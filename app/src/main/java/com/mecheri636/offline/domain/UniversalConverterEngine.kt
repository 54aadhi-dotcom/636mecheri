package com.mecheri636.offline.domain

import java.math.BigInteger
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-JVM, Brand-Free Universal Retail Math Engine (All 17 Formulas + 4 Precision Fixes).
 * - Uses exact integer Long paise (₹1 = 100p), milli-units (1 base unit = 1000 milli),
 *   and Basis Points (1% = 100 bps, 100% = 10,000 bps) with overflow-safe BigInteger Half-Up rounding.
 * - Zero floating-point drift, zero divide-by-zero crashes, zero hardcoded brand names.
 */
object UniversalConverterEngine {

    const val PAISE_PER_RUPEE = 100L
    const val MILLI_PER_UNIT = 1000L
    const val BPS_PER_PCT = 100L
    const val BPS_100_PCT = 10_000L
    const val MAX_MARGIN_BPS = 9_900L // Hard 99% cap to prevent division by zero

    // Formula 13: 4-Value Liquid Density Table (grams per 1000 ml)
    const val DENSITY_OIL_GHEE_G_PER_L = 910L
    const val DENSITY_WATER_G_PER_L = 1000L
    const val DENSITY_MILK_G_PER_L = 1030L
    const val DENSITY_HONEY_G_PER_L = 1420L

    enum class BillingLockMode {
        LOCK_QTY,
        LOCK_RUPEE
    }

    data class CrossSizeComparison(
        val refRatePerBasePaise: Long,
        val targetRatePerBasePaise: Long,
        val equivalentAtRefPaise: Long,
        val savingsPaise: Long,
        val rateDiffBps: Long
    )

    data class CashRoundingResult(
        val exactPaise: Long,
        val cashPaise: Long,
        val roundOffDeltaPaise: Long
    )

    data class GstSplitResult(
        val basePaise: Long,
        val taxPaise: Long,
        val totalPaise: Long
    )

    // ==================== PRECISION ROUNDING HELPERS ====================

    fun divRoundHalfUp(num: Long, den: Long): Long {
        if (den == 0L || num == 0L) return 0L
        return divRoundHalfUpBig(BigInteger.valueOf(num), BigInteger.valueOf(den))
    }

    fun mulDivRoundHalfUp(a: Long, b: Long, den: Long): Long {
        if (den == 0L || a == 0L || b == 0L) return 0L
        val prod = BigInteger.valueOf(a).multiply(BigInteger.valueOf(b))
        return divRoundHalfUpBig(prod, BigInteger.valueOf(den))
    }

    private fun divRoundHalfUpBig(rawNum: BigInteger, rawDen: BigInteger): Long {
        if (rawDen == BigInteger.ZERO || rawNum == BigInteger.ZERO) return 0L
        val negative = (rawNum.signum() < 0) xor (rawDen.signum() < 0)
        val absNum = rawNum.abs()
        val absDen = rawDen.abs()
        val half = absDen.shiftRight(1)
        val rounded = absNum.add(half).divide(absDen).toLong()
        return if (negative) -rounded else rounded
    }

    fun formatBpsAsPct(bps: Long): String {
        val sign = when {
            bps > 0L -> "+"
            bps < 0L -> "-"
            else -> ""
        }
        val absBps = abs(bps)
        val whole = absBps / 100L
        val frac = absBps % 100L
        return when {
            frac == 0L -> "$sign$whole%"
            frac % 10L == 0L -> "$sign$whole.${frac / 10L}%"
            else -> "$sign$whole.%02d%%".format(Locale.US, frac)
        }
    }

    // ==================== FORMULAS 1 & 2: ₹ <-> QTY (WITH TARGET-LOCK & SCALE SNAP) ====================

    /**
     * Formula 1 (₹ -> Qty): Converts rupee amount in paise to milli-units at baseRatePaise.
     * Optional snapStepMilli snaps to practical rural digital scale steps (e.g. 5L for 5g, 10L for 10g).
     */
    fun rupeesToQtyMilli(
        rupeesPaise: Long,
        baseRatePaise: Long,
        snapStepMilli: Long = 0L
    ): Long {
        if (rupeesPaise <= 0L || baseRatePaise <= 0L) return 0L
        val exactMilli = mulDivRoundHalfUp(rupeesPaise, MILLI_PER_UNIT, baseRatePaise).coerceAtLeast(1L)
        if (snapStepMilli <= 1L) return exactMilli
        val snapped = divRoundHalfUp(exactMilli, snapStepMilli) * snapStepMilli
        return snapped.coerceAtLeast(snapStepMilli)
    }

    /**
     * Formula 2 (Qty -> ₹): Converts milli-units to exact rupees in paise at baseRatePaise.
     */
    fun qtyMilliToRupeesPaise(qtyMilli: Long, baseRatePaise: Long): Long {
        if (qtyMilli <= 0L || baseRatePaise <= 0L) return 0L
        return mulDivRoundHalfUp(qtyMilli, baseRatePaise, MILLI_PER_UNIT).coerceAtLeast(0L)
    }

    /**
     * Fix 1 (Target-Lock Rule): Prevents ₹10 -> 27g -> ₹9.99 round-trip drift.
     * When buyer ordered by ₹ (LOCK_RUPEE), bills exact lockedTargetPaise.
     */
    fun resolveLinePaise(
        qtyMilli: Long,
        baseRatePaise: Long,
        lockMode: BillingLockMode = BillingLockMode.LOCK_QTY,
        lockedTargetPaise: Long = 0L
    ): Long = when {
        lockMode == BillingLockMode.LOCK_RUPEE && lockedTargetPaise > 0L -> lockedTargetPaise
        else -> qtyMilliToRupeesPaise(qtyMilli, baseRatePaise)
    }

    // ==================== FORMULAS 3 & 4: ₹ <-> SIGNED % (BASIS POINTS) ====================

    /**
     * Formula 3 (₹ -> Signed % in bps): e.g. base ₹20 (2000p), target ₹17 (1700p) -> -1500 bps (-15%).
     * Also supports premium markup: base ₹17, target ₹20 -> +1765 bps (+17.65%).
     */
    fun priceToSignedBps(basePaise: Long, targetPaise: Long): Long {
        if (basePaise <= 0L || targetPaise < 0L) return 0L
        return mulDivRoundHalfUp(targetPaise - basePaise, BPS_100_PCT, basePaise)
    }

    fun priceToSignedPct(basePaise: Long, targetPaise: Long): Double =
        priceToSignedBps(basePaise, targetPaise) / 100.0

    /**
     * Formula 4 (Signed % in bps -> ₹): e.g. base ₹20 (2000p), -1500 bps -> ₹17 (1700p).
     */
    fun signedBpsToPricePaise(basePaise: Long, signedBps: Long): Long {
        if (basePaise <= 0L) return 0L
        val factor = (BPS_100_PCT + signedBps).coerceAtLeast(0L)
        return mulDivRoundHalfUp(basePaise, factor, BPS_100_PCT)
    }

    fun signedPctToPricePaise(basePaise: Long, signedPct: Double): Long =
        signedBpsToPricePaise(basePaise, Math.round(signedPct * 100.0))

    // ==================== FORMULAS 5 & 6: % <-> QTY ====================

    /**
     * Formula 5A (% Delta -> Qty): e.g. 100g + 20% extra free (+2000 bps) -> 120g.
     */
    fun percentDeltaToQtyMilli(baseQtyMilli: Long, signedBps: Long): Long {
        if (baseQtyMilli <= 0L) return 0L
        val factor = (BPS_100_PCT + signedBps).coerceAtLeast(0L)
        return mulDivRoundHalfUp(baseQtyMilli, factor, BPS_100_PCT)
    }

    /**
     * Formula 5B (% of Total -> Qty): e.g. 25% (2500 bps) of a 25kg (25000m) sack -> 6.25kg (6250m).
     */
    fun percentOfTotalQtyMilli(totalQtyMilli: Long, partBps: Long): Long {
        if (totalQtyMilli <= 0L || partBps <= 0L) return 0L
        return mulDivRoundHalfUp(totalQtyMilli, partBps, BPS_100_PCT)
    }

    /**
     * Formula 6A (Qty Delta -> % in bps): e.g. pack shrinks 100g -> 85g -> -1500 bps (-15%).
     */
    fun qtyToSignedBps(baseQtyMilli: Long, actualQtyMilli: Long): Long {
        if (baseQtyMilli <= 0L || actualQtyMilli < 0L) return 0L
        return mulDivRoundHalfUp(actualQtyMilli - baseQtyMilli, BPS_100_PCT, baseQtyMilli)
    }

    /**
     * Formula 6B (Part Qty of Total -> % in bps): e.g. sold 18kg of 25kg sack -> 7200 bps (72%).
     */
    fun qtyPartToBps(partQtyMilli: Long, totalQtyMilli: Long): Long {
        if (totalQtyMilli <= 0L || partQtyMilli <= 0L) return 0L
        return mulDivRoundHalfUp(partQtyMilli, BPS_100_PCT, totalQtyMilli)
    }

    // ==================== FORMULA 7: PACK <-> BASE RATE & NON-LINEAR CROSS-SIZE COMPARISON ====================

    /**
     * Converts pack price to normalized per-kg / per-L rate (e.g. 100g @ ₹17 -> ₹170/kg).
     */
    fun packPriceToBaseRatePaise(packPaise: Long, packMilli: Long): Long {
        if (packPaise <= 0L || packMilli <= 0L) return 0L
        return mulDivRoundHalfUp(packPaise, MILLI_PER_UNIT, packMilli)
    }

    /**
     * Converts per-kg / per-L rate to pack price (e.g. ₹200/kg -> 50g = ₹10).
     */
    fun baseRateToPackPricePaise(baseRatePaise: Long, packMilli: Long): Long =
        qtyMilliToRupeesPaise(packMilli, baseRatePaise)

    /**
     * Non-linear same-brand pack comparison (e.g. 100g @ ₹17 vs 1kg @ ₹160 -> Save ₹10, -5.88%).
     */
    fun compareCrossSizePacks(
        refPackPaise: Long,
        refPackMilli: Long,
        targetPackPaise: Long,
        targetPackMilli: Long
    ): CrossSizeComparison {
        val refRate = packPriceToBaseRatePaise(refPackPaise, refPackMilli)
        val tgtRate = packPriceToBaseRatePaise(targetPackPaise, targetPackMilli)
        val equivAtRef = qtyMilliToRupeesPaise(targetPackMilli, refRate)
        val savings = equivAtRef - targetPackPaise
        val diffBps = priceToSignedBps(refRate, tgtRate)
        return CrossSizeComparison(
            refRatePerBasePaise = refRate,
            targetRatePerBasePaise = tgtRate,
            equivalentAtRefPaise = equivAtRef,
            savingsPaise = savings,
            rateDiffBps = diffBps
        )
    }

    // ==================== FORMULA 8: BULK PURCHASE -> SINGLE UNIT RATE ====================

    /**
     * Formula 8: Reverse unit rate from bulk sack / egg tray / strip bundle.
     * e.g. 26kg sack ₹1,430 (count=26, packSizeMilli=1000) -> ₹55/kg.
     * e.g. 30-egg tray ₹165 (count=30, packSizeMilli=1000) -> ₹5.50/egg.
     */
    fun bulkPurchaseToUnitRatePaise(
        totalPaise: Long,
        count: Long,
        packSizeMilli: Long = MILLI_PER_UNIT
    ): Long {
        if (totalPaise <= 0L || count <= 0L || packSizeMilli <= 0L) return 0L
        val totalMilli = BigInteger.valueOf(count).multiply(BigInteger.valueOf(packSizeMilli))
        val num = BigInteger.valueOf(totalPaise).multiply(BigInteger.valueOf(MILLI_PER_UNIT))
        return divRoundHalfUpBig(num, totalMilli)
    }

    // ==================== FORMULA 9: BUY X GET Y FREE ====================

    fun buyXGetYFreeEffectiveUnitPaise(unitPricePaise: Long, buyX: Long, freeY: Long): Long {
        if (unitPricePaise <= 0L || buyX <= 0L) return 0L
        val totalUnits = buyX + freeY.coerceAtLeast(0L)
        if (totalUnits <= 0L) return 0L
        return mulDivRoundHalfUp(unitPricePaise, buyX, totalUnits)
    }

    fun buyXGetYFreeDiscountBps(buyX: Long, freeY: Long): Long {
        if (buyX <= 0L || freeY <= 0L) return 0L
        return mulDivRoundHalfUp(freeY, BPS_100_PCT, buyX + freeY)
    }

    // ==================== FORMULA 10: MARKUP % VS MARGIN % VS PROFIT ====================

    fun profitPaise(costPaise: Long, sellPaise: Long): Long = sellPaise - costPaise

    fun costSellToMarkupBps(costPaise: Long, sellPaise: Long): Long {
        if (costPaise <= 0L) return 0L
        return mulDivRoundHalfUp(sellPaise - costPaise, BPS_100_PCT, costPaise)
    }

    fun costMarkupBpsToSellPaise(costPaise: Long, markupBps: Long): Long {
        if (costPaise <= 0L) return 0L
        val factor = (BPS_100_PCT + markupBps).coerceAtLeast(0L)
        return mulDivRoundHalfUp(costPaise, factor, BPS_100_PCT)
    }

    fun costSellToMarginBps(costPaise: Long, sellPaise: Long): Long {
        if (sellPaise <= 0L) return 0L
        return mulDivRoundHalfUp(sellPaise - costPaise, BPS_100_PCT, sellPaise)
    }

    /**
     * Fix 3: Hard-caps Margin at 99% (9900 bps) so denominator (10000 - marginBps) is NEVER zero.
     */
    fun costMarginBpsToSellPaise(costPaise: Long, marginBps: Long): Long {
        if (costPaise <= 0L) return 0L
        val safeMargin = marginBps.coerceIn(-50_000L, MAX_MARGIN_BPS)
        val den = BPS_100_PCT - safeMargin
        return mulDivRoundHalfUp(costPaise, BPS_100_PCT, den)
    }

    // ==================== FORMULA 11: YIELD / CLEANING / GRINDING LOSS ====================

    fun yieldAdjustedRatePaise(rawRatePaise: Long, yieldBps: Long): Long {
        if (rawRatePaise <= 0L || yieldBps <= 0L) return 0L
        return mulDivRoundHalfUp(rawRatePaise, BPS_100_PCT, yieldBps)
    }

    // ==================== FORMULA 12: STACKED DISCOUNTS & FIXED ADD-ON / DEPOSIT ====================

    fun stackedDiscountsPricePaise(basePaise: Long, discountBpsList: List<Long>): Long {
        if (basePaise <= 0L) return 0L
        var current = basePaise
        for (discBps in discountBpsList) {
            val safeDisc = discBps.coerceIn(0L, BPS_100_PCT)
            current = mulDivRoundHalfUp(current, BPS_100_PCT - safeDisc, BPS_100_PCT)
        }
        return current
    }

    fun totalWithFixedAddonPaise(qtyMilli: Long, ratePaise: Long, fixedAddonPaise: Long): Long =
        (qtyMilliToRupeesPaise(qtyMilli, ratePaise) + fixedAddonPaise).coerceAtLeast(0L)

    // ==================== FORMULA 13: UNIT PARSING, 4-DENSITY BRIDGE & REVERSE GST ====================

    private val PACK_UNIT_REGEX = Regex("^(\\d+(?:\\.\\d+)?)\\s*(mg|g|kg|ml|l)$", RegexOption.IGNORE_CASE)

    /**
     * Normalizes unit strings to milli-units of their canonical base (kg for weight, L for volume, 1 for count).
     * Special case: "1g" -> 1000m (base is 1g so 0.5g = 500m), whereas "50g" -> 50m of 1kg.
     */
    fun packUnitToMilli(unitStr: String): Long {
        val u = unitStr.trim()
        when (u.lowercase(Locale.US)) {
            "kg", "l", "pc", "bn", "set", "tray" -> return MILLI_PER_UNIT
        }
        val m = PACK_UNIT_REGEX.matchEntire(u) ?: return MILLI_PER_UNIT
        val v = m.groupValues[1].toDoubleOrNull() ?: return MILLI_PER_UNIT
        return when (m.groupValues[2].lowercase(Locale.US)) {
            "kg", "l" -> Math.round(v * 1000.0).coerceAtLeast(1L)
            "g", "ml" -> Math.round(v).coerceAtLeast(1L)
            "mg" -> Math.round(v / 1000.0).coerceAtLeast(1L)
            else -> MILLI_PER_UNIT
        }
    }

    fun mlToGrams(ml: Long, densityGramsPerLitre: Long = DENSITY_OIL_GHEE_G_PER_L): Long {
        if (ml <= 0L || densityGramsPerLitre <= 0L) return 0L
        return mulDivRoundHalfUp(ml, densityGramsPerLitre, MILLI_PER_UNIT)
    }

    fun gramsToMl(grams: Long, densityGramsPerLitre: Long = DENSITY_OIL_GHEE_G_PER_L): Long {
        if (grams <= 0L || densityGramsPerLitre <= 0L) return 0L
        return mulDivRoundHalfUp(grams, MILLI_PER_UNIT, densityGramsPerLitre)
    }

    fun extractBaseFromGstInclusive(mrpPaise: Long, gstBps: Long): GstSplitResult {
        if (mrpPaise <= 0L) return GstSplitResult(0L, 0L, 0L)
        if (gstBps <= 0L) return GstSplitResult(mrpPaise, 0L, mrpPaise)
        val base = mulDivRoundHalfUp(mrpPaise, BPS_100_PCT, BPS_100_PCT + gstBps)
        return GstSplitResult(basePaise = base, taxPaise = mrpPaise - base, totalPaise = mrpPaise)
    }

    fun addGstToBase(basePaise: Long, gstBps: Long): GstSplitResult {
        if (basePaise <= 0L) return GstSplitResult(0L, 0L, 0L)
        if (gstBps <= 0L) return GstSplitResult(basePaise, 0L, basePaise)
        val tax = mulDivRoundHalfUp(basePaise, gstBps, BPS_100_PCT)
        return GstSplitResult(basePaise = basePaise, taxPaise = tax, totalPaise = basePaise + tax)
    }

    // ==================== FORMULA 14: TARE / OWN-VESSEL NET WEIGHT ====================

    fun netWeightAfterTareMilli(grossMilli: Long, tareMilli: Long): Long =
        (grossMilli - tareMilli.coerceAtLeast(0L)).coerceAtLeast(0L)

    // ==================== FORMULA 15: WEIGHTED AVERAGE COST (OLD + NEW STOCK) ====================

    fun weightedAverageCostPaise(
        qty1Milli: Long,
        cost1Paise: Long,
        qty2Milli: Long,
        cost2Paise: Long
    ): Long {
        val q1 = qty1Milli.coerceAtLeast(0L)
        val q2 = qty2Milli.coerceAtLeast(0L)
        val totalQ = q1 + q2
        if (totalQ <= 0L) return 0L
        val val1 = BigInteger.valueOf(q1).multiply(BigInteger.valueOf(cost1Paise.coerceAtLeast(0L)))
        val val2 = BigInteger.valueOf(q2).multiply(BigInteger.valueOf(cost2Paise.coerceAtLeast(0L)))
        return divRoundHalfUpBig(val1.add(val2), BigInteger.valueOf(totalQ))
    }

    // ==================== FORMULA 16: BREAK-EVEN FLOOR PRICE (ZERO-LOSS GUARD) ====================

    fun breakEvenFloorPaise(
        rawCostPaise: Long,
        yieldBps: Long = BPS_100_PCT,
        fixedPackCostPaise: Long = 0L
    ): Long {
        val adjCost = if (rawCostPaise > 0L) yieldAdjustedRatePaise(rawCostPaise, yieldBps.coerceAtLeast(1L)) else 0L
        return (adjCost + fixedPackCostPaise.coerceAtLeast(0L)).coerceAtLeast(0L)
    }

    fun isBelowBreakEven(sellPaise: Long, floorPaise: Long): Boolean =
        floorPaise > 0L && sellPaise in 1L until floorPaise

    // ==================== FORMULA 17: RURAL CASH ₹1 ROUNDING VS EXACT UPI ====================

    fun roundCashRupee(exactPaise: Long): CashRoundingResult {
        val cashPaise = divRoundHalfUp(exactPaise, PAISE_PER_RUPEE) * PAISE_PER_RUPEE
        return CashRoundingResult(
            exactPaise = exactPaise,
            cashPaise = cashPaise,
            roundOffDeltaPaise = cashPaise - exactPaise
        )
    }
}
