package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.UniversalConverterEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight session cash-budget tracker for Buyer's 1-tap "Fill Remaining ₹" helper.
 * Pure in-memory StateFlow — zero Room DB changes, 100% offline.
 */
object BuyerCashBudgetStore {
    private val _budgetPaise = MutableStateFlow(0L)
    val budgetPaise = _budgetPaise.asStateFlow()

    private val _cartTotalPaise = MutableStateFlow(0L)
    val cartTotalPaise = _cartTotalPaise.asStateFlow()

    fun setBudgetPaise(paise: Long) {
        _budgetPaise.value = paise.coerceAtLeast(0L)
    }

    fun updateCartTotalPaise(totalPaise: Long) {
        _cartTotalPaise.value = totalPaise.coerceAtLeast(0L)
    }

    fun clearBudget() {
        _budgetPaise.value = 0L
    }
}

/**
 * Pure-JVM Buyer Picker Math:
 * - Shows ONLY active Seller slots (zero clutter).
 * - Computes normalized per-kg / per-L Best Value and genuine Save ₹ badges.
 * - Computes 1-tap "Fill Remaining ₹" with Target-Lock (no ₹21.12 drift) and stock capping.
 * - Formats mixed-unit cart selections cleanly (never adding packs + kg into one false number).
 */
object BuyerSlotPickerMath {

    data class BuyerSlotSummary(
        val key: String,
        val label: String,
        val unit: String,
        val pricePaise: Long,
        val signedBps: Long,
        val isAvail: Boolean,
        val stockMilli: Long,
        val perBaseRatePaise: Long,
        val savingsVsRefPaise: Long,
        val isBestPerUnitValue: Boolean
    )

    data class FillBudgetResult(
        val qtyMilli: Long,
        val billedPaise: Long,
        val wasStockCapped: Boolean,
        val lockMode: UniversalConverterEngine.BillingLockMode
    )

    fun visibleShopSlots(item: CatalogDisplayItem, pt: EmojiVisualCodec.ParsedTiers): List<BuyerSlotSummary> {
        val keys = if (pt.isV2) {
            EmojiVisualCodec.activeSlotKeys(pt)
        } else {
            val base = mutableListOf("A")
            listOf("B" to pt.b, "C" to pt.c, "D" to pt.d).forEach { (k, ts) ->
                if (ts.isAvail || ts.pct > 0 || ts.stockMilli > 0L) base += k
            }
            base
        }

        val raw = keys.map { k ->
            val u = EmojiVisualCodec.slotUnitFor(pt, k, item.unit)
            val p = EmojiVisualCodec.slotBasePricePaise(item.pricePaise, pt, k)
            val av = EmojiVisualCodec.isTierAvail(pt, k)
            val stk = EmojiVisualCodec.tierStockMilli(pt, k, item.stockQtyMilli)
            val milli = TamilNaduUnitEngine.packUnitToMilli(u)
            val perBase = if (p > 0L && milli > 0L) UniversalConverterEngine.packPriceToBaseRatePaise(p, milli) else 0L
            BuyerSlotSummary(
                key = k,
                label = EmojiVisualCodec.slotLabelFor(pt, k),
                unit = u,
                pricePaise = p,
                signedBps = EmojiVisualCodec.slotSignedBps(pt, k, item.pricePaise),
                isAvail = av,
                stockMilli = stk,
                perBaseRatePaise = perBase,
                savingsVsRefPaise = 0L,
                isBestPerUnitValue = false
            )
        }

        val livePriced = raw.filter { it.isAvail && it.pricePaise > 0L && it.perBaseRatePaise > 0L }
        if (livePriced.size < 2) return raw

        // Group by canonical base (kg / L / pc) so weights only compare with weights, liquids with liquids
        val minPerBaseByCanon = livePriced
            .groupBy { TamilNaduUnitEngine.canonicalBaseUnit(it.unit) }
            .mapValues { (_, list) ->
                val distinctRates = list.map { it.perBaseRatePaise }.toSet()
                if (distinctRates.size > 1) list.minOf { it.perBaseRatePaise } else -1L
            }

        // Reference pack per canonical base: smallest available pack size (e.g. 50g or 100g) with >0 price
        val smallestRefByCanon = livePriced
            .groupBy { TamilNaduUnitEngine.canonicalBaseUnit(it.unit) }
            .mapValues { (_, list) ->
                list.minWithOrNull(
                    compareBy<BuyerSlotSummary> { TamilNaduUnitEngine.packUnitToMilli(it.unit) }
                        .thenByDescending { it.perBaseRatePaise }
                )
            }

        return raw.map { s ->
            val canon = TamilNaduUnitEngine.canonicalBaseUnit(s.unit)
            val bestRate = minPerBaseByCanon[canon] ?: -1L
            val isBest = s.isAvail && bestRate > 0L && s.perBaseRatePaise == bestRate
            val ref = smallestRefByCanon[canon]
            val savings = if (s.isAvail && ref != null && ref.key != s.key && s.pricePaise > 0L) {
                val refMilli = TamilNaduUnitEngine.packUnitToMilli(ref.unit)
                val tgtMilli = TamilNaduUnitEngine.packUnitToMilli(s.unit)
                val cmp = UniversalConverterEngine.compareCrossSizePacks(ref.pricePaise, refMilli, s.pricePaise, tgtMilli)
                cmp.savingsPaise.coerceAtLeast(0L)
            } else 0L
            s.copy(savingsVsRefPaise = savings, isBestPerUnitValue = isBest)
        }
    }

    /**
     * Clean 1-line price summary for CompactProductRow and GridProductCard.
     * Example: "₹14–₹33 (3)" or "₹200/kg".
     */
    fun cardPriceSummary(item: CatalogDisplayItem, pt: EmojiVisualCodec.ParsedTiers, langCode: String?): String {
        if (langCode.isNullOrBlank() || langCode.equals("en", ignoreCase = true)) {
            return cardPriceSummary(item, pt)
        }
        val locItemUnit = PanIndiaUnitStrings.localizeUnit(item.unit, langCode)
        val raw = if (!pt.isV2) {
            "${CatalogFilterEngine.formatRsClean(item.pricePaise)}/$locItemUnit"
        } else {
            val liveSlots = visibleShopSlots(item, pt).filter { it.isAvail && it.pricePaise > 0L }
            when {
                liveSlots.isEmpty() -> "${CatalogFilterEngine.formatRsClean(item.pricePaise)}/$locItemUnit"
                liveSlots.size == 1 -> {
                    val s = liveSlots.first()
                    "₹${SellerSlotEditorMath.formatPaiseCompact(s.pricePaise)}/${PanIndiaUnitStrings.localizeUnit(s.unit, langCode)}"
                }
                else -> {
                    val minP = liveSlots.minOf { it.pricePaise }
                    val maxP = liveSlots.maxOf { it.pricePaise }
                    if (minP == maxP) "₹${SellerSlotEditorMath.formatPaiseCompact(minP)} (${liveSlots.size})"
                    else "₹${SellerSlotEditorMath.formatPaiseCompact(minP)}–₹${SellerSlotEditorMath.formatPaiseCompact(maxP)} (${liveSlots.size})"
                }
            }
        }
        return if (PanIndiaLanguageEngine.byCode(langCode).isRtl) PanIndiaLanguageEngine.ltrAmount(raw) else raw
    }

    fun cardPriceSummary(item: CatalogDisplayItem, pt: EmojiVisualCodec.ParsedTiers): String {
        if (!pt.isV2) {
            return "${CatalogFilterEngine.formatRsClean(item.pricePaise)}/${item.unit}"
        }
        val liveSlots = visibleShopSlots(item, pt).filter { it.isAvail && it.pricePaise > 0L }
        if (liveSlots.isEmpty()) {
            return "${CatalogFilterEngine.formatRsClean(item.pricePaise)}/${item.unit}"
        }
        if (liveSlots.size == 1) {
            val s = liveSlots.first()
            return "₹${SellerSlotEditorMath.formatPaiseCompact(s.pricePaise)}/${s.unit}"
        }
        val minP = liveSlots.minOf { it.pricePaise }
        val maxP = liveSlots.maxOf { it.pricePaise }
        return if (minP == maxP) {
            "₹${SellerSlotEditorMath.formatPaiseCompact(minP)} (${liveSlots.size})"
        } else {
            "₹${SellerSlotEditorMath.formatPaiseCompact(minP)}–₹${SellerSlotEditorMath.formatPaiseCompact(maxP)} (${liveSlots.size})"
        }
    }

    fun computeRemainingBudgetPaise(
        budgetPaise: Long,
        currentCartTotalPaise: Long,
        currentItemTotalPaise: Long
    ): Long {
        if (budgetPaise <= 0L) return 0L
        val otherItems = (currentCartTotalPaise - currentItemTotalPaise).coerceAtLeast(0L)
        return (budgetPaise - otherItems).coerceAtLeast(0L)
    }

    /**
     * 1-tap "Fill Remaining ₹" calculation:
     * - Loose (kg/L): uses Formula 1 (₹ -> Qty) + Fix 1 (LOCK_RUPEE so ₹21 bills exact ₹21.00, NOT ₹21.12),
     *   clamping cleanly to available jar stock (e.g. 80g cap).
     * - Fixed pack (e.g. 100g @ ₹17): chooses maximum whole packs fitting inside remainingPaise & stock.
     */
    fun fillRemainingRupeesForSlot(
        remainingPaise: Long,
        slotPricePaise: Long,
        slotUnit: String,
        maxStockMilli: Long,
        trackedStock: Boolean
    ): FillBudgetResult {
        if (remainingPaise <= 0L || slotPricePaise <= 0L) {
            return FillBudgetResult(0L, 0L, false, UniversalConverterEngine.BillingLockMode.LOCK_QTY)
        }
        val isLoose = TamilNaduUnitEngine.isFractionalUnit(slotUnit)
        return if (isLoose) {
            val rawQty = UniversalConverterEngine.rupeesToQtyMilli(remainingPaise, slotPricePaise)
            val capped = trackedStock && maxStockMilli >= 0L && rawQty > maxStockMilli
            val finalQty = if (capped) maxStockMilli.coerceAtLeast(0L) else rawQty
            val lockMode = if (capped) UniversalConverterEngine.BillingLockMode.LOCK_QTY else UniversalConverterEngine.BillingLockMode.LOCK_RUPEE
            val billed = UniversalConverterEngine.resolveLinePaise(finalQty, slotPricePaise, lockMode, remainingPaise)
            FillBudgetResult(finalQty, billed, capped, lockMode)
        } else {
            val maxAffordablePacks = remainingPaise / slotPricePaise
            val maxStockPacks = if (trackedStock) (maxStockMilli / 1000L).coerceAtLeast(0L) else Long.MAX_VALUE
            val capped = trackedStock && maxAffordablePacks > maxStockPacks
            val packs = minOf(maxAffordablePacks, maxStockPacks).coerceAtLeast(0L)
            FillBudgetResult(packs * 1000L, packs * slotPricePaise, capped, UniversalConverterEngine.BillingLockMode.LOCK_QTY)
        }
    }

    /**
     * Safe mixed-unit draft summary (e.g. "1×100g + 50g") — never adds packs and kg into a false total!
     */
    fun formatMixedDraftSummary(
        draftMap: Map<String, Long>,
        pt: EmojiVisualCodec.ParsedTiers,
        defaultUnit: String
    ): String {
        val parts = EmojiVisualCodec.SLOT_KEYS.mapNotNull { k ->
            val q = (draftMap[k] ?: 0L).coerceAtLeast(0L)
            if (q <= 0L) return@mapNotNull null
            val u = EmojiVisualCodec.slotUnitFor(pt, k, defaultUnit)
            TamilNaduUnitEngine.formatQty(q, u)
        }
        return parts.joinToString(" + ")
    }
}
