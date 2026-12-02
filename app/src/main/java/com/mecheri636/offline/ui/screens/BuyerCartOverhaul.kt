package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.ui.catalog.*
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToLong

@Composable internal fun BuyerCartInteractiveRow(
    ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, isHomeList: Boolean, isHeld: Boolean,
    onSetQty: (Int, Long, Long) -> Unit, onRemove: (Int) -> Unit, onToggleHold: (Int) -> Unit,
    onRequestSwap: () -> Unit, onRequestEdit: () -> Unit, sameFamilyInStock: List<CatalogDisplayItem> = emptyList()
) {
    val gPrefs = LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE)
    val gKey = "${ci.shopId}_${ci.productId}"
    val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
    val unavail = !isHomeList && (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0)
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    val vt = prod?.varietyTag.orEmpty()
    val bInfo = vt.substringAfter("|B:", "").substringBefore("|"); val cInfo = vt.substringAfter("|C:", "").substringBefore("|")
    val bDisc = bInfo.substringBefore(":").toIntOrNull() ?: 0; val bStk = bInfo.substringAfter(":", "").toDoubleOrNull() ?: 0.0
    val cDisc = cInfo.substringBefore(":").toIntOrNull() ?: 0; val cStk = cInfo.substringAfter(":", "").toDoubleOrNull() ?: 0.0
    val aStk = (prod?.stockQtyMilli ?: 0L) / 1000.0
    var selGr by remember(ci.productId, baseP) { mutableStateOf(gPrefs.getString(gKey, null) ?: gPrefs.getString("HOME_LIST_${ci.productId}", "A") ?: "A") }
    val effP = when (selGr) { "B" -> (baseP * (100 - bDisc)) / 100L; "C" -> (baseP * (100 - cDisc)) / 100L; else -> baseP }
    val lineP = if (effP > 0L) (ci.qtyMilli * effP) / 1000L else 0L
    val name = prod?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#${ci.productId}"
    Card(Modifier.fillMaxWidth().alpha(if (unavail || isHeld) 0.55f else 1f).clickable(enabled = !unavail && !isHeld, onClick = onRequestEdit)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                        if (isHeld) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) { Text("Held", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                        if (unavail) Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(6.dp)) { Text("Out of Stock", fontSize = 10.sp, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                    }
                    Text(if (isHomeList) "${CatalogFilterEngine.formatQty(ci.qtyMilli, unit)} • Pref: Gr $selGr" else "${CatalogFilterEngine.formatQty(ci.qtyMilli, unit)} × ${CatalogFilterEngine.formatRs(effP)}/$unit (Gr $selGr)", style = MaterialTheme.typography.bodySmall)
                }
                if (!unavail && effP > 0L) Text(CatalogFilterEngine.formatRs(lineP), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            if (!unavail) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selGr == "A", { selGr = "A"; gPrefs.edit().putString(gKey, "A").apply(); onSetQty(ci.productId, ci.qtyMilli, baseP) }, label = { Text(if (isHomeList) "Gr A (Fresh)" else "Gr A (${String.format(java.util.Locale.US, "%.1f", aStk)}$unit)", fontSize = 10.sp) })
                if (isHomeList || bDisc > 0 || bStk > 0.0) FilterChip(selGr == "B", { selGr = "B"; gPrefs.edit().putString(gKey, "B").apply(); onSetQty(ci.productId, ci.qtyMilli, (baseP * (100 - bDisc)) / 100L) }, label = { Text(if (isHomeList) "Gr B (Reg)" else "Gr B -$bDisc% (${String.format(java.util.Locale.US, "%.1f", bStk)}$unit)", fontSize = 10.sp) })
                if (isHomeList || cDisc > 0 || cStk > 0.0) FilterChip(selGr == "C", { selGr = "C"; gPrefs.edit().putString(gKey, "C").apply(); onSetQty(ci.productId, ci.qtyMilli, (baseP * (100 - cDisc)) / 100L) }, label = { Text(if (isHomeList) "Gr C (Offer)" else "Gr C -$cDisc% (${String.format(java.util.Locale.US, "%.1f", cStk)}$unit)", fontSize = 10.sp) })
            }
            if (!isHomeList && (unavail || (selGr == "A" && aStk <= 0.0))) {
                Text("⚠ Grade A Out of Stock — Pick Gr B/C or 1-Tap Family Swap:", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                if (sameFamilyInStock.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sameFamilyInStock.forEach { alt -> AssistChip({ onRemove(ci.productId); onSetQty(alt.productId, ci.qtyMilli, alt.pricePaise) }, label = { Text("⇄ ${alt.nameTa.ifBlank { alt.nameEn }} (${CatalogFilterEngine.formatRs(alt.pricePaise)})", fontSize = 11.sp) }) }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton({ val nq = ci.qtyMilli - step; if (nq <= 0L) onRemove(ci.productId) else onSetQty(ci.productId, nq, effP) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("-", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onRequestEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text("✎ Qty/Gr/Bulk", fontSize = 11.sp) }
                    FilledTonalButton({ onSetQty(ci.productId, ci.qtyMilli + step, effP) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+", fontWeight = FontWeight.Bold) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) { Text(if (isHeld) "Include" else "Hold", fontSize = 11.sp) }
                    TextButton(onClick = onRequestSwap, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) { Text("🔍⇄", fontSize = 12.sp) }
                    TextButton({ onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable internal fun BuyerCartEditDialog(ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, onApply: (Long) -> Unit, onDismiss: () -> Unit) {
    val gPrefs = LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE)
    val gKey = "${ci.shopId}_${ci.productId}"
    val unit = prod?.unit ?: "kg"; val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    val vt = prod?.varietyTag.orEmpty()
    val bDisc = vt.substringAfter("|B:", "").substringBefore("|").substringBefore(":").toIntOrNull() ?: 0
    val cDisc = vt.substringAfter("|C:", "").substringBefore("|").substringBefore(":").toIntOrNull() ?: 0
    val s2Raw = vt.substringAfter("|S2:", "").substringBefore("|")
    val s2QtyM = ((s2Raw.substringBefore(":").toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong()
    val s2Pct = s2Raw.substringAfter(":", "").toIntOrNull() ?: 0
    var selGr by remember(ci.productId) { mutableStateOf(gPrefs.getString(gKey, null) ?: gPrefs.getString("HOME_LIST_${ci.productId}", "A") ?: "A") }
    val grPriceP = when (selGr) { "B" -> (baseP * (100 - bDisc)) / 100L; "C" -> (baseP * (100 - cDisc)) / 100L; else -> baseP }
    var byRupees by remember { mutableStateOf(false) }; var useGrams by remember { mutableStateOf(unit == "kg") }
    var qtyStr by remember { mutableStateOf(if (unit == "kg") "${ci.qtyMilli}" else PillSliderMath.formatCleanDecimal(ci.qtyMilli / 1000.0)) }
    var rsStr by remember { mutableStateOf(PillSliderMath.formatCleanDecimal(if (grPriceP > 0L) (ci.qtyMilli * grPriceP) / 100000.0 else 10.0)) }
    val qMilli = if (byRupees && grPriceP > 0L) (((rsStr.toDoubleOrNull() ?: 0.0) * 100.0 * 1000.0) / grPriceP).roundToLong()
                 else if (unit == "kg" && useGrams) (qtyStr.toDoubleOrNull() ?: 0.0).roundToLong()
                 else ((qtyStr.toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong()
    val bulk1Ok = prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L && qMilli >= prod.bulkMinQtyMilli
    val bulk2Ok = s2QtyM > 0L && s2Pct > 0 && qMilli >= s2QtyM
    val effUnitP = when {
        bulk2Ok -> (grPriceP * (100 - s2Pct)) / 100L
        bulk1Ok -> minOf(grPriceP, prod!!.bulkPricePaise)
        else -> grPriceP
    }
    val estPaise = if (effUnitP > 0L) (qMilli * effUnitP) / 1000L else 0L
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(prod?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#${ci.productId}", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    if (effUnitP > 0L) Text("1 $unit • ${CatalogFilterEngine.formatRs(effUnitP)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selGr == "A", { selGr = "A"; gPrefs.edit().putString(gKey, "A").apply() }, label = { Text("Gr A (Fresh)", fontSize = 11.sp) })
                    FilterChip(selGr == "B", { selGr = "B"; gPrefs.edit().putString(gKey, "B").apply() }, label = { Text(if (bDisc > 0) "Gr B (-$bDisc%)" else "Gr B (Reg)", fontSize = 11.sp) })
                    FilterChip(selGr == "C", { selGr = "C"; gPrefs.edit().putString(gKey, "C").apply() }, label = { Text(if (cDisc > 0) "Gr C (-$cDisc%)" else "Gr C (Offer)", fontSize = 11.sp) })
                }
                if ((prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) || (s2QtyM > 0L && s2Pct > 0)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) AssistChip({ byRupees = false; useGrams = false; qtyStr = PillSliderMath.formatCleanDecimal(prod.bulkMinQtyMilli / 1000.0) }, label = { Text("Bulk 1: ${CatalogFilterEngine.formatQty(prod.bulkMinQtyMilli, unit)}+ @ ${CatalogFilterEngine.formatRs(prod.bulkPricePaise)}", fontSize = 11.sp) })
                        if (s2QtyM > 0L && s2Pct > 0) AssistChip({ byRupees = false; useGrams = false; qtyStr = PillSliderMath.formatCleanDecimal(s2QtyM / 1000.0) }, label = { Text("Bulk 2: ${CatalogFilterEngine.formatQty(s2QtyM, unit)}+ (-$s2Pct%)", fontSize = 11.sp) })
                    }
                }
                if (effUnitP > 0L) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!byRupees, { byRupees = false }, label = { Text(if (unit == "kg") "Grams → ₹" else "Qty → ₹") }, modifier = Modifier.weight(1f))
                    FilterChip(byRupees, { byRupees = true }, label = { Text(if (unit == "kg") "₹ → Grams" else "₹ → Qty") }, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chips = if (byRupees) listOf("10", "20", "50", "100", "200") else if (unit == "kg") listOf("100g", "250g", "500g", "1kg", "2kg", "5kg") else listOf("1", "2", "5", "10")
                    chips.forEach { ch -> OutlinedButton({ if (byRupees) rsStr = ch else if (unit == "kg") { if (ch.endsWith("kg")) { useGrams = false; qtyStr = ch.removeSuffix("kg") } else { useGrams = true; qtyStr = ch.removeSuffix("g") } } else qtyStr = ch }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text(ch, fontSize = 11.sp) } }
                }
                if (byRupees) TenStopCapsuleSlider("Budget", rsStr.toDoubleOrNull() ?: 20.0, 5.0, 500.0, 5.0, 20.0, "₹", onValueCommitted = { v -> rsStr = PillSliderMath.formatCleanDecimal(v) })
                else if (unit == "kg" && useGrams) TenStopCapsuleSlider("Weight", qtyStr.toDoubleOrNull() ?: 250.0, 50.0, 2000.0, 50.0, 250.0, "g", onValueCommitted = { v -> qtyStr = PillSliderMath.formatCleanDecimal(v) })
                else TenStopCapsuleSlider(if (unit == "kg") "Weight (kg)" else "Quantity", qtyStr.toDoubleOrNull() ?: 1.0, if (unit == "kg") 0.25 else 1.0, 25.0, if (unit == "kg") 0.25 else 1.0, 1.0, if (unit == "kg") "kg" else " $unit", onValueCommitted = { v -> qtyStr = PillSliderMath.formatCleanDecimal(v) })
                OutlinedTextField(value = if (byRupees) rsStr else qtyStr, onValueChange = { if (byRupees) rsStr = it else qtyStr = it }, label = { Text(if (byRupees) "Amount (₹)" else if (unit == "kg" && useGrams) "Weight (g)" else if (unit == "kg") "Weight (kg)" else "Quantity ($unit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (estPaise > 0L) Text("Total: ${CatalogFilterEngine.formatQty(qMilli, unit)} = ${CatalogFilterEngine.formatRs(estPaise)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) { TextButton(onClick = onDismiss) { Text("Cancel") }; Spacer(Modifier.width(8.dp)); Button(onClick = { if (qMilli > 0L) onApply(qMilli); onDismiss() }, enabled = qMilli > 0L) { Text("Apply") } }
            }
        }
    }
}

@Composable internal fun BuyerCartPickerDialog(title: String, items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp); TextButton(onDismiss) { Text("✕") } }
                val freqItems = remember(items, scores) { items.sortedByDescending { scores[it.productId] ?: 0 } }; UnifiedWheelSearchPicker(freqItems, scores, isTamil, { onPick(it); onDismiss() })
            }
        }
    }
}
@Composable internal fun TemplateRenameDialog(oldName: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(oldName) { mutableStateOf(oldName) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Rename Template") }, text = { OutlinedTextField(name, { name = it }, label = { Text("New Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ if (name.isNotBlank()) onRename(name); onDismiss() }) { Text("Rename") } })
}


@Composable internal fun BudgetSplitDialog(activeCart: List<BuyerCartItemEntity>, catalogMap: Map<Int, CatalogDisplayItem>, onApplyAll: (List<Triple<Int, Long, Long>>) -> Unit, onDismiss: () -> Unit) {
    var budgetStr by remember { mutableStateOf("55") }; var equalWeight by remember { mutableStateOf(false) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val priced = remember(activeCart, catalogMap) { activeCart.mapNotNull { ci -> val p = catalogMap[ci.productId]; val r = p?.pricePaise ?: 0L; if (r > 0L) Triple(ci, p!!, r) else null } }
    val budPaise = ((budgetStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val breakdown = remember(priced, budPaise, equalWeight) {
        if (priced.isEmpty() || budPaise <= 0L) emptyList()
        else if (equalWeight) { val sumRate = priced.sumOf { it.third }; val qM = ((budPaise * 1000.0) / sumRate).roundToLong().coerceAtLeast(10L); priced.map { (ci, _, r) -> Triple(ci.productId, qM, r) } }
        else { val perItemP = budPaise / priced.size; priced.map { (ci, _, r) -> Triple(ci.productId, ((perItemP * 1000.0) / r).roundToLong().coerceAtLeast(10L), r) } }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("₹ Budget Split → Exact Grams", fontWeight = FontWeight.Bold, fontSize = 15.sp) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("30", "50", "55", "100", "200").forEach { r -> AssistChip({ budgetStr = r }, { Text("₹$r") }) } }
            OutlinedTextField(budgetStr, { budgetStr = it }, label = { Text("Total Cash Budget ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!equalWeight, { equalWeight = false }, { Text("Equal ₹ Share") }, Modifier.weight(1f)); FilterChip(equalWeight, { equalWeight = true }, { Text("Equal Weight") }, Modifier.weight(1f)) }
            if (priced.isEmpty()) Text("Scan Shop S1 QR first to load live item rates.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else breakdown.forEach { (pid, qM, r) -> val nm = catalogMap[pid]?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#$pid"; val totP = (qM * r) / 1000L; Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(nm, fontSize = 12.sp); Text("${CatalogFilterEngine.formatQty(qM, catalogMap[pid]?.unit ?: "kg")} (${CatalogFilterEngine.formatRs(totP)})", fontWeight = FontWeight.Bold, fontSize = 12.sp) } }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ onApplyAll(breakdown); onDismiss() }, enabled = breakdown.isNotEmpty()) { Text("Apply All") } })
}
