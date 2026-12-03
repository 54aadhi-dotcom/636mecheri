package com.mecheri636.offline.ui.catalog

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mecheri636.offline.ui.screens.OfflineSpeechEngine

object OfflineVoiceHelper {
    var enabled: Boolean by mutableStateOf(true)

    fun speak(ctx: Context, textTa: String, textEn: String = textTa, preferTamil: Boolean = true) {
        if (!enabled) return
        val useTa = preferTamil && textTa.isNotBlank()
        OfflineSpeechEngine.speakOfflineOrChime(ctx, if (useTa) textTa else textEn, if (useTa) "ta" else "en")
    }
}
