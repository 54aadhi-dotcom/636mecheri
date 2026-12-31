package com.mecheri636.offline.ui.screens

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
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
    private fun showToastMain(context: Context, msg: String) {
        runCatching {
            val appCtx = context.applicationContext
            Handler(Looper.getMainLooper()).post {
                runCatching { Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show() }
            }
        }
    }

    fun stop(context: Context? = null) {
        OfflineTtsManager.stop(context)
    }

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
            onVolumeMuted = {
                val msg = PanIndiaStrings.bi(
                    "Phone volume is 0 — raise media volume",
                    "போன் ஒலி 0-இல் உள்ளது — வால்யூம் உயர்த்தவும்",
                    langCode
                )
                showToastMain(context, msg)
            },
            onFallbackChime = {
                PosSoundFeedback.beepPaid()
                val spec = com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.byCode(langCode)
                val msg = PanIndiaStrings.bi(
                    "${spec.nativeName}: Offline voice not installed — open 🎙️ Voice & Quality → TTS Settings",
                    "${spec.nativeName}: ஆஃப்லைன் குரல் இல்லை — 🎙️ குரல் & தரம் → Android TTS அமைப்பைத் திறக்கவும்",
                    langCode
                )
                showToastMain(context, msg)
            }
        )
    }
}
