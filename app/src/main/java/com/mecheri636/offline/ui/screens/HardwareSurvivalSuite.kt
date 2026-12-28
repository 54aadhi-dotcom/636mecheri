package com.mecheri636.offline.ui.screens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.qr.MultiFrameQrBox
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EdgeFlashType { NONE, ADD_BLUE, PAID_GREEN, WARN_AMBER }

data class HardwareSurvivalConfig(
    val flip180: Boolean = false,
    val safeInsetDp: Int = 0,
    val edgeFlashEnabled: Boolean = true
)

object HardwareSurvivalMath {
    const val EDGE_FLASH_MS = 180L
    const val DOUBLE_TAP_WAKE_MS = 450L

    fun clampSafeInsetDp(dp: Int): Int = when {
        dp <= 0 -> 0
        else -> dp.coerceIn(16, 48)
    }

    fun isDoubleTapWake(firstTapMs: Long, secondTapMs: Long, windowMs: Long = DOUBLE_TAP_WAKE_MS): Boolean =
        firstTapMs > 0L && secondTapMs >= firstTapMs && (secondTapMs - firstTapMs) <= windowMs

    fun isCriticalBattery(levelPct: Int, isCharging: Boolean): Boolean =
        !isCharging && levelPct in 1..5

    fun buildEmergencySmsSummary(
        shopName: String,
        orders: Int,
        cashPaise: Long,
        upiPaise: Long,
        netPaise: Long,
        batteryPct: Int
    ): String =
        "636mecheri SOS (${batteryPct}% bat) ${shopName.ifBlank { "Shop" }}: " +
            "Orders=$orders, Cash=${CatalogFilterEngine.formatRs(cashPaise)}, " +
            "UPI=${CatalogFilterEngine.formatRs(upiPaise)}, Net=${CatalogFilterEngine.formatRs(netPaise)}"
}

object EdgeFlashBus {
    private val _pulse = MutableStateFlow(0L to EdgeFlashType.NONE)
    val pulse = _pulse.asStateFlow()

    fun emit(type: EdgeFlashType) {
        _pulse.value = System.nanoTime() to type
    }
}

class HardwareSurvivalStore(context: Context) {
    private val prefs = context.getSharedPreferences("mecheri636_survival", Context.MODE_PRIVATE)

    fun load(): HardwareSurvivalConfig = HardwareSurvivalConfig(
        flip180 = prefs.getBoolean("flip_180", false),
        safeInsetDp = HardwareSurvivalMath.clampSafeInsetDp(prefs.getInt("safe_inset_dp", 0)),
        edgeFlashEnabled = prefs.getBoolean("edge_flash", true)
    )

    fun save(cfg: HardwareSurvivalConfig) {
        prefs.edit()
            .putBoolean("flip_180", cfg.flip180)
            .putInt("safe_inset_dp", HardwareSurvivalMath.clampSafeInsetDp(cfg.safeInsetDp))
            .putBoolean("edge_flash", cfg.edgeFlashEnabled)
            .apply()
    }
}

fun readBatteryStatus(context: Context): Pair<Int, Boolean> {
    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull() ?: return 100 to false
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val pct = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else 100
    return pct to charging
}

@Composable
fun EdgeFlashOverlay(enabled: Boolean) {
    val pulse by EdgeFlashBus.pulse.collectAsState()
    val view = LocalView.current
    var activeType by remember { mutableStateOf(EdgeFlashType.NONE) }

    LaunchedEffect(pulse.first, enabled) {
        if (!enabled || pulse.second == EdgeFlashType.NONE) return@LaunchedEffect
        activeType = pulse.second
        val haptic = when (pulse.second) {
            EdgeFlashType.PAID_GREEN -> HapticFeedbackConstants.LONG_PRESS
            EdgeFlashType.WARN_AMBER -> HapticFeedbackConstants.LONG_PRESS
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        runCatching { view.performHapticFeedback(haptic) }
        delay(HardwareSurvivalMath.EDGE_FLASH_MS)
        activeType = EdgeFlashType.NONE
    }

    if (activeType != EdgeFlashType.NONE) {
        val color = when (activeType) {
            EdgeFlashType.PAID_GREEN -> Color(0xFF00E676)
            EdgeFlashType.ADD_BLUE -> Color(0xFF29B6F6)
            EdgeFlashType.WARN_AMBER -> Color(0xFFFFB300)
            EdgeFlashType.NONE -> Color.Transparent
        }
        Box(modifier = Modifier.fillMaxSize().border(10.dp, color))
    }
}

@Composable
fun OledDimCurtainOverlay(active: Boolean, onWake: () -> Unit) {
    if (!active) return
    var lastTapMs by remember { mutableLongStateOf(0L) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures {
                    val now = System.currentTimeMillis()
                    if (HardwareSurvivalMath.isDoubleTapWake(lastTapMs, now)) {
                        lastTapMs = 0L
                        onWake()
                    } else {
                        lastTapMs = now
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            "OLED Curtain ON\nDouble-tap to wake",
            color = Color(0xFF262626),
            fontSize = 12.sp
        )
    }
}

@Composable
fun HardwareSurvivalDialog(
    config: HardwareSurvivalConfig,
    batteryPct: Int,
    sosFrames: List<String>,
    smsSummary: String,
    onUpdateConfig: (HardwareSurvivalConfig) -> Unit,
    onEnableOledCurtain: () -> Unit,
    onOpenVaultBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var showSosQr by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Hardware Survival", "பாதுகாப்பு கருவிகள்"), fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("180° Screen Flip", "180° Screen Flip"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Avoid cracked lower touch", "Avoid cracked lower touch"), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = config.flip180, onCheckedChange = { onUpdateConfig(config.copy(flip180 = it)) })
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Safe-Inset Padding: ${config.safeInsetDp} dp", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 16, 24, 36, 48).forEach { dp ->
                            FilterChip(
                                selected = config.safeInsetDp == dp,
                                onClick = { onUpdateConfig(config.copy(safeInsetDp = dp)) },
                                label = { Text("${dp}dp", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Edge Flash & Haptics (180ms)", "Edge Flash & Haptics (180ms)"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("For broken speaker / loud market", "For broken speaker / loud market"), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = config.edgeFlashEnabled, onCheckedChange = { onUpdateConfig(config.copy(edgeFlashEnabled = it)) })
                }
                OutlinedButton(
                    onClick = { EdgeFlashBus.emit(EdgeFlashType.PAID_GREEN) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Test Green Edge Flash", "Test Green Edge Flash"), fontSize = 12.sp) }

                HorizontalDivider()

                Button(
                    onClick = { onDismiss(); onEnableOledCurtain() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("OLED Dim Curtain (Power Btn)", "OLED Dim Curtain (Power Btn)"), fontSize = 12.sp) }

                HorizontalDivider()

                Text("Emergency Handoff (Battery: $batteryPct%)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showSosQr = !showSosQr },
                        modifier = Modifier.weight(1f)
                    ) { Text(if (showSosQr) "Hide SOS QR" else "SOS Shop QR", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                                    putExtra("sms_body", com.mecheri636.offline.legal.LegalShareDisclaimerHelper.appendBilingualDisclaimer(smsSummary))
                                }
                                com.mecheri636.offline.security.AppLockManager(ctx).markExternalAppSwitch()
                                ctx.startActivity(sms)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("1-SMS Owner", "1-SMS Owner"), fontSize = 11.sp) }
                }
                OutlinedButton(
                    onClick = { onDismiss(); onOpenVaultBackup() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Open Backup Vault (0% Net Tab)", "Open Backup Vault (0% Net Tab)"), fontSize = 11.sp) }

                if (showSosQr && sosFrames.isNotEmpty()) {
                    MultiFrameQrBox(sosFrames, "SOS Shop QR", 190.dp, { "SOS X1 (${it.length}B)" }, { c, t -> "SOS $c/$t" }, 420, 8.dp)
                } else if (showSosQr) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Add 1+ priced item to build SOS Shop QR.", "Add 1+ priced item to build SOS Shop QR."), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
