package com.mecheri636.offline.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class TtsSpeedPreset(val rate: Float) {
    SLOW(0.85f),
    NORMAL(1.0f),
    FAST(1.15f)
}

data class OfflineVoiceCandidate(
    val name: String,
    val language: String,
    val country: String,
    val quality: Int,
    val latency: Int,
    val isNetworkRequired: Boolean,
    val isNotInstalled: Boolean
)

data class OfflineVoiceOption(
    val name: String,
    val indexNum: Int,
    val localeTag: String,
    val qualityLabel: String,
    val shortCode: String,
    val isFamilyFallback: Boolean
)

/**
 * Production 100% Offline 23-Language TTS Manager:
 * - Strictly locks KEY_FEATURE_EMBEDDED_SYNTHESIS = true & KEY_FEATURE_NETWORK_SYNTHESIS = false.
 * - Filters out uninstalled stub voices (KEY_FEATURE_NOT_INSTALLED) and ranks QUALITY_VERY_HIGH first.
 * - Supports persistent per-language preferred voice selection + optional cross-language fallback.
 * - Mandatory open-speaker privacy masking across all 23 languages (< 1 ms earphone check).
 * - Hazard / Non-Edible Pooja 0.25s ToneGenerator double-beep + AudioFocus ducking.
 */
object OfflineTtsManager {

    private const val PREFS_NAME = "mecheri_ui_prefs"
    private const val PREF_VOICE_PREFIX = "tts_voice_"
    private const val PREF_ALLOW_FALLBACK = "tts_allow_fallback"

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false
    @Volatile private var initInFlight: Boolean = false
    @Volatile private var pausedForCall: Boolean = false
    @Volatile private var lastUtterance: Triple<String, String, Int>? = null
    @Volatile private var speakGeneration: Int = 0
    @Volatile private var activeUtteranceId: String = ""
    @Volatile private var voicePrefsLoaded: Boolean = false
    @Volatile var speedPreset: TtsSpeedPreset = TtsSpeedPreset.NORMAL
    @Volatile var discreetShopMode: Boolean = true
    @Volatile var allowCrossLangFallback: Boolean = false

    private val preferredVoices = ConcurrentHashMap<String, String>()
    private val pendingReadyCallbacks = mutableListOf<() -> Unit>()

    val isSpeakingFlow = MutableStateFlow(false)
    val voicesReadyTick = MutableStateFlow(0)

    private var activeFocusRequest: AudioFocusRequest? = null

    fun normalizeLangCode(raw: String): String =
        raw.trim().lowercase(Locale.US).substringBefore('-').substringBefore('_').ifBlank { "en" }

    fun familyFallbackFor(code: String): String? = when (normalizeLangCode(code)) {
        "as", "mni" -> "bn"
        "kok" -> "mr"
        "ks", "sd" -> "ur"
        "mai", "doi", "brx", "sa", "sat" -> "hi"
        else -> null
    }

    fun rankBestCandidate(
        candidates: List<OfflineVoiceCandidate>,
        langCode: String,
        preferredVoiceName: String? = null,
        allowCrossLangFallback: Boolean = false
    ): OfflineVoiceCandidate? {
        val usable = candidates.filter { !it.isNetworkRequired && !it.isNotInstalled }
        if (usable.isEmpty()) return null

        val primary = normalizeLangCode(langCode)
        val tiers = buildList {
            add(primary)
            familyFallbackFor(primary)?.let { add(it) }
            if (allowCrossLangFallback) {
                add("hi")
                add("en")
            }
        }.distinct()

        for (code in tiers) {
            val matches = usable.filter { normalizeLangCode(it.language) == code }
            if (matches.isNotEmpty()) {
                if (!preferredVoiceName.isNullOrBlank()) {
                    matches.firstOrNull { it.name == preferredVoiceName }?.let { return it }
                }
                return sortCandidatesByQuality(matches).first()
            }
        }
        return if (allowCrossLangFallback) sortCandidatesByQuality(usable).firstOrNull() else null
    }

    fun sortCandidatesByQuality(list: List<OfflineVoiceCandidate>): List<OfflineVoiceCandidate> =
        list.sortedWith(
            compareByDescending<OfflineVoiceCandidate> { it.country.equals("IN", ignoreCase = true) }
                .thenByDescending { it.quality }
                .thenBy { it.latency }
                .thenBy { it.name }
        )

    fun qualityLabelFor(quality: Int): String = when {
        quality >= Voice.QUALITY_VERY_HIGH -> "Very High"
        quality >= Voice.QUALITY_HIGH -> "High"
        quality >= Voice.QUALITY_NORMAL -> "Normal"
        quality >= Voice.QUALITY_LOW -> "Low"
        else -> "Basic"
    }

    fun shortCodeFromVoiceName(name: String): String {
        val parts = name.lowercase(Locale.US).split('-', '_').filter { it.isNotBlank() }
        val filtered = parts.filterNot {
            it in setOf("local", "network", "x", "in", "us", "gb", "au", "language", "voice") || it.length == 2
        }
        return (filtered.firstOrNull() ?: parts.lastOrNull() ?: name).take(10)
    }

    fun ensureVoicePrefsLoaded(context: Context) {
        if (voicePrefsLoaded) return
        voicePrefsLoaded = true
        runCatching {
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            allowCrossLangFallback = sp.getBoolean(PREF_ALLOW_FALLBACK, false)
            sp.all.forEach { (k, v) ->
                if (k.startsWith(PREF_VOICE_PREFIX) && v is String && v.isNotBlank()) {
                    val code = normalizeLangCode(k.removePrefix(PREF_VOICE_PREFIX))
                    preferredVoices[code] = v
                }
            }
        }
    }

    fun getPreferredVoice(langCode: String): String? = preferredVoices[normalizeLangCode(langCode)]

    fun setPreferredVoice(context: Context, langCode: String, voiceName: String?) {
        ensureVoicePrefsLoaded(context)
        val code = normalizeLangCode(langCode)
        val clean = voiceName?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == null) preferredVoices.remove(code) else preferredVoices[code] = clean
        runCatching {
            val ed = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            if (clean == null) ed.remove("$PREF_VOICE_PREFIX$code") else ed.putString("$PREF_VOICE_PREFIX$code", clean)
            ed.apply()
        }
        voicesReadyTick.value += 1
    }

    fun setAllowCrossLangFallback(context: Context, allow: Boolean) {
        ensureVoicePrefsLoaded(context)
        allowCrossLangFallback = allow
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_ALLOW_FALLBACK, allow)
                .apply()
        }
        voicesReadyTick.value += 1
    }

    fun isEngineReady(): Boolean = tts != null && ready

    fun warmUp(context: Context, onReady: (() -> Unit)? = null) {
        ensureVoicePrefsLoaded(context)
        if (tts != null && ready) {
            voicesReadyTick.value += 1
            onReady?.invoke()
            return
        }
        synchronized(pendingReadyCallbacks) {
            if (onReady != null) pendingReadyCallbacks.add(onReady)
            if (initInFlight) return
            initInFlight = true
        }
        runCatching {
            val appCtx = context.applicationContext
            var created: TextToSpeech? = null
            created = TextToSpeech(appCtx) { status ->
                val inst = created
                val callbacks: List<() -> Unit>
                synchronized(pendingReadyCallbacks) {
                    initInFlight = false
                    if (status == TextToSpeech.SUCCESS && inst != null) {
                        tts = inst
                        ready = true
                        attachProgressListener(appCtx, inst)
                    }
                    callbacks = pendingReadyCallbacks.toList()
                    pendingReadyCallbacks.clear()
                }
                voicesReadyTick.value += 1
                callbacks.forEach { cb -> runCatching { cb() } }
            }
        }.onFailure {
            synchronized(pendingReadyCallbacks) {
                initInFlight = false
                pendingReadyCallbacks.clear()
            }
        }
    }

    fun listOfflineVoiceOptions(langCode: String): List<OfflineVoiceOption> {
        val engine = tts ?: return emptyList()
        if (!ready) return emptyList()
        val usable = extractUsableCandidates(engine)
        if (usable.isEmpty()) return emptyList()

        val primary = normalizeLangCode(langCode)
        val nativeMatches = sortCandidatesByQuality(usable.filter { normalizeLangCode(it.language) == primary })
        val isFamily: Boolean
        val chosen = if (nativeMatches.isNotEmpty()) {
            isFamily = false
            nativeMatches
        } else {
            val fam = familyFallbackFor(primary)
            if (fam != null) {
                isFamily = true
                sortCandidatesByQuality(usable.filter { normalizeLangCode(it.language) == fam })
            } else {
                isFamily = false
                emptyList()
            }
        }

        return chosen.mapIndexed { idx, c ->
            val tag = if (c.country.isNotBlank()) "${c.language}-${c.country}" else c.language
            OfflineVoiceOption(
                name = c.name,
                indexNum = idx + 1,
                localeTag = tag,
                qualityLabel = qualityLabelFor(c.quality),
                shortCode = shortCodeFromVoiceName(c.name),
                isFamilyFallback = isFamily
            )
        }
    }

    fun hasNativeOrFamilyOfflineVoice(langCode: String): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        val primary = normalizeLangCode(langCode)
        if (selectOfflineVoice(engine, primary, allowFallbackOverride = false) != null) return true
        val tiers = listOfNotNull(primary, familyFallbackFor(primary)).distinct()
        return tiers.any { code ->
            val availIn = runCatching { engine.isLanguageAvailable(Locale(code, "IN")) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            val availAny = runCatching { engine.isLanguageAvailable(Locale(code)) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            availIn >= TextToSpeech.LANG_AVAILABLE || availAny >= TextToSpeech.LANG_AVAILABLE
        }
    }

    fun applyPrivacyMask(
        rawText: String,
        safetyClass: Int,
        langCode: String,
        isPrivateAudioConnected: Boolean
    ): String {
        val isSensitive = safetyClass == ZeroTrustCartValidator.SAFE_PRIVACY || containsSensitiveKeyword(rawText)
        if (!isSensitive || isPrivateAudioConnected) return rawText
        return when (normalizeLangCode(langCode)) {
            "ta" -> "தனிப்பட்ட பராமரிப்புப் பொருள், திரையில் பார்க்கவும்"
            "hi" -> "पर्सनल केयर पैक, स्क्रीन देखें"
            "te" -> "పర్సనల్ కేర్ ప్యాక్, స్క్రీన్ చూడండి"
            "kn" -> "ಪರ್ಸನಲ್ ಕೇರ್ ಪ್ಯಾಕ್, ಸ್ಕ್ರೀನ್ ನೋಡಿ"
            "ml" -> "പേഴ്സണൽ കെയർ പാക്ക്, സ്ക്രീൻ നോക്കുക"
            "bn" -> "পার্সোনাল কেয়ার প্যাক, স্ক্রিন দেখুন"
            "mr" -> "पर्सनल केअर पॅक, स्क्रीन पहा"
            "gu" -> "પર્સનલ કેર પેક, સ્ક્રીન જુઓ"
            "pa" -> "ਪਰਸਨਲ ਕੇਅਰ ਪੈਕ, ਸਕਰੀਨ ਦੇਖੋ"
            "ur" -> "پرسنل کیئر پیک، اسکرین دیکھیں"
            "mai" -> "पर्सनल केयर पैक, स्क्रीन देखू"
            "doi" -> "पर्सनल केयर पैक, स्क्रीन दिक्खो"
            "ks" -> "پرسنل کیئر پیک، اسکرین وُچھو"
            "sa" -> "वैयक्तिकवस्तु, पटले पश्यतु"
            "kok" -> "पर्सनल केअर पॅक, स्क्रीन पळयात"
            "sd" -> "پرسنل ڪيئر پيڪ، اسڪرين ڏسو"
            "or" -> "ପର୍ସନାଲ୍ କେୟାର୍ ପ୍ୟାକ୍, ସ୍କ୍ରିନ୍ ଦେଖନ୍ତୁ"
            "as" -> "পাৰ্চনেল কেয়াৰ পেক, স্ক্ৰীণ চাওক"
            "ne" -> "पर्सनल केयर प्याक, स्क्रिन हेर्नुहोस्"
            "brx" -> "पार्सनेल केयार पेक, स्क्रिन नाय"
            "mni" -> "পার্সনেল কেয়ার পেক, স্ক্রিন য়েংউ"
            "sat" -> "पार्सनेल केयार पेक, स्क्रीन नेल मे"
            else -> "Personal care item, check screen"
        }
    }

    private fun containsSensitiveKeyword(text: String): Boolean {
        val low = text.lowercase(Locale.US)
        return "sanitary" in low || "panty liner" in low || "adult diaper" in low ||
            "சானிட்டரி" in low || "நாப்கின்" in low
    }

    fun isPrivateAudioConnected(context: Context): Boolean = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        outputs.any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> (Build.VERSION.SDK_INT >= 26 && dev.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                    (Build.VERSION.SDK_INT >= 31 && dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        }
    }.getOrDefault(false)

    fun isMediaVolumeMuted(context: Context): Boolean = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    }.getOrDefault(false)

    fun buildTtsSettingsIntent(): Intent =
        Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun isOfflineVoiceAvailable(langCode: String): Boolean = hasNativeOrFamilyOfflineVoice(langCode)

    fun stop(context: Context? = null) {
        speakGeneration += 1
        activeUtteranceId = ""
        isSpeakingFlow.value = false
        runCatching { tts?.stop() }
        if (context != null) abandonFocus(context.applicationContext)
    }

    fun pauseForCall() {
        pausedForCall = true
        stop(null)
    }

    fun resumeAfterCall(context: Context) {
        pausedForCall = false
        val last = lastUtterance ?: return
        speak(context, last.first, last.second, last.third)
    }

    fun speak(
        context: Context,
        rawText: String,
        langCode: String,
        safetyClass: Int = ZeroTrustCartValidator.SAFE_NONE,
        onFallbackChime: (() -> Unit)? = null,
        onVolumeMuted: (() -> Unit)? = null
    ) {
        if (pausedForCall) return
        ensureVoicePrefsLoaded(context)
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        if (isMediaVolumeMuted(context)) {
            onVolumeMuted?.invoke()
        }
        val normCode = normalizeLangCode(langCode)
        lastUtterance = Triple(clean, normCode, safetyClass)
        val myGen = speakGeneration + 1
        speakGeneration = myGen
        val uttId = "m636_tts_$myGen"

        val privateAudio = isPrivateAudioConnected(context)
        val masked = applyPrivacyMask(clean, safetyClass, normCode, privateAudio)
        val normalized = IndianSpokenNormalizer.normalizeFreeText(masked, normCode)

        if (safetyClass == ZeroTrustCartValidator.SAFE_HAZARD_CHEM ||
            safetyClass == ZeroTrustCartValidator.SAFE_NON_EDIBLE_POOJA
        ) {
            playHazardDoubleBeep()
        }

        val engine = tts
        if (engine != null && ready) {
            if (!speakInternal(context, engine, normalized, normCode, uttId)) {
                isSpeakingFlow.value = false
                onFallbackChime?.invoke()
            }
            return
        }

        val appCtx = context.applicationContext
        warmUp(appCtx) {
            val inst = tts
            if (speakGeneration == myGen) {
                if (inst == null || !ready || !speakInternal(appCtx, inst, normalized, normCode, uttId)) {
                    isSpeakingFlow.value = false
                    onFallbackChime?.invoke()
                }
            }
        }
    }

    private fun attachProgressListener(appCtx: Context, inst: TextToSpeech) {
        inst.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == activeUtteranceId) {
                    isSpeakingFlow.value = true
                }
            }
            override fun onDone(utteranceId: String?) {
                if (utteranceId == activeUtteranceId) {
                    isSpeakingFlow.value = false
                    abandonFocus(appCtx)
                }
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == activeUtteranceId) {
                    isSpeakingFlow.value = false
                    abandonFocus(appCtx)
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == activeUtteranceId) {
                    isSpeakingFlow.value = false
                    abandonFocus(appCtx)
                }
            }
        })
    }

    private fun speakInternal(
        context: Context,
        engine: TextToSpeech,
        text: String,
        langCode: String,
        utteranceId: String
    ): Boolean =
        runCatching {
            val primary = normalizeLangCode(langCode)
            val voice = selectOfflineVoice(engine, primary, allowFallbackOverride = null)
            val voiceLang: String
            if (voice != null) {
                voiceLang = normalizeLangCode(voice.locale.language)
                engine.voice = voice
            } else {
                voiceLang = selectOfflineLocaleFallback(engine, primary) ?: return@runCatching false
            }
            val bridged = BrahmiScriptBridge.bridgeForTts(text, voiceLang)

            engine.setSpeechRate(speedPreset.rate)
            requestDuckFocus(context)

            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true")
                putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
            }
            activeUtteranceId = utteranceId
            isSpeakingFlow.value = true
            val ok = engine.speak(bridged, TextToSpeech.QUEUE_FLUSH, params, utteranceId) == TextToSpeech.SUCCESS
            if (!ok) {
                isSpeakingFlow.value = false
            }
            ok
        }.getOrDefault(false)

    private fun selectOfflineLocaleFallback(engine: TextToSpeech, langCode: String): String? {
        val primary = normalizeLangCode(langCode)
        val candidates = buildList {
            add(primary)
            familyFallbackFor(primary)?.let { add(it) }
            if (allowCrossLangFallback) {
                add("hi")
                add("en")
            }
        }.distinct()
        for (code in candidates) {
            val locIn = Locale(code, "IN")
            val availIn = runCatching { engine.isLanguageAvailable(locIn) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (availIn >= TextToSpeech.LANG_AVAILABLE) {
                val res = runCatching { engine.setLanguage(locIn) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (res >= TextToSpeech.LANG_AVAILABLE) return code
            }
            val locAny = Locale(code)
            val availAny = runCatching { engine.isLanguageAvailable(locAny) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (availAny >= TextToSpeech.LANG_AVAILABLE) {
                val res = runCatching { engine.setLanguage(locAny) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (res >= TextToSpeech.LANG_AVAILABLE) return code
            }
        }
        return null
    }

    private fun isVoiceNotInstalled(v: Voice): Boolean {
        val feats = runCatching { v.features }.getOrNull().orEmpty()
        return TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in feats ||
            feats.any { it.equals("notInstalled", ignoreCase = true) }
    }

    private fun extractUsableCandidates(engine: TextToSpeech): List<OfflineVoiceCandidate> {
        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        return rawVoices.map { v ->
            OfflineVoiceCandidate(
                name = v.name,
                language = v.locale?.language ?: "",
                country = v.locale?.country ?: "",
                quality = v.quality,
                latency = v.latency,
                isNetworkRequired = v.isNetworkConnectionRequired,
                isNotInstalled = isVoiceNotInstalled(v)
            )
        }.filter { !it.isNetworkRequired && !it.isNotInstalled }
    }

    private fun selectOfflineVoice(
        engine: TextToSpeech,
        langCode: String,
        allowFallbackOverride: Boolean? = null
    ): Voice? {
        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (rawVoices.isEmpty()) return null
        val byName = rawVoices.associateBy { it.name }
        val candidates = rawVoices.map { v ->
            OfflineVoiceCandidate(
                name = v.name,
                language = v.locale?.language ?: "",
                country = v.locale?.country ?: "",
                quality = v.quality,
                latency = v.latency,
                isNetworkRequired = v.isNetworkConnectionRequired,
                isNotInstalled = isVoiceNotInstalled(v)
            )
        }
        val primary = normalizeLangCode(langCode)
        val allowFb = allowFallbackOverride ?: allowCrossLangFallback
        val picked = rankBestCandidate(
            candidates = candidates,
            langCode = primary,
            preferredVoiceName = preferredVoices[primary],
            allowCrossLangFallback = allowFb
        ) ?: return null
        return byName[picked.name]
    }

    fun playHazardDoubleBeep() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 250)
            val beepPosted = runCatching {
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                    { runCatching { tg.release() } },
                    380L
                )
            }.getOrDefault(false)
            if (!beepPosted) runCatching { tg.release() }
        }
    }

    private fun requestDuckFocus(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .build()
                activeFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }
    }

    private fun abandonFocus(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }

    fun shutdown() {
        speakGeneration += 1
        activeUtteranceId = ""
        isSpeakingFlow.value = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
        initInFlight = false
    }
}
