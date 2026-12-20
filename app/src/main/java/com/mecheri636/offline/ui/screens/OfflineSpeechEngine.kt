package com.mecheri636.offline.ui.screens

import android.content.Context
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import com.mecheri636.offline.ui.catalog.LangMode
import com.mecheri636.offline.voice.OfflineTtsManager

class LangModeStore(context: Context) {
    private val prefs = context.getSharedPreferences("mecheri636_lang", Context.MODE_PRIVATE)
    fun load(): LangMode = LangMode.fromCode(prefs.getString("mode_code", "ta_en"))
    fun save(mode: LangMode) { prefs.edit().putString("mode_code", mode.code).apply() }
}

object OfflineSpeechEngine {
    fun speakOfflineOrChime(
        context: Context,
        text: String,
        langCode: String,
        safetyClass: Int = ZeroTrustCartValidator.SAFE_NONE
    ) {
        OfflineTtsManager.speak(
            context = context,
            rawText = text,
            langCode = langCode,
            safetyClass = safetyClass,
            onFallbackChime = { PosSoundFeedback.beepPaid() }
        )
    }
}
