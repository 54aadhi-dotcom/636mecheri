package com.mecheri636.offline.qr

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.theme.CatalogOnlyQrSafetyBanner
import com.mecheri636.offline.ui.theme.Core6Palette
import kotlinx.coroutines.delay

@Composable
fun AsyncQrImageBox(
    payload: String,
    contentDescription: String,
    sizeDp: Dp,
    sizePx: Int = 512,
    paddingDp: Dp = 10.dp,
    tonalElevationDp: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val bmp = rememberAsyncQrBitmap(payload, sizePx)
    val img = remember(bmp) { bmp?.asImageBitmap() }
    // HARD LOCK: Always pure #FFFFFF white quiet-zone even in pitch-black #000000 OLED Dark Mode
    Surface(
        color = Core6Palette.QrPureWhite,
        contentColor = Core6Palette.QrPureBlack,
        tonalElevation = 0.dp,
        shadowElevation = tonalElevationDp,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(12.dp))
    ) {
        if (img != null) {
            Image(img, contentDescription, Modifier.size(sizeDp).padding(paddingDp))
        } else {
            Box(Modifier.size(sizeDp).padding(paddingDp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp, color = Core6Palette.QrPureBlack)
            }
        }
    }
}

@Composable
fun MultiFrameQrBox(
    frames: List<String>,
    contentDescription: String,
    sizeDp: Dp,
    singleFrameCaption: (String) -> String,
    multiFrameCaption: (Int, Int) -> String,
    sizePx: Int = 512,
    paddingDp: Dp = 10.dp,
    tonalElevationDp: Dp = 0.dp,
    showNoMoneyBanner: Boolean = true
) {
    if (frames.isEmpty()) return
    val qrCtx = LocalContext.current
    DisposableEffect(qrCtx) {
        ScannerCameraHelper.setWindowBrightness(qrCtx, 0.90f)
        onDispose {
            ScannerCameraHelper.setWindowBrightness(qrCtx, WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }
    var idx by remember(frames) { mutableStateOf(0) }
    var paused by remember(frames) { mutableStateOf(false) }
    var slowMode by remember { mutableStateOf(false) }
    val safeIdx = idx.coerceIn(0, frames.lastIndex)
    val payload = frames[safeIdx]

    LaunchedEffect(frames, paused, slowMode) {
        if (frames.size <= 1) return@LaunchedEffect
        if (paused) {
            delay(45_000L)
            paused = false
        } else {
            while (true) {
                delay(if (slowMode) 2000L else 1200L)
                idx = (idx + 1) % frames.size
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showNoMoneyBanner) {
            CatalogOnlyQrSafetyBanner()
        }
        AsyncQrImageBox(payload, contentDescription, sizeDp, sizePx, paddingDp, tonalElevationDp)
        Text(
            if (frames.size > 1) multiFrameCaption(safeIdx + 1, frames.size) + (if (paused) " (Paused)" else "")
            else singleFrameCaption(payload),
            color = MaterialTheme.colorScheme.primary
        )
        if (frames.size > 1) {
            val pad = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    { idx = if (safeIdx <= 0) frames.lastIndex else safeIdx - 1; paused = true },
                    contentPadding = pad,
                    modifier = Modifier.height(32.dp)
                ) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("◀ Prev", "◀ Prev"), fontSize = 11.sp) }
                FilledTonalButton(
                    { paused = !paused },
                    contentPadding = pad,
                    modifier = Modifier.height(32.dp)
                ) { Text(if (paused) "▶ Play" else "⏸ Pause", fontSize = 11.sp) }
                OutlinedButton(
                    { idx = (safeIdx + 1) % frames.size; paused = true },
                    contentPadding = pad,
                    modifier = Modifier.height(32.dp)
                ) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Next ▶", "Next ▶"), fontSize = 11.sp) }
                OutlinedButton(
                    { slowMode = !slowMode },
                    contentPadding = pad,
                    modifier = Modifier.height(32.dp)
                ) { Text(if (slowMode) "2.0s" else "1.2s", fontSize = 11.sp) }
            }
        }
    }
}
