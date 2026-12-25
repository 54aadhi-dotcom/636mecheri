package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.MasterProductEntity
import com.mecheri636.offline.data.db.SellerExpenseEntity
import com.mecheri636.offline.data.db.SellerOrderEntity
import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.data.db.SellerWasteEntity
import com.mecheri636.offline.data.db.CustomerUdhaarEntity
import com.mecheri636.offline.qr.BinaryQrCodec
import com.mecheri636.offline.qr.QrCodec
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec

enum class LineStatus { OK, PARTIAL_CLAMPED, SOLD_OUT_OR_HIDDEN }

enum class VarianceReason { EXACT, ROUND_OFF, BARGAIN_DISCOUNT, SHORT_FALSE_PAYMENT, FAKE_UPI, UDHAAR_DUE, OVERPAID }

data class CounterPackingLine(
    val productId: Int,
    val nameEn: String,
    val nameTa: String,
    val unit: String,
    val qtyMilli: Long,
    val liveUnitPricePaise: Long,
    val lineTotalPaise: Long,
    val lineCogsPaise: Long,
    val status: LineStatus,
    val requestedQtyMilli: Long = qtyMilli,
    val availableStockMilli: Long = qtyMilli,
    val bulkApplied: Boolean = false,
    val isFreebie: Boolean = false,
    val tierKey: String = "A"
)

data class CounterPackingSummary(
    val isWrongShop: Boolean,
    val buyerAlias: String,
    val lines: List<CounterPackingLine>,
    val activeBillPaise: Long,
    val totalCogsPaise: Long,
    val unavailableCount: Int,
    val clampedCount: Int = 0,
    val buyerMobile: String = "",
    val buyerArea: String = "",
    val buyerLangCode: String = "en",
    val matchedCustomerId: Long = 0L,
    val matchedUdhaarPaise: Long = 0L,
    val matchedCustomerAlias: String = "",
    val sessionId: Long = System.nanoTime()
)

data class DailyProfitReport(
    val totalSalesPaise: Long,
    val totalCogsPaise: Long,
    val totalExpensesPaise: Long,
    val totalWasteLossPaise: Long,
    val trueNetProfitPaise: Long,
    val completedOrders: Int,
    val originalBilledPaise: Long = totalSalesPaise,
    val cashPaise: Long = totalSalesPaise,
    val upiPaise: Long = 0L,
    val roundOffPaise: Long = 0L,
    val shortFalsePayPaise: Long = 0L,
    val shortFalsePayCount: Int = 0,
    val udhaarPendingPaise: Long = 0L,
    val pendingPaymentCount: Int = 0
)

object SellerOperationsEngine {
    // Half-up paise rounding prevents silent truncation drift on 125g / 333g / 750g weights.
    fun computeLinePaise(qtyMilli: Long, unitPricePaise: Long): Long {
        if (qtyMilli <= 0L || unitPricePaise <= 0L) return 0L
        val safeQ = qtyMilli.coerceAtMost(10_000_000L)
        val safeP = unitPricePaise.coerceAtMost(100_000_000L)
        return ((safeQ * safeP) + 500L) / 1000L
    }

    fun effectiveSlotCostPaise(
        baseCostPaise: Long,
        slotUnit: String,
        defaultUnit: String
    ): Long {
        if (baseCostPaise <= 0L) return 0L
        val sU = slotUnit.trim().ifBlank { defaultUnit.trim() }
        val dU = defaultUnit.trim().ifBlank { sU }
        if (sU.equals(dU, ignoreCase = true)) return baseCostPaise
        val sCanon = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.canonicalBaseUnit(sU)
        val dCanon = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.canonicalBaseUnit(dU)
        if (!sCanon.equals(dCanon, ignoreCase = true)) return baseCostPaise
        val defMilli = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(dU)
        val slotMilli = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(sU)
        val basePerUnit = UniversalConverterEngine.packPriceToBaseRatePaise(baseCostPaise, defMilli)
        return UniversalConverterEngine.baseRateToPackPricePaise(basePerUnit, slotMilli)
    }

    // Optimal reverse calculator: picks qFloor vs qCeil minimizing paise error (e.g. ₹20 @ ₹21.25/kg -> 941g = ₹20.00 exact).
    fun rupeesToMilliQty(targetPaise: Long, unitPricePaise: Long): Long {
        if (targetPaise <= 0L || unitPricePaise <= 0L) return 0L
        val qFloor = (targetPaise * 1000L) / unitPricePaise
        val qCeil = qFloor + 1L
        val pFloor = computeLinePaise(qFloor, unitPricePaise)
        val pCeil = computeLinePaise(qCeil, unitPricePaise)
        val errFloor = kotlin.math.abs(pFloor - targetPaise)
        val errCeil = kotlin.math.abs(pCeil - targetPaise)
        return when {
            qFloor <= 0L -> qCeil
            errFloor < errCeil -> qFloor
            else -> qCeil
        }
    }

    // Standard Indian retail Round-Off (stepPaise = 100L for ₹1 or 50L for ₹0.50). Returns (payablePaise, roundOffPaise).
    fun computeIndianRoundOff(rawTotalPaise: Long, stepPaise: Long = 100L): Pair<Long, Long> {
        if (rawTotalPaise <= 0L || stepPaise <= 1L) return rawTotalPaise to 0L
        val payable = ((rawTotalPaise + (stepPaise / 2L)) / stepPaise) * stepPaise
        return payable to (payable - rawTotalPaise)
    }

    fun resolveEffectiveUnitPrice(
        qtyMilli: Long,
        basePricePaise: Long,
        bulkMinQtyMilli: Long,
        bulkPricePaise: Long
    ): Pair<Long, Boolean> {
        val useBulk = bulkMinQtyMilli > 0L && bulkPricePaise in 1L until basePricePaise && qtyMilli >= bulkMinQtyMilli
        return if (useBulk) bulkPricePaise to true else basePricePaise to false
    }

    fun buildPackingChecklist(
        myShopId: String,
        cart: QrCodec.BuyerCartPayload,
        masterMap: Map<Int, MasterProductEntity>,
        sellerItemsMap: Map<Int, SellerShopItemEntity>,
        reservedByProductTier: Map<Pair<Int, String>, Long> = emptyMap()
    ): CounterPackingSummary {
        if (cart.shopId != myShopId) {
            return CounterPackingSummary(
                isWrongShop = true, buyerAlias = cart.buyerAlias,
                lines = emptyList(), activeBillPaise = 0L, totalCogsPaise = 0L, unavailableCount = 0
            )
        }
        val mergedItems = LinkedHashMap<Pair<Int, String>, Long>()
        cart.items.filter { it.productId > 0 && it.qtyMilli > 0L }.forEach { cl ->
            val gk = cl.grade.ifBlank { "A" }.uppercase()
            val key = cl.productId to gk
            mergedItems[key] = (mergedItems[key] ?: 0L) + cl.qtyMilli
        }
        val resolvedLines = mergedItems.entries.mapNotNull { (key, mergedQty) ->
            val cartLine = QrCodec.CartLine(key.first, mergedQty, key.second)
            val master = masterMap[cartLine.productId] ?: return@mapNotNull null
            val shopItem = sellerItemsMap[cartLine.productId]
            val pt = EmojiVisualCodec.decode(shopItem?.varietyTag.orEmpty(), shopItem?.stockQtyMilli ?: 0L)
            val g = cartLine.grade.ifBlank { "A" }
            val enabled = shopItem != null && shopItem.isEnabled && shopItem.stockStatus > 0 && EmojiVisualCodec.isTierAvail(pt, g)
            val isTracked = pt.hasTrackedTierStock || (shopItem?.stockQtyMilli ?: 0L) > 0L
            val rawCap = if (shopItem == null) 0L else EmojiVisualCodec.tierStockMilli(pt, g, shopItem.stockQtyMilli)
            val posRes = reservedByProductTier[cartLine.productId to g] ?: 0L
            val stockCap = if (!isTracked) cartLine.qtyMilli else (rawCap - posRes).coerceAtLeast(0L)
            val gDisc = EmojiVisualCodec.tierDiscPct(pt, g)
            val gTag = if (g != "A") " [T:$g${if (gDisc > 0) " -$gDisc%" else ""}]" else ""
            val slotUnit = EmojiVisualCodec.slotUnitFor(pt, g, master.defaultUnit)
            val isFixedPack = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(slotUnit)
            val reqQty = if (isFixedPack) {
                com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.sanitizeQtyMilliForUnit(cartLine.qtyMilli, slotUnit)
            } else cartLine.qtyMilli
            val clampedRaw = when {
                !enabled -> 0L
                !isTracked -> reqQty
                stockCap <= 0L -> 0L
                reqQty > stockCap -> stockCap
                else -> reqQty
            }
            val clampedQty = if (isFixedPack && clampedRaw > 0L) (clampedRaw / 1000L) * 1000L else clampedRaw
            val status = when {
                !enabled || clampedQty <= 0L -> LineStatus.SOLD_OUT_OR_HIDDEN
                clampedQty < reqQty -> LineStatus.PARTIAL_CLAMPED
                else -> LineStatus.OK
            }
            val (unitPrice, badgeIcon) = if (shopItem != null && status != LineStatus.SOLD_OUT_OR_HIDDEN) {
                EmojiVisualCodec.unitPriceWithBulkPaise(shopItem.pricePaise, pt, g, clampedQty, shopItem.bulkMinQtyMilli, shopItem.bulkPricePaise)
            } else 0L to ""
            val bulkApplied = badgeIcon.contains("📦") || badgeIcon.contains("🚚")
            val lineTotal = computeLinePaise(clampedQty, unitPrice)
            val effCostPaise = if (shopItem != null) {
                effectiveSlotCostPaise(shopItem.costPricePaise, slotUnit, master.defaultUnit)
            } else 0L
            val lineCogs = if (shopItem != null && status != LineStatus.SOLD_OUT_OR_HIDDEN) {
                computeLinePaise(clampedQty, effCostPaise)
            } else 0L
            CounterPackingLine(
                productId = master.productId, nameEn = master.nameEn + gTag, nameTa = master.nameTa + gTag,
                unit = slotUnit, qtyMilli = clampedQty, liveUnitPricePaise = unitPrice,
                lineTotalPaise = lineTotal, lineCogsPaise = lineCogs, status = status,
                requestedQtyMilli = cartLine.qtyMilli, availableStockMilli = stockCap,
                bulkApplied = bulkApplied,
                tierKey = g
            )
        }
        return CounterPackingSummary(
            isWrongShop = false, buyerAlias = cart.buyerAlias, lines = resolvedLines,
            activeBillPaise = resolvedLines.sumOf { it.lineTotalPaise },
            totalCogsPaise = resolvedLines.sumOf { it.lineCogsPaise },
            unavailableCount = resolvedLines.count { it.status == LineStatus.SOLD_OUT_OR_HIDDEN },
            clampedCount = resolvedLines.count { it.status == LineStatus.PARTIAL_CLAMPED },
            buyerMobile = cart.buyerMobile,
            buyerArea = cart.buyerArea,
            buyerLangCode = cart.langCode
        )
    }

    fun matchUdhaarByMobile(rawMobile: String, customers: List<CustomerUdhaarEntity>): CustomerUdhaarEntity? {
        val norm = BinaryQrCodec.normalizeMobile10(rawMobile)
        if (norm.length != 10) return null
        val active = customers.filterNot { it.isArchived }
        return active.firstOrNull { BinaryQrCodec.normalizeMobile10(it.alias) == norm || BinaryQrCodec.normalizeMobile10(it.areaNote) == norm }
            ?: active.firstOrNull { it.areaNote.filter(Char::isDigit).endsWith(norm) || it.alias.filter(Char::isDigit).endsWith(norm) }
    }

    fun buildReceiptQr(
        shopId: String, receiptCode: String, epochMinutes: Long, summary: CounterPackingSummary
    ): String {
        val activeLines = summary.lines
            .filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && it.qtyMilli > 0L }
            .map { QrCodec.ReceiptLine(it.productId, it.qtyMilli, it.liveUnitPricePaise) }
        return QrCodec.encodeReceipt(
            QrCodec.ReceiptPayload(
                shopId = shopId, receiptCode = receiptCode,
                epochMinutes = epochMinutes, totalPaise = summary.activeBillPaise, lines = activeLines
            )
        )
    }

    fun computeTrueProfit(
        salesPaise: Long, cogsPaise: Long, expensesPaise: Long, wasteLossPaise: Long, completedOrders: Int
    ): DailyProfitReport = DailyProfitReport(
        totalSalesPaise = salesPaise, totalCogsPaise = cogsPaise,
        totalExpensesPaise = expensesPaise, totalWasteLossPaise = wasteLossPaise,
        trueNetProfitPaise = salesPaise - cogsPaise - expensesPaise - wasteLossPaise,
        completedOrders = completedOrders
    )

    fun computeFullReport(
        orders: List<SellerOrderEntity>,
        expenses: List<SellerExpenseEntity>,
        waste: List<SellerWasteEntity>
    ): DailyProfitReport {
        val active = orders.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }
        val collected = active.sumOf { it.collectedPaise }
        val original = active.sumOf { if (it.originalTotalPaise > 0L) it.originalTotalPaise else it.totalPaise }
        val cogs = active.sumOf { it.cogsPaise }
        val exp = expenses.sumOf { it.amountPaise }
        val wasteLoss = waste.sumOf { it.lossPaise }
        val shortOrders = active.filter { it.varianceReason in setOf("SHORT_FALSE_PAYMENT", "FAKE_UPI", "SHORT_CASH") }
        val roundOff = active.filter { it.varianceReason in setOf("ROUND_OFF", "BARGAIN_DISCOUNT", "DISCOUNT_GIVEN") }.sumOf { it.variancePaise.coerceAtLeast(0L) }
        val udhaar = active.filter { it.varianceReason == "UDHAAR_DUE" }.sumOf { it.variancePaise.coerceAtLeast(0L) }
        return DailyProfitReport(
            totalSalesPaise = collected, totalCogsPaise = cogs,
            totalExpensesPaise = exp, totalWasteLossPaise = wasteLoss,
            trueNetProfitPaise = collected - cogs - exp - wasteLoss,
            completedOrders = active.size, originalBilledPaise = original,
            cashPaise = active.sumOf { it.cashPaise }, upiPaise = active.sumOf { it.upiPaise },
            roundOffPaise = roundOff,
            shortFalsePayPaise = shortOrders.sumOf { it.variancePaise.coerceAtLeast(0L) },
            shortFalsePayCount = shortOrders.size,
            udhaarPendingPaise = udhaar,
            pendingPaymentCount = active.count { it.paymentStatus in setOf("PENDING_PAYMENT", "UPI_PENDING", "PARTIAL") }
        )
    }
}
