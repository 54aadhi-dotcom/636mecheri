package com.mecheri636.offline.ui.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import com.mecheri636.offline.ui.screens.OfflineSpeechEngine
import com.mecheri636.offline.voice.IndianSpokenNormalizer
import com.mecheri636.offline.voice.OfflineTtsManager
import com.mecheri636.offline.voice.TtsSpeedPreset

object OfflineVoiceHelper {
    var enabled: Boolean by mutableStateOf(true)
    var activeLangCode: String by mutableStateOf("ta")
    var speedPreset: TtsSpeedPreset by mutableStateOf(OfflineTtsManager.speedPreset)
    @Volatile private var speedPrefsLoaded: Boolean = false

    private val RUPEE_WORD_23: Map<String, String> = mapOf(
        "en" to "rupees", "ta" to "ரூபாய்", "te" to "రూపాయలు", "kn" to "ರೂಪಾಯಿ",
        "ml" to "രൂപ", "hi" to "रुपये", "pa" to "ਰੁਪਏ", "ur" to "روپے",
        "mai" to "टाका", "doi" to "रुपये", "ks" to "روپیہ", "sa" to "रूप्यकाणि",
        "mr" to "रुपये", "gu" to "રૂપિયા", "kok" to "रुपया", "sd" to "رپيا",
        "bn" to "টাকা", "or" to "ଟଙ୍କା", "as" to "টকা", "ne" to "रुपैयाँ",
        "brx" to "रां", "mni" to "লুপা", "sat" to "टाका"
    )

    private val NON_EDIBLE_WARN_23: Map<String, String> = mapOf(
        "en" to "not for cooking", "ta" to "சமையலுக்கு அல்ல", "te" to "వంటకు కాదు",
        "kn" to "ಅಡುಗೆಗೆ ಅಲ್ಲ", "ml" to "പാചകത്തിന് അല്ല", "hi" to "खाने के लिए नहीं",
        "pa" to "ਖਾਣ ਲਈ ਨਹੀਂ", "ur" to "کھانے کے لیے نہیں", "mai" to "खाय लेल नहि",
        "doi" to "खाने आस्तै नेईं", "ks" to "کھینس خاطرہ نہ", "sa" to "भोजनाय न",
        "mr" to "स्वयंपाकासाठी नाही", "gu" to "રસોઈ માટે નથી", "kok" to "जेवणाखातीर न्हय",
        "sd" to "کاڌي لاءِ ناهي", "bn" to "রান্নার জন্য নয়", "or" to "ରୋଷେଇ ପାଇଁ ନୁହେଁ",
        "as" to "ৰন্ধাৰ বাবে নহয়", "ne" to "पकाउनको लागि होइन", "brx" to "जानो थाखाय नङा",
        "mni" to "চানবা নত্তে", "sat" to "जॉम लागित बाङ"
    )

    fun ensureSpeedLoaded(ctx: Context) {
        OfflineTtsManager.ensureVoicePrefsLoaded(ctx)
        if (speedPrefsLoaded) return
        speedPrefsLoaded = true
        runCatching {
            val sp = ctx.applicationContext.getSharedPreferences("mecheri_ui_prefs", Context.MODE_PRIVATE)
            val saved = sp.getString("tts_speed_preset", null)
            val match = TtsSpeedPreset.values().firstOrNull { it.name == saved }
            if (match != null) {
                speedPreset = match
                OfflineTtsManager.speedPreset = match
            }
        }
    }

    fun setSpeed(preset: TtsSpeedPreset, ctx: Context? = null) {
        speedPreset = preset
        OfflineTtsManager.speedPreset = preset
        if (ctx != null) {
            speedPrefsLoaded = true
            runCatching {
                ctx.applicationContext
                    .getSharedPreferences("mecheri_ui_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("tts_speed_preset", preset.name)
                    .apply()
            }
        }
    }

    @Composable
    fun isSpeakingNow(): Boolean = OfflineTtsManager.isSpeakingFlow.collectAsState().value

    fun stop(ctx: Context? = null) {
        OfflineSpeechEngine.stop(ctx)
    }

    fun toggleEnabled(ctx: Context? = null): Boolean {
        enabled = !enabled
        if (!enabled) {
            OfflineSpeechEngine.stop(ctx)
        }
        return enabled
    }

    fun speakNow(
        ctx: Context,
        text: String,
        langCode: String = activeLangCode,
        safetyClass: Int = ZeroTrustCartValidator.SAFE_NONE
    ) {
        ensureSpeedLoaded(ctx)
        val clean = text.trim()
        if (clean.isEmpty()) return
        val code = langCode.trim().lowercase().ifBlank { "ta" }
        OfflineSpeechEngine.speakOfflineOrChime(ctx, clean, code, safetyClass)
    }

    fun sampleShopSentence(langCode: String): String = when (OfflineTtsManager.normalizeLangCode(langCode)) {
        "ta" -> "நாட்டு தக்காளி, அரை கிலோ, 25 ரூபாய்"
        "te" -> "నాటు టమాటా, అర కిలో, 25 రూపాయలు"
        "kn" -> "ನಾಟಿ ಟೊಮೆಟೊ, ಅರ್ಧ ಕಿಲೋ, 25 ರೂಪಾಯಿ"
        "ml" -> "നാടൻ തക്കാളി, അര കിലോ, 25 രൂപ"
        "hi" -> "देशी टमाटर, आधा किलो, 25 रुपये"
        "pa" -> "ਦੇਸੀ ਟਮਾਟਰ, ਅੱਧਾ ਕਿਲੋ, 25 ਰੁਪਏ"
        "ur" -> "دیسی ٹماٹر، آدھا کلو، 25 روپے"
        "mai" -> "देशी टमाटर, आधा किलो, 25 टाका"
        "doi" -> "देशी टमाटर, अद्धा किलो, 25 रुपये"
        "ks" -> "ٹماٹر، اوٚد کلو، 25 روپیہ"
        "sa" -> "रक्तफलम्, अर्ध किलोग्राम, 25 रूप्यकाणि"
        "mr" -> "देशी टोमॅटो, अर्धा किलो, 25 रुपये"
        "gu" -> "દેશી ટામેટા, અડધો કિલો, 25 રૂપિયા"
        "kok" -> "टोमॅटो, अर्द किलो, 25 रुपया"
        "sd" -> "ٽماٽو، اڌ ڪلو، 25 رپيا"
        "bn" -> "দেশি টমেটো, হাফ কিলো, 25 টাকা"
        "or" -> "ଦେଶୀ ବିଲାତି, ଅଧା କିଲୋ, 25 ଟଙ୍କା"
        "as" -> "থলুৱা বিলাহী, আধা কিলো, 25 টকা"
        "ne" -> "लोकल गोलभेडा, आधा किलो, 25 रुपैयाँ"
        "brx" -> "टमाटर, 500 ग्राम, 25 रां"
        "mni" -> "খামেন অসিনবা, তংখাই কিলো, 25 লুপা"
        "sat" -> "टमाटर, 500 ग्राम, 25 टाका"
        else -> "Country Tomato, half kilo, 25 rupees"
    }

    fun buildAmountLine(
        langCode: String,
        label: String,
        amountPaise: Long,
        speakZero: Boolean = false
    ): String {
        val code = OfflineTtsManager.normalizeLangCode(langCode)
        val parts = ArrayList<String>(2)
        if (label.isNotBlank()) parts.add(label.trim())
        val absPaise = kotlin.math.abs(amountPaise)
        if (absPaise > 0L || speakZero) {
            parts.add(IndianSpokenNormalizer.formatRupeesPaise(absPaise, code))
        }
        return parts.joinToString(", ")
    }

    fun speakAmount(
        ctx: Context,
        label: String,
        amountPaise: Long,
        speakZero: Boolean = false,
        forceSpeak: Boolean = true
    ) {
        if (!enabled && !forceSpeak) return
        ensureSpeedLoaded(ctx)
        val code = activeLangCode.trim().lowercase().ifBlank { "ta" }
        val spoken = buildAmountLine(code, label, amountPaise, speakZero)
        if (spoken.isNotBlank()) {
            OfflineSpeechEngine.speakOfflineOrChime(ctx, spoken, code, ZeroTrustCartValidator.SAFE_NONE)
        }
    }

    /**
     * Pure-JVM 23-language builder strictly for the 6 core fields:
     * Product Name, Seller Label, Selling ₹, Qty, Non-Edible Warning.
     */
    fun buildCoreSpokenLine(
        langCode: String,
        displayName: String,
        slotLabel: String = "",
        sellingPaise: Long = 0L,
        qtyText: String = "",
        isNonEdible: Boolean = false
    ): String {
        val code = langCode.trim().lowercase().ifBlank { "ta" }
        val parts = ArrayList<String>(5)
        if (displayName.isNotBlank()) parts.add(displayName.trim())
        if (slotLabel.isNotBlank()) parts.add(slotLabel.trim())
        if (qtyText.isNotBlank()) parts.add(qtyText.trim())
        if (sellingPaise > 0L) {
            parts.add(IndianSpokenNormalizer.formatRupeesPaise(sellingPaise, code))
        }
        if (isNonEdible) {
            parts.add(NON_EDIBLE_WARN_23[code] ?: NON_EDIBLE_WARN_23["en"]!!)
        }
        return parts.joinToString(", ")
    }

    fun speakCoreProductLine(
        ctx: Context,
        displayName: String,
        slotLabel: String = "",
        sellingPaise: Long = 0L,
        qtyText: String = "",
        isNonEdible: Boolean = false,
        forceSpeak: Boolean = false
    ) {
        if (!enabled && !forceSpeak) return
        ensureSpeedLoaded(ctx)
        val code = activeLangCode.trim().lowercase().ifBlank { "ta" }
        val spoken = buildCoreSpokenLine(code, displayName, slotLabel, sellingPaise, qtyText, isNonEdible)
        val safety = if (isNonEdible) ZeroTrustCartValidator.SAFE_NON_EDIBLE_POOJA else ZeroTrustCartValidator.SAFE_NONE
        OfflineSpeechEngine.speakOfflineOrChime(ctx, spoken, code, safety)
    }

    fun speak(
        ctx: Context,
        textTa: String,
        textEn: String = textTa,
        preferTamil: Boolean = true,
        safetyClass: Int = ZeroTrustCartValidator.SAFE_NONE
    ) {
        if (!enabled) return
        ensureSpeedLoaded(ctx)
        val spec = PanIndiaLanguageEngine.byCode(activeLangCode)
        val useTa = activeLangCode == "ta" && preferTamil && textTa.isNotBlank()
        val spoken = if (useTa) textTa else textEn.ifBlank { textTa }
        val tag = if (useTa) "ta" else if (activeLangCode == "en") "en" else spec.code
        OfflineSpeechEngine.speakOfflineOrChime(ctx, spoken, tag, safetyClass)
    }
}
