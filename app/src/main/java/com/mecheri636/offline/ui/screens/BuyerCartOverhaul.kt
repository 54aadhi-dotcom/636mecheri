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
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

private fun buyerZeroNum(v: String): String {
    var dot = false
    val f = buildString { for (ch in v) { if (ch.isDigit()) append(ch) else if (ch == '.' && !dot) { dot = true; append(ch) } } }
    return if (f.isEmpty()) "0" else if (f.length > 1 && f[0] == '0' && f[1] != '.') f.trimStart('0').ifEmpty { "0" } else f
}

@Composable internal fun BuyerCartInteractiveRow(
    ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, isHomeList: Boolean, isHeld: Boolean,
    onSetQty: (Int, Long, Long) -> Unit, onRemove: (Int) -> Unit, onToggleHold: (Int) -> Unit,
    onRequestSwap: () -> Unit, onRequestEdit: () -> Unit, sameFamilyInStock: List<CatalogDisplayItem> = emptyList(),
    onGradeChanged: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val gPrefs = ctx.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE)
    val gKey = "${ci.shopId}_${ci.productId}"
    val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) { EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L) }
    val unavail = !isHomeList && (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt))
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    var selGr by remember(ci.productId, baseP) {
        mutableStateOf(gPrefs.getString(gKey, null) ?: gPrefs.getString("SHOP_${ci.productId}", null) ?: gPrefs.getString("HOME_LIST_${ci.productId}", "A") ?: "A")
    }
    val (effP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, selGr, ci.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    val lineP = SellerOperationsEngine.computeLinePaise(ci.qtyMilli, effP)
    val tierAvail = isHomeList || EmojiVisualCodec.isTierAvail(pt, selGr)
    val tierStkM = EmojiVisualCodec.tierStockMilli(pt, selGr, prod?.stockQtyMilli ?: 0L)
    val tracked = !isHomeList && (pt.hasTrackedTierStock || (prod?.stockQtyMilli ?: 0L) > 0L)
    val overStock = !isHomeList && !unavail && tierAvail && tracked && tierStkM > 0L && ci.qtyMilli > tierStkM
    val name = prod?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#${ci.productId}"

    Card(Modifier.fillMaxWidth().alpha(if (unavail || isHeld) 0.58f else 1f).clickable(enabled = !unavail && !isHeld, onClick = onRequestEdit)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("$activeBadge $name", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                        if (isHeld) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) { Text("⏸️", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                        else if (unavail) Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(6.dp)) { Text("⛔ 0", fontSize = 10.sp, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                        else if (!isHomeList && tierAvail && !overStock) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) { Text("✓ 👍", fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                    }
                    Text(if (isHomeList) "${CatalogFilterEngine.formatQty(ci.qtyMilli, unit)} • ${EmojiVisualCodec.uiFor(selGr).taName}" else "${CatalogFilterEngine.formatQty(ci.qtyMilli, unit)} × ${CatalogFilterEngine.formatRs(effP)}/$unit", style = MaterialTheme.typography.bodySmall)
                }
                if (!unavail && effP > 0L) Text(CatalogFilterEngine.formatRs(lineP), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            if (!unavail) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                    val av = isHomeList || EmojiVisualCodec.isTierAvail(pt, tu.key)
                    val dP = EmojiVisualCodec.tierDiscPct(pt, tu.key)
                    val tS = EmojiVisualCodec.tierStockMilli(pt, tu.key, prod?.stockQtyMilli ?: 0L)
                    val (tUnitP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, tu.key, ci.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                    if (isHomeList || av || selGr == tu.key) {
                        FilterChip(selGr == tu.key, {
                            if (av) {
                                selGr = tu.key; gPrefs.edit().putString(gKey, tu.key).apply()
                                onSetQty(ci.productId, ci.qtyMilli, tUnitP); onGradeChanged()
                                OfflineVoiceHelper.speak(ctx, "$name, ${tu.taName}, ${CatalogFilterEngine.formatRs(tUnitP)}", "$name ${tu.enName}")
                            }
                        }, enabled = av, label = {
                            val stkTxt = if (!isHomeList && pt.hasTrackedTierStock) " (${CatalogFilterEngine.formatQty(tS, unit)})" else ""
                            Text("${tu.icon}${if (!av) "⛔" else if (dP > 0) " -$dP%" else ""}$stkTxt", fontSize = 10.sp)
                        })
                    }
                }
            }
            if (!isHomeList && !isHeld) {
                if (overStock) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("✋ Left: ${CatalogFilterEngine.formatQty(tierStkM, unit)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        FilledTonalButton({ onSetQty(ci.productId, tierStkM, effP); OfflineVoiceHelper.speak(ctx, "$name ${CatalogFilterEngine.formatQty(tierStkM, unit)}", "Capped") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text("⚖️ ${CatalogFilterEngine.formatQty(tierStkM, unit)} 👍", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                } else if (!unavail && !tierAvail) {
                    Text("✋ ${EmojiVisualCodec.uiFor(selGr).icon} ⛔ — Pick Live Tier:", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        EmojiVisualCodec.ALL_TIERS.filter { EmojiVisualCodec.isTierAvail(pt, it.key) }.forEach { altT ->
                            val (altP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, altT.key, ci.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                            AssistChip({ selGr = altT.key; gPrefs.edit().putString(gKey, altT.key).apply(); onSetQty(ci.productId, ci.qtyMilli, altP); onGradeChanged() }, { Text("👉 ${altT.icon} ${CatalogFilterEngine.formatRs(altP)}", fontSize = 11.sp) })
                        }
                    }
                } else if (unavail && sameFamilyInStock.isNotEmpty()) {
                    Text("⛔ 0 — 1-Tap Swap:", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sameFamilyInStock.forEach { alt -> AssistChip({ onRemove(ci.productId); onSetQty(alt.productId, ci.qtyMilli, alt.pricePaise) }, { Text("👉 ${alt.nameTa.ifBlank { alt.nameEn }} (${CatalogFilterEngine.formatRs(alt.pricePaise)})", fontSize = 11.sp) }) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton({ val nq = ci.qtyMilli - step; if (nq <= 0L) onRemove(ci.productId) else onSetQty(ci.productId, nq, effP) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("-", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onRequestEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text("✎ ⚖️/₹", fontSize = 11.sp) }
                    FilledTonalButton({ onSetQty(ci.productId, ci.qtyMilli + step, effP) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+", fontWeight = FontWeight.Bold) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) { Text(if (isHeld) "▶" else "⏸️", fontSize = 12.sp) }
                    TextButton(onClick = onRequestSwap, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) { Text("🔄", fontSize = 12.sp) }
                    TextButton({ onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) { Text("🗑️", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable internal fun BuyerCartEditDialog(ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, onApply: (Long, Long) -> Unit, onDismiss: () -> Unit) {
    val gPrefs = LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE)
    val gKey = "${ci.shopId}_${ci.productId}"
    val unit = prod?.unit ?: "kg"; val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) { EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L) }
    var selGr by remember(ci.productId) { mutableStateOf(gPrefs.getString(gKey, null) ?: gPrefs.getString("HOME_LIST_${ci.productId}", "A") ?: "A") }
    val grPriceP = (baseP * (100L - EmojiVisualCodec.tierDiscPct(pt, selGr))) / 100L
    var byRupees by remember { mutableStateOf(false) }; var useGrams by remember { mutableStateOf(unit == "kg") }
    var qtyStr by remember { mutableStateOf(if (unit == "kg") "${ci.qtyMilli}" else PillSliderMath.formatCleanDecimal(ci.qtyMilli / 1000.0)) }
    var rsStr by remember { mutableStateOf(if (grPriceP > 0L) PillSliderMath.formatCleanDecimal((ci.qtyMilli * grPriceP) / 100000.0) else "0") }
    val qMilli = if (byRupees && grPriceP > 0L) SellerOperationsEngine.rupeesToMilliQty(((rsStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong(), grPriceP)
                 else if (unit == "kg" && useGrams) (qtyStr.toDoubleOrNull() ?: 0.0).roundToLong()
                 else ((qtyStr.toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong()
    val (effUnitP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, selGr, qMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    val estPaise = SellerOperationsEngine.computeLinePaise(qMilli, effUnitP)
    val s2QtyM = (pt.bulk2MinKg * 1000.0).roundToLong()
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("$activeBadge ${prod?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#${ci.productId}"}", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    if (effUnitP > 0L) Text("${CatalogFilterEngine.formatRs(effUnitP)}/$unit", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val av = prod == null || baseP == 0L || EmojiVisualCodec.isTierAvail(pt, tu.key)
                        val d = EmojiVisualCodec.tierDiscPct(pt, tu.key)
                        FilterChip(selGr == tu.key, { if (av) { selGr = tu.key; gPrefs.edit().putString(gKey, tu.key).apply() } }, enabled = av, label = { Text("${tu.icon}${if (!av) "⛔" else if (d > 0) " -$d%" else ""}", fontSize = 11.sp) })
                    }
                }
                if ((prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) || (s2QtyM > 0L && pt.bulk2Pct > 0)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) AssistChip({ byRupees = false; useGrams = false; qtyStr = PillSliderMath.formatCleanDecimal(prod.bulkMinQtyMilli / 1000.0) }, label = { Text("📦 ${CatalogFilterEngine.formatQty(prod.bulkMinQtyMilli, unit)}+ @ ${CatalogFilterEngine.formatRs(prod.bulkPricePaise)}", fontSize = 11.sp) })
                        if (s2QtyM > 0L && pt.bulk2Pct > 0) AssistChip({ byRupees = false; useGrams = false; qtyStr = PillSliderMath.formatCleanDecimal(s2QtyM / 1000.0) }, label = { Text("🚚 ${CatalogFilterEngine.formatQty(s2QtyM, unit)}+ (-${pt.bulk2Pct}%)", fontSize = 11.sp) })
                    }
                }
                if (effUnitP > 0L) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!byRupees, { byRupees = false }, label = { Text("⚖️ → ₹") }, modifier = Modifier.weight(1f))
                    FilterChip(byRupees, { byRupees = true }, label = { Text("₹ → ⚖️") }, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chips = if (byRupees) listOf("0", "10", "20", "50", "100", "200") else if (unit == "kg") listOf("100g", "250g", "500g", "1kg", "2kg", "5kg") else listOf("1", "2", "5", "10")
                    chips.forEach { ch -> OutlinedButton({ if (byRupees) rsStr = ch else if (unit == "kg") { if (ch.endsWith("kg")) { useGrams = false; qtyStr = ch.removeSuffix("kg") } else { useGrams = true; qtyStr = ch.removeSuffix("g") } } else qtyStr = ch }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text(if (byRupees && ch != "0") "₹$ch" else ch, fontSize = 11.sp) } }
                }
                if (byRupees) TenStopCapsuleSlider("₹ → ⚖️", rsStr.toDoubleOrNull() ?: 0.0, 0.0, 500.0, 5.0, 0.0, "₹", onValueCommitted = { v -> rsStr = PillSliderMath.formatCleanDecimal(v) })
                else if (unit == "kg" && useGrams) TenStopCapsuleSlider("⚖️ g", qtyStr.toDoubleOrNull() ?: 0.0, 0.0, 2000.0, 50.0, 0.0, "g", onValueCommitted = { v -> qtyStr = PillSliderMath.formatCleanDecimal(v) })
                else TenStopCapsuleSlider(if (unit == "kg") "⚖️ kg" else "Qty", qtyStr.toDoubleOrNull() ?: 0.0, 0.0, 25.0, if (unit == "kg") 0.25 else 1.0, 0.0, if (unit == "kg") "kg" else " $unit", onValueCommitted = { v -> qtyStr = PillSliderMath.formatCleanDecimal(v) })
                OutlinedTextField(value = if (byRupees) rsStr else qtyStr, onValueChange = { if (byRupees) rsStr = buyerZeroNum(it) else qtyStr = buyerZeroNum(it) }, label = { Text(if (byRupees) "₹" else if (unit == "kg" && useGrams) "g" else unit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (estPaise > 0L) Text("${CatalogFilterEngine.formatQty(qMilli, unit)} = ${CatalogFilterEngine.formatRs(estPaise)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) { TextButton(onClick = onDismiss) { Text("✕") }; Spacer(Modifier.width(8.dp)); Button(onClick = { if (qMilli > 0L) onApply(qMilli, effUnitP); onDismiss() }, enabled = qMilli > 0L) { Text("✅") } }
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
    val gPrefs = LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE)
    var budgetStr by remember { mutableStateOf("0") }; var equalWeight by remember { mutableStateOf(false) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val priced = remember(activeCart, catalogMap) {
        activeCart.mapNotNull { ci ->
            val p = catalogMap[ci.productId] ?: return@mapNotNull null
            val pt = EmojiVisualCodec.decode(p.varietyTag, p.stockQtyMilli)
            val gr = gPrefs.getString("${ci.shopId}_${ci.productId}", null) ?: gPrefs.getString("HOME_LIST_${ci.productId}", "A") ?: "A"
            val r = (p.pricePaise * (100L - EmojiVisualCodec.tierDiscPct(pt, gr))) / 100L
            if (r > 0L) Triple(ci, p, r) else null
        }
    }
    val budPaise = ((budgetStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val breakdown = remember(priced, budPaise, equalWeight) {
        if (priced.isEmpty() || budPaise <= 0L) emptyList()
        else if (equalWeight) { val sumRate = priced.sumOf { it.third }; val qM = ((budPaise * 1000.0) / sumRate).roundToLong().coerceAtLeast(10L); priced.map { (ci, _, r) -> Triple(ci.productId, qM, r) } }
        else { val perItemP = budPaise / priced.size; priced.map { (ci, _, r) -> Triple(ci.productId, ((perItemP * 1000.0) / r).roundToLong().coerceAtLeast(10L), r) } }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("🎯₹ Budget Split → ⚖️", fontWeight = FontWeight.Bold, fontSize = 15.sp) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("0", "30", "50", "100", "200").forEach { r -> AssistChip({ budgetStr = r }, { Text(if (r == "0") "0" else "₹$r") }) } }
            OutlinedTextField(budgetStr, { budgetStr = buyerZeroNum(it) }, label = { Text("Total Cash Budget ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!equalWeight, { equalWeight = false }, { Text("Equal ₹ Share") }, Modifier.weight(1f)); FilterChip(equalWeight, { equalWeight = true }, { Text("Equal Weight") }, Modifier.weight(1f)) }
            if (priced.isEmpty()) Text("Scan Shop S1 QR first to load live item rates.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else breakdown.forEach { (pid, qM, r) -> val nm = catalogMap[pid]?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#$pid"; val totP = SellerOperationsEngine.computeLinePaise(qM, r); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(nm, fontSize = 12.sp); Text("${CatalogFilterEngine.formatQty(qM, catalogMap[pid]?.unit ?: "kg")} (${CatalogFilterEngine.formatRs(totP)})", fontWeight = FontWeight.Bold, fontSize = 12.sp) } }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("✕") } }, confirmButton = { Button({ onApplyAll(breakdown); onDismiss() }, enabled = breakdown.isNotEmpty()) { Text("✅ Apply") } })
}
