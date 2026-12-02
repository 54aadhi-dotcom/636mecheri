package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

@Composable
fun SellerEditItemDialog(
    item: CatalogDisplayItem,
    onSave: (Double, Double, String, Int, Double, Double, Double, String) -> Unit,
    onDismiss: () -> Unit,
    initialDraft: String? = null,
    onDraftChanged: (String) -> Unit = {}
) {
    val isKg = item.unit == "kg"
    var inGrams by remember(item.productId) { mutableStateOf(false) }
    fun toDisp(kgVal: Double): String = if (kgVal <= 0.0) "" else if (isKg && inGrams) "${(kgVal * 1000.0).roundToLong()}" else PillSliderMath.formatCleanDecimal(kgVal)
    fun toKg(s: String): Double { val v = s.toDoubleOrNull() ?: 0.0; return if (isKg && inGrams) v / 1000.0 else v }

    var pr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0) PillSliderMath.formatCleanDecimal(item.pricePaise / 100.0) else "") }
    var co by remember(item.productId) { mutableStateOf(if (item.costPricePaise > 0) PillSliderMath.formatCleanDecimal(item.costPricePaise / 100.0) else "") }
    var qt by remember(item.productId) { mutableStateOf(if (item.stockQtyMilli > 0) PillSliderMath.formatCleanDecimal(item.stockQtyMilli / 1000.0) else "") }
    var bMin by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0) PillSliderMath.formatCleanDecimal(item.bulkMinQtyMilli / 1000.0) else "") }
    var bPr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0) PillSliderMath.formatCleanDecimal(item.bulkPricePaise / 100.0) else "") }
    var vTag by remember(item.productId) { mutableStateOf(item.varietyTag) }
    var gr by remember(item.productId) { mutableStateOf(item.qualityGrade) }
    var st by remember(item.productId) { mutableStateOf(item.stockStatus) }
    var hyd by remember(item.productId) { mutableStateOf(false) }
    var showSliders by remember { mutableStateOf(true) }

    LaunchedEffect(initialDraft) {
        val d = if (!hyd) initialDraft?.split("|") else null
        if (d != null && d.size >= 8) { hyd = true; pr = d[0]; co = d[1]; qt = d[2]; bMin = d[3]; bPr = d[4]; vTag = d[5].replace(";", "|"); gr = d[6].ifBlank { gr }; st = d[7].toIntOrNull() ?: st }
    }
    LaunchedEffect(pr, co, qt, bMin, bPr, vTag, gr, st) {
        onDraftChanged(listOf(pr, co, qt, bMin, bPr, vTag.replace("|", ";"), gr, "$st").joinToString("|"))
    }
    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
    val prD = pr.toDoubleOrNull() ?: 0.0; val coD = co.toDoubleOrNull() ?: 0.0
    val qtKg = toKg(qt); val bPrD = bPr.toDoubleOrNull() ?: 0.0
    val uLbl = if (isKg && inGrams) "g" else item.unit
    val cleanVariety = remember(vTag) { vTag.split("|").firstOrNull { t -> t.isNotBlank() && !t.startsWith("B:") && !t.startsWith("C:") && !t.startsWith("S2:") } ?: "" }
    var bRateStr by remember(item.productId) { mutableStateOf(vTag.substringAfter("|B:", "").substringBefore("|").substringBefore(":")) }
    var bQtyStr by remember(item.productId) { mutableStateOf(vTag.substringAfter("|B:", "").substringBefore("|").substringAfter(":", "")) }
    var cRateStr by remember(item.productId) { mutableStateOf(vTag.substringAfter("|C:", "").substringBefore("|").substringBefore(":")) }
    var cQtyStr by remember(item.productId) { mutableStateOf(vTag.substringAfter("|C:", "").substringBefore("|").substringAfter(":", "")) }
    var s2Min by remember(item.productId) { mutableStateOf(vTag.substringAfter("|S2:", "").substringBefore("|").substringBefore(":")) }
    var s2Pr by remember(item.productId) { mutableStateOf(vTag.substringAfter("|S2:", "").substringBefore("|").substringAfter(":", "")) }

    fun syncTag(nv: String = cleanVariety) {
        val bKg = toKg(bQtyStr); val cKg = toKg(cQtyStr); val s2Kg = toKg(s2Min)
        val bQs = if (bKg > 0.0) PillSliderMath.formatCleanDecimal(bKg) else ""
        val cQs = if (cKg > 0.0) PillSliderMath.formatCleanDecimal(cKg) else ""
        val s2Ms = if (s2Kg > 0.0) PillSliderMath.formatCleanDecimal(s2Kg) else ""
        vTag = listOfNotNull(
            nv.trim().ifBlank { null },
            if (bRateStr.isNotBlank() || bQs.isNotBlank()) "B:${bRateStr.trim()}:$bQs" else null,
            if (cRateStr.isNotBlank() || cQs.isNotBlank()) "C:${cRateStr.trim()}:$cQs" else null,
            if (s2Ms.isNotBlank() && s2Pr.isNotBlank()) "S2:$s2Ms:${s2Pr.trim()}" else null
        ).joinToString("|")
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.94f).imePadding().heightIn(max = 650.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${item.nameEn} • ${item.nameTa}", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (isKg) {
                        FilterChip(inGrams, {
                            val a = toKg(qt); val b = toKg(bQtyStr); val c = toKg(cQtyStr); val m1 = toKg(bMin); val m2 = toKg(s2Min)
                            inGrams = !inGrams
                            qt = toDisp(a); bQtyStr = toDisp(b); cQtyStr = toDisp(c); bMin = toDisp(m1); s2Min = toDisp(m2)
                        }, { Text(if (inGrams) "Unit: g" else "Unit: kg", fontSize = 11.sp) })
                        Spacer(Modifier.width(4.dp))
                    }
                    FilterChip(showSliders, { showSliders = !showSliders }, { Text("Sliders", fontSize = 11.sp) })
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmartSuggestTextField(pr, { pr = it }, "Selling ₹/${item.unit}", suggestions = remember(coD) { AutoSuggestCatalog.sellPriceFromCostChips(coD) }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        if (coD > 0.0) TenStopCapsuleSlider("Margin Dial", (((prD - coD) / coD) * 100.0).coerceIn(0.0, 100.0), 0.0, 100.0, 5.0, 20.0, "%", { m -> pr = PillSliderMath.formatCleanDecimal(coD * (1.0 + m / 100.0)) })
                        else TenStopCapsuleSlider("Selling ₹", prD.coerceIn(0.0, maxOf(200.0, prD)), 0.0, maxOf(200.0, prD), 5.0, 40.0, "₹", { v -> pr = PillSliderMath.formatCleanDecimal(v) })
                    })
                    SmartSuggestTextField(co, { co = it }, "Cost ₹/${item.unit}", suggestions = remember(prD) { AutoSuggestCatalog.costFromSellChips(prD) }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        TenStopCapsuleSlider("Cost ₹", coD.coerceIn(0.0, maxOf(200.0, prD)), 0.0, maxOf(200.0, prD), 2.0, (prD * 0.8).coerceAtLeast(0.0), "₹", { v -> co = PillSliderMath.formatCleanDecimal(v) })
                    })
                    SmartSuggestTextField(qt, { qt = it }, "Grade A Stock ($uLbl)", suggestions = remember(inGrams, isKg) { if (isKg && inGrams) listOf("250", "500", "750", "1000", "2000").map { SuggestChip("${it}g", it) } else listOf("0.5", "1", "2", "5", "10").map { SuggestChip("$it ${item.unit}", it) } }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        val maxS = if (isKg && inGrams) 5000.0 else 50.0; val stpS = if (isKg && inGrams) 50.0 else 0.5
                        TenStopCapsuleSlider("Grade A Stock", qtD_safe(qt).coerceIn(0.0, maxOf(maxS, qtD_safe(qt))), 0.0, maxOf(maxS, qtD_safe(qt)), stpS, 0.0, " $uLbl", { v -> qt = PillSliderMath.formatCleanDecimal(v) })
                    })
                    SmartSuggestTextField(bMin, { bMin = it }, "Bulk 1 Min ($uLbl)", suggestions = remember(inGrams, isKg) { if (isKg && inGrams) listOf("500", "1000", "2000").map { SuggestChip("${it}g", it) } else listOf("2", "5", "10").map { SuggestChip("$it ${item.unit}", it) } }, keyboardOptions = kb, forceShowControls = showSliders)
                    SmartSuggestTextField(bPr, { bPr = it }, "Bulk 1 ₹/${item.unit}", suggestions = remember(prD) { AutoSuggestCatalog.bulkPriceFromSellChips(prD) }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        if (prD > 0.0) TenStopCapsuleSlider("Bulk Off", (if (bPrD in 0.01..prD) ((prD - bPrD) / prD) * 100.0 else 10.0).coerceIn(0.0, 50.0), 0.0, 50.0, 5.0, 10.0, "%", { pct -> bPr = PillSliderMath.formatCleanDecimal(prD * (1.0 - pct / 100.0)) })
                    })
                    SmartSuggestTextField(cleanVariety, { syncTag(it) }, "Variety (e.g. Naatu)", suggestions = remember(vTag) { AutoSuggestCatalog.buildRanked(SuggestField.VARIETY_TAG, query = cleanVariety) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), forceShowControls = showSliders)
                    Text("Bulk Tier 2 (Separate Qty Discount):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(s2Min, { s2Min = it; syncTag() }, label = { Text("Tier 2 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(s2Pr, { s2Pr = it; syncTag() }, label = { Text("Tier 2 Disc %") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    val bPct = bRateStr.toIntOrNull() ?: 0; val cPct = cRateStr.toIntOrNull() ?: 0
                    val bPrice = prD * (1.0 - bPct / 100.0); val cPrice = prD * (1.0 - cPct / 100.0)
                    Text("All Grades Rate & Stock (A / B / C):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple("A", "Gr A", "₹${PillSliderMath.formatCleanDecimal(prD)} (${CatalogFilterEngine.formatQty((qtKg * 1000).roundToLong(), item.unit)})"),
                            Triple("B", "Gr B -$bPct%", "₹${PillSliderMath.formatCleanDecimal(bPrice)} (${CatalogFilterEngine.formatQty((toKg(bQtyStr) * 1000).roundToLong(), item.unit)})"),
                            Triple("C", "Gr C -$cPct%", "₹${PillSliderMath.formatCleanDecimal(cPrice)} (${CatalogFilterEngine.formatQty((toKg(cQtyStr) * 1000).roundToLong(), item.unit)})")
                        ).forEach { (g, topL, subL) ->
                            FilterChip(gr == g, { gr = g }, { Column(Modifier.padding(vertical = 2.dp)) { Text(topL, fontWeight = FontWeight.Bold, fontSize = 11.sp); Text(subL, fontSize = 10.sp) } }, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(bRateStr, { bRateStr = it; syncTag() }, label = { Text("B-Reg Disc %") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bQtyStr, { bQtyStr = it; syncTag() }, label = { Text("B Stock ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (isKg) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("0" to 0.0, "250g" to 0.25, "500g" to 0.5, "1kg" to 1.0, "2kg" to 2.0).forEach { (lbl, kgV) ->
                            AssistChip({ bQtyStr = toDisp(kgV); syncTag() }, { Text("B: $lbl", fontSize = 10.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(cRateStr, { cRateStr = it; syncTag() }, label = { Text("C-Offer Disc %") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(cQtyStr, { cQtyStr = it; syncTag() }, label = { Text("C Stock ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (isKg) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("0" to 0.0, "250g" to 0.25, "500g" to 0.5, "1kg" to 1.0, "2kg" to 2.0).forEach { (lbl, kgV) ->
                            AssistChip({ cQtyStr = toDisp(kgV); syncTag() }, { Text("C: $lbl", fontSize = 10.sp) })
                        }
                    }
                    Text("Stock / இருப்பு:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(1 to "In", 2 to "Low", 0 to "Out").forEach { (k, l) -> FilterChip(st == k, { st = k }, { Text(l) }) } }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton(onDismiss) { Text("Cancel") }; Spacer(Modifier.width(8.dp))
                    Button({
                        syncTag()
                        val totKg = qtKg + toKg(bQtyStr) + toKg(cQtyStr)
                        val finalSt = if (st == 0 && totKg > 0.0) 1 else st
                        onSave(prD, coD, gr, finalSt, qtKg, toKg(bMin), bPrD, vTag)
                        onDismiss()
                    }) { Text("Save / சேமி") }
                }
            }
        }
    }
}
private fun qtD_safe(s: String): Double = s.toDoubleOrNull() ?: 0.0
