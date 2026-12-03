package com.mecheri636.offline.ui.catalog

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mecheri636.offline.ui.screens.OfflineSpeechEngine

object OfflineVoiceHelper {
    var enabled: Boolean by mutableStateOf(true)
    var activeLangCode: String by mutableStateOf("ta")

    fun speak(ctx: Context, textTa: String, textEn: String = textTa, preferTamil: Boolean = true) {
        if (!enabled) return
        val spec = PanIndiaLanguageEngine.byCode(activeLangCode)
        val useTa = activeLangCode == "ta" && preferTamil && textTa.isNotBlank()
        val spoken = if (useTa) textTa else textEn.ifBlank { textTa }
        val tag = if (useTa) "ta" else if (activeLangCode == "en") "en" else spec.ttsTag
        OfflineSpeechEngine.speakOfflineOrChime(ctx, spoken, tag)
    }
}
