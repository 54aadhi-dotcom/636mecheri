package com.mecheri636.offline.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SettlementCalc(
    val collectedPaise: Long,
    val variancePaise: Long,
    val isOverpaid: Boolean,
    val paymentStatus: String,
    val varianceReason: String
)


enum class StockWarningLevel { OK, LOW_STOCK, EXCEEDS_STOCK }

data class StockCheckResult(
    val level: StockWarningLevel,
    val shortfallMilli: Long = 0L,
    val remainingAfterMilli: Long = 0L
)

enum class ProfitRange(val labelEn: String, val labelTa: String) {
    TODAY("Today", "இன்று"), YESTERDAY("Yesterday", "நேற்று"), LAST_7_DAYS("7 Days", "7 நாட்கள்")
}
data class PartialReturnAdjustment(
    val newTotalPaise: Long,
    val newOriginalTotalPaise: Long,
    val newCogsPaise: Long,
    val newCollectedPaise: Long,
    val newCashPaise: Long,
    val newUpiPaise: Long,
    val newVariancePaise: Long,
    val udhaarReductionPaise: Long
)

data class MidShiftXReport(
    val istDayKey: String = "", val openingFloatPaise: Long = 0L, val cashSalesPaise: Long = 0L,
    val upiSalesPaise: Long = 0L, val cashExpensesPaise: Long = 0L,
    val expectedDrawerCashPaise: Long = 0L, val activeOrderCount: Int = 0, val voidedOrderCount: Int = 0
)

object AccountingMath {
    private val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun istDayKey(epochMs: Long, compact: Boolean = false): String {
        val pattern = if (compact) "yyyyMMdd" else "yyyy-MM-dd"
        return SimpleDateFormat(pattern, Locale.US).apply { timeZone = IST }.format(Date(epochMs))
    }

    fun istDayBoundsMs(epochMs: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance(IST).apply { timeInMillis = epochMs }
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
        return start to cal.timeInMillis
    }

    fun shouldSyncSingleShopExpense(matchCount: Int): Boolean = matchCount == 1

    fun computeSettlement(
        totalPaise: Long,
        mode: String,
        cashPaise: Long,
        upiPaise: Long,
        requestedReason: String = "EXACT"
    ): SettlementCalc {
        val safeTotal = totalPaise.coerceAtLeast(0L)
        val collected = when (mode) {
            "UDHAAR" -> 0L
            "CASH" -> cashPaise.coerceAtLeast(0L)
            "UPI" -> upiPaise.coerceAtLeast(0L)
            else -> cashPaise.coerceAtLeast(0L) + upiPaise.coerceAtLeast(0L)
        }
        val variance = safeTotal - collected
        val overpaid = collected > safeTotal
        val status = when {
            mode == "UDHAAR" -> "PENDING_PAYMENT"
            requestedReason == "FAKE_UPI" -> "UPI_PENDING"
            collected >= safeTotal -> "PAID"
            else -> "PARTIAL"
        }
        val reason = when {
            mode == "UDHAAR" -> "UDHAAR_DUE"
            overpaid -> "OVERPAID"
            variance == 0L -> "EXACT"
            requestedReason == "EXACT" || requestedReason == "NONE" -> "SHORT_CASH"
            else -> requestedReason
        }
        return SettlementCalc(collected, variance, overpaid, status, reason)
    }

    fun computeSignedUdhaarDelta(oldDuePaise: Long, newDuePaise: Long): Long =
        newDuePaise.coerceAtLeast(0L) - oldDuePaise.coerceAtLeast(0L)

    fun computeWeightedAverageCostPaise(
        onHandQtyMilli: Long,
        inwardsNewestFirst: List<Pair<Long, Long>>,
        latestInwardEpochMs: Long,
        lastManualRateEpochMs: Long,
        currentCostPaise: Long
    ): Long {
        if (lastManualRateEpochMs > latestInwardEpochMs && currentCostPaise > 0L) return currentCostPaise
        val valid = inwardsNewestFirst.filter { it.first > 0L && it.second > 0L }
        if (valid.isEmpty()) return currentCostPaise
        var remaining = onHandQtyMilli
        var weightedSum = 0L; var totalTaken = 0L
        for ((qty, cost) in valid) {
            val take = if (onHandQtyMilli > 0L) minOf(qty, remaining) else qty
            if (take <= 0L) break
            weightedSum += take * cost; totalTaken += take
            if (onHandQtyMilli > 0L) { remaining -= take; if (remaining <= 0L) break }
        }
        return if (totalTaken > 0L) (weightedSum + totalTaken / 2L) / totalTaken else currentCostPaise
    }

    fun aggregateReservedByProduct(drafts: List<Pair<Int, Long>>): Map<Int, Long> =
        drafts.filter { it.first > 0 && it.second > 0L }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, qtys) -> qtys.sum() }

    fun evaluateSlotStock(
        stockQtyMilli: Long,
        lowStockMilli: Long,
        totalReservedMilli: Long,
        includeZeroStockLegacy: Boolean = false
    ): StockCheckResult {
        if (stockQtyMilli <= 0L && !includeZeroStockLegacy) return StockCheckResult(StockWarningLevel.OK)
        if (totalReservedMilli > stockQtyMilli) {
            return StockCheckResult(StockWarningLevel.EXCEEDS_STOCK, totalReservedMilli - stockQtyMilli, 0L)
        }
        val rem = (stockQtyMilli - totalReservedMilli).coerceAtLeast(0L)
        val lvl = if (rem <= lowStockMilli) StockWarningLevel.LOW_STOCK else StockWarningLevel.OK
        return StockCheckResult(lvl, 0L, rem)
    }

    fun aggregateReservedByProductTier(drafts: List<Triple<Int, String, Long>>): Map<Pair<Int, String>, Long> =
        drafts.filter { it.first > 0 && it.third > 0L }
            .groupBy({ it.first to it.second.ifBlank { "A" }.uppercase() }, { it.third })
            .mapValues { (_, qtys) -> qtys.sum() }

    fun evaluateTierStock(
        tierStockMilli: Long,
        isTrackedStock: Boolean,
        lowStockMilli: Long,
        totalReservedMilli: Long
    ): StockCheckResult {
        if (!isTrackedStock) return StockCheckResult(StockWarningLevel.OK)
        val safeStock = tierStockMilli.coerceAtLeast(0L)
        val safeReq = totalReservedMilli.coerceAtLeast(0L)
        if (safeReq > safeStock) {
            return StockCheckResult(StockWarningLevel.EXCEEDS_STOCK, safeReq - safeStock, 0L)
        }
        val rem = (safeStock - safeReq).coerceAtLeast(0L)
        val lvl = if (rem <= lowStockMilli) StockWarningLevel.LOW_STOCK else StockWarningLevel.OK
        return StockCheckResult(lvl, 0L, rem)
    }

    fun istRangeBoundsMs(nowMs: Long, range: ProfitRange): Pair<Long, Long> {
        val (todayStart, todayEnd) = istDayBoundsMs(nowMs)
        return when (range) {
            ProfitRange.TODAY -> todayStart to todayEnd
            ProfitRange.YESTERDAY -> { val c = Calendar.getInstance(IST).apply { timeInMillis = todayStart; add(Calendar.DAY_OF_MONTH, -1) }; istDayBoundsMs(c.timeInMillis) }
            ProfitRange.LAST_7_DAYS -> { val c = Calendar.getInstance(IST).apply { timeInMillis = todayStart; add(Calendar.DAY_OF_MONTH, -6) }; c.timeInMillis to todayEnd }
        }
    }
    fun msUntilNextIstMidnight(nowMs: Long): Long = (istDayBoundsMs(nowMs).second - nowMs + 1L).coerceAtLeast(1000L)
    fun applyEveningDiscountPaise(rawPaise: Long, discountPercent: Int): Long {
        if (rawPaise <= 0L) return 0L
        val pct = discountPercent.coerceIn(1, 90)
        return ((rawPaise * (100 - pct).toLong()) + 50L) / 100L
    }
    fun validPositivePresets(vararg values: Int): List<Int> = values.filter { it > 0 }.distinct()

    fun safeRsToPaise(rs: Double, maxPaise: Long = 100_000_000L): Long {
        if (!rs.isFinite() || rs <= 0.0) return 0L
        val scaled = rs * 100.0
        if (!scaled.isFinite() || scaled >= maxPaise.toDouble()) return maxPaise
        return kotlin.math.round(scaled).toLong().coerceIn(0L, maxPaise)
    }

    fun safeQtyToMilli(qty: Double, maxMilli: Long = 10_000_000L): Long {
        if (!qty.isFinite() || qty <= 0.0) return 0L
        val scaled = qty * 1000.0
        if (!scaled.isFinite() || scaled >= maxMilli.toDouble()) return maxMilli
        return kotlin.math.round(scaled).toLong().coerceIn(0L, maxMilli)
    }

    fun safeParseDecimal(raw: String): Double? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty() || cleaned == ".") return null
        val v = cleaned.toDoubleOrNull() ?: return null
        return if (v.isFinite() && v >= 0.0) v else null
    }

    fun computePartialReturnAdjustment(
        totalPaise: Long,
        originalTotalPaise: Long,
        cogsPaise: Long,
        collectedPaise: Long,
        cashPaise: Long,
        upiPaise: Long,
        variancePaise: Long,
        paymentMode: String,
        varianceReason: String,
        refundPaise: Long,
        returnedCogsPaise: Long
    ): PartialReturnAdjustment {
        val ref = refundPaise.coerceIn(0L, totalPaise.coerceAtLeast(0L))
        val newTotal = (totalPaise - ref).coerceAtLeast(0L)
        val baseOrig = if (originalTotalPaise > 0L) originalTotalPaise else totalPaise
        val newOrig = (baseOrig - ref).coerceAtLeast(0L)
        val newCogs = (cogsPaise - returnedCogsPaise.coerceAtLeast(0L)).coerceAtLeast(0L)
        val isUdhaar = paymentMode == "UDHAAR" || varianceReason == "UDHAAR_DUE"
        val udhaarRed = if (isUdhaar) minOf(ref, variancePaise.coerceAtLeast(0L)) else 0L
        val remCashUpiRefund = (ref - udhaarRed).coerceAtLeast(0L)
        val collRed = minOf(remCashUpiRefund, collectedPaise.coerceAtLeast(0L))
        val newColl = (collectedPaise - collRed).coerceAtLeast(0L)
        val cashRed = minOf(collRed, cashPaise.coerceAtLeast(0L))
        val newCash = (cashPaise - cashRed).coerceAtLeast(0L)
        val upiRed = minOf((collRed - cashRed).coerceAtLeast(0L), upiPaise.coerceAtLeast(0L))
        val newUpi = (upiPaise - upiRed).coerceAtLeast(0L)
        val newVar = (newTotal - newColl).coerceAtLeast(0L)
        return PartialReturnAdjustment(newTotal, newOrig, newCogs, newColl, newCash, newUpi, newVar, udhaarRed)
    }
}
