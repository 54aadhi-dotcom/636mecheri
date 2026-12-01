package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong
@Composable internal fun BuyerCartInteractiveRow(
    ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, isHomeList: Boolean, isHeld: Boolean,
    onSetQty: (Int, Long, Long) -> Unit, onRemove: (Int) -> Unit, onToggleHold: (Int) -> Unit,
    onRequestSwap: () -> Unit, onRequestEdit: () -> Unit, sameFamilyInStock: List<CatalogDisplayItem> = emptyList()
) {
    val unavail = prod != null && !prod.isEnabledInShop
    val gPrefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE); val gKey = "${ci.shopId}_${ci.productId}"; val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
    val baseP = prod?.pricePaise ?: 0L; val vt = prod?.varietyTag.orEmpty()
    val bDisc = vt.substringAfter("|B:", "").substringBefore("|").substringBefore(":").toIntOrNull() ?: 0
    val bStk = vt.substringAfter("|B:", "").substringBefore("|").substringAfter(":", "0").toDoubleOrNull() ?: 0.0
    val cDisc = vt.substringAfter("|C:", "").substringBefore("|").substringBefore(":").toIntOrNull() ?: 0
    val cStk = vt.substringAfter("|C:", "").substringBefore("|").substringAfter(":", "0").toDoubleOrNull() ?: 0.0
    val aStk = (prod?.stockQtyMilli ?: 0L) / 1000.0
    var selGr by remember(ci.productId, baseP) { mutableStateOf(gPrefs.getString(gKey, "A") ?: "A") }
    val priceP = when (selGr) { "B" -> (baseP * (100 - bDisc)) / 100L; "C" -> (baseP * (100 - cDisc)) / 100L; else -> baseP }
    val (lineTot, isBulk) = BuyerRecipeAndTemplates.computeEffectiveLinePaise(ci, prod?.copy(pricePaise = priceP))
    val presets = remember(unit) { if (unit == "kg") TouchPresets.WEIGHT_KG else TouchPresets.QTY_UNIT }
    var scrubPrev by remember { mutableStateOf<String?>(null) }
    val ciIdx = presets.indexOfFirst { it.second >= ci.qtyMilli }.let { if (it < 0) presets.lastIndex else it }
    Surface(shape = RoundedCornerShape(10.dp), color = if (isHeld) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, if (isHeld) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().alpha(if (unavail || isHeld) 0.6f else 1f).safeEdgeSwipeActions(onSwipeLeft = { onRemove(ci.productId) }, onSwipeRight = { onToggleHold(ci.productId) })) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { onRequestEdit() }) {
                    Text(prod?.nameTa ?: prod?.nameEn ?: "#${ci.productId}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, lineHeight = 16.sp, overflow = TextOverflow.Ellipsis)
                    if (isHeld) Text("⏸ Held for next visit (excluded from QR)", fontSize = 10.sp, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                    else if (unavail) Text("Not in this shop / கடையில் இல்லை", fontSize = 10.sp, color = MaterialTheme.colorScheme.error)
                    else if (isBulk) Text("Bulk Rate Applied", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    else Text(if (isHomeList) "Tap to edit qty" else "${CatalogFilterEngine.formatRs(priceP)}/$unit • Tap to edit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (unavail || isHomeList || isHeld) "-" else CatalogFilterEngine.formatRs(lineTot), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(28.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.fillMaxHeight().width(28.dp).instantTapOrHoldRepeat { val nq = ci.qtyMilli - step; if (nq <= 0L) onRemove(ci.productId) else onSetQty(ci.productId, nq, priceP) }, contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
                            Box(Modifier.fillMaxHeight().touchHoldSlideScrub(presets, ciIdx, onRequestEdit, { scrubPrev = it }, { v -> onSetQty(ci.productId, v, priceP) }).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { Text(scrubPrev ?: CatalogFilterEngine.formatQty(ci.qtyMilli, unit), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                            Box(Modifier.fillMaxHeight().width(28.dp).instantTapOrHoldRepeat { onSetQty(ci.productId, ci.qtyMilli + step, priceP) }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
                        }
                    }
                }
            }
            if (!isHomeList && !unavail && (bDisc > 0 || cDisc > 0 || aStk <= 0.0)) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selGr == "A", { selGr = "A"; gPrefs.edit().putString(gKey, "A").apply(); onSetQty(ci.productId, ci.qtyMilli, baseP) }, { Text(if (aStk > 0.0) "Gr A (${String.format(java.util.Locale.US, "%.1f", aStk)})" else "Gr A (Out)") })
                if (bDisc > 0 || bStk > 0.0) FilterChip(selGr == "B", { selGr = "B"; gPrefs.edit().putString(gKey, "B").apply(); onSetQty(ci.productId, ci.qtyMilli, (baseP * (100 - bDisc)) / 100L) }, { Text("Gr B -$bDisc% (${String.format(java.util.Locale.US, "%.1f", bStk)})") })
                if (cDisc > 0 || cStk > 0.0) FilterChip(selGr == "C", { selGr = "C"; gPrefs.edit().putString(gKey, "C").apply(); onSetQty(ci.productId, ci.qtyMilli, (baseP * (100 - cDisc)) / 100L) }, { Text("Gr C -$cDisc% (${String.format(java.util.Locale.US, "%.1f", cStk)})") })
            }
            if (!isHomeList && (unavail || (selGr == "A" && aStk <= 0.0))) { Text("⚠ Grade A Out of Stock — Tap Gr B/C or 1-Tap Family Swap:", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold); if (sameFamilyInStock.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { sameFamilyInStock.forEach { alt -> AssistChip({ onRemove(ci.productId); onSetQty(alt.productId, ci.qtyMilli, alt.pricePaise) }, label = { Text("⇄ ${alt.nameTa.ifBlank { alt.nameEn }} (${CatalogFilterEngine.formatRs(alt.pricePaise)})", fontSize = 11.sp) }) } } }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onRequestSwap, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("⇄ Swap", fontSize = 11.sp) }
                OutlinedButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(if (isHeld) "▶ Restore" else "⏸ Hold", fontSize = 11.sp) }
                OutlinedButton(onRequestEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("✎ Qty/₹", fontSize = 11.sp) }
                Spacer(Modifier.weight(1f))
                TextButton({ onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("✕", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
@Composable internal fun BuyerCartEditDialog(ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, onSaveQty: (Long) -> Unit, onDismiss: () -> Unit) {
    val unit = prod?.unit ?: "kg"; val priceP = prod?.pricePaise ?: 0L
    var useGrams by remember { mutableStateOf(unit == "kg" && ci.qtyMilli < 1000L) }
    var qtyStr by remember { mutableStateOf(if (unit == "kg" && ci.qtyMilli < 1000L) "${ci.qtyMilli}" else "${ci.qtyMilli / 1000.0}") }
    var rsStr by remember { mutableStateOf("") }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val computedFromRs = remember(rsStr, priceP) { val rs = rsStr.toDoubleOrNull() ?: 0.0; if (rs > 0.0 && priceP > 0L) ((rs * 100.0 / priceP) * 1000.0).roundToLong().coerceAtLeast(10L) else 0L }
    var byRs by remember { mutableStateOf(false) }; var estRateStr by remember { mutableStateOf(if (priceP > 0L) "${priceP / 100.0}" else "50") }
    val effRateP = if (priceP > 0L) priceP else ((estRateStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val curMilli = if (byRs) { val rs = rsStr.toDoubleOrNull() ?: 0.0; if (rs > 0.0 && effRateP > 0L) ((rs * 100.0 / effRateP) * 1000.0).roundToLong().coerceAtLeast(10L) else 0L } else { val v = qtyStr.toDoubleOrNull() ?: 0.0; if (unit == "kg" && useGrams) v.roundToLong() else (v * 1000.0).roundToLong() }
    val estTotalP = if (byRs) ((rsStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L) else ((curMilli * effRateP) / 1000L)
    AlertDialog(onDismissRequest = onDismiss, title = { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(prod?.nameTa ?: prod?.nameEn ?: "#${ci.productId}", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f)); Text("${CatalogFilterEngine.formatQty(curMilli, unit)} • ${CatalogFilterEngine.formatRs(estTotalP)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary) } }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(!byRs, { byRs = false; useGrams = unit == "kg"; qtyStr = if (curMilli > 0L) "$curMilli" else "250" }, { Text("Grams → ₹") }, Modifier.weight(1f))
                FilterChip(byRs, { byRs = true; if (rsStr.isBlank()) rsStr = "20" }, { Text("₹ → Grams") }, Modifier.weight(1f))
            }
            if (!byRs) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (if (unit == "kg") listOf("100g" to 100L, "250g" to 250L, "500g" to 500L, "1kg" to 1000L, "2kg" to 2000L) else listOf("1" to 1000L, "2" to 2000L, "3" to 3000L, "5" to 5000L)).forEach { (l, m) -> AssistChip({ useGrams = unit == "kg"; qtyStr = if (unit == "kg") "$m" else "${m / 1000L}" }, { Text(l) }) }
                }
                TenStopCapsuleSlider(if (unit == "kg") "Weight" else "Qty", curMilli.toDouble(), 50.0, 5000.0, 50.0, 250.0, if (unit == "kg") "g" else "", { v -> val snapped = v.roundToLong().coerceAtLeast(50L); useGrams = unit == "kg"; qtyStr = if (unit == "kg") "$snapped" else "${snapped / 1000.0}" })
                OutlinedTextField(qtyStr, { qtyStr = it }, label = { Text(if (unit == "kg") "Weight (g)" else "Quantity ($unit)") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("10", "15", "20", "25", "30", "50", "100").forEach { r -> AssistChip({ rsStr = r }, { Text("₹$r") }) }
                }
                TenStopCapsuleSlider("Budget", (rsStr.toDoubleOrNull() ?: 20.0), 5.0, 500.0, 5.0, 20.0, "₹", { v -> rsStr = "${v.roundToLong().coerceAtLeast(5L)}" })
                OutlinedTextField(rsStr, { rsStr = it }, label = { Text("Budget ₹ Amount") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (priceP <= 0L) OutlinedTextField(estRateStr, { estRateStr = it }, label = { Text("Est. Rate ₹/$unit (Home Mode)") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = {
        Button({ val m = curMilli; if (m > 0L) onSaveQty(m); onDismiss() }) { Text("Apply") }
    })
}
@Composable internal fun BuyerCartPickerDialog(title: String, items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp); TextButton(onDismiss) { Text("✕") } }
                UnifiedWheelSearchPicker(items, scores, isTamil, { onPick(it); onDismiss() })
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
