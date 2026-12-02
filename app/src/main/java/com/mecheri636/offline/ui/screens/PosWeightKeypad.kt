package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.ui.catalog.PillSliderMath
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import kotlin.math.roundToLong

@Composable
fun PosWeightKeypadDialog(
    itemName: String, unit: String, unitStepMode: String, unitPricePaise: Long,
    initialQtyMilli: Long, onConfirm: (qtyMilli: Long, overrideLineTotalPaise: Long?) -> Unit,
    onDismiss: () -> Unit, tareEnabled: Boolean = true, tarePresetsGrams: List<Int> = listOf(150, 200),
    kooruEnabled: Boolean = true, kooruPresetsRs: List<Int> = listOf(10, 20, 30),
    varietyTag: String = "", stockAMilli: Long = -1L
) {
    val isWeight = unitStepMode == CatalogMetadataV3.STEP_WEIGHT_GRAMS
    val isHalfPc = unitStepMode == CatalogMetadataV3.STEP_HALF_ALLOWED_PC
    val bInf = varietyTag.substringAfter("|B:", "").substringBefore("|")
    val cInf = varietyTag.substringAfter("|C:", "").substringBefore("|")
    val bPct = bInf.substringBefore(":").toIntOrNull()?.takeIf { it > 0 } ?: 20
    val cPct = cInf.substringBefore(":").toIntOrNull()?.takeIf { it > 0 } ?: 40
    val bStkM = ((bInf.substringAfter(":", "").toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong()
    val cStkM = ((cInf.substringAfter(":", "").toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong()
    var byRs by remember { mutableStateOf(false) }
    var inputInKg by remember { mutableStateOf(false) }
    var rawInput by remember { mutableStateOf(if (initialQtyMilli <= 0L) "" else if (isWeight) "$initialQtyMilli" else PillSliderMath.formatCleanDecimal(initialQtyMilli / 1000.0)) }
    var gradeDiscPct by remember { mutableStateOf(0) }
    var bonusQtyPct by remember { mutableStateOf(0) }
    var tareStr by remember { mutableStateOf("0") }
    var tareInKg by remember { mutableStateOf(false) }
    var editTare by remember { mutableStateOf(false) }
    val tareGrams = remember(tareStr, tareInKg) { val tv = tareStr.toDoubleOrNull() ?: 0.0; if (tareInKg) (tv * 1000.0).roundToLong().coerceAtLeast(0L) else tv.roundToLong().coerceAtLeast(0L) }
    val effUnitP = (unitPricePaise * (100L - gradeDiscPct)) / 100L
    val grossMilli: Long = remember(rawInput, inputInKg, byRs, isWeight, effUnitP) {
        val num = rawInput.toDoubleOrNull() ?: 0.0
        if (num <= 0.0) 0L
        else if (byRs) { if (effUnitP > 0L) SellerOperationsEngine.rupeesToMilliQty((num * 100.0).roundToLong(), effUnitP).coerceAtLeast(10L) else 0L }
        else if (isWeight) { if (inputInKg) (num * 1000.0).roundToLong() else num.roundToLong() }
        else (num * 1000.0).roundToLong()
    }
    val computedMilli = if (isWeight && !byRs) (grossMilli - tareGrams).coerceAtLeast(0L) else grossMilli.coerceAtLeast(0L)
    val finalMilli = (computedMilli * (100L + bonusQtyPct)) / 100L
    val estPaise = SellerOperationsEngine.computeLinePaise(computedMilli, effUnitP)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(itemName, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column {
                        Text(CatalogFilterEngine.formatQty(finalMilli, unit), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        if (isWeight && tareGrams > 0L) Text("Gross ${CatalogFilterEngine.formatQty(grossMilli, unit)} − Tare ${CatalogFilterEngine.formatQty(tareGrams, unit)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text(CatalogFilterEngine.formatRs(estPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                if (isWeight && unitPricePaise > 0L) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(!byRs && !inputInKg, { byRs = false; inputInKg = false; rawInput = "" }, { Text("Grams (g)", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(!byRs && inputInKg, { byRs = false; inputInKg = true; rawInput = "" }, { Text("Kg", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(byRs, { byRs = true; rawInput = "" }, { Text("₹ → Grams", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                    }
                }
                if (isWeight && tareEnabled) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        AssistChip({ editTare = !editTare }, { Text(if (tareGrams > 0L) "⚖ Tare: ${CatalogFilterEngine.formatQty(tareGrams, unit)} (✎ Edit)" else "⚖ Tare: 0g (✎ Any Vessel)", fontSize = 11.sp) })
                        if (tareGrams > 0L) TextButton({ tareStr = "0"; editTare = false }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Reset 0g", fontSize = 11.sp) }
                    }
                    if (editTare) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(tareStr, { tareStr = it }, label = { Text(if (tareInKg) "Vessel Tare (kg)" else "Vessel Tare (g)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            FilterChip(tareInKg, { tareInKg = !tareInKg }, { Text(if (tareInKg) "kg" else "g", fontSize = 11.sp) })
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("0" to false, "50" to false, "100" to false, "150" to false, "200" to false, "500" to false, "1" to true).forEach { (v, kgM) ->
                                AssistChip({ tareInKg = kgM; tareStr = v }, { Text(if (kgM) "${v}kg" else "${v}g", fontSize = 10.sp) })
                            }
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val chips = if (byRs) listOf("10" to "₹10", "20" to "₹20", "30" to "₹30", "50" to "₹50", "100" to "₹100")
                    else if (isWeight) listOf("0" to "0", "100" to "100g", "250" to "250g", "500" to "500g", "1000" to "1kg", "2000" to "2kg")
                    else if (isHalfPc) listOf("0" to "0", "0.5" to "½", "1" to "1", "1.5" to "1½", "2" to "2", "5" to "5")
                    else listOf("0" to "0", "1" to "1", "2" to "2", "3" to "3", "5" to "5", "10" to "10")
                    chips.forEach { (v, l) ->
                        AssistChip({ if (!byRs && isWeight) inputInKg = false; rawInput = if (v == "0") "" else v }, { Text(l, fontSize = 11.sp) })
                    }
                }
                val pB = (unitPricePaise * (100L - bPct)) / 100L; val pC = (unitPricePaise * (100L - cPct)) / 100L
                val sA = if (stockAMilli >= 0L) " (${CatalogFilterEngine.formatQty(stockAMilli, unit)})" else ""
                val sB = if (bStkM > 0L) " (${CatalogFilterEngine.formatQty(bStkM, unit)})" else ""
                val sC = if (cStkM > 0L) " (${CatalogFilterEngine.formatQty(cStkM, unit)})" else ""
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple(0, "Gr A$sA", CatalogFilterEngine.formatRs(unitPricePaise)),
                        Triple(bPct, "B -${bPct}%$sB", CatalogFilterEngine.formatRs(pB)),
                        Triple(cPct, "C -${cPct}%$sC", CatalogFilterEngine.formatRs(pC))
                    ).forEach { (d, topL, subL) ->
                        FilterChip(gradeDiscPct == d, { gradeDiscPct = d }, { Column(Modifier.padding(vertical = 1.dp)) { Text(topL, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1); Text(subL, fontSize = 10.sp, maxLines = 1) } }, modifier = Modifier.weight(1f))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25 to "+25% Bonus Qty", 50 to "+50% Bonus Qty").forEach { (b, l) -> FilterChip(bonusQtyPct == b, { bonusQtyPct = if (bonusQtyPct == b) 0 else b }, { Text(l, fontSize = 10.sp) }) }
                    if (kooruEnabled) kooruPresetsRs.filter { it > 0 }.forEach { rs ->
                        AssistChip({ val kM = SellerOperationsEngine.rupeesToMilliQty(rs * 100L, effUnitP).coerceAtLeast(10L); onConfirm(kM, rs * 100L) }, { Text("கூறு ₹$rs", fontSize = 10.sp) })
                    }
                }
                val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", ".", "⌫"))
                keys.forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        r.forEach { k ->
                            FilledTonalButton({
                                when (k) {
                                    "C" -> rawInput = ""
                                    "⌫" -> rawInput = rawInput.dropLast(1)
                                    "." -> if ("." !in rawInput && (byRs || inputInKg || !isWeight)) rawInput = if (rawInput.isEmpty()) "0." else "$rawInput."
                                    else -> if (rawInput.length < 6) rawInput += k
                                }
                            }, Modifier.weight(1f).height(42.dp), contentPadding = PaddingValues(0.dp)) { Text(k, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        confirmButton = { Button({ if (computedMilli > 0L) onConfirm(finalMilli, if (gradeDiscPct > 0) estPaise else null) }, enabled = computedMilli > 0L) { Text("Set / சேர்") } }
    )
}
