package com.mecheri636.offline.ui.screens

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartFloatingOverlay(
    uiMode: UiExperienceMode,
    visible: Boolean,
    liveBillPaise: Long,
    privacyVeilOn: Boolean,
    onTogglePos: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSurvival: () -> Unit,
    onTogglePrivacyVeil: () -> Unit,
    isPosOpen: Boolean = false,
    isSeller: Boolean = true,
    onOpenLang: () -> Unit = {}
) {
    if (!visible || uiMode == UiExperienceMode.BASIC) return
    val ctx = LocalContext.current
    val dens = LocalDensity.current
    val fabPrefs = remember(ctx) { ctx.getSharedPreferences("mecheri636_fab_pos", Context.MODE_PRIVATE) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var fx by remember { mutableFloatStateOf(fabPrefs.getFloat("orb_x", 0.84f).coerceIn(0.05f, 0.92f)) }
    var fy by remember { mutableFloatStateOf(fabPrefs.getFloat("orb_y", 0.56f).coerceIn(0.12f, 0.78f)) }
    var rx by remember { mutableFloatStateOf(fabPrefs.getFloat("rem_x", 0.62f).coerceIn(0.05f, 0.72f)) }
    var ry by remember { mutableFloatStateOf(fabPrefs.getFloat("rem_y", 0.34f).coerceIn(0.14f, 0.70f)) }
    var menuOpen by remember { mutableStateOf(false) }
    var remoteOpen by remember { mutableStateOf(false) }
    var showExplainer by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).onSizeChanged { boxSize = it }) {
        val orbPx = with(dens) { 52.dp.toPx() }
        val maxX = (boxSize.width - orbPx).coerceAtLeast(1f)
        val maxY = (boxSize.height - orbPx).coerceAtLeast(1f)
        val curX = (fx * maxX).roundToInt()
        val curY = (fy * maxY).roundToInt()

        Column(
            modifier = Modifier
                .offset { IntOffset(curX, curY) }
                .pointerInput(boxSize) {
                    detectDragGestures(
                        onDragEnd = { fabPrefs.edit().putFloat("orb_x", fx).putFloat("orb_y", fy).apply() }
                    ) { change, drag ->
                        change.consume()
                        if (boxSize.width > 0 && boxSize.height > 0) {
                            fx = ((fx * maxX + drag.x) / maxX).coerceIn(0.02f, 0.98f)
                            fy = ((fy * maxY + drag.y) / maxY).coerceIn(0.08f, 0.84f)
                        }
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (uiMode == UiExperienceMode.PRO && menuOpen) {
                Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 8.dp, shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (isSeller && !isPosOpen) IconButton({ menuOpen = false; onTogglePos() }, Modifier.size(36.dp)) { Text("⚡", fontSize = 15.sp) }
                        IconButton({ menuOpen = false; remoteOpen = !remoteOpen }, Modifier.size(36.dp)) { Text("✥", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        IconButton({ menuOpen = false; showExplainer = true }, Modifier.size(36.dp)) { Text("🔊", fontSize = 15.sp) }
                        IconButton({ menuOpen = false; onOpenLang() }, Modifier.size(36.dp)) { Text("🌐", fontSize = 15.sp) }
                        IconButton({ menuOpen = false; onOpenControlCenter() }, Modifier.size(36.dp)) { Text("🎛️", fontSize = 15.sp) }
                        IconButton({ menuOpen = false; onTogglePrivacyVeil() }, Modifier.size(36.dp)) { Text(if (privacyVeilOn) "🔒" else "👁️", fontSize = 15.sp) }
                        if (isSeller) IconButton({ menuOpen = false; onOpenAdmin() }, Modifier.size(36.dp)) { Text("⚙️", fontSize = 15.sp) }
                        IconButton({ menuOpen = false; onOpenSurvival() }, Modifier.size(36.dp)) { Text("🛠", fontSize = 15.sp) }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                tonalElevation = 8.dp,
                shadowElevation = 6.dp,
                color = if (uiMode == UiExperienceMode.PRO) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(48.dp).combinedClickable(
                    onClick = {
                        if (uiMode == UiExperienceMode.PRO) menuOpen = !menuOpen
                        else { showExplainer = true; OfflineVoiceHelper.speak(ctx, "சின்னங்கள் உதவி", "Symbol Guide") }
                    },
                    onLongClick = { onOpenControlCenter() }
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (uiMode == UiExperienceMode.PRO) {
                        val badge = when {
                            menuOpen -> "✕"
                            !isPosOpen && isSeller && liveBillPaise > 0L -> "₹${liveBillPaise / 100L}"
                            else -> "⚡"
                        }
                        Text(badge, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = if (badge.length > 3) 10.sp else 14.sp)
                    } else {
                        Text("🔊👁️", fontSize = 13.sp)
                    }
                }
            }
        }

        if (uiMode == UiExperienceMode.PRO && remoteOpen) {
            val remW = with(dens) { 126.dp.toPx() }
            val maxRX = (boxSize.width - remW).coerceAtLeast(1f)
            val maxRY = (boxSize.height - remW).coerceAtLeast(1f)
            Surface(
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 10.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                modifier = Modifier
                    .offset { IntOffset((rx * maxRX).roundToInt(), (ry * maxRY).roundToInt()) }
                    .pointerInput(boxSize) {
                        detectDragGestures(
                            onDragEnd = { fabPrefs.edit().putFloat("rem_x", rx).putFloat("rem_y", ry).apply() }
                        ) { change, drag ->
                            change.consume()
                            if (boxSize.width > 0 && boxSize.height > 0) {
                                rx = ((rx * maxRX + drag.x) / maxRX).coerceIn(0.02f, 0.98f)
                                ry = ((ry * maxRY + drag.y) / maxRY).coerceIn(0.08f, 0.82f)
                            }
                        }
                    }
            ) {
                Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.size(32.dp))
                        FilledTonalIconButton({ DirectionalRemoteBus.emit("UP") }, Modifier.size(34.dp)) { Text("↑", fontWeight = FontWeight.ExtraBold) }
                        IconButton({ remoteOpen = false }, Modifier.size(32.dp)) { Text("✕", fontSize = 11.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton({ DirectionalRemoteBus.emit("LEFT") }, Modifier.size(34.dp)) { Text("←", fontWeight = FontWeight.ExtraBold) }
                        FilledIconButton({ DirectionalRemoteBus.emit("OK") }, Modifier.size(34.dp)) { Text("●", fontSize = 12.sp) }
                        FilledTonalIconButton({ DirectionalRemoteBus.emit("RIGHT") }, Modifier.size(34.dp)) { Text("→", fontWeight = FontWeight.ExtraBold) }
                    }
                    FilledTonalIconButton({ DirectionalRemoteBus.emit("DOWN") }, Modifier.size(34.dp)) { Text("↓", fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
    }

    if (showExplainer) TapToExplainDialog { showExplainer = false }
}
