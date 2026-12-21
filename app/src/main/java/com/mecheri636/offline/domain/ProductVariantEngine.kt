package com.mecheri636.offline.domain

import java.math.BigInteger
import java.util.Locale

/**
 * Strictly separates edible culinary SKUs from bath/herbal and non-edible pooja items.
 * Zero hardcoded third-party trademarks anywhere in this file.
 */
enum class VariantSubType(
    val code: Int,
    val isEdible: Boolean,
    val labelEn: String,
    val labelTa: String
) {
    STANDARD(0, true, "Standard", "சாதாரண"),
    CULINARY(1, true, "Culinary / Cooking", "சமையல்"),
    COSMETIC_BATH(2, false, "Bath / Herbal", "குளியல் / மூலிகை"),
    POOJA_NON_EDIBLE(3, false, "Pooja (Non-Edible)", "பூஜை (உண்ணக் கூடாது)"),
    ORGANIC_SPECIALTY(4, true, "Organic / Specialty", "இயற்கை / சிறப்பு");

    companion object {
        fun fromCode(code: Int): VariantSubType = entries.firstOrNull { it.code == code } ?: STANDARD
    }
}

enum class VariantPackMode(
    val code: Int,
    val isFractionalAllowed: Boolean,
    val isPackagedFixed: Boolean
) {
    LOOSE_WEIGHT(0, true, false),
    LOOSE_LIQUID(1, true, false),
    SINGLE_PACK(2, false, true),
    SACHET_PRICE_POINT(3, false, true),
    MULTIPACK(4, false, true),
    WHOLESALE_BALE(5, false, true),
    COUNT_WHOLE(6, false, false),
    COUNT_HALF(7, true, false);

    companion object {
        fun fromCode(code: Int): VariantPackMode = entries.firstOrNull { it.code == code } ?: SINGLE_PACK
    }
}

enum class CanonicalMeasure(
    val code: Int,
    val baseUnit: String,
    val subUnit: String
) {
    WEIGHT(0, "kg", "g"),
    VOLUME(1, "L", "ml"),
    COUNT(2, "pc", "pc");

    companion object {
        fun fromCode(code: Int): CanonicalMeasure = entries.firstOrNull { it.code == code } ?: WEIGHT
    }
}

enum class VariantBillingLock {
    LOCK_QTY,
    LOCK_RUPEE
}

/**
 * Relational-ready unlimited product variation model (variantCode: 1..65535 per product).
 * Pure Selling Rs only (no MRP fields), explicit stockTracked flag (untracked != Sold Out).
 */
data class ProductVariantSpec(
    val variantCode: Int,
    val productId: Int,
    val subType: VariantSubType = VariantSubType.STANDARD,
    val brandName: String = "",
    val variantStyle: String = "",
    val packMode: VariantPackMode = VariantPackMode.SINGLE_PACK,
    val measure: CanonicalMeasure = CanonicalMeasure.WEIGHT,
    val unitNetMilli: Long = 1000L,
    val packCount: Int = 1,
    val sellingPricePaise: Long = 0L,
    val costPricePaise: Long = 0L,
    val stockTracked: Boolean = false,
    val stockQtyMilli: Long = 0L,
    val isAvailable: Boolean = true,
    val sortOrder: Int = 0
)

data class VariantComparisonSummary(
    val variant: ProductVariantSpec,
    val totalNetMilli: Long,
    val normalizedPerBasePaise: Long,
    val savingsVsRefPaise: Long,
    val isBestValueInGroup: Boolean
)

data class VariantLineBill(
    val variantCode: Int,
    val sanitizedQtyMilli: Long,
    val unitPricePaise: Long,
    val lineTotalPaise: Long,
    val lockMode: VariantBillingLock,
    val wasAdjustedToWholePack: Boolean
)

data class SpokenWeightResolution(
    val qtyMilli: Long,
    val totalDeliveredNetMilli: Long,
    val isExactMatch: Boolean,
    val wholePacksCount: Long
)

data class BaleBreakResult(
    val updatedBale: ProductVariantSpec,
    val updatedSinglePack: ProductVariantSpec,
    val balesBroken: Int,
    val singlePacksAdded: Int
)

data class VariantFilterState(
    val subType: VariantSubType? = null,
    val brandName: String? = null,
    val packMode: VariantPackMode? = null,
    val unitNetMilli: Long? = null,
    val query: String = ""
)

data class VariantFilterResult(
    val items: List<ProductVariantSpec>,
    val availableSubTypes: List<VariantSubType>,
    val availableBrands: List<String>,
    val availablePackModes: List<VariantPackMode>,
    val availableUnitNetMillis: List<Long>
)

/**
 * Pure-JVM Unlimited Variant Matrix v3 Math Engine:
 * - Zero 256/640-char limits, zero 10-slot (A..J) caps, zero hardcoded trademarks.
 * - Overflow-safe BigInteger integer arithmetic for paise & milli calculations.
 * - Strict Whole-Pack Guard so sealed pouches, sachets, multipacks & bales can NEVER become 0.05 packs.
 * - Sub-type & canonical-measure isolated Save Rs comparison.
 * - Explicit stockTracked deduction/restore & 1-tap Bale-to-Pack conversion.
 */
object ProductVariantEngine {
    const val MIN_VARIANT_CODE = 1
    const val MAX_VARIANT_CODE = 65_535
    const val ONE_UNIT_MILLI = 1_000L

    private val BI_1000 = BigInteger.valueOf(1_000L)
    private val BI_500 = BigInteger.valueOf(500L)

    fun isValidVariantCode(code: Int): Boolean = code in MIN_VARIANT_CODE..MAX_VARIANT_CODE

    fun totalNetMilli(v: ProductVariantSpec): Long = when (v.packMode) {
        VariantPackMode.LOOSE_WEIGHT,
        VariantPackMode.LOOSE_LIQUID,
        VariantPackMode.COUNT_WHOLE,
        VariantPackMode.COUNT_HALF -> ONE_UNIT_MILLI
        VariantPackMode.SINGLE_PACK,
        VariantPackMode.SACHET_PRICE_POINT,
        VariantPackMode.MULTIPACK,
        VariantPackMode.WHOLESALE_BALE -> {
            val inner = v.unitNetMilli.coerceAtLeast(1L)
            val cnt = v.packCount.coerceAtLeast(1).toLong()
            inner * cnt
        }
    }

    /**
     * Computes exact Selling Rs per canonical base unit (per 1 kg, per 1 L, or per 1 pc).
     * Uses BigInteger half-up rounding so even 10 kg bales or large prices never overflow Long.
     */
    fun normalizedPerBasePaise(v: ProductVariantSpec): Long {
        if (v.sellingPricePaise <= 0L) return 0L
        if (!v.packMode.isPackagedFixed) return v.sellingPricePaise
        val net = totalNetMilli(v)
        if (net <= 0L) return 0L
        val num = BigInteger.valueOf(v.sellingPricePaise).multiply(BI_1000)
        val den = BigInteger.valueOf(net)
        return num.add(den.shiftRight(1)).divide(den).toLong()
    }

    /**
     * Strict Whole-Pack Guard:
     * - Sealed modes (SINGLE_PACK, SACHET_PRICE_POINT, MULTIPACK, WHOLESALE_BALE, COUNT_WHOLE)
     *   ONLY allow whole integer multiples of 1000 milli (1, 2, 3...).
     * - COUNT_HALF snaps to 500 milli (0.5, 1, 1.5...).
     * - LOOSE_WEIGHT / LOOSE_LIQUID allow exact positive grams/ml (1..N).
     */
    fun sanitizeQtyMilli(rawQtyMilli: Long, packMode: VariantPackMode): Long {
        if (rawQtyMilli <= 0L) return 0L
        return when (packMode) {
            VariantPackMode.LOOSE_WEIGHT,
            VariantPackMode.LOOSE_LIQUID -> rawQtyMilli
            VariantPackMode.COUNT_HALF -> ((rawQtyMilli + 250L) / 500L).coerceAtLeast(1L) * 500L
            VariantPackMode.SINGLE_PACK,
            VariantPackMode.SACHET_PRICE_POINT,
            VariantPackMode.MULTIPACK,
            VariantPackMode.WHOLESALE_BALE,
            VariantPackMode.COUNT_WHOLE -> {
                if (rawQtyMilli < ONE_UNIT_MILLI) ONE_UNIT_MILLI
                else ((rawQtyMilli + 500L) / ONE_UNIT_MILLI).coerceAtLeast(1L) * ONE_UNIT_MILLI
            }
        }
    }

    /**
     * Resolves a spoken weight/volume request (e.g., 50g -> 50L, 1.5kg -> 1500L) against a specific variant.
     * For sealed packs, always selects whole ceiling packs (never fractional 0.05 packs) and flags isExactMatch.
     */
    fun resolveSpokenWeightToQtyMilli(requestedBaseMilli: Long, v: ProductVariantSpec): SpokenWeightResolution {
        val req = requestedBaseMilli.coerceAtLeast(1L)
        if (v.packMode == VariantPackMode.LOOSE_WEIGHT || v.packMode == VariantPackMode.LOOSE_LIQUID) {
            return SpokenWeightResolution(
                qtyMilli = req,
                totalDeliveredNetMilli = req,
                isExactMatch = true,
                wholePacksCount = 0L
            )
        }
        val net = totalNetMilli(v).coerceAtLeast(1L)
        val packs = ((req + net - 1L) / net).coerceAtLeast(1L)
        val delivered = packs * net
        return SpokenWeightResolution(
            qtyMilli = packs * ONE_UNIT_MILLI,
            totalDeliveredNetMilli = delivered,
            isExactMatch = (delivered == req),
            wholePacksCount = packs
        )
    }

    /**
     * Exact integer paise billing for a variant line.
     * - LOCK_QTY: exact (sanitizedQty * sellingPrice) / 1000 with half-up rounding.
     * - LOCK_RUPEE:
     *   - Loose modes: computes exact grams/ml for targetPaise and locks billed amount == targetPaise.
     *   - Sealed modes: picks maximum whole packs fitting inside targetPaise (NEVER fractional packs!).
     */
    fun computeLineBill(
        v: ProductVariantSpec,
        rawQtyMilli: Long,
        lockMode: VariantBillingLock = VariantBillingLock.LOCK_QTY,
        targetRupeesPaise: Long = 0L
    ): VariantLineBill {
        val price = v.sellingPricePaise.coerceAtLeast(0L)
        if (lockMode == VariantBillingLock.LOCK_RUPEE && targetRupeesPaise > 0L && price > 0L) {
            return if (v.packMode.isFractionalAllowed && v.packMode != VariantPackMode.COUNT_HALF) {
                val qty = BigInteger.valueOf(targetRupeesPaise)
                    .multiply(BI_1000)
                    .add(BigInteger.valueOf(price / 2L))
                    .divide(BigInteger.valueOf(price))
                    .toLong()
                    .coerceAtLeast(1L)
                VariantLineBill(
                    variantCode = v.variantCode,
                    sanitizedQtyMilli = qty,
                    unitPricePaise = price,
                    lineTotalPaise = targetRupeesPaise,
                    lockMode = VariantBillingLock.LOCK_RUPEE,
                    wasAdjustedToWholePack = false
                )
            } else {
                val packs = (targetRupeesPaise / price).coerceAtLeast(0L)
                val qty = packs * ONE_UNIT_MILLI
                VariantLineBill(
                    variantCode = v.variantCode,
                    sanitizedQtyMilli = qty,
                    unitPricePaise = price,
                    lineTotalPaise = packs * price,
                    lockMode = VariantBillingLock.LOCK_QTY,
                    wasAdjustedToWholePack = true
                )
            }
        }

        val cleanQty = sanitizeQtyMilli(rawQtyMilli, v.packMode)
        val total = if (cleanQty <= 0L || price <= 0L) {
            0L
        } else {
            BigInteger.valueOf(cleanQty)
                .multiply(BigInteger.valueOf(price))
                .add(BI_500)
                .divide(BI_1000)
                .toLong()
        }
        return VariantLineBill(
            variantCode = v.variantCode,
            sanitizedQtyMilli = cleanQty,
            unitPricePaise = price,
            lineTotalPaise = total,
            lockMode = VariantBillingLock.LOCK_QTY,
            wasAdjustedToWholePack = (cleanQty != rawQtyMilli)
        )
    }

    /**
     * Fair Save Rs & Best Value engine:
     * Strictly groups by (subType, measure) so Culinary NEVER compares against Pooja or Cosmetic Bath,
     * and Weight NEVER compares against Volume or Count.
     */
    fun evaluateComparisons(variants: List<ProductVariantSpec>): List<VariantComparisonSummary> {
        if (variants.isEmpty()) return emptyList()

        val liveByGroup = variants
            .filter { it.isAvailable && it.sellingPricePaise > 0L }
            .groupBy { it.subType to it.measure }

        val bestRateByGroup = liveByGroup.mapValues { (_, list) ->
            val rates = list.map { normalizedPerBasePaise(it) }.filter { it > 0L }
            if (rates.toSet().size > 1) rates.min() else -1L
        }

        val refVariantByGroup = liveByGroup.mapValues { (_, list) ->
            list.minWithOrNull(
                compareBy<ProductVariantSpec> { totalNetMilli(it) }
                    .thenByDescending { normalizedPerBasePaise(it) }
            )
        }

        return variants.map { v ->
            val net = totalNetMilli(v)
            val perBase = normalizedPerBasePaise(v)
            val groupKey = v.subType to v.measure
            val bestRate = bestRateByGroup[groupKey] ?: -1L
            val isBest = v.isAvailable && bestRate > 0L && perBase == bestRate

            val ref = refVariantByGroup[groupKey]
            val savings = if (v.isAvailable && v.sellingPricePaise > 0L && ref != null && ref.variantCode != v.variantCode) {
                val refPerBase = normalizedPerBasePaise(ref)
                val equivalentAtRefRate = BigInteger.valueOf(refPerBase)
                    .multiply(BigInteger.valueOf(net))
                    .add(BI_500)
                    .divide(BI_1000)
                    .toLong()
                (equivalentAtRefRate - v.sellingPricePaise).coerceAtLeast(0L)
            } else {
                0L
            }

            VariantComparisonSummary(
                variant = v,
                totalNetMilli = net,
                normalizedPerBasePaise = perBase,
                savingsVsRefPaise = savings,
                isBestValueInGroup = isBest
            )
        }
    }

    /**
     * Explicit stockTracked single-pass delta:
     * - Untracked variants (stockTracked == false) NEVER flip to Sold Out on checkout.
     * - Tracked variants deduct/restore exact signedDeltaMilli and clamp >= 0L.
     */
    fun applyStockDelta(v: ProductVariantSpec, signedDeltaMilli: Long): ProductVariantSpec {
        if (!v.stockTracked) {
            return v
        }
        val nextStock = (v.stockQtyMilli + signedDeltaMilli).coerceAtLeast(0L)
        return v.copy(
            stockQtyMilli = nextStock,
            isAvailable = nextStock > 0L
        )
    }

    /**
     * Atomic 1-tap Bale-to-Pack conversion (e.g., break 1 x 10kg bale [500g x 20] into +20 x 500g single packs).
     */
    fun breakBaleToSinglePacks(
        bale: ProductVariantSpec,
        singlePack: ProductVariantSpec,
        balesToBreak: Int = 1
    ): Result<BaleBreakResult> {
        if (balesToBreak <= 0) return Result.failure(IllegalArgumentException("balesToBreak must be > 0"))
        if (bale.packMode != VariantPackMode.WHOLESALE_BALE && bale.packMode != VariantPackMode.MULTIPACK) {
            return Result.failure(IllegalArgumentException("Source variant must be WHOLESALE_BALE or MULTIPACK"))
        }
        if (bale.packCount <= 1) {
            return Result.failure(IllegalArgumentException("Source bale packCount must be > 1"))
        }
        if (singlePack.packMode != VariantPackMode.SINGLE_PACK) {
            return Result.failure(IllegalArgumentException("Target variant must be SINGLE_PACK"))
        }
        if (bale.productId != singlePack.productId || bale.subType != singlePack.subType || bale.measure != singlePack.measure) {
            return Result.failure(IllegalArgumentException("Product, subType, and measure must match"))
        }
        if (!bale.brandName.trim().equals(singlePack.brandName.trim(), ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Brand name must match for bale break"))
        }
        if (bale.unitNetMilli != singlePack.unitNetMilli) {
            return Result.failure(IllegalArgumentException("Inner pack weight/volume (${bale.unitNetMilli}) must match target (${singlePack.unitNetMilli})"))
        }
        val baleMilliNeeded = balesToBreak.toLong() * ONE_UNIT_MILLI
        if (bale.stockTracked && bale.stockQtyMilli < baleMilliNeeded) {
            return Result.failure(IllegalStateException("Not enough bale stock to break $balesToBreak bale(s)"))
        }

        val addedPacks = balesToBreak * bale.packCount
        val addedMilli = addedPacks.toLong() * ONE_UNIT_MILLI
        val nextBale = if (bale.stockTracked) {
            val rem = (bale.stockQtyMilli - baleMilliNeeded).coerceAtLeast(0L)
            bale.copy(stockQtyMilli = rem, isAvailable = rem > 0L)
        } else {
            bale
        }
        val nextSingle = singlePack.copy(
            stockTracked = true,
            stockQtyMilli = singlePack.stockQtyMilli.coerceAtLeast(0L) + addedMilli,
            isAvailable = true
        )
        return Result.success(BaleBreakResult(nextBale, nextSingle, balesToBreak, addedPacks))
    }

    /**
     * 3-level rural-friendly filter for products with 5 to 100+ variations.
     */
    fun filterVariants(all: List<ProductVariantSpec>, state: VariantFilterState): VariantFilterResult {
        val subTypes = all.map { it.subType }.distinct().sortedBy { it.code }
        val bySub = if (state.subType != null) all.filter { it.subType == state.subType } else all
        val brands = bySub.map { it.brandName.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val byBrand = if (!state.brandName.isNullOrBlank()) {
            bySub.filter { it.brandName.trim().equals(state.brandName.trim(), ignoreCase = true) }
        } else {
            bySub
        }
        val modes = byBrand.map { it.packMode }.distinct().sortedBy { it.code }
        val byMode = if (state.packMode != null) byBrand.filter { it.packMode == state.packMode } else byBrand
        val sizes = byMode.map { it.unitNetMilli }.distinct().sorted()
        val bySize = if (state.unitNetMilli != null) byMode.filter { it.unitNetMilli == state.unitNetMilli } else byMode

        val q = state.query.trim().lowercase(Locale.ROOT)
        val finalList = if (q.isEmpty()) {
            bySize
        } else {
            bySize.filter { v ->
                v.brandName.lowercase(Locale.ROOT).contains(q) ||
                    v.variantStyle.lowercase(Locale.ROOT).contains(q) ||
                    formatPackSpecLabel(v).lowercase(Locale.ROOT).contains(q) ||
                    v.subType.labelEn.lowercase(Locale.ROOT).contains(q) ||
                    v.subType.labelTa.contains(q)
            }
        }
        return VariantFilterResult(
            items = finalList.sortedWith(compareBy<ProductVariantSpec> { it.sortOrder }.thenBy { it.sellingPricePaise }.thenBy { it.variantCode }),
            availableSubTypes = subTypes,
            availableBrands = brands,
            availablePackModes = modes,
            availableUnitNetMillis = sizes
        )
    }

    fun formatPaiseCompact(paise: Long): String {
        val safe = paise.coerceAtLeast(0L)
        val rs = safe / 100L
        val rem = safe % 100L
        return when {
            rem == 0L -> "$rs"
            rem % 10L == 0L -> "$rs.${rem / 10L}"
            else -> "$rs.%02d".format(Locale.US, rem)
        }
    }

    fun formatNetMeasure(milli: Long, measure: CanonicalMeasure): String {
        val safe = milli.coerceAtLeast(0L)
        return when (measure) {
            CanonicalMeasure.WEIGHT -> {
                if (safe < ONE_UNIT_MILLI) "${safe}g"
                else "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')}kg"
            }
            CanonicalMeasure.VOLUME -> {
                if (safe < ONE_UNIT_MILLI) "${safe}ml"
                else "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')}L"
            }
            CanonicalMeasure.COUNT -> {
                "${String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')} pc"
            }
        }
    }

    fun formatPackSpecLabel(v: ProductVariantSpec): String = when (v.packMode) {
        VariantPackMode.LOOSE_WEIGHT -> "Loose (kg)"
        VariantPackMode.LOOSE_LIQUID -> "Loose (L)"
        VariantPackMode.COUNT_WHOLE, VariantPackMode.COUNT_HALF -> v.measure.baseUnit
        VariantPackMode.SACHET_PRICE_POINT -> {
            val rsTag = if (v.sellingPricePaise > 0L) "₹${formatPaiseCompact(v.sellingPricePaise)} " else ""
            "${rsTag}Sachet (${formatNetMeasure(v.unitNetMilli, v.measure)})"
        }
        VariantPackMode.SINGLE_PACK -> formatNetMeasure(v.unitNetMilli, v.measure)
        VariantPackMode.MULTIPACK -> {
            val inner = formatNetMeasure(v.unitNetMilli, v.measure)
            val tot = formatNetMeasure(totalNetMilli(v), v.measure)
            "$inner×${v.packCount} ($tot)"
        }
        VariantPackMode.WHOLESALE_BALE -> {
            val inner = formatNetMeasure(v.unitNetMilli, v.measure)
            val tot = formatNetMeasure(totalNetMilli(v), v.measure)
            "$tot Bale ($inner×${v.packCount})"
        }
    }

    /**
     * Honest order quantity formatter: NEVER rounds 0.05 up to 0.1 while billing 0.05.
     */
    fun formatOrderQty(qtyMilli: Long, v: ProductVariantSpec): String {
        val safe = qtyMilli.coerceAtLeast(0L)
        return when (v.packMode) {
            VariantPackMode.LOOSE_WEIGHT -> formatNetMeasure(safe, CanonicalMeasure.WEIGHT)
            VariantPackMode.LOOSE_LIQUID -> formatNetMeasure(safe, CanonicalMeasure.VOLUME)
            VariantPackMode.COUNT_WHOLE, VariantPackMode.COUNT_HALF -> {
                val cnt = String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
                "$cnt ${v.measure.baseUnit}"
            }
            VariantPackMode.SINGLE_PACK,
            VariantPackMode.SACHET_PRICE_POINT,
            VariantPackMode.MULTIPACK,
            VariantPackMode.WHOLESALE_BALE -> {
                val cnt = String.format(Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
                val packTag = when (v.packMode) {
                    VariantPackMode.SINGLE_PACK -> formatNetMeasure(v.unitNetMilli, v.measure)
                    VariantPackMode.SACHET_PRICE_POINT -> "Sachet(${formatNetMeasure(v.unitNetMilli, v.measure)})"
                    VariantPackMode.MULTIPACK -> "${formatNetMeasure(v.unitNetMilli, v.measure)}×${v.packCount}"
                    VariantPackMode.WHOLESALE_BALE -> "${formatNetMeasure(totalNetMilli(v), v.measure)} Bale"
                    else -> v.measure.baseUnit
                }
                "${cnt}×$packTag"
            }
        }
    }
}
