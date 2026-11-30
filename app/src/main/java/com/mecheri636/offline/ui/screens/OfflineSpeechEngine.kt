package com.mecheri636.offline.ui.screens

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import com.mecheri636.offline.ui.catalog.LangMode
import java.util.Locale

class LangModeStore(context: Context) {
    private val prefs = context.getSharedPreferences("mecheri636_lang", Context.MODE_PRIVATE)
    fun load(): LangMode = LangMode.fromCode(prefs.getString("mode_code", "ta_en"))
    fun save(mode: LangMode) { prefs.edit().putString("mode_code", mode.code).apply() }
}

object OfflineSpeechEngine {
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false

    fun speakOfflineOrChime(context: Context, text: String, langCode: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val engine = tts
        if (engine != null && ready) {
            if (!trySpeakOffline(engine, clean, langCode)) PosSoundFeedback.beepPaid()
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
                    if (!trySpeakOffline(inst, clean, langCode)) PosSoundFeedback.beepPaid()
                } else {
                    PosSoundFeedback.beepPaid()
                }
            }
        }.onFailure { PosSoundFeedback.beepPaid() }
    }

    private fun trySpeakOffline(engine: TextToSpeech, text: String, langCode: String): Boolean = runCatching {
        val loc = Locale(langCode, "IN")
        val offlineVoice = engine.voices?.firstOrNull { v ->
            !v.isNetworkConnectionRequired && v.locale.language.equals(loc.language, ignoreCase = true)
        } ?: return@runCatching false
        engine.voice = offlineVoice
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "mecheri636_offline") == TextToSpeech.SUCCESS
    }.getOrDefault(false)
}
