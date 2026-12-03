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

private fun cleanBlankNum(v: String): String {
    var dot = false
    return buildString {
        for (ch in v) {
            if (ch.isDigit()) append(ch)
            else if (ch == '.' && !dot) { dot = true; append(ch) }
        }
    }
}

@Composable internal fun BuyerCartInteractiveRow(
    ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, isHomeList: Boolean, isHeld: Boolean,
    onSetQty: (Int, Long, Long) -> Unit, onRemove: (Int) -> Unit, onToggleHold: (Int) -> Unit,
    onRequestSwap: () -> Unit, onRequestEdit: () -> Unit, sameFamilyInStock: List<CatalogDisplayItem> = emptyList(),
    onGradeChanged: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val uiMode = LocalUiExperienceMode.current
    val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) { EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L) }
    val unavail = !isHomeList && (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt))
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    var localTick by remember(ci.productId) { mutableIntStateOf(0) }
    var showAddTier by remember(ci.productId) { mutableStateOf(false) }
    val tierLines = remember(ci.shopId, ci.productId, ci.qtyMilli, localTick) { BuyerMultiTierCartStore.resolveLines(ctx, ci) }
    val activeKeys = remember(tierLines) { tierLines.map { it.tierKey }.toSet() }
    val itemTotalP = remember(tierLines, baseP, prod) {
        if (unavail) 0L else tierLines.sumOf { ln ->
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, ln.tierKey, ln.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
            SellerOperationsEngine.computeLinePaise(ln.qtyMilli, uP)
        }
    }
    val tracked = !isHomeList && (pt.hasTrackedTierStock || (prod?.stockQtyMilli ?: 0L) > 0L)
    val name = prod?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#${ci.productId}"

    fun syncAfterTierEdit(newTotalMilli: Long, tierKeyForPrice: String) {
        localTick++
        if (newTotalMilli <= 0L) {
            BuyerMultiTierCartStore.clearProduct(ctx, ci.shopId, ci.productId)
            onRemove(ci.productId)
        } else {
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, tierKeyForPrice, newTotalMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
            onSetQty(ci.productId, newTotalMilli, uP)
        }
        onGradeChanged()
    }

    Card(Modifier.fillMaxWidth().alpha(if (unavail || isHeld) 0.58f else 1f)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable(enabled = !unavail && !isHeld, onClick = onRequestEdit), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                    if (isHeld) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) { Text("⏸️", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                    else if (unavail) Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(6.dp)) { Text("⛔", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) }
                }
                if (!unavail && itemTotalP > 0L) Text(CatalogFilterEngine.formatRs(itemTotalP), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }

            tierLines.forEach { ln ->
                val (effP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, ln.tierKey, ln.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                val lineP = SellerOperationsEngine.computeLinePaise(ln.qtyMilli, effP)
                val tierAvail = isHomeList || EmojiVisualCodec.isTierAvail(pt, ln.tierKey)
                val tierStkM = EmojiVisualCodec.tierStockMilli(pt, ln.tierKey, prod?.stockQtyMilli ?: 0L)
                val overStock = !isHomeList && !unavail && tierAvail && tracked && tierStkM > 0L && ln.qtyMilli > tierStkM
                val bulkLvl = if (activeBadge.contains("🚚")) 2 else if (activeBadge.contains("📦")) 1 else 0

                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                TierCanvasBadge(ln.tierKey, bulkTier = bulkLvl, soldOut = !tierAvail, sizeDp = 20.dp)
                                Column {
                                    Text(CatalogFilterEngine.formatQty(ln.qtyMilli, unit), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (!isHomeList && effP > 0L) Text("${CatalogFilterEngine.formatRs(effP)}/$unit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilledTonalButton({
                                    val tot = BuyerMultiTierCartStore.addTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, -step, ci.qtyMilli)
                                    syncAfterTierEdit(tot, ln.tierKey)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(28.dp)) { Text("−", fontWeight = FontWeight.Bold) }
                                FilledTonalButton({
                                    val tot = BuyerMultiTierCartStore.addTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, step, ci.qtyMilli)
                                    syncAfterTierEdit(tot, ln.tierKey)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(28.dp)) { Text("+", fontWeight = FontWeight.Bold) }
                                if (!isHomeList && lineP > 0L) Text(CatalogFilterEngine.formatRs(lineP), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                if (tierLines.size > 1) IconButton({
                                    val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, 0L, ci.qtyMilli)
                                    syncAfterTierEdit(tot, "A")
                                }, Modifier.size(24.dp)) { Text("✕", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        if (!isHomeList && !isHeld) {
                            if (overStock) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text("✋ ${CatalogFilterEngine.formatQty(tierStkM, unit)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    FilledTonalButton({
                                        val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, tierStkM, ci.qtyMilli)
                                        syncAfterTierEdit(tot, ln.tierKey)
                                    }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text("⚖️ ${CatalogFilterEngine.formatQty(tierStkM, unit)} 👍", fontSize = 10.sp) }
                                }
                            } else if (!unavail && !tierAvail) {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    EmojiVisualCodec.ALL_TIERS.filter { EmojiVisualCodec.isTierAvail(pt, it.key) }.forEach { altT ->
                                        val (altP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, altT.key, ln.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                        AssistChip({
                                            val tot = BuyerMultiTierCartStore.moveTierTo(ctx, ci.shopId, ci.productId, ln.tierKey, altT.key, ci.qtyMilli)
                                            syncAfterTierEdit(tot, altT.key)
                                        }, { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Text("👉"); TierCanvasBadge(altT.key, sizeDp = 16.dp); Text(CatalogFilterEngine.formatRs(altP), fontSize = 10.sp) } })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isHomeList && !isHeld && unavail && sameFamilyInStock.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sameFamilyInStock.forEach { alt ->
                        AssistChip({
                            BuyerMultiTierCartStore.clearProduct(ctx, ci.shopId, ci.productId)
                            onRemove(ci.productId)
                            val tot = BuyerMultiTierCartStore.addTierQty(ctx, ci.shopId, alt.productId, "A", ci.qtyMilli, 0L)
                            onSetQty(alt.productId, tot, alt.pricePaise)
                        }, { Text("👉 ${alt.nameTa.ifBlank { alt.nameEn }}", fontSize = 11.sp) })
                    }
                }
            }

            val addableTiers = EmojiVisualCodec.ALL_TIERS.filter { tu -> tu.key !in activeKeys && (isHomeList || EmojiVisualCodec.isTierAvail(pt, tu.key)) }
            if (showAddTier && !unavail && addableTiers.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    addableTiers.forEach { tu ->
                        val dP = EmojiVisualCodec.tierDiscPct(pt, tu.key)
                        AssistChip({
                            val tot = BuyerMultiTierCartStore.addTierQty(ctx, ci.shopId, ci.productId, tu.key, step, ci.qtyMilli)
                            syncAfterTierEdit(tot, tu.key)
                            showAddTier = false
                            OfflineVoiceHelper.speak(ctx, "$name, ${tu.taName}", "$name ${tu.enName}")
                        }, { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Text("+"); TierCanvasBadge(tu.key, sizeDp = 18.dp); if (dP > 0) Text("-$dP%", fontSize = 10.sp) } })
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!unavail && addableTiers.isNotEmpty()) OutlinedButton({ showAddTier = !showAddTier }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(if (showAddTier) "✕" else "+ 1/2/3/4", fontSize = 11.sp) }
                    OutlinedButton(onClick = onRequestEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("✎ ⚖️/₹", fontSize = 11.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(28.dp)) { Text(if (uiMode == UiExperienceMode.BASIC) (if (isHeld) "▶ மீள்" else "⏸️ வை") else (if (isHeld) "▶" else "⏸️"), fontSize = 11.sp) }
                    TextButton(onClick = onRequestSwap, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(28.dp)) { Text(if (uiMode == UiExperienceMode.BASIC) "🔄 மாற்று" else "🔄", fontSize = 11.sp) }
                    TextButton({ BuyerMultiTierCartStore.clearProduct(ctx, ci.shopId, ci.productId); onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(28.dp)) { Text(if (uiMode == UiExperienceMode.BASIC) "🗑️ நீக்கு" else "🗑️", color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable internal fun BuyerCartEditDialog(ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, onApply: (Long, Long) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) { EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L) }
    val curMap = remember(ci.shopId, ci.productId, ci.qtyMilli) { BuyerMultiTierCartStore.getTierMap(ctx, ci.shopId, ci.productId, ci.qtyMilli) }
    var selGr by remember(ci.productId) { mutableStateOf(curMap.keys.firstOrNull() ?: EmojiVisualCodec.firstAvailKey(pt)) }
    val existingM = curMap[selGr] ?: 0L
    val grPriceP = (baseP * (100L - EmojiVisualCodec.tierDiscPct(pt, selGr))) / 100L
    var byRupees by remember { mutableStateOf(false) }; var useGrams by remember { mutableStateOf(unit == "kg") }
    var qtyStr by remember(selGr, useGrams) { mutableStateOf(if (existingM <= 0L) "" else if (unit == "kg" && useGrams) "$existingM" else PillSliderMath.formatCleanDecimal(existingM / 1000.0)) }
    var rsStr by remember(selGr) { mutableStateOf(if (existingM <= 0L || grPriceP <= 0L) "" else PillSliderMath.formatCleanDecimal((existingM * grPriceP) / 100000.0)) }
    val qMilli = if (byRupees && grPriceP > 0L) SellerOperationsEngine.rupeesToMilliQty(((rsStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong(), grPriceP)
                 else if (unit == "kg" && useGrams) (qtyStr.toDoubleOrNull() ?: 0.0).roundToLong()
                 else ((qtyStr.toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong()
    val (effUnitP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, selGr, qMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    val estPaise = SellerOperationsEngine.computeLinePaise(qMilli, effUnitP)
    val s2QtyM = (pt.bulk2MinKg * 1000.0).roundToLong()
    val keys = listOf("A", "B", "C", "D")

    fun stepTier(delta: Int) {
        val idx = keys.indexOf(selGr).coerceAtLeast(0)
        for (i in 1..4) {
            val cand = keys[(idx + delta * i + 40) % 4]
            if (prod == null || baseP == 0L || EmojiVisualCodec.isTierAvail(pt, cand)) { selGr = cand; break }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        TierCanvasBadge(selGr, bulkTier = if (activeBadge.contains("🚚")) 2 else if (activeBadge.contains("📦")) 1 else 0, sizeDp = 22.dp)
                        Text(prod?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#${ci.productId}", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (effUnitP > 0L) Text("${CatalogFilterEngine.formatRs(effUnitP)}/$unit", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    FilledTonalButton({ stepTier(-1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("←", fontWeight = FontWeight.Bold) }
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                            val av = prod == null || baseP == 0L || EmojiVisualCodec.isTierAvail(pt, tu.key)
                            val inCartM = curMap[tu.key] ?: 0L
                            FilterChip(selGr == tu.key, { if (av) selGr = tu.key }, enabled = av, label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    TierCanvasBadge(tu.key, soldOut = !av, sizeDp = 16.dp)
                                    if (inCartM > 0L) Text(CatalogFilterEngine.formatQty(inCartM, unit), fontSize = 9.sp)
                                }
                            })
                        }
                    }
                    FilledTonalButton({ stepTier(1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("→", fontWeight = FontWeight.Bold) }
                }
                if ((prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) || (s2QtyM > 0L && pt.bulk2Pct > 0)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) AssistChip({ byRupees = false; useGrams = false; qtyStr = PillSliderMath.formatCleanDecimal(prod.bulkMinQtyMilli / 1000.0) }, label = { Text("B1 ${CatalogFilterEngine.formatQty(prod.bulkMinQtyMilli, unit)}+ @ ${CatalogFilterEngine.formatRs(prod.bulkPricePaise)}", fontSize = 11.sp) })
                        if (s2QtyM > 0L && pt.bulk2Pct > 0) AssistChip({ byRupees = false; useGrams = false; qtyStr = PillSliderMath.formatCleanDecimal(s2QtyM / 1000.0) }, label = { Text("B2 ${CatalogFilterEngine.formatQty(s2QtyM, unit)}+ (-${pt.bulk2Pct}%)", fontSize = 11.sp) })
                    }
                }
                if (effUnitP > 0L) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!byRupees, { byRupees = false }, label = { Text("⚖️ → ₹") }, modifier = Modifier.weight(1f))
                    FilterChip(byRupees, { byRupees = true }, label = { Text("₹ → ⚖️") }, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chips = if (byRupees) listOf("10", "20", "50", "100", "200") else if (unit == "kg") listOf("100g", "250g", "500g", "1kg", "2kg", "5kg") else listOf("1", "2", "5", "10")
                    chips.forEach { ch -> OutlinedButton({ if (byRupees) rsStr = ch else if (unit == "kg") { if (ch.endsWith("kg")) { useGrams = false; qtyStr = ch.removeSuffix("kg") } else { useGrams = true; qtyStr = ch.removeSuffix("g") } } else qtyStr = ch }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text(if (byRupees) "₹$ch" else ch, fontSize = 11.sp) } }
                }
                if (byRupees) TenStopCapsuleSlider("₹ → ⚖️", rsStr.toDoubleOrNull() ?: 0.0, 0.0, 500.0, 5.0, 0.0, "₹", onValueCommitted = { v -> rsStr = if (v <= 0.0) "" else PillSliderMath.formatCleanDecimal(v) })
                else if (unit == "kg" && useGrams) TenStopCapsuleSlider("⚖️ g", qtyStr.toDoubleOrNull() ?: 0.0, 0.0, 2000.0, 50.0, 0.0, "g", onValueCommitted = { v -> qtyStr = if (v <= 0.0) "" else PillSliderMath.formatCleanDecimal(v) })
                else TenStopCapsuleSlider(if (unit == "kg") "⚖️ kg" else "Qty", qtyStr.toDoubleOrNull() ?: 0.0, 0.0, 25.0, if (unit == "kg") 0.25 else 1.0, 0.0, if (unit == "kg") "kg" else " $unit", onValueCommitted = { v -> qtyStr = if (v <= 0.0) "" else PillSliderMath.formatCleanDecimal(v) })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton({
                        val nxt = (qMilli - step).coerceAtLeast(0L)
                        byRupees = false
                        qtyStr = if (nxt <= 0L) "" else if (unit == "kg" && useGrams) "$nxt" else PillSliderMath.formatCleanDecimal(nxt / 1000.0)
                    }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("↓", fontWeight = FontWeight.Bold) }
                    OutlinedTextField(value = if (byRupees) rsStr else qtyStr, onValueChange = { if (byRupees) rsStr = cleanBlankNum(it) else qtyStr = cleanBlankNum(it) }, label = { Text(if (byRupees) "₹" else if (unit == "kg" && useGrams) "g" else unit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    FilledTonalButton({
                        val nxt = qMilli + step
                        byRupees = false
                        qtyStr = if (unit == "kg" && useGrams) "$nxt" else PillSliderMath.formatCleanDecimal(nxt / 1000.0)
                    }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("↑", fontWeight = FontWeight.Bold) }
                }
                if (estPaise > 0L) Text("${CatalogFilterEngine.formatQty(qMilli, unit)} = ${CatalogFilterEngine.formatRs(estPaise)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("✕") }
                    Button(onClick = {
                        val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, selGr, qMilli, ci.qtyMilli)
                        if (tot > 0L) onApply(tot, effUnitP)
                        onDismiss()
                    }, enabled = qMilli > 0L) { Text("✅") }
                }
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
    val ctx = LocalContext.current
    var budgetStr by remember { mutableStateOf("") }; var equalWeight by remember { mutableStateOf(false) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val priced = remember(activeCart, catalogMap) {
        activeCart.mapNotNull { ci ->
            val p = catalogMap[ci.productId] ?: return@mapNotNull null
            val pt = EmojiVisualCodec.decode(p.varietyTag, p.stockQtyMilli)
            val gr = BuyerMultiTierCartStore.resolveLines(ctx, ci).firstOrNull()?.tierKey ?: "A"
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
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("30", "50", "100", "200").forEach { r -> AssistChip({ budgetStr = r }, { Text("₹$r") }) } }
            OutlinedTextField(budgetStr, { budgetStr = cleanBlankNum(it) }, label = { Text("Total Cash Budget ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!equalWeight, { equalWeight = false }, { Text("Equal ₹ Share") }, Modifier.weight(1f)); FilterChip(equalWeight, { equalWeight = true }, { Text("Equal Weight") }, Modifier.weight(1f)) }
            if (priced.isEmpty()) Text("Scan Shop QR first to load live item rates.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else breakdown.forEach { (pid, qM, r) -> val nm = catalogMap[pid]?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#$pid"; val totP = SellerOperationsEngine.computeLinePaise(qM, r); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(nm, fontSize = 12.sp); Text("${CatalogFilterEngine.formatQty(qM, catalogMap[pid]?.unit ?: "kg")} (${CatalogFilterEngine.formatRs(totP)})", fontWeight = FontWeight.Bold, fontSize = 12.sp) } }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("✕") } }, confirmButton = { Button({ onApplyAll(breakdown); onDismiss() }, enabled = breakdown.isNotEmpty()) { Text("✅ Apply") } })
}
