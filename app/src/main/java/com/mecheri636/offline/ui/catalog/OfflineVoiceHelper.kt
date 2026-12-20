package com.mecheri636.offline.ui.catalog

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import com.mecheri636.offline.ui.screens.OfflineSpeechEngine
import com.mecheri636.offline.voice.OfflineTtsManager
import com.mecheri636.offline.voice.TtsSpeedPreset

object OfflineVoiceHelper {
    var enabled: Boolean by mutableStateOf(true)
    var activeLangCode: String by mutableStateOf("ta")

    fun setSpeed(preset: TtsSpeedPreset) {
        OfflineTtsManager.speedPreset = preset
    }

    fun speak(
        ctx: Context,
        textTa: String,
        textEn: String = textTa,
        preferTamil: Boolean = true,
        safetyClass: Int = ZeroTrustCartValidator.SAFE_NONE
    ) {
        if (!enabled) return
        val spec = PanIndiaLanguageEngine.byCode(activeLangCode)
        val useTa = activeLangCode == "ta" && preferTamil && textTa.isNotBlank()
        val spoken = if (useTa) textTa else textEn.ifBlank { textTa }
        val tag = if (useTa) "ta" else if (activeLangCode == "en") "en" else spec.ttsTag
        OfflineSpeechEngine.speakOfflineOrChime(ctx, spoken, tag, safetyClass)
    }
}
