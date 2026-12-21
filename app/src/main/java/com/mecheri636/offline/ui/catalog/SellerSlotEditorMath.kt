package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.domain.UniversalConverterEngine
import java.util.Locale

/**
 * Pure-JVM Seller UI helper for bidirectional Selling ₹ <-> ±% and non-linear Pack comparisons.
 * Strictly Selling ₹ only (zero MRP, zero Cost, zero Profit/Income fields).
 */
object SellerSlotEditorMath {

    val WEIGHT_PACK_CHIPS: List<String> = listOf(
        "kg", "5g", "25g", "50g", "100g", "200g", "250g", "500g", "1kg", "5kg", "25kg", "50kg"
    )

    val VOLUME_PACK_CHIPS: List<String> = listOf(
        "L", "50ml", "100ml", "200ml", "250ml", "500ml", "1L", "2L", "5L", "15L"
    )

    val COUNT_PACK_CHIPS: List<String> = listOf("pc", "bn", "set", "tray")

    val QUICK_PCT_CHIPS: List<Long> = listOf(-2500L, -2000L, -1500L, -1000L, -500L, 1000L, 2000L)

    fun packChoicesFor(defaultUnit: String): List<String> {
        val u = defaultUnit.trim()
        return when {
            u == "kg" || TamilNaduUnitEngine.isWeightPackUnit(u) -> WEIGHT_PACK_CHIPS
            u == "L" || TamilNaduUnitEngine.isVolumePackUnit(u) -> VOLUME_PACK_CHIPS
            else -> (listOf(u.ifBlank { "pc" }) + COUNT_PACK_CHIPS).distinct()
        }
    }

    fun packBridgeChoicesFor(defaultUnit: String): List<String> = when (defaultUnit.trim()) {
        "kg" -> listOf("kg", "50g", "100g", "250g", "500g")
        "L" -> listOf("L", "100ml", "200ml", "250ml", "500ml")
        else -> listOf(defaultUnit.trim().ifBlank { "pc" })
    }

    fun cleanSignedDecimal(raw: String): String {
        var dot = false
        var sign = false
        return buildString {
            for (ch in raw) {
                when {
                    (ch == '-' || ch == '+') && isEmpty() && !sign -> {
                        sign = true
                        append(ch)
                    }
                    ch.isDigit() -> append(ch)
                    ch == '.' && !dot -> {
                        dot = true
                        append(ch)
                    }
                }
            }
        }
    }

    fun formatPaiseCompact(paise: Long): String {
        val safe = paise.coerceAtLeast(0L)
        return if (safe % 100L == 0L) "${safe / 100L}"
        else String.format(Locale.US, "%.2f", safe / 100.0).trimEnd('0').trimEnd('.')
    }

    fun formatBpsInput(bps: Long): String {
        if (bps == 0L) return ""
        val sign = if (bps < 0L) "-" else "+"
        val absB = kotlin.math.abs(bps)
        val whole = absB / 100L
        val frac = absB % 100L
        return when {
            frac == 0L -> "$sign$whole"
            frac % 10L == 0L -> "$sign$whole.${frac / 10L}"
            else -> "$sign$whole.%02d".format(Locale.US, frac)
        }
    }

    fun parsePctToBps(pctStr: String): Long {
        val d = pctStr.trim().toDoubleOrNull() ?: return 0L
        return Math.round(d * 100.0).coerceIn(-9_900L, 500_000L)
    }

    fun parseRsToPaise(rsStr: String): Long {
        val d = rsStr.trim().toDoubleOrNull() ?: return 0L
        return Math.round(d * 100.0).coerceAtLeast(0L)
    }

    /**
     * Computes linear equivalent price of targetUnit when priced at refSlot's per-kg / per-L rate.
     * Example: refSlot = 100g @ ₹17 -> targetUnit "1kg" returns ₹170 (17000p).
     */
    fun linearEquivalentPaise(
        refSlot: EmojiVisualCodec.SlotSpec,
        targetUnit: String,
        defaultUnit: String
    ): Long {
        if (refSlot.directPaise <= 0L) return 0L
        val refU = refSlot.packUnit.ifBlank { defaultUnit }
        val tgtU = targetUnit.ifBlank { defaultUnit }
        val refMilli = TamilNaduUnitEngine.packUnitToMilli(refU)
        val tgtMilli = TamilNaduUnitEngine.packUnitToMilli(tgtU)
        val refRate = UniversalConverterEngine.packPriceToBaseRatePaise(refSlot.directPaise, refMilli)
        return UniversalConverterEngine.baseRateToPackPricePaise(refRate, tgtMilli)
    }

    /**
     * Bidirectional: Selling ₹ -> Signed Basis Points vs refSlot (normalized per-kg / per-L).
     * Example 1 (Same size): 100g ₹20 vs 100g ₹17 -> -1500 bps (-15%).
     * Example 2 (Cross size): 100g ₹17 vs 1kg ₹160 -> -588 bps (-5.88%).
     */
    fun priceToSlotBps(
        refSlot: EmojiVisualCodec.SlotSpec,
        targetUnit: String,
        targetPaise: Long,
        defaultUnit: String
    ): Long {
        if (refSlot.directPaise <= 0L || targetPaise <= 0L) return 0L
        val refMilli = TamilNaduUnitEngine.packUnitToMilli(refSlot.packUnit.ifBlank { defaultUnit })
        val tgtMilli = TamilNaduUnitEngine.packUnitToMilli(targetUnit.ifBlank { defaultUnit })
        return UniversalConverterEngine.compareCrossSizePacks(
            refPackPaise = refSlot.directPaise,
            refPackMilli = refMilli,
            targetPackPaise = targetPaise,
            targetPackMilli = tgtMilli
        ).rateDiffBps
    }

    /**
     * Bidirectional: Signed Basis Points -> Selling ₹ for targetUnit vs refSlot.
     * Example 1: 100g ₹20 with -1500 bps -> ₹17 (1700p).
     * Example 2: 100g ₹17 -> 1kg with -588 bps -> ₹160 (16000p).
     */
    fun bpsToSlotPricePaise(
        refSlot: EmojiVisualCodec.SlotSpec,
        targetUnit: String,
        signedBps: Long,
        defaultUnit: String
    ): Long {
        val equiv = linearEquivalentPaise(refSlot, targetUnit, defaultUnit)
        if (equiv <= 0L) return 0L
        return UniversalConverterEngine.signedBpsToPricePaise(equiv, signedBps)
    }

    /**
     * Non-linear bulk pack savings vs buying smaller refSlot packs.
     * Positive value = buyer saves money (e.g. 1kg ₹160 vs 10x100g ₹170 -> +1000p = Save ₹10).
     */
    fun savingsVsRefPaise(
        refSlot: EmojiVisualCodec.SlotSpec,
        targetUnit: String,
        targetPaise: Long,
        defaultUnit: String
    ): Long {
        if (refSlot.directPaise <= 0L || targetPaise <= 0L) return 0L
        val equiv = linearEquivalentPaise(refSlot, targetUnit, defaultUnit)
        return equiv - targetPaise
    }

    /**
     * Converts a slot's Selling ₹ to canonical per-kg or per-L rate for live ₹ -> Qty preview.
     */
    fun effectiveBaseRatePerKgOrL(slotPaise: Long, slotUnit: String, defaultUnit: String): Long {
        if (slotPaise <= 0L) return 0L
        val u = slotUnit.ifBlank { defaultUnit }
        val milli = TamilNaduUnitEngine.packUnitToMilli(u)
        return UniversalConverterEngine.packPriceToBaseRatePaise(slotPaise, milli)
    }

    /**
     * Builds initial slot list when Seller opens an item (seamlessly upgrades legacy v1 to 10-slot v2).
     */
    fun initialSlotsFor(
        defaultUnit: String,
        pricePaise: Long,
        stockQtyMilli: Long,
        varietyTag: String
    ): List<EmojiVisualCodec.SlotSpec> {
        val pt = EmojiVisualCodec.decode(varietyTag, stockQtyMilli)
        if (pt.isV2 && pt.slots.isNotEmpty()) {
            return EmojiVisualCodec.SLOT_KEYS.mapNotNull { pt.slots[it] }
        }
        val out = mutableListOf<EmojiVisualCodec.SlotSpec>()
        val aStock = if (pt.hasTrackedTierStock) pt.aStockMilli else stockQtyMilli.coerceAtLeast(0L)
        out += EmojiVisualCodec.SlotSpec(
            key = "A",
            isAvail = pt.aAvail,
            packUnit = defaultUnit,
            directPaise = pricePaise.coerceAtLeast(0L),
            signedBps = 0L,
            stockMilli = aStock,
            label = pt.variety
        )
        listOf("B" to pt.b, "C" to pt.c, "D" to pt.d).forEach { (k, ts) ->
            if (ts.isAvail || ts.pct > 0 || ts.stockMilli > 0L) {
                val bps = -(ts.pct * 100L)
                val dp = if (pricePaise > 0L) UniversalConverterEngine.signedBpsToPricePaise(pricePaise, bps) else 0L
                out += EmojiVisualCodec.SlotSpec(
                    key = k,
                    isAvail = ts.isAvail,
                    packUnit = defaultUnit,
                    directPaise = dp,
                    signedBps = bps,
                    stockMilli = ts.stockMilli,
                    label = ""
                )
            }
        }
        return out
    }

    fun nextFreeSlotKey(currentSlots: List<EmojiVisualCodec.SlotSpec>): String? {
        val used = currentSlots.map { it.key.uppercase() }.toSet()
        return EmojiVisualCodec.SLOT_KEYS.firstOrNull { it !in used }
    }
}
