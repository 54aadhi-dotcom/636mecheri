package com.mecheri636.offline.ui.screens

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

internal fun cleanBlankDec(v: String): String {
    var dot = false
    return buildString {
        for (ch in v) {
            if (ch.isDigit()) append(ch)
            else if (ch == '.' && !dot) { dot = true; append(ch) }
        }
    }
}

@Composable
internal fun SellerTierPopPanel(
    tierKey: String, unit: String, isKg: Boolean, inGrams: Boolean,
    curMilli: Long, isLive: Boolean, discPctStr: String,
    baseRateD: Double, costRateD: Double, bagLeftMilli: Long,
    onSwitchTier: (String) -> Unit, onToggleLive: () -> Unit,
    onSetStock: (Long) -> Unit, onMoveTo: (String, Long) -> Unit,
    onDiscChange: (String) -> Unit, onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val tu = EmojiVisualCodec.uiFor(tierKey)
    val keys = listOf("A", "B", "C", "D")
    val stepM = if (isKg) 500L else 1000L
    val uLbl = if (isKg && inGrams) com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.subUnitLabel(unit) else unit
    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
    fun toDisp(m: Long): String = if (m <= 0L) "" else if (isKg && inGrams) "$m" else PillSliderMath.formatCleanDecimal(m / 1000.0)
    fun toMilli(s: String): Long { val d = s.toDoubleOrNull() ?: 0.0; return ((if (isKg && inGrams) d else d * 1000.0)).roundToLong().coerceAtLeast(0L) }

    var mode by remember(tierKey) { mutableStateOf("EDIT") }
    var exactStr by remember(tierKey, inGrams) { mutableStateOf(toDisp(curMilli)) }
    LaunchedEffect(curMilli, inGrams) { if (toMilli(exactStr) != curMilli) exactStr = toDisp(curMilli) }
    val dPct = (discPctStr.toIntOrNull() ?: 0).coerceIn(0, 100)
    val effRate = baseRateD * (1.0 - dPct / 100.0)
    val tierDispName = L.tierName(tierKey)
    val isTierSpeaking = OfflineVoiceHelper.isSpeakingNow()
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(ctx) }
    }

    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FilledTonalButton({ val i = keys.indexOf(tierKey); onSwitchTier(keys[(i + 3) % 4]) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("←", fontWeight = FontWeight.Bold) }
                    TierCanvasBadge(tierKey, soldOut = !isLive, sizeDp = 22.dp)
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(tierDispName, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (baseRateD > 0.0) Text("₹${PillSliderMath.formatCleanDecimal(effRate)}/$unit${if (dPct > 0) " (-$dPct%)" else ""}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton({ val i = keys.indexOf(tierKey); onSwitchTier(keys[(i + 1) % 4]) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("→", fontWeight = FontWeight.Bold) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (isTierSpeaking) {
                                OfflineVoiceHelper.stop(ctx)
                            } else {
                                OfflineVoiceHelper.speakCoreProductLine(
                                    ctx = ctx,
                                    displayName = tierDispName,
                                    slotLabel = unit,
                                    sellingPaise = (effRate * 100.0).roundToLong().coerceAtLeast(0L),
                                    forceSpeak = true
                                )
                            }
                        },
                        modifier = Modifier.size(28.dp)
                    ) { Text(if (isTierSpeaking) "⏹️" else "🔊", fontSize = 14.sp) }
                    FilterChip(isLive, onToggleLive, { Text(if (isLive) "✓" else "⛔", fontSize = 11.sp) })
                    IconButton({ OfflineVoiceHelper.stop(ctx); onClose() }, Modifier.size(28.dp)) { Text("✕", fontSize = 12.sp) }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("SUB" to "−", "ADD" to "+", "MOVE" to "⇄ Move", "EDIT" to "✎ Edit").forEach { (id, lbl) ->
                    val dis = (id == "SUB" || id == "MOVE") && curMilli <= 0L
                    FilterChip(mode == id, { mode = id }, { Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold) }, enabled = !dis, modifier = Modifier.weight(1f))
                }
            }

            if (mode == "SUB" || mode == "ADD") {
                val isSub = mode == "SUB"
                val maxV = if (isSub) (curMilli / 1000.0).coerceAtLeast(0.5) else maxOf(50.0, bagLeftMilli / 1000.0)
                var dKg by remember(tierKey, mode, curMilli) { mutableStateOf(if (isSub) minOf(stepM / 1000.0, curMilli / 1000.0) else (if (bagLeftMilli > 0L) bagLeftMilli / 1000.0 else stepM / 1000.0)) }
                TenStopCapsuleSlider(if (isSub) "− Remove" else "+ Add", dKg, 0.0, maxV, if (isKg) 0.25 else 1.0, 0.0, " $unit", { dKg = it })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val chips = if (isSub) listOf(0.25, 0.5, 1.0, 2.0, curMilli / 1000.0) else listOf(0.5, 1.0, 2.0, 5.0, 10.0, 25.0, 50.0)
                    chips.distinct().filter { it > 0.0 }.forEach { q -> AssistChip({ dKg = q.coerceAtMost(maxV) }, { Text(PillSliderMath.formatCleanDecimal(q) + unit, fontSize = 10.sp) }) }
                }
                Button({
                    val dM = (dKg * 1000.0).roundToLong().coerceAtLeast(0L)
                    if (dM > 0L) {
                        val nxt = if (isSub) (curMilli - dM).coerceAtLeast(0L) else curMilli + dM
                        onSetStock(nxt)
                        OfflineVoiceHelper.speakCoreProductLine(
                            ctx = ctx,
                            displayName = tierDispName,
                            qtyText = TamilNaduUnitEngine.formatQty(nxt, unit, OfflineVoiceHelper.activeLangCode)
                        )
                    }
                    mode = "EDIT"
                }, Modifier.fillMaxWidth()) { Text(if (isSub) "✅ − ${PillSliderMath.formatCleanDecimal(dKg)} $unit" else "✅ + ${PillSliderMath.formatCleanDecimal(dKg)} $unit") }
            } else if (mode == "MOVE") {
                val targets = EmojiVisualCodec.ALL_TIERS.filter { it.key != tierKey }.map { it.key } + "WASTE"
                var tgt by remember(tierKey) { mutableStateOf(targets.first()) }
                val maxMv = (curMilli / 1000.0).coerceAtLeast(0.25)
                var mvKg by remember(tierKey, curMilli) { mutableStateOf(minOf(1.0, curMilli / 1000.0)) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    targets.forEach { t ->
                        FilterChip(tgt == t, { tgt = t }, {
                            if (t == "WASTE") Text("→ 🥀", fontSize = 11.sp)
                            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) { Text("→", fontSize = 10.sp); TierCanvasBadge(t, sizeDp = 16.dp) }
                        })
                    }
                }
                TenStopCapsuleSlider("⇄ Move", mvKg, 0.0, maxMv, if (isKg) 0.25 else 1.0, 0.0, " $unit", { mvKg = it })
                val mvM = (mvKg * 1000.0).roundToLong().coerceIn(0L, curMilli)
                Button({
                    if (mvM > 0L) {
                        onMoveTo(tgt, mvM)
                        if (OfflineVoiceHelper.enabled) {
                            val code = OfflineVoiceHelper.activeLangCode
                            val qtyTxt = TamilNaduUnitEngine.formatQty(mvM, unit, code)
                            val movedLbl = PanIndiaStrings.bi("moved", "மாற்றப்பட்டது", code)
                            OfflineVoiceHelper.speakNow(ctx, "$qtyTxt $movedLbl", code)
                        }
                    }
                    mode = "EDIT"
                }, Modifier.fillMaxWidth(), enabled = mvM > 0L) { Text("✅ Move ${CatalogFilterEngine.formatQty(mvM, unit)}") }
            } else {
                TenStopCapsuleSlider("Stock ($unit)", curMilli / 1000.0, 0.0, maxOf(50.0, curMilli / 1000.0), if (isKg) 0.5 else 1.0, 0.0, " $unit", { v -> val m = (v * 1000.0).roundToLong(); onSetStock(m); exactStr = toDisp(m) })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton({ val n = (curMilli - stepM).coerceAtLeast(0L); onSetStock(n); exactStr = toDisp(n) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("↓", fontWeight = FontWeight.Bold) }
                    OutlinedTextField(exactStr, { exactStr = cleanBlankDec(it); onSetStock(toMilli(exactStr)) }, label = { Text("Stock ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    FilledTonalButton({ val n = curMilli + stepM; onSetStock(n); exactStr = toDisp(n) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("↑", fontWeight = FontWeight.Bold) }
                }
                if (tierKey != "A") {
                    TenStopCapsuleSlider("Discount %", dPct.toDouble(), 0.0, 100.0, 5.0, 0.0, "%", { v -> onDiscChange(if (v <= 0.0) "" else "${v.toInt()}") })
                    OutlinedTextField(discPctStr, { onDiscChange(cleanBlankDec(it).substringBefore(".")) }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Discount -%", "Discount -%")) }, keyboardOptions = kb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (costRateD > 0.0 && baseRateD > 0.0 && effRate < costRateD) {
                        Text("⚠️📉 < 🚜₹${PillSliderMath.formatCleanDecimal(costRateD)}", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
