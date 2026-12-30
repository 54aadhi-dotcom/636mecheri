package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.UniversalConverterEngine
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

@Composable
internal fun BuyerSlotBadge(slotKey: String, bulkTier: Int = 0, soldOut: Boolean = false, sizeDp: Dp = 20.dp) {
    val k = slotKey.uppercase()
    if (k in listOf("A", "B", "C", "D")) {
        TierCanvasBadge(k, bulkTier = bulkTier, soldOut = soldOut, sizeDp = sizeDp)
    } else {
        val idx = EmojiVisualCodec.slotIndexOf(k) + 1
        val bg = if (soldOut) MaterialTheme.colorScheme.outline else EmojiVisualCodec.uiFor(k).color
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(sizeDp).clip(CircleShape).background(bg)
        ) {
            Text(
                text = "$idx",
                color = Color.White,
                fontSize = if (idx >= 10) 8.sp else 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun BuyerCartInteractiveRow(
    ci: BuyerCartItemEntity,
    prod: CatalogDisplayItem?,
    isHomeList: Boolean,
    isHeld: Boolean,
    onSetQty: (Int, Long, Long) -> Unit,
    onRemove: (Int) -> Unit,
    onToggleHold: (Int) -> Unit,
    onRequestSwap: () -> Unit,
    onRequestEdit: () -> Unit,
    sameFamilyInStock: List<CatalogDisplayItem> = emptyList(),
    onGradeChanged: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val uiMode = LocalUiExperienceMode.current
    val C = ConverterStrings.current()
    val storeVer by BuyerMultiTierCartStore.version.collectAsState()
    val baseUnit = prod?.unit ?: "kg"
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) {
        EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L)
    }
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
    val tracked = false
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

            val cartLang = com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code
            tierLines.forEach { ln ->
                val slotUnit = EmojiVisualCodec.slotUnitFor(pt, ln.tierKey, baseUnit)
                val locSlotUnit = com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(slotUnit, cartLang)
                val slotLabel = EmojiVisualCodec.slotLabelFor(pt, ln.tierKey)
                val slotStep = TamilNaduUnitEngine.stepMilliFor(slotUnit, prod?.categoryCode.orEmpty(), if (slotUnit == baseUnit) prod?.unitStepMode.orEmpty() else "")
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
                                if (!isHomeList) BuyerSlotBadge(ln.tierKey, bulkTier = bulkLvl, soldOut = !tierAvail, sizeDp = 20.dp)
                                Column {
                                    val qtyTitle = buildString {
                                        append(TamilNaduUnitEngine.formatQty(ln.qtyMilli, slotUnit, cartLang))
                                        if (slotLabel.isNotBlank()) append(" • $slotLabel")
                                    }
                                    Text(qtyTitle, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!isHomeList && effP > 0L) {
                                        Text(com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.ltrAmount("${CatalogFilterEngine.formatRs(effP)}/$locSlotUnit"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilledTonalButton({
                                    val baseQ = TamilNaduUnitEngine.sanitizeQtyMilliForUnit(ln.qtyMilli, slotUnit, prod?.categoryCode.orEmpty(), if (slotUnit == baseUnit) prod?.unitStepMode.orEmpty() else "")
                                    val nextM = (baseQ - slotStep).coerceAtLeast(0L)
                                    val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, nextM, ci.qtyMilli)
                                    syncAfterTierEdit(tot, ln.tierKey)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("−", fontWeight = FontWeight.Bold) }
                                FilledTonalButton({
                                    val baseQ = TamilNaduUnitEngine.sanitizeQtyMilliForUnit(ln.qtyMilli, slotUnit, prod?.categoryCode.orEmpty(), if (slotUnit == baseUnit) prod?.unitStepMode.orEmpty() else "")
                                    val nextM = baseQ + slotStep
                                    val cappedRaw = if (tracked) minOf(nextM, tierStkM) else nextM
                                    val cappedM = if (!TamilNaduUnitEngine.isFractionalUnit(slotUnit) && cappedRaw > 0L) (cappedRaw / 1000L) * 1000L else cappedRaw
                                    val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, cappedM, ci.qtyMilli)
                                    syncAfterTierEdit(tot, ln.tierKey)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+", fontWeight = FontWeight.Bold) }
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
                                    Text("✋ ${com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickLabel("Max", cartLang)} ${TamilNaduUnitEngine.formatQty(tierStkM, slotUnit, cartLang)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    FilledTonalButton({
                                        val tot = BuyerMultiTierCartStore.setTierQty(ctx, ci.shopId, ci.productId, ln.tierKey, tierStkM, ci.qtyMilli)
                                        syncAfterTierEdit(tot, ln.tierKey)
                                    }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) {
                                        Text("⚖️ ${TamilNaduUnitEngine.formatQty(tierStkM, slotUnit, cartLang)} 👍", fontSize = 10.sp, maxLines = 1, softWrap = false)
                                    }
                                }
                            } else if (!unavail && !tierAvail) {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    EmojiVisualCodec.activeSlotKeys(pt).filter { EmojiVisualCodec.isTierAvail(pt, it) }.forEach { altKey ->
                                        val altUnit = EmojiVisualCodec.slotUnitFor(pt, altKey, baseUnit)
                                        val (altP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, altKey, ln.qtyMilli, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                        AssistChip({
                                            val tot = BuyerMultiTierCartStore.moveTierTo(ctx, ci.shopId, ci.productId, ln.tierKey, altKey, ci.qtyMilli)
                                            syncAfterTierEdit(tot, altKey)
                                        }, {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text("👉")
                                                BuyerSlotBadge(altKey, sizeDp = 16.dp)
                                                Text("${CatalogFilterEngine.formatRs(altP)}/$altUnit", fontSize = 10.sp)
                                            }
                                        })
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

            val addableKeys = EmojiVisualCodec.activeSlotKeys(pt).filter { k -> k !in activeKeys && (isHomeList || EmojiVisualCodec.isTierAvail(pt, k)) }
            if (showAddTier && !unavail && addableKeys.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    addableKeys.forEach { k ->
                        val kUnit = EmojiVisualCodec.slotUnitFor(pt, k, baseUnit)
                        val kStep = TamilNaduUnitEngine.stepMilliFor(kUnit, prod?.categoryCode.orEmpty(), if (kUnit == baseUnit) prod?.unitStepMode.orEmpty() else "")
                        val kPrice = EmojiVisualCodec.slotBasePricePaise(baseP, pt, k)
                        val kLabel = EmojiVisualCodec.slotLabelFor(pt, k).ifBlank { kUnit }
                        AssistChip({
                            val tot = BuyerMultiTierCartStore.addTierQty(ctx, ci.shopId, ci.productId, k, kStep, ci.qtyMilli)
                            syncAfterTierEdit(tot, k)
                            showAddTier = false
                            OfflineVoiceHelper.speak(ctx, "$name, $kLabel", "$name $kLabel")
                        }, {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("+")
                                BuyerSlotBadge(k, sizeDp = 18.dp)
                                Text("$kLabel ₹${SellerSlotEditorMath.formatPaiseCompact(kPrice)}", fontSize = 10.sp)
                            }
                        })
                    }
                }
            }

            val S = PanIndiaStrings.simpleCurrent()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isHomeList && !unavail && addableKeys.isNotEmpty()) {
                    OutlinedButton({ showAddTier = !showAddTier }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 30.dp)) {
                        Text(if (showAddTier) "✕" else "+ ${C.optionPrefix}", fontSize = 10.sp, maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(onClick = onRequestEdit, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 30.dp)) {
                    Text("✎ ${S.edit}", fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
                TextButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 30.dp)) {
                    Text(if (isHeld) "▶" else "⏸", fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                TextButton(onClick = onRequestSwap, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 30.dp)) {
                    Text("🔄", fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                TextButton({ BuyerMultiTierCartStore.clearProduct(ctx, ci.shopId, ci.productId); onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp), modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 30.dp)) {
                    Text("🗑️ ${S.delete}", color = MaterialTheme.colorScheme.error, fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun BuyerCartEditDialog(
    ci: BuyerCartItemEntity,
    prod: CatalogDisplayItem?,
    onApply: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val C = ConverterStrings.current()
    val bridge = LocalBuyerCartBridge.current
    val defaultUnit = prod?.unit ?: "kg"
    val isHomeList = BuyerMultiTierCartStore.isHomeShop(ci.shopId) || prod == null
    val baseP: Long = prod?.pricePaise ?: ci.snapshotPricePaise
    val pt = remember(prod?.varietyTag, prod?.stockQtyMilli) {
        EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L)
    }
    val tracked = false
    val visibleSlots = remember(prod?.productId, baseP, prod?.varietyTag, prod?.stockQtyMilli) {
        if (prod != null) BuyerSlotPickerMath.visibleShopSlots(prod, pt)
        else listOf(BuyerSlotPickerMath.BuyerSlotSummary("A", "", defaultUnit, baseP, 0L, true, 0L, baseP, 0L, false))
    }
    val initMap = remember(ci.shopId, ci.productId, ci.qtyMilli) {
        BuyerMultiTierCartStore.getTierMap(ctx, ci.shopId, ci.productId, ci.qtyMilli)
    }
    val budgetP by BuyerCashBudgetStore.budgetPaise.collectAsState()
    val cartTotP by BuyerCashBudgetStore.cartTotalPaise.collectAsState()

    var draftMap by remember(ci.productId) {
        val seed: Map<String, Long> = if (isHomeList) {
            linkedMapOf("A" to initMap.values.sum())
        } else {
            val cleaned = LinkedHashMap<String, Long>()
            initMap.forEach { (k, q) ->
                if (q > 0L) {
                    val kUnit = EmojiVisualCodec.slotUnitFor(pt, k, defaultUnit)
                    val kMode = if (kUnit == defaultUnit) prod?.unitStepMode.orEmpty() else ""
                    val effSrc = if (TamilNaduUnitEngine.isFixedPackUnit(kUnit) && q in 1L..999L && TamilNaduUnitEngine.isFractionalUnit(defaultUnit)) defaultUnit else kUnit
                    cleaned[k] = TamilNaduUnitEngine.convertQtyAcrossUnits(q, effSrc, kUnit, prod?.categoryCode.orEmpty(), kMode)
                }
            }
            cleaned
        }
        mutableStateOf(seed)
    }
    var selKey by remember(ci.productId) {
        mutableStateOf(
            if (isHomeList) "A"
            else initMap.keys.firstOrNull { EmojiVisualCodec.isTierAvail(pt, it) }
                ?: visibleSlots.firstOrNull { it.isAvail }?.key
                ?: EmojiVisualCodec.firstAvailKey(pt)
        )
    }

    val activeSlot = visibleSlots.firstOrNull { it.key == selKey } ?: visibleSlots.first()
    val slotUnit = if (isHomeList) defaultUnit else activeSlot.unit
    val isLooseSlot = TamilNaduUnitEngine.isFractionalUnit(slotUnit)
    val subLbl = TamilNaduUnitEngine.subUnitLabel(slotUnit)
    val slotStepMode = if (slotUnit == defaultUnit) prod?.unitStepMode.orEmpty() else ""
    val isFineG = TamilNaduUnitEngine.kindFor(slotUnit, prod?.categoryCode.orEmpty(), slotStepMode) == TnUnitKind.WEIGHT_FINE
    val slotStep = TamilNaduUnitEngine.stepMilliFor(slotUnit, prod?.categoryCode.orEmpty(), slotStepMode)
    val coinPresets = TamilNaduUnitEngine.coinPresetsFor(slotUnit, prod?.categoryCode.orEmpty(), slotStepMode)
    val qtyPresets = TamilNaduUnitEngine.presetsFor(slotUnit, prod?.categoryCode.orEmpty(), slotStepMode)

    var inGrams by remember(ci.productId, selKey) { mutableStateOf(isLooseSlot && (draftMap[selKey] ?: 0L) in 1L..999L) }
    var byRupees by remember(ci.productId, selKey) { mutableStateOf(false) }

    fun draftOf(k: String): Long = draftMap[k] ?: 0L
    fun maxStockOf(k: String): Long = if (!tracked || prod == null) 0L else EmojiVisualCodec.tierStockMilli(pt, k, prod.stockQtyMilli)
    fun fmtDisp(m: Long, gramsMode: Boolean): String = if (m <= 0L) "" else if (isLooseSlot && gramsMode) "$m" else PillSliderMath.formatCleanDecimal(m / 1000.0)
    fun setDraftOf(k: String, rawM: Long): Long {
        val kUnit = if (isHomeList) defaultUnit else EmojiVisualCodec.slotUnitFor(pt, k, defaultUnit)
        val kMode = if (kUnit == defaultUnit) prod?.unitStepMode.orEmpty() else ""
        val cleanM = if (rawM <= 0L) 0L else TamilNaduUnitEngine.sanitizeQtyMilliForUnit(rawM, kUnit, prod?.categoryCode.orEmpty(), kMode)
        val mx = maxStockOf(k)
        val cRaw = if (tracked && prod != null) cleanM.coerceIn(0L, mx) else cleanM.coerceAtLeast(0L)
        val c = if (!TamilNaduUnitEngine.isFractionalUnit(kUnit) && cRaw > 0L) (cRaw / 1000L) * 1000L else cRaw
        val next = LinkedHashMap(draftMap)
        if (c <= 0L) next.remove(k) else next[k] = c
        draftMap = next
        return c
    }

    var qtyStr by remember(ci.productId, selKey) { mutableStateOf(fmtDisp(draftOf(selKey), inGrams)) }
    var rsStr by remember(ci.productId, selKey) { mutableStateOf("") }

    fun loadFieldsFor(k: String, gramsMode: Boolean) {
        val m = draftOf(k)
        qtyStr = fmtDisp(m, gramsMode)
        if (m > 0L && baseP > 0L) {
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, k, m, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
            rsStr = SellerSlotEditorMath.formatPaiseCompact(SellerOperationsEngine.computeLinePaise(m, uP))
        } else rsStr = ""
    }

    val curM = draftOf(selKey)
    val curMaxM = maxStockOf(selKey)
    val (effUnitP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, selKey, curM.coerceAtLeast(1000L), prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    val totalMilli = draftMap.values.sum()
    val totalPaise = remember(draftMap, baseP, prod) {
        if (baseP <= 0L) 0L else BuyerMultiTierCartStore.computeMultiTierTotalPaise(baseP, pt, draftMap, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    }
    val initItemPaise = remember(initMap, baseP, prod) {
        if (baseP <= 0L) 0L else BuyerMultiTierCartStore.computeMultiTierTotalPaise(baseP, pt, initMap, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    }
    val remBudgetP = BuyerSlotPickerMath.computeRemainingBudgetPaise(budgetP, cartTotP, initItemPaise)
    val s2QtyM = (pt.bulk2MinKg * 1000.0).roundToLong()
    val prodDisplayName = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${ci.productId}"

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(18.dp), tonalElevation = 6.dp, modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(0.95f).imePadding().heightIn(max = 680.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header: Product Name + Mixed Summary & ₹ + Voice + g/kg Toggle
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(prodDisplayName, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sum = buildString {
                            val mTxt = BuyerSlotPickerMath.formatMixedDraftSummary(draftMap, pt, defaultUnit)
                            if (mTxt.isNotEmpty()) append(mTxt)
                            if (totalPaise > 0L) {
                                if (isNotEmpty()) append(" • ")
                                append(CatalogFilterEngine.formatRs(totalPaise))
                            }
                        }
                        if (sum.isNotEmpty()) Text(sum, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val isCartEditSpeaking = OfflineVoiceHelper.isSpeakingNow()
                    IconButton(
                        onClick = {
                            if (isCartEditSpeaking) {
                                OfflineVoiceHelper.stop(ctx)
                            } else {
                                OfflineVoiceHelper.speakCoreProductLine(
                                    ctx = ctx,
                                    displayName = prodDisplayName,
                                    slotLabel = if (isHomeList) slotUnit else activeSlot.label.ifBlank { slotUnit },
                                    sellingPaise = if (isHomeList) 0L else effUnitP,
                                    forceSpeak = true
                                )
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) { Text(if (isCartEditSpeaking) "⏹️" else "🔊", fontSize = 15.sp) }
                    if (isLooseSlot) {
                        FilterChip(inGrams, {
                            inGrams = !inGrams
                            qtyStr = fmtDisp(draftOf(selKey), inGrams)
                        }, { Text(if (inGrams) subLbl else slotUnit, fontSize = 11.sp, fontWeight = FontWeight.Bold) })
                    }
                }

                // Shop's Active Variation Slots (Up to 10 Slots A..J, Zero Clutter)
                if (!isHomeList) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleSlots.forEach { slot ->
                            val qM = draftOf(slot.key)
                            val sel = selKey == slot.key
                            Surface(
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else if (qM > 0L) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .widthIn(min = 84.dp)
                                    .alpha(if (slot.isAvail) 1f else 0.45f)
                                    .clickable(enabled = slot.isAvail) {
                                        selKey = slot.key
                                        val nextLoose = TamilNaduUnitEngine.isFractionalUnit(slot.unit)
                                        val nextGrams = nextLoose && draftOf(slot.key) in 1L..999L
                                        inGrams = nextGrams
                                        if (!nextLoose) byRupees = false
                                        loadFieldsFor(slot.key, nextGrams)
                                    }
                            ) {
                                Column(Modifier.padding(vertical = 7.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        BuyerSlotBadge(slot.key, soldOut = !slot.isAvail, sizeDp = 18.dp)
                                        Text(slot.label.ifBlank { slot.unit }, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        "₹${SellerSlotEditorMath.formatPaiseCompact(slot.pricePaise)}/${slot.unit}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    if (qM > 0L) {
                                        Text(
                                            "✓ ${TamilNaduUnitEngine.formatQty(qM, slot.unit)}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                    when {
                                        !slot.isAvail -> Text("⛔", fontSize = 9.sp)
                                        slot.savingsVsRefPaise >= 100L -> Text("${C.saveAmt} ₹${SellerSlotEditorMath.formatPaiseCompact(slot.savingsVsRefPaise)}", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), maxLines = 1)
                                        slot.isBestPerUnitValue -> Text("★ ${C.bestValue}", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), maxLines = 1)
                                        tracked && slot.stockMilli > 0L -> Text("≤${TamilNaduUnitEngine.formatQty(slot.stockMilli, slot.unit)}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Slot Controls
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isHomeList) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                        BuyerSlotBadge(selKey, bulkTier = if (activeBadge.contains("🚚")) 2 else if (activeBadge.contains("📦")) 1 else 0, sizeDp = 22.dp)
                                        Column {
                                            Text(activeSlot.label.ifBlank { "${C.optionPrefix} ${EmojiVisualCodec.slotIndexOf(selKey) + 1}" }, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            val rateTxt = buildString {
                                                if (effUnitP > 0L) append("₹${SellerSlotEditorMath.formatPaiseCompact(effUnitP)}/$slotUnit")
                                                if (activeSlot.signedBps != 0L) append(" (${UniversalConverterEngine.formatBpsAsPct(activeSlot.signedBps)})")
                                                if (curMaxM > 0L) { if (isNotEmpty()) append(" • "); append("Max ${TamilNaduUnitEngine.formatQty(curMaxM, slotUnit)}") }
                                            }
                                            if (rateTxt.isNotEmpty()) Text(rateTxt, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    if (curM > 0L) IconButton({ setDraftOf(selKey, 0L); qtyStr = ""; rsStr = "" }, Modifier.size(28.dp)) { Text("🗑️", fontSize = 13.sp) }
                                }
                            }

                            if ((prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) || (s2QtyM > 0L && pt.bulk2Pct > 0)) {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (prod != null && prod.bulkMinQtyMilli > 0L && prod.bulkPricePaise > 0L) {
                                        AssistChip({
                                            byRupees = false; inGrams = false
                                            val c = setDraftOf(selKey, prod.bulkMinQtyMilli); qtyStr = fmtDisp(c, false)
                                        }, label = { Text("B1 ${TamilNaduUnitEngine.formatQty(TamilNaduUnitEngine.sanitizeQtyMilliForUnit(prod.bulkMinQtyMilli, slotUnit, prod.categoryCode, slotStepMode), slotUnit)}+ @ ${CatalogFilterEngine.formatRs(prod.bulkPricePaise)}", fontSize = 10.sp) })
                                    }
                                    if (s2QtyM > 0L && pt.bulk2Pct > 0) {
                                        AssistChip({
                                            byRupees = false; inGrams = false
                                            val c = setDraftOf(selKey, s2QtyM); qtyStr = fmtDisp(c, false)
                                        }, label = { Text("B2 ${TamilNaduUnitEngine.formatQty(TamilNaduUnitEngine.sanitizeQtyMilliForUnit(s2QtyM, slotUnit, prod?.categoryCode.orEmpty(), slotStepMode), slotUnit)}+ (-${pt.bulk2Pct}%)", fontSize = 10.sp) })
                                    }
                                }
                            }

                            if (isLooseSlot && effUnitP > 0L) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(!byRupees, { byRupees = false; qtyStr = fmtDisp(curM, inGrams) }, label = { Text("⚖️ ${C.byQty} → ₹", fontWeight = FontWeight.Bold) }, modifier = Modifier.weight(1f))
                                    FilterChip(byRupees, { byRupees = true; loadFieldsFor(selKey, inGrams) }, label = { Text("🪙 ${C.byRupees} → ⚖️", fontWeight = FontWeight.Bold) }, modifier = Modifier.weight(1f))
                                }
                            }

                            // 1-Tap Fill Remaining Cash Budget Button (if Budget is active)
                            if (!isHomeList && remBudgetP > 0L && effUnitP > 0L) {
                                val fill = BuyerSlotPickerMath.fillRemainingRupeesForSlot(remBudgetP, effUnitP, slotUnit, curMaxM, tracked)
                                if (fill.qtyMilli > 0L) {
                                    FilledTonalButton(
                                        onClick = {
                                            val c = setDraftOf(selKey, fill.qtyMilli)
                                            inGrams = isLooseSlot && c < 1000L
                                            qtyStr = fmtDisp(c, inGrams)
                                            rsStr = SellerSlotEditorMath.formatPaiseCompact(fill.billedPaise)
                                        },
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 42.dp)
                                    ) {
                                        Text(
                                            "🎯 ${C.fillRemaining} ₹${SellerSlotEditorMath.formatPaiseCompact(fill.billedPaise)} → ${TamilNaduUnitEngine.formatQty(fill.qtyMilli, slotUnit)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Big Touch-Friendly Coin Buttons OR Qty Pills
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (byRupees && isLooseSlot && effUnitP > 0L) {
                                    coinPresets.forEach { r ->
                                        val q = BuyerMultiTierCartStore.rupeesToTierMilliQty(r * 100L, baseP, pt, selKey, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                        OutlinedButton({
                                            rsStr = "$r"
                                            val c = setDraftOf(selKey, q)
                                            inGrams = c < 1000L
                                            qtyStr = fmtDisp(c, inGrams)
                                        }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                                            Text("₹$r (${TamilNaduUnitEngine.formatQty(q, slotUnit)})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    qtyPresets.forEach { (lbl, qM) ->
                                        val pP = if (effUnitP > 0L) UniversalConverterEngine.qtyMilliToRupeesPaise(qM, effUnitP) else 0L
                                        OutlinedButton({
                                            val gramsMode = isLooseSlot && qM < 1000L
                                            inGrams = gramsMode
                                            val c = setDraftOf(selKey, qM)
                                            qtyStr = fmtDisp(c, gramsMode)
                                            if (pP > 0L) rsStr = SellerSlotEditorMath.formatPaiseCompact(pP)
                                        }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                                            Text(if (pP > 0L) "$lbl · ₹${SellerSlotEditorMath.formatPaiseCompact(pP)}" else lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }

                            val maxKgSl = if (curMaxM > 0L) (curMaxM / 1000.0).coerceAtLeast(1.0) else if (isLooseSlot) 25.0 else 20.0
                            val maxGSl = if (curMaxM > 0L) minOf(2000.0, curMaxM.toDouble()).coerceAtLeast(100.0) else 2000.0
                            val isWholeOnlySlot = !isLooseSlot && TamilNaduUnitEngine.kindFor(slotUnit, prod?.categoryCode.orEmpty(), slotStepMode) != TnUnitKind.COUNT_HALF
                            val inputLabel = when {
                                byRupees -> "₹"
                                isLooseSlot && inGrams -> subLbl
                                TamilNaduUnitEngine.isFixedPackUnit(slotUnit) -> PanIndiaStrings.biText("Packs", "பேக்") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(slotUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")"
                                !isLooseSlot -> PanIndiaStrings.biText("Count", "எண்ணிக்கை") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(slotUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")"
                                else -> slotUnit
                            }
                            if (byRupees && isLooseSlot && effUnitP > 0L) {
                                TenStopCapsuleSlider("🪙 ₹ → ⚖️", rsStr.toDoubleOrNull() ?: 0.0, 0.0, 500.0, 5.0, 0.0, "₹", { v ->
                                    rsStr = if (v <= 0.0) "" else PillSliderMath.formatCleanDecimal(v)
                                    val q = BuyerMultiTierCartStore.rupeesToTierMilliQty((v * 100.0).roundToLong(), baseP, pt, selKey, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L, defaultUnit)
                                    val c = setDraftOf(selKey, q); qtyStr = fmtDisp(c, inGrams)
                                })
                            } else if (isLooseSlot && inGrams) {
                                TenStopCapsuleSlider("⚖️ $subLbl", curM.toDouble().coerceAtMost(maxGSl), 0.0, maxGSl, if (isFineG) 10.0 else 50.0, 0.0, subLbl, { v ->
                                    val c = setDraftOf(selKey, v.roundToLong()); qtyStr = fmtDisp(c, true)
                                })
                            } else {
                                TenStopCapsuleSlider(
                                    title = if (isLooseSlot) "⚖️ $slotUnit" else "${C.byQty} ($slotUnit)",
                                    currentValue = (curM / 1000.0).coerceAtMost(maxKgSl),
                                    minVal = 0.0,
                                    maxVal = maxKgSl,
                                    step = if (isLooseSlot) 0.25 else 1.0,
                                    resetValue = 0.0,
                                    unitSuffix = if (isLooseSlot) slotUnit else "×",
                                    onValueCommitted = { v ->
                                        val c = setDraftOf(selKey, (v * 1000.0).roundToLong()); qtyStr = fmtDisp(c, false)
                                    },
                                    customStops = if (isLooseSlot) null else listOf(0.0, 1.0, 2.0, 5.0, 10.0).filter { it <= maxKgSl }
                                )
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalButton({
                                    byRupees = false
                                    val c = setDraftOf(selKey, (curM - slotStep).coerceAtLeast(0L))
                                    qtyStr = fmtDisp(c, inGrams)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("↓", fontWeight = FontWeight.Bold) }
                                OutlinedTextField(
                                    value = if (byRupees) rsStr else qtyStr,
                                    onValueChange = { raw ->
                                        if (byRupees && isLooseSlot && effUnitP > 0L) {
                                            val cl = cleanBlankNum(raw)
                                            rsStr = cl
                                            val q = BuyerMultiTierCartStore.rupeesToTierMilliQty(((cl.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong(), baseP, pt, selKey, prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L, defaultUnit)
                                            val c = setDraftOf(selKey, q); qtyStr = fmtDisp(c, inGrams)
                                        } else if (isWholeOnlySlot) {
                                            val cl = raw.filter { it.isDigit() }.take(5)
                                            qtyStr = cl
                                            val wholeCount = cl.toLongOrNull() ?: 0L
                                            setDraftOf(selKey, wholeCount * 1000L)
                                        } else {
                                            val cl = cleanBlankNum(raw)
                                            qtyStr = cl
                                            val d = cl.toDoubleOrNull() ?: 0.0
                                            val rawM = if (isLooseSlot && inGrams) d.roundToLong() else (d * 1000.0).roundToLong()
                                            setDraftOf(selKey, rawM)
                                        }
                                    },
                                    label = { Text(inputLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = if (isWholeOnlySlot && !byRupees) KeyboardType.Number else KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton({
                                    byRupees = false
                                    val c = setDraftOf(selKey, curM + slotStep)
                                    qtyStr = fmtDisp(c, inGrams)
                                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("↑", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }

                // Single Atomic Save for ALL 10 Slots
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(L.cancel) }
                    Button(
                        onClick = {
                            if (bridge.onApplyMultiTier != null) {
                                bridge.onApplyMultiTier.invoke(ci.productId, draftMap, baseP)
                            } else {
                                val tot = BuyerMultiTierCartStore.saveTierMap(ctx, ci.shopId, ci.productId, draftMap)
                                val firstK = EmojiVisualCodec.SLOT_KEYS.firstOrNull { (draftMap[it] ?: 0L) > 0L } ?: "A"
                                val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, firstK, (draftMap[firstK] ?: 0L).coerceAtLeast(1000L), prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
                                onApply(tot, uP)
                            }
                            onDismiss()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) { Text(if (totalMilli > 0L) "✅ ${L.save}" else "🗑️ ${PanIndiaStrings.simpleCurrent().delete}") }
                }
            }
        }
    }
}

@Composable
internal fun BuyerCartPickerDialog(
    title: String,
    items: List<CatalogDisplayItem>,
    scores: Map<Int, Int>,
    isTamil: Boolean,
    onPick: (CatalogDisplayItem) -> Unit,
    onDismiss: () -> Unit
) {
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
                                    val pt = EmojiVisualCodec.decode(it.varietyTag, it.stockQtyMilli)
                                    Text(if (it.pricePaise > 0L) BuyerSlotPickerMath.cardPriceSummary(it, pt) else it.unit, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TemplateRenameDialog(oldName: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(oldName) { mutableStateOf(oldName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Rename Template", "Rename Template")) },
        text = { OutlinedTextField(name, { name = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("New Name", "New Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        dismissButton = { TextButton(onDismiss) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } },
        confirmButton = { Button({ if (name.isNotBlank()) onRename(name); onDismiss() }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Rename", "Rename")) } }
    )
}

@Composable
internal fun BudgetSplitDialog(
    activeCart: List<BuyerCartItemEntity>,
    catalogMap: Map<Int, CatalogDisplayItem>,
    onApplyAll: (List<Triple<Int, Long, Long>>) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val C = ConverterStrings.current()
    val savedBud by BuyerCashBudgetStore.budgetPaise.collectAsState()
    var budgetStr by remember { mutableStateOf(if (savedBud > 0L) SellerSlotEditorMath.formatPaiseCompact(savedBud) else "") }
    var equalWeight by remember { mutableStateOf(false) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val shopId = activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID
    val priced = remember(activeCart, catalogMap) {
        activeCart.mapNotNull { ci ->
            val p = catalogMap[ci.productId] ?: return@mapNotNull null
            val pt = EmojiVisualCodec.decode(p.varietyTag, p.stockQtyMilli)
            val gr = BuyerMultiTierCartStore.resolveLines(ctx, ci).firstOrNull()?.tierKey ?: "A"
            val r = EmojiVisualCodec.slotBasePricePaise(p.pricePaise, pt, gr)
            if (r > 0L) Triple(ci, gr, r) else null
        }
    }
    val budPaise = ((budgetStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val isHomeShop = BuyerMultiTierCartStore.isHomeShop(shopId)
    val breakdown = remember(priced, budPaise, equalWeight, isHomeShop) {
        if (priced.isEmpty() || budPaise <= 0L) emptyList()
        else if (equalWeight) {
            val sumRate = priced.sumOf { it.third }
            val rawQ = UniversalConverterEngine.rupeesToQtyMilli(budPaise, sumRate).coerceAtLeast(10L)
            priced.mapNotNull { (ci, gr, r) ->
                val capQ = BuyerMultiTierCartStore.capTierQty(catalogMap[ci.productId], gr, rawQ, isHomeShop)
                if (capQ > 0L) Triple(ci.productId, capQ, r) to gr else null
            }
        } else {
            val perItemP = budPaise / priced.size
            priced.mapNotNull { (ci, gr, r) ->
                val rawQ = UniversalConverterEngine.rupeesToQtyMilli(perItemP, r).coerceAtLeast(10L)
                val capQ = BuyerMultiTierCartStore.capTierQty(catalogMap[ci.productId], gr, rawQ, isHomeShop)
                if (capQ > 0L) Triple(ci.productId, capQ, r) to gr else null
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎯 ${C.budgetCap} → ⚖️", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("30", "50", "75", "100", "200").forEach { r -> AssistChip({ budgetStr = r }, { Text("₹$r") }) }
                }
                OutlinedTextField(budgetStr, { budgetStr = cleanBlankNum(it) }, label = { Text(C.budgetCap) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(!equalWeight, { equalWeight = false }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Equal ₹", "Equal ₹")) }, Modifier.weight(1f))
                    FilterChip(equalWeight, { equalWeight = true }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Equal ⚖️", "Equal ⚖️")) }, Modifier.weight(1f))
                }
                if (priced.isEmpty()) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Scan Shop QR first to load live item rates.", "Scan Shop QR first to load live item rates."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                else breakdown.forEach { (tr, gr) ->
                    val (pid, qM, r) = tr
                    val item = catalogMap[pid]
                    val pt = EmojiVisualCodec.decode(item?.varietyTag.orEmpty(), item?.stockQtyMilli ?: 0L)
                    val u = EmojiVisualCodec.slotUnitFor(pt, gr, item?.unit ?: "kg")
                    val nm = item?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#$pid"
                    val totP = SellerOperationsEngine.computeLinePaise(qM, r)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(nm, fontSize = 12.sp)
                        Text("${TamilNaduUnitEngine.formatQty(qM, u)} (${CatalogFilterEngine.formatRs(totP)})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        },
        dismissButton = {
            TextButton({
                BuyerCashBudgetStore.clearBudget()
                onDismiss()
            }) { Text("✕") }
        },
        confirmButton = {
            Button({
                BuyerCashBudgetStore.setBudgetPaise(budPaise)
                breakdown.forEach { (tr, gr) -> BuyerMultiTierCartStore.saveTierMap(ctx, shopId, tr.first, mapOf(gr to tr.second)) }
                onApplyAll(breakdown.map { it.first })
                onDismiss()
            }, enabled = breakdown.isNotEmpty()) { Text("✅ ${PanIndiaStrings.current().save}") }
        }
    )
}
