package com.mecheri636.offline.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

@Composable internal fun SellerPackingEditLineDialog(
    line: CounterPackingLine, onSave: (Long, Long) -> Unit, onOutOfStock: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit
) {
    val packEditCtx = LocalContext.current
    val lineDispName = PanIndiaProduceNames.displayName(line.productId, line.nameEn, line.nameTa)
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(packEditCtx) }
    }
    val isKg = line.unit == "kg"
    var useG by remember(line) { mutableStateOf(isKg) }
    var showSliders by remember { mutableStateOf(true) }
    var qStr by remember(line) { mutableStateOf(if (isKg) "${line.qtyMilli}" else "${line.qtyMilli / 1000.0}") }
    var pStr by remember(line) { mutableStateOf("${line.liveUnitPricePaise / 100.0}") }
    val baseQ = remember(line, useG) { if (isKg && useG) line.qtyMilli.toDouble() else line.qtyMilli / 1000.0 }
    val baseP = remember(line) { line.liveUnitPricePaise / 100.0 }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val qM = remember(qStr, useG, isKg) { val v = qStr.toDoubleOrNull() ?: 0.0; (if (isKg && useG) v.roundToLong() else (v * 1000.0).roundToLong()).coerceAtLeast(0L) }
    val uP = remember(pStr) { ((pStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L) }
    val totP = remember(qM, uP) { SellerOperationsEngine.computeLinePaise(qM, uP) }
    val qChips = remember(isKg, useG) {
        if (isKg && useG) listOf("250", "500", "750", "1000").map { SuggestChip("${it}g", it) }
        else if (isKg) listOf("0.25", "0.5", "1", "2").map { SuggestChip("${it}kg", it) }
        else listOf("1", "2", "5", "10").map { SuggestChip("$it ${line.unit}", it) }
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(0.94f).imePadding().heightIn(max = 580.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${line.nameTa} • ${line.nameEn}", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    FilterChip(showSliders, { showSliders = !showSliders }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Sliders", "Sliders"), fontSize = 11.sp) })
                }
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isKg) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(useG, { useG = true; qStr = "$qM" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Grams (g)", "Grams (g)")) })
                        FilterChip(!useG, { useG = false; qStr = "${qM / 1000.0}" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("kg", "kg")) })
                        AssistChip({ val nq = (qM + 40L).coerceAtLeast(0L); qStr = if (useG) "$nq" else "${nq / 1000.0}" }, { Text("+40g") })
                        listOf(10L,20L,30L,50L).forEach { rs -> AssistChip({ if (uP > 0L) { useG = true; qStr = "${SellerOperationsEngine.rupeesToMilliQty(rs * 100L, uP).coerceAtLeast(10L)}" } }, { Text("₹$rs→g") }) }
                    }
                    SmartSuggestTextField(qStr, { qStr = it }, if (isKg) (if (useG) "Actual Weighed (g)" else "Actual Weighed (kg)") else "Quantity (${line.unit})", suggestions = qChips, keyboardOptions = numKb, forceShowControls = showSliders, sliderSlot = {
                        CenteredOffsetSlider("Weight Trim", baseQ, if (isKg && useG) 200.0 else if (isKg) 0.5 else 5.0, if (isKg && useG) 10.0 else if (isKg) 0.05 else 1.0, if (isKg && useG) "g" else line.unit) { v -> qStr = PillSliderMath.formatCleanDecimal(v) }
                    })
                    SmartSuggestTextField(pStr, { pStr = it }, "Unit Rate ₹ / ${line.unit}", keyboardOptions = numKb, forceShowControls = showSliders, sliderSlot = {
                        CenteredOffsetSlider("Rate Trim", baseP, 50.0, 2.0, "₹") { v -> pStr = PillSliderMath.formatCleanDecimal(v) }
                    })
                    val isLineEditSpeaking = OfflineVoiceHelper.isSpeakingNow()
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(
                            "Live Line Total: ${CatalogFilterEngine.formatRs(totP)}",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (isLineEditSpeaking) {
                                    OfflineVoiceHelper.stop(packEditCtx)
                                } else {
                                    val qtyTxt = TamilNaduUnitEngine.formatQty(qM, line.unit, OfflineVoiceHelper.activeLangCode)
                                    OfflineVoiceHelper.speakCoreProductLine(
                                        ctx = packEditCtx,
                                        displayName = lineDispName,
                                        qtyText = qtyTxt,
                                        sellingPaise = totP,
                                        forceSpeak = true
                                    )
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) { Text(if (isLineEditSpeaking) "⏹️" else "🔊", fontSize = 15.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton({ onOutOfStock(); onDismiss() }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Out (0g)", "Out (0g)"), fontSize = 11.sp) }
                        OutlinedButton({ onDelete(); onDismiss() }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Delete", "Delete"), fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton({ OfflineVoiceHelper.stop(packEditCtx); onDismiss() }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) }; Spacer(Modifier.width(8.dp))
                    Button({ OfflineVoiceHelper.stop(packEditCtx); onSave(qM, uP); onDismiss() }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save", "Save")) }
                }
            }
        }
    }
}

@Composable internal fun SellerPackingAddPickerDialog(items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    BuyerCartPickerDialog(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("Add Packing Item", "கூடுதல் பொருள் சேர்"), items, scores, isTamil, onPick, onDismiss)
}
