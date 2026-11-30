package com.mecheri636.offline.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.abs

@Composable
fun SmartSuggestTextField(
    value: String, onValueChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, suggestions: List<SuggestChip> = emptyList(),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    forceShowControls: Boolean = false, showFocusJump: Boolean = true,
    onPickSuggestion: ((SuggestChip) -> Unit)? = null,
    sliderSlot: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focusMgr = LocalFocusManager.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(value, onValueChange, label = { Text(label) }, keyboardOptions = keyboardOptions, singleLine = true, modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused })
        if (focused && (suggestions.isNotEmpty() || showFocusJump)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showFocusJump) {
                    SuggestionChip({ runCatching { focusMgr.moveFocus(FocusDirection.Previous) } }, { Text("↑", fontSize = 11.sp, fontWeight = FontWeight.Bold) })
                    SuggestionChip({ runCatching { focusMgr.moveFocus(FocusDirection.Next) } }, { Text("↓", fontSize = 11.sp, fontWeight = FontWeight.Bold) })
                }
                suggestions.forEach { c -> SuggestionChip({ if (onPickSuggestion != null) onPickSuggestion(c) else onValueChange(c.value) }, { Text(c.label, fontSize = 11.sp) }) }
            }
        }
        if (focused && (imeOpen || forceShowControls) && sliderSlot != null) sliderSlot()
    }
}

@Composable
fun TenStopCapsuleSlider(
    title: String, currentValue: Double, minVal: Double, maxVal: Double,
    step: Double = 1.0, resetValue: Double = minVal, unitSuffix: String = "",
    onValueCommitted: (Double) -> Unit, modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val primary = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val dotCol = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val frac = PillSliderMath.valueToFraction(currentValue, minVal, maxVal)
    var lastStop by remember { mutableStateOf<Int?>(null) }
    Column(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text("${PillSliderMath.formatCleanDecimal(currentValue)}$unitSuffix (${(frac * 100f).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton({ runCatching { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }; onValueCommitted((currentValue - step).coerceIn(minVal, maxVal)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("−", fontWeight = FontWeight.Bold) }
            Box(Modifier.weight(1f).height(28.dp)
                .pointerInput(minVal, maxVal, step, resetValue) {
                    detectTapGestures(
                        onDoubleTap = { runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }; onValueCommitted(resetValue.coerceIn(minVal, maxVal)) },
                        onTap = { pos -> val (sn, st) = PillSliderMath.snapFractionToTenStop(pos.x / size.width.toFloat().coerceAtLeast(1f)); if (st != null) runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }; onValueCommitted(PillSliderMath.fractionToValue(sn, minVal, maxVal, step)) }
                    )
                }
                .pointerInput(minVal, maxVal, step) {
                    detectHorizontalDragGestures { ch, _ -> ch.consume(); val (sn, st) = PillSliderMath.snapFractionToTenStop(ch.position.x / size.width.toFloat().coerceAtLeast(1f)); if (st != null && st != lastStop) { lastStop = st; runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } } else if (st == null) lastStop = null; onValueCommitted(PillSliderMath.fractionToValue(sn, minVal, maxVal, step)) }
                }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.height / 2f
                    drawRoundRect(trackBg, cornerRadius = CornerRadius(r, r), size = size)
                    drawRoundRect(primary.copy(alpha = 0.85f), cornerRadius = CornerRadius(r, r), size = Size((size.width * frac).coerceIn(size.height.coerceAtMost(size.width), size.width), size.height))
                    for (i in 1..9) drawCircle(dotCol, 2.5f, Offset(size.width * (i / 10f), size.height / 2f))
                }
            }
            FilledTonalButton({ runCatching { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }; onValueCommitted((currentValue + step).coerceIn(minVal, maxVal)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun LinkedCashUpiSlider(
    totalPaise: Long, cashPercent: Int, lockedExact: Boolean,
    onToggleLock: (Boolean) -> Unit, onSplitChanged: (Int, Long, Long) -> Unit
) {
    val (cP, uP) = PillSliderMath.splitCashUpiPaise(totalPaise, cashPercent)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Cash $cashPercent% (₹${PillSliderMath.formatCleanDecimal(cP / 100.0)}) ↔ UPI ${100 - cashPercent}% (₹${PillSliderMath.formatCleanDecimal(uP / 100.0)})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            FilterChip(!lockedExact, { onToggleLock(!lockedExact) }, { Text(if (lockedExact) "Locked" else "Unlock Exact", fontSize = 10.sp) })
        }
        if (lockedExact && totalPaise > 0L) {
            TenStopCapsuleSlider("Cash Share", cashPercent.toDouble(), 0.0, 100.0, 5.0, 50.0, "%", { v ->
                val p = v.toInt().coerceIn(0, 100)
                val (c, u) = PillSliderMath.splitCashUpiPaise(totalPaise, p)
                onSplitChanged(p, c, u)
            })
        }
    }
}

@Composable
fun CenteredOffsetSlider(
    title: String, baseValue: Double, maxOffset: Double,
    step: Double, unitSuffix: String, onApplyValue: (Double) -> Unit
) {
    var offset by remember(baseValue) { mutableStateOf(0.0) }
    TenStopCapsuleSlider("$title (${if (offset >= 0) "+" else ""}${PillSliderMath.formatCleanDecimal(offset)}$unitSuffix)", offset, -maxOffset, maxOffset, step, 0.0, unitSuffix, { n ->
        offset = n
        onApplyValue((baseValue + n).coerceAtLeast(0.0))
    })
}

@Composable
fun InfiniteRulerSlider(
    title: String, currentValue: Double, stepValue: Double = 50.0,
    unitPrefix: String = "₹", onValueChanged: (Double) -> Unit
) {
    val view = LocalView.current; val primary = MaterialTheme.colorScheme.primary; val bg = MaterialTheme.colorScheme.surfaceVariant
    var accumPx by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("$title (Drag ↔)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text("$unitPrefix${PillSliderMath.formatCleanDecimal(currentValue)}", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(28.dp).pointerInput(currentValue, stepValue) {
            detectHorizontalDragGestures(onDragEnd = { accumPx = 0f }, onHorizontalDrag = { ch, dx ->
                ch.consume(); accumPx += dx
                if (abs(accumPx) >= 24f) {
                    val nxt = PillSliderMath.applyInfiniteRulerDelta(currentValue, accumPx, 24f, stepValue)
                    accumPx = 0f; runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }; onValueChanged(nxt)
                }
            })
        }) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(bg, cornerRadius = CornerRadius(14f, 14f))
                for (i in 1..15) {
                    val x = size.width * (i / 16f); val tall = i % 4 == 0
                    drawLine(primary.copy(alpha = if (tall) 0.8f else 0.35f), Offset(x, if (tall) 4f else 10f), Offset(x, size.height - if (tall) 4f else 10f), if (tall) 3f else 1.5f)
                }
            }
        }
    }
}

@Composable
fun VerticalPillSlider(label: String, percent: Int, onPercentChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current; val primary = MaterialTheme.colorScheme.primary; val track = MaterialTheme.colorScheme.surfaceVariant
    val frac = percent.coerceIn(10, 100) / 100f; var lastStop by remember { mutableStateOf<Int?>(null) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.width(44.dp).height(120.dp).pointerInput(Unit) {
            detectVerticalDragGestures { ch, _ ->
                ch.consume()
                val (sn, st) = PillSliderMath.snapFractionToTenStop(1f - (ch.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f))
                if (st != null && st != lastStop) { lastStop = st; runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } }
                onPercentChange((sn * 100f).toInt().coerceIn(10, 100))
            }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.width / 2f; val fh = (size.height * frac).coerceIn(size.width.coerceAtMost(size.height), size.height)
                drawRoundRect(track, cornerRadius = CornerRadius(r, r), size = size)
                drawRoundRect(primary.copy(alpha = 0.88f), Offset(0f, size.height - fh), Size(size.width, fh), CornerRadius(r, r))
            }
        }
        Text("$percent%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
    }
}
