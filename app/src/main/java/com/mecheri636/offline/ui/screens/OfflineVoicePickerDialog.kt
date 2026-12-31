package com.mecheri636.offline.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.ui.catalog.OfflineVoiceHelper
import com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.voice.OfflineTtsManager

@Composable
fun OfflineVoicePickerDialog(
    langCode: String,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val normCode = remember(langCode) { OfflineTtsManager.normalizeLangCode(langCode) }
    val spec = remember(normCode) { PanIndiaLanguageEngine.byCode(normCode) }
    val readyTick by OfflineTtsManager.voicesReadyTick.collectAsState()
    val isSpeaking = OfflineVoiceHelper.isSpeakingNow()

    var engineReady by remember { mutableStateOf(OfflineTtsManager.isEngineReady()) }
    var selectedVoice by remember(normCode, readyTick) {
        mutableStateOf(OfflineTtsManager.getPreferredVoice(normCode))
    }
    var allowFallback by remember(readyTick) {
        mutableStateOf(OfflineTtsManager.allowCrossLangFallback)
    }

    LaunchedEffect(normCode) {
        OfflineTtsManager.warmUp(ctx) {
            engineReady = OfflineTtsManager.isEngineReady()
        }
    }
    LaunchedEffect(readyTick) {
        engineReady = OfflineTtsManager.isEngineReady()
    }
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(ctx) }
    }

    val options = remember(normCode, readyTick, engineReady) {
        if (engineReady) OfflineTtsManager.listOfflineVoiceOptions(normCode) else emptyList()
    }
    val hasVoice = remember(normCode, readyTick, engineReady, options) {
        engineReady && (options.isNotEmpty() || OfflineTtsManager.hasNativeOrFamilyOfflineVoice(normCode))
    }
    val familyCode = remember(normCode) { OfflineTtsManager.familyFallbackFor(normCode) }
    val isFamilyUsed = options.firstOrNull()?.isFamilyFallback == true

    fun openAndroidTtsSettings() {
        val intents = listOf(
            OfflineTtsManager.buildTtsSettingsIntent(),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        var launched = false
        for (itx in intents) {
            if (runCatching { ctx.startActivity(itx); true }.getOrDefault(false)) {
                launched = true
                break
            }
        }
        if (!launched) {
            val errMsg = PanIndiaStrings.bi(
                "Open phone Settings → Accessibility → Text-to-speech",
                "போன் அமைப்புகள் → Accessibility → Text-to-speech திறக்கவும்",
                normCode
            )
            runCatching { Toast.makeText(ctx, errMsg, Toast.LENGTH_LONG).show() }
        }
    }

    Dialog(onDismissRequest = { OfflineVoiceHelper.stop(ctx); onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🎙️ " + PanIndiaStrings.biText("Offline Voice & Quality", "ஆஃப்லைன் குரல் & தரம்"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            lineHeight = 1.35.em,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${spec.nativeName} (${spec.enName})",
                            fontSize = 12.sp,
                            lineHeight = 1.35.em,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { OfflineVoiceHelper.stop(ctx); onDismiss() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text("✕", fontWeight = FontWeight.Bold)
                    }
                }

                val statusBg = when {
                    !engineReady -> MaterialTheme.colorScheme.surfaceVariant
                    hasVoice && !isFamilyUsed -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    hasVoice && isFamilyUsed -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val statusTitle = when {
                            !engineReady -> "⏳ " + PanIndiaStrings.biText(
                                "Checking offline voices on phone...",
                                "போனில் உள்ள ஆஃப்லைன் குரல்களைச் சரிபார்க்கிறது..."
                            )
                            hasVoice && !isFamilyUsed -> "✅ " + PanIndiaStrings.biText(
                                "${options.size.coerceAtLeast(1)} offline voice(s) ready",
                                "${options.size.coerceAtLeast(1)} ஆஃப்லைன் குரல்(கள்) தயார்"
                            )
                            hasVoice && isFamilyUsed -> {
                                val famName = familyCode?.let { PanIndiaLanguageEngine.byCode(it).nativeName } ?: ""
                                "ℹ️ " + PanIndiaStrings.biText(
                                    "Using $famName script-family voice (${options.size})",
                                    "$famName எழுத்துக் குடும்பக் குரல் (${options.size})"
                                )
                            }
                            else -> "⚠️ " + PanIndiaStrings.biText(
                                "Offline voice pack not installed on this phone",
                                "இந்த போனில் ஆஃப்லைன் குரல் பேக் நிறுவப்படவில்லை"
                            )
                        }
                        Text(
                            text = statusTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 1.35.em
                        )
                        if (engineReady && !hasVoice) {
                            Text(
                                text = PanIndiaStrings.biText(
                                    "Tap TTS Settings → Google Speech Services → Install voice data → download ${spec.enName} once.",
                                    "TTS அமைப்பு → Google Speech Services → Install voice data → ${spec.nativeName} ஒருமுறை பதிவிறக்கவும்."
                                ),
                                fontSize = 11.5.sp,
                                lineHeight = 1.35.em
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (engineReady && options.isNotEmpty()) {
                        val autoSelected = selectedVoice == null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (autoSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (autoSelected) 1.5.dp else 1.dp,
                                color = if (autoSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    OfflineTtsManager.setPreferredVoice(ctx, normCode, null)
                                    selectedVoice = null
                                    val sample = OfflineVoiceHelper.sampleShopSentence(normCode)
                                    OfflineVoiceHelper.speakNow(ctx, sample, normCode)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = (if (autoSelected) "✓ " else "") + PanIndiaStrings.biText(
                                            "Auto (Best Offline Quality)",
                                            "தானியங்கி (உயர்ந்த தரம்)"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        lineHeight = 1.35.em,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = PanIndiaStrings.biText(
                                            "Automatically picks highest quality local voice",
                                            "மிக உயர்ந்த தர ஆஃப்லைன் குரலைத் தானாகத் தேரும்"
                                        ),
                                        fontSize = 11.sp,
                                        lineHeight = 1.35.em,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("🔊", fontSize = 14.sp)
                            }
                        }

                        options.forEach { opt ->
                            val isSel = selectedVoice == opt.name
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        OfflineTtsManager.setPreferredVoice(ctx, normCode, opt.name)
                                        selectedVoice = opt.name
                                        val sample = OfflineVoiceHelper.sampleShopSentence(normCode)
                                        OfflineVoiceHelper.speakNow(ctx, sample, normCode)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${if (isSel) "✓ " else ""}Voice ${opt.indexNum} • ${opt.qualityLabel}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            lineHeight = 1.35.em,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${opt.localeTag} • ${opt.shortCode}",
                                            fontSize = 11.sp,
                                            lineHeight = 1.35.em,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text("🔊", fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    FilterChip(
                        selected = allowFallback,
                        onClick = {
                            val next = !allowFallback
                            allowFallback = next
                            OfflineTtsManager.setAllowCrossLangFallback(ctx, next)
                        },
                        label = {
                            Text(
                                text = (if (allowFallback) "✓ " else "") + PanIndiaStrings.biText(
                                    "Allow Fallback Accent (if pack missing)",
                                    "மாற்று மொழி உச்சரிப்பை அனுமதி (பேக் இல்லாதபோது)"
                                ),
                                fontSize = 11.sp,
                                lineHeight = 1.35.em,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { openAndroidTtsSettings() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "⚙️ " + PanIndiaStrings.biText("TTS Settings", "TTS அமைப்பு"),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (isSpeaking) {
                                OfflineVoiceHelper.stop(ctx)
                            } else {
                                val sample = OfflineVoiceHelper.sampleShopSentence(normCode)
                                OfflineVoiceHelper.speakNow(ctx, sample, normCode)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isSpeaking) {
                                "⏹️ " + PanIndiaStrings.biText("Stop", "நிறுத்து")
                            } else {
                                "🔊 " + PanIndiaStrings.biText("Test Voice", "குரல் சோதனை")
                            },
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
