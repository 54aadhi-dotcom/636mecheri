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

@Composable
fun SellerEditItemDialog(
    item: CatalogDisplayItem,
    onSave: (Double, Double, String, Int, Double, Double, Double, String) -> Unit,
    onDismiss: () -> Unit,
    initialDraft: String? = null,
    onDraftChanged: (String) -> Unit = {}
) {
    var pr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0) "${item.pricePaise / 100.0}" else "") }
    var co by remember(item.productId) { mutableStateOf(if (item.costPricePaise > 0) "${item.costPricePaise / 100.0}" else "") }
    var qt by remember(item.productId) { mutableStateOf(if (item.stockQtyMilli > 0) "${item.stockQtyMilli / 1000.0}" else "10") }
    var bMin by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0) "${item.bulkMinQtyMilli / 1000.0}" else "") }
    var bPr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0) "${item.bulkPricePaise / 100.0}" else "") }
    var vTag by remember(item.productId) { mutableStateOf(item.varietyTag) }
    var gr by remember(item.productId) { mutableStateOf(item.qualityGrade) }
    var st by remember(item.productId) { mutableStateOf(item.stockStatus) }
    var hyd by remember(item.productId) { mutableStateOf(false) }
    var showSliders by remember { mutableStateOf(true) }
    LaunchedEffect(initialDraft) {
        val d = if (!hyd) initialDraft?.split("|") else null
        if (d != null && d.size >= 8) { hyd = true; pr = d[0]; co = d[1]; qt = d[2]; bMin = d[3]; bPr = d[4]; vTag = d[5]; gr = d[6].ifBlank { gr }; st = d[7].toIntOrNull() ?: st }
    }
    LaunchedEffect(pr, co, qt, bMin, bPr, vTag, gr, st) {
        onDraftChanged(listOf(pr, co, qt, bMin, bPr, vTag.replace("|", ""), gr, "$st").joinToString("|"))
    }
    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
    val prD = pr.toDoubleOrNull() ?: 0.0; val coD = co.toDoubleOrNull() ?: 0.0
    val qtD = qt.toDoubleOrNull() ?: 0.0; val bPrD = bPr.toDoubleOrNull() ?: 0.0
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.94f).imePadding().heightIn(max = 640.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${item.nameEn} • ${item.nameTa}", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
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
                    SmartSuggestTextField(qt, { qt = it }, "Stock (${item.unit})", suggestions = remember(item.unit) { listOf("5", "10", "25", "50").map { SuggestChip("$it ${item.unit}", it) } }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        TenStopCapsuleSlider("Stock", qtD.coerceIn(0.0, maxOf(100.0, qtD)), 0.0, maxOf(100.0, qtD), 1.0, 10.0, " ${item.unit}", { v -> qt = PillSliderMath.formatCleanDecimal(v) })
                    })
                    SmartSuggestTextField(bMin, { bMin = it }, "Bulk Min (${item.unit})", suggestions = remember(item.unit) { listOf("2", "5", "10").map { SuggestChip("$it ${item.unit}", it) } }, keyboardOptions = kb, forceShowControls = showSliders)
                    SmartSuggestTextField(bPr, { bPr = it }, "Bulk ₹/${item.unit}", suggestions = remember(prD) { AutoSuggestCatalog.bulkPriceFromSellChips(prD) }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        if (prD > 0.0) TenStopCapsuleSlider("Bulk Off", (if (bPrD in 0.01..prD) ((prD - bPrD) / prD) * 100.0 else 10.0).coerceIn(0.0, 50.0), 0.0, 50.0, 5.0, 10.0, "%", { pct -> bPr = PillSliderMath.formatCleanDecimal(prD * (1.0 - pct / 100.0)) })
                    })
                    SmartSuggestTextField(cleanVariety, { val nv = it.trim(); vTag = listOfNotNull(nv.ifBlank { null }, vTag.substringAfter("|", "").ifBlank { null }).joinToString("|") }, "Variety (e.g. Naatu)", suggestions = remember(vTag) { AutoSuggestCatalog.buildRanked(SuggestField.VARIETY_TAG, query = vTag) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), forceShowControls = showSliders)
                    var bRateStr by remember { mutableStateOf(vTag.substringAfter("|B:", "").substringBefore("|").substringBefore(":")) }
                    var bQtyStr by remember { mutableStateOf(vTag.substringAfter("|B:", "").substringBefore("|").substringAfter(":", "")) }
                    var cRateStr by remember { mutableStateOf(vTag.substringAfter("|C:", "").substringBefore("|").substringBefore(":")) }
                    var cQtyStr by remember { mutableStateOf(vTag.substringAfter("|C:", "").substringBefore("|").substringAfter(":", "")) }
                    var s2Min by remember { mutableStateOf(vTag.substringAfter("|S2:", "").substringBefore("|").substringBefore(":")) }
                    var s2Pr by remember { mutableStateOf(vTag.substringAfter("|S2:", "").substringBefore("|").substringAfter(":", "")) }
                    val cleanVariety = vTag.substringBefore("|")
                    fun syncTag() { vTag = listOfNotNull(cleanVariety.ifBlank { null }, if (bRateStr.isNotBlank() || bQtyStr.isNotBlank()) "B:${bRateStr.trim()}:${bQtyStr.trim()}" else null, if (cRateStr.isNotBlank() || cQtyStr.isNotBlank()) "C:${cRateStr.trim()}:${cQtyStr.trim()}" else null, if (s2Min.isNotBlank() && s2Pr.isNotBlank()) "S2:${s2Min.trim()}:${s2Pr.trim()}" else null).joinToString("|") }
                    Text("Bulk Tier 2 (Separate Qty Discount):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(s2Min, { s2Min = it; syncTag() }, label = { Text("Tier 2 Min (${item.unit})") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(s2Pr, { s2Pr = it; syncTag() }, label = { Text("Tier 2 Disc %") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("All Grades Rate & Stock (A / B / C):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("A" to "A-Fresh", "B" to "B-Reg", "C" to "C-Offer").forEach { (g, l) -> FilterChip(gr == g, { gr = g }, { Text(l) }) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(bRateStr, { bRateStr = it; syncTag() }, label = { Text("B-Reg Disc %") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bQtyStr, { bQtyStr = it; syncTag() }, label = { Text("B Stock (${item.unit})") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(cRateStr, { cRateStr = it; syncTag() }, label = { Text("C-Offer Disc %") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(cQtyStr, { cQtyStr = it; syncTag() }, label = { Text("C Stock (${item.unit})") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Stock / இருப்பு:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(1 to "In", 2 to "Low", 0 to "Out").forEach { (k, l) -> FilterChip(st == k, { st = k }, { Text(l) }) } }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton(onDismiss) { Text("Cancel") }; Spacer(Modifier.width(8.dp))
                    Button({ onSave(pr.toDoubleOrNull() ?: 0.0, co.toDoubleOrNull() ?: 0.0, gr, st, qt.toDoubleOrNull() ?: 0.0, bMin.toDoubleOrNull() ?: 0.0, bPr.toDoubleOrNull() ?: 0.0, vTag); onDismiss() }) { Text("Save / சேமி") }
                }
            }
        }
    }
}
