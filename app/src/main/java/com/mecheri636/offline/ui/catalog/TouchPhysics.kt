package com.mecheri636.offline.ui.catalog
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*
object TouchPresets {
    val WEIGHT_KG = listOf("100g" to 100L, "250g" to 250L, "500g" to 500L, "1kg" to 1000L, "2kg" to 2000L)
    val QTY_UNIT = listOf("1" to 1000L, "2" to 2000L, "3" to 3000L, "5" to 5000L, "10" to 10000L)
    val RATE_DELTA = listOf("-₹10" to -1000L, "-₹5" to -500L, "0" to 0L, "+₹5" to 500L, "+₹10" to 1000L)
    val KOORU = listOf("₹10" to 1000L, "₹20" to 2000L, "₹30" to 3000L, "₹50" to 5000L)
    val TARE = listOf("-100g" to -100L, "-150g" to -150L, "-200g" to -200L, "-250g" to -250L)
}
@Composable fun Modifier.instantTapOrHoldRepeat(onStep: () -> Unit): Modifier {
    val step by rememberUpdatedState(onStep); val h = LocalHapticFeedback.current
    return pointerInput(Unit) { coroutineScope { awaitEachGesture {
        val d = awaitFirstDown(false); var fired = false; var moved = false
        val job = launch { delay(400L); var g = 240L; while (true) { fired = true; h.performHapticFeedback(HapticFeedbackType.TextHandleMove); step(); delay(g); g = (g - 30L).coerceAtLeast(85L) } }
        while (true) { val ch = awaitPointerEvent().changes.firstOrNull { it.id == d.id }; if (ch == null || !ch.pressed) break; if ((ch.position - d.position).getDistance() > viewConfiguration.touchSlop) { moved = true; break } }
        job.cancel(); if (!fired && !moved) step()
    } } }
}
@Composable fun Modifier.headerMultiTap(onDoubleTap: (() -> Unit)? = null, onTripleTap: (() -> Unit)? = null): Modifier {
    val dbl by rememberUpdatedState(onDoubleTap); val tri by rememberUpdatedState(onTripleTap)
    return pointerInput(Unit) { coroutineScope { var n = 0; var last = 0L; var pJob: Job? = null; awaitEachGesture {
        val d = awaitFirstDown(false); var ok = true
        while (true) { val ch = awaitPointerEvent().changes.firstOrNull { it.id == d.id }; if (ch == null || !ch.pressed) break; if ((ch.position - d.position).getDistance() > viewConfiguration.touchSlop) { ok = false; break } }
        if (ok) { val now = System.currentTimeMillis(); n = if (now - last < 440L) n + 1 else 1; last = now; pJob?.cancel()
            if (n >= 3 && tri != null) { n = 0; tri?.invoke() } else if (n == 2 && dbl != null) { if (tri == null) { n = 0; dbl?.invoke() } else pJob = launch { delay(260L); n = 0; dbl?.invoke() } } }
    } } }
}
@Composable fun Modifier.touchHoldSlideScrub(steps: List<Pair<String, Long>>, startIndex: Int = 0, onTapDefault: () -> Unit, onPreview: (String?) -> Unit, onCommit: (Long) -> Unit): Modifier =
    touchHoldSlideScrub(steps, startIndex, false, onTapDefault, onPreview, onCommit)
@Composable fun Modifier.touchHoldSlideScrub(steps: List<Pair<String, Long>>, startIndex: Int = 0, requireHoldBeforeScrub: Boolean, onTapDefault: () -> Unit, onPreview: (String?) -> Unit, onCommit: (Long) -> Unit): Modifier {
    val st by rememberUpdatedState(steps); val tap by rememberUpdatedState(onTapDefault); val prev by rememberUpdatedState(onPreview); val com by rememberUpdatedState(onCommit)
    val h = LocalHapticFeedback.current; val stepPx = with(LocalDensity.current) { 36.dp.toPx() }
    return pointerInput(startIndex, requireHoldBeforeScrub) { coroutineScope { awaitEachGesture {
        val d = awaitFirstDown(false); var sc = false; var abort = false; var idx = -1
        val hj = launch { delay(if (requireHoldBeforeScrub) 320L else 260L); if (!abort && st.isNotEmpty()) { sc = true; idx = startIndex.coerceIn(0, st.lastIndex); h.performHapticFeedback(HapticFeedbackType.LongPress); prev(st[idx].first) } }
        while (true) { val ch = awaitPointerEvent().changes.firstOrNull { it.id == d.id }; if (ch == null || !ch.pressed) break
            val dx = ch.position.x - d.position.x; val dy = ch.position.y - d.position.y
            if (!sc && abs(dy) > viewConfiguration.touchSlop * 1.5f && abs(dy) > abs(dx)) { abort = true; break }
            if (!sc && !requireHoldBeforeScrub && abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy) && st.isNotEmpty()) { sc = true; hj.cancel(); idx = startIndex.coerceIn(0, st.lastIndex); h.performHapticFeedback(HapticFeedbackType.LongPress) }
            if (sc && st.isNotEmpty()) { ch.consume(); val ni = (startIndex + ((dx - dy * 0.35f) / stepPx).roundToInt()).coerceIn(0, st.lastIndex); if (ni != idx) { idx = ni; h.performHapticFeedback(HapticFeedbackType.TextHandleMove); prev(st[ni].first) } }
        }
        hj.cancel(); if (sc && idx in st.indices) { prev(null); com(st[idx].second) } else { prev(null); if (!abort) tap() }
    } } }
}
@Composable fun Modifier.safeEdgeSwipeActions(onSwipeLeft: (() -> Unit)? = null, onSwipeRight: (() -> Unit)? = null, onDragOffset: (Float) -> Unit = {}): Modifier {
    val l by rememberUpdatedState(onSwipeLeft); val r by rememberUpdatedState(onSwipeRight); val off by rememberUpdatedState(onDragOffset)
    val h = LocalHapticFeedback.current; val edgePx = with(LocalDensity.current) { 24.dp.toPx() }
    return pointerInput(Unit) { awaitEachGesture {
        val d = awaitFirstDown(false); if (d.position.x < edgePx || d.position.x > size.width - edgePx) return@awaitEachGesture
        var drag = false; var tot = 0f; var ticked = false; val thr = (size.width * 0.36f).coerceAtLeast(96f)
        while (true) { val ch = awaitPointerEvent().changes.firstOrNull { it.id == d.id }; if (ch == null || !ch.pressed) break
            val dx = ch.position.x - d.position.x; val dy = ch.position.y - d.position.y
            if (!drag && abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) break
            if (!drag && abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy) * 1.2f) drag = true
            if (drag) { ch.consume(); tot = dx; off(tot); if (!ticked && abs(tot) >= thr) { ticked = true; h.performHapticFeedback(HapticFeedbackType.LongPress) } }
        }
        off(0f); if (drag && tot <= -thr) l?.invoke() else if (drag && tot >= thr) r?.invoke()
    } }
}
@Composable fun Modifier.twoFingerPinchAndUndo(onPinchIn: () -> Unit, onPinchOut: () -> Unit, onTwoFingerTap: () -> Unit): Modifier {
    val pIn by rememberUpdatedState(onPinchIn); val pOut by rememberUpdatedState(onPinchOut); val undo by rememberUpdatedState(onTwoFingerTap)
    return pointerInput(Unit) { awaitEachGesture {
        awaitFirstDown(false); var two = false; var t0 = 0L; var zoom = 1f; var fired = false; var maxMove = 0f
        while (true) { val ev = awaitPointerEvent(); val pr = ev.changes.filter { it.pressed }; if (pr.isEmpty()) break
            if (pr.size >= 2) { if (!two) { two = true; t0 = System.currentTimeMillis() }; zoom *= ev.calculateZoom(); maxMove = max(maxMove, pr.maxOf { it.positionChange().getDistance() })
                if (!fired && zoom > 1.22f) { fired = true; pOut() } else if (!fired && zoom < 0.80f) { fired = true; pIn() } }
        }
        if (two && !fired && System.currentTimeMillis() - t0 < 280L && maxMove < 28f) undo()
    } }
}
@Composable fun TamilScrubberRail(groups: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    if (groups.size < 3) return; val h = LocalHapticFeedback.current; val sel by rememberUpdatedState(onSelect); val grps by rememberUpdatedState(groups)
    Column(modifier.width(24.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), RoundedCornerShape(8.dp)).padding(vertical = 2.dp).pointerInput(Unit) {
        awaitEachGesture { val d = awaitFirstDown(false); var last = -1; fun pick(y: Float) { if (grps.isEmpty() || size.height <= 0) return; val i = ((y / size.height) * grps.size).toInt().coerceIn(0, grps.lastIndex); if (i != last) { last = i; h.performHapticFeedback(HapticFeedbackType.TextHandleMove); sel(grps[i]) } }
            pick(d.position.y); while (true) { val ch = awaitPointerEvent().changes.firstOrNull { it.id == d.id }; if (ch == null || !ch.pressed) break; ch.consume(); pick(ch.position.y) } }
    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        groups.forEach { g -> val act = g == selected; Text(g.take(2), fontSize = 9.sp, fontWeight = if (act) FontWeight.ExtraBold else FontWeight.Medium, color = if (act) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}
