package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Rotation-safe ModalBottomSheet wrapper for Activities with android:configChanges.
 * Prevents Material 3 1.2.x Bug 292204649 (left-half Landscape pinning & off-right
 * Portrait clipping) by recreating the sheet window cleanly on (orientation, screenWidthDp)
 * changes while keeping callers' hoisted state and active TTS speech intact.
 * Intentionally excludes screenHeightDp from the key so opening the IME keyboard never resets the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RotationSafeModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    windowInsets: WindowInsets = BottomSheetDefaults.windowInsets,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalConfiguration.current
    val effectiveMaxWidth = minOf(sheetMaxWidth, config.screenWidthDp.dp)
    key(config.orientation, config.screenWidthDp) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            sheetMaxWidth = effectiveMaxWidth,
            shape = shape,
            containerColor = containerColor,
            windowInsets = windowInsets,
            dragHandle = dragHandle,
            content = content
        )
    }
}
