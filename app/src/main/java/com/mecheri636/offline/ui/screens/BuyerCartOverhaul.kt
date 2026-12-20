package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.window.DialogProperties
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
    val storeVer by BuyerMultiTierCartStore.version.collectAsState()
    val unit = prod?.unit ?: "kg"; val step = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.stepMilliFor(unit, prod?.categoryCode.orEmpty(), prod?.unitStepMode.orEmpty())
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) { EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L) }
    val unavail = !isHomeList && (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt))
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    var showAddTier by remember(ci.productId) { mutableStateOf(false) }
    val tierLines = remember(ci.shopId, ci.productId, ci.qtyMilli, storeVer) { BuyerMultiTierCartStore.resolveLines(ctx, ci) }
    val activeKeys = remember(tierLines) { tierLines.map { it.tierKey }.toSet() }
    val itemTotalP = remember(tierLines, baseP, prod) {
        if (unavail) 0L else tierLines.sumOf { ln ->
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, ln.tierKey, ln.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
            SellerOperationsEngine.computeLinePaise(ln.qtyMilli, uP)
        }
    }
    val tracked = !isHomeList && (pt.hasTrackedTierStock || (prod?.stockQtyMilli ?: 0L) > 0L)
    val name = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${ci.productId}"

    fun syncAfterTierEdit(newTotalMilli: Long, tierKeyForPrice: String) {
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
                val overStock = !isHomeList && !unavail && tierAvail && tracked && ln.qtyMilli > tierStkM
                val bulkLvl = if (activeBadge.contains("🚚")) 2 else if (activeBadge.contains("📦")) 1 else 0

                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                if (!isHomeList) TierCanvasBadge(ln.tierKey, bulkTier = bulkLvl, soldOut = !tierAvail, sizeDp = 20.dp)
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
                                    val nextM = ln.qtyMilli + step
                                    val cappedM = if (tracked) minOf(nextM, tierStkM) else nextM
                                    val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, cappedM, ci.qtyMilli)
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
                                    Text("✋ Max ${CatalogFilterEngine.formatQty(tierStkM, unit)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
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
                        }, { Text("👉 ${PanIndiaProduceNames.displayName(alt.productId, alt.nameEn, alt.nameTa)}", fontSize = 11.sp) })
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

            val S = PanIndiaStrings.simpleCurrent()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isHomeList && !unavail && addableTiers.isNotEmpty()) {
                    OutlinedButton({ showAddTier = !showAddTier }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minHeight = 32.dp)) {
                        Text(if (showAddTier) "✕" else "+ 1/2/3/4", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(onClick = onRequestEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minHeight = 32.dp)) {
                    Text(if (isHomeList) "✎ ${S.edit}" else "✎ 1·2·3·4", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                TextButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minHeight = 32.dp)) {
                    Text(if (uiMode == UiExperienceMode.BASIC) (if (isHeld) "▶ ${S.resume}" else "⏸ ${S.hold}") else (if (isHeld) "▶" else "⏸"), fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                TextButton(onClick = onRequestSwap, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minHeight = 32.dp)) {
                    Text(if (uiMode == UiExperienceMode.BASIC) "🔄 ${S.swap}" else "🔄", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                TextButton({ BuyerMultiTierCartStore.clearProduct(ctx, ci.shopId, ci.productId); onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minHeight = 32.dp)) {
                    Text(if (uiMode == UiExperienceMode.BASIC) "🗑️ ${S.delete}" else "🗑️", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable internal fun BuyerCartEditDialog(ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, onApply: (Long, Long) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val bridge = LocalBuyerCartBridge.current
    val unit = prod?.unit ?: "kg"; val isKg = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFractionalUnit(unit); val subLbl = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.subUnitLabel(unit); val isFineG = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.kindFor(unit, prod?.categoryCode.orEmpty(), prod?.unitStepMode.orEmpty()) == com.mecheri636.offline.ui.catalog.TnUnitKind.WEIGHT_FINE; val step = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.stepMilliFor(unit, prod?.categoryCode.orEmpty(), prod?.unitStepMode.orEmpty())
    val isHomeList = BuyerMultiTierCartStore.isHomeShop(ci.shopId) || prod == null
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) { EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L) }
    val tracked = !isHomeList && (pt.hasTrackedTierStock || (prod?.stockQtyMilli ?: 0L) > 0L)
    val initMap = remember(ci.shopId, ci.productId, ci.qtyMilli) { BuyerMultiTierCartStore.getTierMap(ctx, ci.shopId, ci.productId, ci.qtyMilli) }

    // Shared 4-tier draft memory (change all 4 qualities & tap Save ONCE)
    var dA by remember(ci.productId) { mutableLongStateOf(if (isHomeList) initMap.values.sum() else (initMap["A"] ?: 0L)) }
    var dB by remember(ci.productId) { mutableLongStateOf(if (isHomeList) 0L else (initMap["B"] ?: 0L)) }
    var dC by remember(ci.productId) { mutableLongStateOf(if (isHomeList) 0L else (initMap["C"] ?: 0L)) }
    var dD by remember(ci.productId) { mutableLongStateOf(if (isHomeList) 0L else (initMap["D"] ?: 0L)) }
    var selGr by remember(ci.productId) { mutableStateOf(if (isHomeList) "A" else (initMap.keys.firstOrNull() ?: EmojiVisualCodec.firstAvailKey(pt))) }
    var inGrams by remember(ci.productId) { mutableStateOf(isKg && (initMap.values.firstOrNull() ?: 0L) in 1L..999L) }
    var byRupees by remember(ci.productId) { mutableStateOf(false) }

    fun draftOf(k: String): Long = when (k) { "A" -> dA; "B" -> dB; "C" -> dC; else -> dD }
    fun maxStockOf(k: String): Long = if (!tracked || prod == null) 0L else EmojiVisualCodec.tierStockMilli(pt, k, prod.stockQtyMilli)
    fun tierAvail(k: String): Boolean = isHomeList || baseP == 0L || EmojiVisualCodec.isTierAvail(pt, k)
    fun fmtDisp(m: Long, gramsMode: Boolean): String = if (m <= 0L) "" else if (isKg && gramsMode) "$m" else PillSliderMath.formatCleanDecimal(m / 1000.0)
    fun setDraftOf(k: String, rawM: Long): Long {
        val mx = maxStockOf(k)
        val c = if (tracked && prod != null) rawM.coerceIn(0L, mx) else rawM.coerceAtLeast(0L)
        when (k) { "A" -> dA = c; "B" -> dB = c; "C" -> dC = c; else -> dD = c }
        return c
    }

    var qtyStr by remember(ci.productId) { mutableStateOf(fmtDisp(draftOf(selGr), inGrams)) }
    var rsStr by remember(ci.productId) { mutableStateOf("") }

    fun loadFieldsFor(k: String, gramsMode: Boolean) {
        val m = draftOf(k)
        qtyStr = fmtDisp(m, gramsMode)
        if (m > 0L && baseP > 0L) {
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, k, m, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
            rsStr = PillSliderMath.formatCleanDecimal(SellerOperationsEngine.computeLinePaise(m, uP) / 100.0)
        } else rsStr = ""
    }

    val curM = draftOf(selGr)
    val curMaxM = maxStockOf(selGr)
    val curDisc = EmojiVisualCodec.tierDiscPct(pt, selGr)
    val (effUnitP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, selGr, curM.coerceAtLeast(1000L), prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    val draftMap = remember(dA, dB, dC, dD) { linkedMapOf("A" to dA, "B" to dB, "C" to dC, "D" to dD) }
    val totalMilli = dA + dB + dC + dD
    val totalPaise = remember(draftMap, baseP, prod) {
        if (baseP <= 0L) 0L else BuyerMultiTierCartStore.computeMultiTierTotalPaise(baseP, pt, draftMap, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    }
    val keys = listOf("A", "B", "C", "D")
    val s2QtyM = (pt.bulk2MinKg * 1000.0).roundToLong()

    fun switchTier(k: String) {
        if (!tierAvail(k)) return
        selGr = k
        loadFieldsFor(k, inGrams)
    }
    fun stepTier(delta: Int) {
        val idx = keys.indexOf(selGr).coerceAtLeast(0)
        for (i in 1..4) {
            val cand = keys[(idx + delta * i + 40) % 4]
            if (tierAvail(cand)) { switchTier(cand); break }
        }
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(18.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.95f).imePadding().heightIn(max = 660.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header mirroring Seller Edit: Title + Combined 4-Tier Weight & ₹ + g/kg toggle
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${ci.productId}", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sum = buildString {
                            if (totalMilli > 0L) append(CatalogFilterEngine.formatQty(totalMilli, unit))
                            if (totalPaise > 0L) { if (isNotEmpty()) append(" • "); append(CatalogFilterEngine.formatRs(totalPaise)) }
                        }
                        if (sum.isNotEmpty()) Text(sum, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                    }
                    if (isKg) FilterChip(inGrams, {
                        inGrams = !inGrams
                        qtyStr = fmtDisp(draftOf(selGr), inGrams)
                    }, { Text(if (inGrams) subLbl else unit, fontSize = 11.sp, fontWeight = FontWeight.Bold) })
                }

                // Row 1: Fixed 4-Column Canvas Grid (hidden in Pre-Shop Home List per Option A)
                if (!isHomeList) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val av = tierAvail(tu.key)
                        val qM = draftOf(tu.key)
                        val mxM = maxStockOf(tu.key)
                        val sel = selGr == tu.key
                        Surface(
                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.weight(1f).alpha(if (av) 1f else 0.45f).clickable(enabled = av) { switchTier(tu.key) }
                        ) {
                            Column(Modifier.padding(vertical = 7.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                TierCanvasBadge(tu.key, soldOut = !av, sizeDp = 22.dp)
                                Text(if (qM > 0L) CatalogFilterEngine.formatQty(qM, unit) else "—", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                val sub = when {
                                    !av -> "⛔"
                                    mxM > 0L -> "≤${CatalogFilterEngine.formatQty(mxM, unit)}"
                                    EmojiVisualCodec.tierDiscPct(pt, tu.key) > 0 -> "-${EmojiVisualCodec.tierDiscPct(pt, tu.key)}%"
                                    else -> ""
                                }
                                if (sub.isNotEmpty()) Text(sub, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }

                // Active Tier Controls (scrollable)
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isHomeList) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton({ stepTier(-1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("←", fontWeight = FontWeight.Bold) }
                                    TierCanvasBadge(selGr, bulkTier = if (activeBadge.contains("🚚")) 2 else if (activeBadge.contains("📦")) 1 else 0, sizeDp = 22.dp)
                                    Column {
                                        Text(L.tierName(selGr), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        val rateTxt = buildString {
                                            if (effUnitP > 0L) append("${CatalogFilterEngine.formatRs(effUnitP)}/$unit")
                                            if (curDisc > 0) append(" (-$curDisc%)")
                                            if (curMaxM > 0L) { if (isNotEmpty()) append(" • "); append("Max ${CatalogFilterEngine.formatQty(curMaxM, unit)}") }
                                        }
                                        if (rateTxt.isNotEmpty()) Text(rateTxt, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                    FilledTonalButton({ stepTier(1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("→", fontWeight = FontWeight.Bold) }
                                }
                                if (curM > 0L) IconButton({ setDraftOf(selGr, 0L); qtyStr = ""; rsStr = "" }, Modifier.size(28.dp)) { Text("🗑️", fontSize = 13.sp) }
                            }

                            if ((prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) || (s2QtyM > 0L && pt.bulk2Pct > 0)) {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) AssistChip({
                                        byRupees = false; inGrams = false
                                        val c = setDraftOf(selGr, prod.bulkMinQtyMilli); qtyStr = fmtDisp(c, false)
                                    }, label = { Text("B1 ${CatalogFilterEngine.formatQty(prod.bulkMinQtyMilli, unit)}+ @ ${CatalogFilterEngine.formatRs(prod.bulkPricePaise)}", fontSize = 10.sp) })
                                    if (s2QtyM > 0L && pt.bulk2Pct > 0) AssistChip({
                                        byRupees = false; inGrams = false
                                        val c = setDraftOf(selGr, s2QtyM); qtyStr = fmtDisp(c, false)
                                    }, label = { Text("B2 ${CatalogFilterEngine.formatQty(s2QtyM, unit)}+ (-${pt.bulk2Pct}%)", fontSize = 10.sp) })
                                }
                            }

                            if (baseP > 0L) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(!byRupees, { byRupees = false; qtyStr = fmtDisp(curM, inGrams) }, label = { Text("⚖️ → ₹") }, modifier = Modifier.weight(1f))
                                FilterChip(byRupees, { byRupees = true; loadFieldsFor(selGr, inGrams) }, label = { Text("₹ → ⚖️") }, modifier = Modifier.weight(1f))
                            }

                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (byRupees) {
                                    listOf(10, 20, 50, 100, 200).forEach { r ->
                                        OutlinedButton({
                                            rsStr = "$r"
                                            val q = BuyerMultiTierCartStore.rupeesToTierMilliQty(r * 100L, baseP, pt, selGr, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                            val c = setDraftOf(selGr, q); qtyStr = fmtDisp(c, inGrams)
                                        }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("₹$r", fontSize = 11.sp) }
                                    }
                                } else if (isKg) {
                                    com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.presetsFor(unit, prod?.categoryCode.orEmpty(), prod?.unitStepMode.orEmpty()).forEach { (lbl, qM) ->
                                        OutlinedButton({
                                            val gramsMode = qM < 1000L
                                            inGrams = gramsMode
                                            val c = setDraftOf(selGr, qM)
                                            qtyStr = fmtDisp(c, gramsMode)
                                        }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp)) { Text(lbl, fontSize = 11.sp) }
                                    }
                                } else {
                                    listOf(1L, 2L, 5L, 10L).forEach { n ->
                                        OutlinedButton({
                                            val c = setDraftOf(selGr, n * 1000L)
                                            qtyStr = fmtDisp(c, false)
                                        }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("$n", fontSize = 11.sp) }
                                    }
                                }
                            }

                            val maxKgSl = if (curMaxM > 0L) (curMaxM / 1000.0).coerceAtLeast(1.0) else 25.0
                            val maxGSl = if (curMaxM > 0L) minOf(2000.0, curMaxM.toDouble()).coerceAtLeast(100.0) else 2000.0
                            if (byRupees) {
                                TenStopCapsuleSlider("₹ → ⚖️", rsStr.toDoubleOrNull() ?: 0.0, 0.0, 500.0, 5.0, 0.0, "₹", { v ->
                                    rsStr = if (v <= 0.0) "" else PillSliderMath.formatCleanDecimal(v)
                                    val q = BuyerMultiTierCartStore.rupeesToTierMilliQty((v * 100.0).roundToLong(), baseP, pt, selGr, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                    val c = setDraftOf(selGr, q); qtyStr = fmtDisp(c, inGrams)
                                })
                            } else if (isKg && inGrams) {
                                TenStopCapsuleSlider("⚖️ $subLbl", curM.toDouble().coerceAtMost(maxGSl), 0.0, maxGSl, if (isFineG) 10.0 else 50.0, 0.0, subLbl, { v ->
                                    val c = setDraftOf(selGr, v.roundToLong()); qtyStr = fmtDisp(c, true)
                                })
                            } else {
                                TenStopCapsuleSlider(if (isKg) "⚖️ $unit" else "Qty", (curM / 1000.0).coerceAtMost(maxKgSl), 0.0, maxKgSl, if (isKg) 0.25 else 1.0, 0.0, if (isKg) unit else " $unit", { v ->
                                    val c = setDraftOf(selGr, (v * 1000.0).roundToLong()); qtyStr = fmtDisp(c, false)
                                })
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalButton({
                                    byRupees = false
                                    val c = setDraftOf(selGr, curM - step)
                                    qtyStr = fmtDisp(c, inGrams)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("↓", fontWeight = FontWeight.Bold) }
                                OutlinedTextField(
                                    value = if (byRupees) rsStr else qtyStr,
                                    onValueChange = { raw ->
                                        val cl = cleanBlankNum(raw)
                                        if (byRupees) {
                                            rsStr = cl
                                            val q = BuyerMultiTierCartStore.rupeesToTierMilliQty(((cl.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong(), baseP, pt, selGr, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                            val c = setDraftOf(selGr, q); qtyStr = fmtDisp(c, inGrams)
                                        } else {
                                            qtyStr = cl
                                            val d = cl.toDoubleOrNull() ?: 0.0
                                            val rawM = if (isKg && inGrams) d.roundToLong() else (d * 1000.0).roundToLong()
                                            setDraftOf(selGr, rawM)
                                        }
                                    },
                                    label = { Text(if (byRupees) "₹" else if (isKg && inGrams) subLbl else unit) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton({
                                    byRupees = false
                                    val c = setDraftOf(selGr, curM + step)
                                    qtyStr = fmtDisp(c, inGrams)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("↑", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }

                // Single Atomic Save for ALL 4 Qualities
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("✕") }
                    Button(onClick = {
                        if (bridge.onApplyMultiTier != null) {
                            bridge.onApplyMultiTier.invoke(ci.productId, draftMap, baseP)
                        } else {
                            val tot = BuyerMultiTierCartStore.saveTierMap(ctx, ci.shopId, ci.productId, draftMap)
                            val firstK = keys.firstOrNull { (draftMap[it] ?: 0L) > 0L } ?: "A"
                            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, firstK, (draftMap[firstK] ?: 0L).coerceAtLeast(1000L), prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                            onApply(tot, uP)
                        }
                        onDismiss()
                    }) { Text(if (totalMilli > 0L) "✅ ${L.save}" else "🗑️ Remove") }
                }
            }
        }
    }
}

@Composable internal fun BuyerCartPickerDialog(title: String, items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    var useAz by remember { mutableStateOf(!isTamil) }
    var pQuery by remember { mutableStateOf("") }
    var pLetter by remember { mutableStateOf<String?>(null) }
    val pLetters = remember(items) { com.mecheri636.offline.domain.AZIndexHelper.letterCounts(items, { it.nameEn }, { it.nameTa }) }
    val pFiltered = remember(items, pQuery, pLetter) { com.mecheri636.offline.domain.AZIndexHelper.filterAndSortAZ(items, pLetter, pQuery, { it.nameEn }, { it.nameTa }) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(useAz, { useAz = !useAz }, { Text(if (useAz) "A-Z" else "அ-ன", fontSize = 10.sp) })
                        TextButton(onDismiss, contentPadding = PaddingValues(0.dp)) { Text("✕") }
                    }
                }
                if (!useAz) {
                    val freqItems = remember(items, scores) { items.sortedByDescending { scores[it.productId] ?: 0 } }
                    UnifiedWheelSearchPicker(freqItems, scores, isTamil, { onPick(it); onDismiss() })
                } else {
                    CompactSearchAndAZBar(pQuery, { pQuery = it }, pLetters, pLetter, { pLetter = it }, "🔍 Search A–Z")
                    LazyColumn(Modifier.weight(1f, false).heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(pFiltered, key = { it.productId }) { it ->
                            Card(Modifier.fillMaxWidth().clickable { onPick(it); onDismiss() }) {
                                Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (it.pricePaise > 0L) "${CatalogFilterEngine.formatRs(it.pricePaise)}/${it.unit}" else it.unit, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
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
    val shopId = activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID
    val priced = remember(activeCart, catalogMap) {
        activeCart.mapNotNull { ci ->
            val p = catalogMap[ci.productId] ?: return@mapNotNull null
            val pt = EmojiVisualCodec.decode(p.varietyTag, p.stockQtyMilli)
            val gr = BuyerMultiTierCartStore.resolveLines(ctx, ci).firstOrNull()?.tierKey ?: "A"
            val r = (p.pricePaise * (100L - EmojiVisualCodec.tierDiscPct(pt, gr))) / 100L
            if (r > 0L) Triple(ci, gr, r) else null
        }
    }
    val budPaise = ((budgetStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val isHomeShop = BuyerMultiTierCartStore.isHomeShop(shopId)
    val breakdown = remember(priced, budPaise, equalWeight, isHomeShop) {
        if (priced.isEmpty() || budPaise <= 0L) emptyList()
        else if (equalWeight) {
            val sumRate = priced.sumOf { it.third }
            val rawQ = ((budPaise * 1000.0) / sumRate).roundToLong().coerceAtLeast(10L)
            priced.mapNotNull { (ci, gr, r) ->
                val capQ = BuyerMultiTierCartStore.capTierQty(catalogMap[ci.productId], gr, rawQ, isHomeShop)
                if (capQ > 0L) Triple(ci.productId, capQ, r) to gr else null
            }
        } else {
            val perItemP = budPaise / priced.size
            priced.mapNotNull { (ci, gr, r) ->
                val rawQ = ((perItemP * 1000.0) / r).roundToLong().coerceAtLeast(10L)
                val capQ = BuyerMultiTierCartStore.capTierQty(catalogMap[ci.productId], gr, rawQ, isHomeShop)
                if (capQ > 0L) Triple(ci.productId, capQ, r) to gr else null
            }
        }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("🎯₹ Budget Split → ⚖️", fontWeight = FontWeight.Bold, fontSize = 15.sp) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("30", "50", "100", "200").forEach { r -> AssistChip({ budgetStr = r }, { Text("₹$r") }) } }
            OutlinedTextField(budgetStr, { budgetStr = cleanBlankNum(it) }, label = { Text("Total Cash Budget ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!equalWeight, { equalWeight = false }, { Text("Equal ₹ Share") }, Modifier.weight(1f)); FilterChip(equalWeight, { equalWeight = true }, { Text("Equal Weight") }, Modifier.weight(1f)) }
            if (priced.isEmpty()) Text("Scan Shop QR first to load live item rates.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else breakdown.forEach { (tr, _) -> val (pid, qM, r) = tr; val nm = catalogMap[pid]?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#$pid"; val totP = SellerOperationsEngine.computeLinePaise(qM, r); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(nm, fontSize = 12.sp); Text("${CatalogFilterEngine.formatQty(qM, catalogMap[pid]?.unit ?: "kg")} (${CatalogFilterEngine.formatRs(totP)})", fontWeight = FontWeight.Bold, fontSize = 12.sp) } }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("✕") } }, confirmButton = { Button({
        breakdown.forEach { (tr, gr) -> BuyerMultiTierCartStore.saveTierMap(ctx, shopId, tr.first, mapOf(gr to tr.second)) }
        onApplyAll(breakdown.map { it.first })
        onDismiss()
    }, enabled = breakdown.isNotEmpty()) { Text("✅ Apply") } })
}
