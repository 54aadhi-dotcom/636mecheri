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
import java.util.Locale

enum class TtsSpeedPreset(val rate: Float) {
    SLOW(0.85f),
    NORMAL(1.0f),
    FAST(1.15f)
}

/**
 * Production 100% Offline 23-Language TTS Manager:
 * - Strictly locks KEY_FEATURE_EMBEDDED_SYNTHESIS = true & KEY_FEATURE_NETWORK_SYNTHESIS = false.
 * - Mandatory open-speaker privacy masking (< 1 ms AudioManager earphone check).
 * - Hazard / Non-Edible Pooja 0.25s ToneGenerator double-beep.
 * - AudioFocus ducking, muted-volume warning check, call pause/resume, and MIUI-safe fallback.
 */
object OfflineTtsManager {

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false
    @Volatile private var pausedForCall: Boolean = false
    @Volatile private var lastUtterance: Triple<String, String, Int>? = null
    @Volatile var speedPreset: TtsSpeedPreset = TtsSpeedPreset.NORMAL
    @Volatile var discreetShopMode: Boolean = true

    private var activeFocusRequest: AudioFocusRequest? = null

    /**
     * Pure deterministic masking rule (unit-testable on JVM without Android framework).
     * Never announces privacy-sensitive hygiene items on an open speaker.
     */
    fun applyPrivacyMask(
        rawText: String,
        safetyClass: Int,
        langCode: String,
        isPrivateAudioConnected: Boolean
    ): String {
        val isSensitive = safetyClass == ZeroTrustCartValidator.SAFE_PRIVACY || containsSensitiveKeyword(rawText)
        if (!isSensitive || isPrivateAudioConnected) return rawText
        return when (langCode.trim().lowercase()) {
            "ta" -> "தனிப்பட்ட பராமரிப்புப் பொருள், திரையில் பார்க்கவும்"
            "hi" -> "पर्सनल केयर पैक, स्क्रीन देखें"
            "te" -> "పర్సనల్ కేర్ ప్యాక్, స్క్రీన్ చూడండి"
            "kn" -> "ಪರ್ಸನಲ್ ಕೇರ್ ಪ್ಯಾಕ್, ಸ್ಕ್ರೀನ್ ನೋಡಿ"
            "ml" -> "പേഴ്സണൽ കെയർ പാക്ക്, സ്ക്രീൻ നോക്കുക"
            "bn" -> "পার্সোনাল কেয়ার প্যাক, স্ক্রিন দেখুন"
            "mr" -> "पर्सनल केअर पॅक, स्क्रीन पहा"
            "gu" -> "પર્સનલ કેર પેક, સ્ક્રીન જુઓ"
            else -> "Personal care item, check screen"
        }
    }

    private fun containsSensitiveKeyword(text: String): Boolean {
        val low = text.lowercase(Locale.US)
        return "sanitary" in low || "panty liner" in low || "adult diaper" in low ||
            "சானிட்டரி" in low || "நாப்கின்" in low
    }

    /**
     * < 1 ms AudioManager output-device check: true ONLY for wired/Bluetooth/USB earphones.
     */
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

    fun isOfflineVoiceAvailable(langCode: String): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        return selectOfflineVoice(engine, langCode) != null
    }

    fun pauseForCall() {
        pausedForCall = true
        runCatching { tts?.stop() }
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
        onFallbackChime: (() -> Unit)? = null
    ) {
        if (pausedForCall) return
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        lastUtterance = Triple(clean, langCode, safetyClass)

        val privateAudio = isPrivateAudioConnected(context)
        val masked = applyPrivacyMask(clean, safetyClass, langCode, privateAudio)
        val normalized = IndianSpokenNormalizer.normalizeFreeText(masked, langCode)

        if (safetyClass == ZeroTrustCartValidator.SAFE_HAZARD_CHEM ||
            safetyClass == ZeroTrustCartValidator.SAFE_NON_EDIBLE_POOJA
        ) {
            playHazardDoubleBeep()
        }

        val engine = tts
        if (engine != null && ready) {
            if (!speakInternal(context, engine, normalized, langCode)) {
                onFallbackChime?.invoke()
            }
            return
        }

        runCatching {
            val appCtx = context.applicationContext
            var created: TextToSpeech? = null
            created = TextToSpeech(appCtx) { status ->
                val inst = created
                if (status == TextToSpeech.SUCCESS && inst != null) {
                    tts = inst
                    ready = true
                    inst.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) { abandonFocus(appCtx) }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { abandonFocus(appCtx) }
                    })
                    if (!speakInternal(appCtx, inst, normalized, langCode)) {
                        onFallbackChime?.invoke()
                    }
                } else {
                    onFallbackChime?.invoke()
                }
            }
        }.onFailure { onFallbackChime?.invoke() }
    }

    private fun speakInternal(context: Context, engine: TextToSpeech, text: String, langCode: String): Boolean =
        runCatching {
            val voice = selectOfflineVoice(engine, langCode) ?: return@runCatching false
            val voiceLang = voice.locale.language.lowercase(Locale.US)
            val bridged = BrahmiScriptBridge.bridgeForTts(text, voiceLang)

            engine.voice = voice
            engine.setSpeechRate(speedPreset.rate)
            requestDuckFocus(context)

            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true")
                putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
            }
            engine.speak(bridged, TextToSpeech.QUEUE_FLUSH, params, "m636_tts") == TextToSpeech.SUCCESS
        }.getOrDefault(false)

    private fun selectOfflineVoice(engine: TextToSpeech, langCode: String): Voice? {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { !it.isNetworkConnectionRequired }
        if (voices.isEmpty()) return null

        val primary = langCode.trim().lowercase(Locale.US)
        val fallbacks = listOf(primary, fallbackLangFor(primary), "hi", "en")
        for (code in fallbacks.distinct()) {
            val inMatch = voices.firstOrNull {
                it.locale.language.equals(code, ignoreCase = true) &&
                    it.locale.country.equals("IN", ignoreCase = true)
            }
            if (inMatch != null) return inMatch
            val anyMatch = voices.firstOrNull { it.locale.language.equals(code, ignoreCase = true) }
            if (anyMatch != null) return anyMatch
        }
        return voices.firstOrNull()
    }

    private fun fallbackLangFor(code: String): String = when (code) {
        "as", "mni", "or" -> "bn"
        "kok" -> "mr"
        "ks", "sd" -> "ur"
        "mai", "doi", "brx", "sa", "sat", "pa", "ne" -> "hi"
        else -> "en"
    }

    private fun playHazardDoubleBeep() {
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
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }
}
