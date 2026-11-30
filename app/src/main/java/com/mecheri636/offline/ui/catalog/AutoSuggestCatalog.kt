package com.mecheri636.offline.ui.catalog

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class SuggestField {
    VARIETY_TAG, SHOP_AREA, UPI_HANDLE, EXPENSE_NOTE, WASTE_REASON,
    INWARD_NOTE, UDHAAR_AREA, TEMPLATE_NAME, BUYER_AREA, ZREPORT_NOTE, POS_MISC_LABEL
}

data class SuggestChip(val label: String, val value: String)

object AutoSuggestCatalog {
    fun presetsFor(field: SuggestField): List<String> = when (field) {
        SuggestField.VARIETY_TAG -> listOf("Naatu / நாட்டு", "Hybrid", "Ooty", "Farm Fresh", "Organic", "Small / சின்ன")
        SuggestField.SHOP_AREA -> listOf("Mecheri Bus Stand", "Mecheri Market", "Main Road", "Salem Road", "Mettur Road", "Omalur Cross")
        SuggestField.UPI_HANDLE -> listOf("@oksbi", "@okaxis", "@ybl", "@ibl", "@okhdfcbank", "@okicici", "@paytm")
        SuggestField.EXPENSE_NOTE -> listOf("Salem Mandi Auto", "Loadman Coolie", "Carry Bags", "Shop Rent", "EB Bill", "Tea / Snacks")
        SuggestField.WASTE_REASON -> listOf("Rotten / அழுகியது", "Heat Wilted", "Crushed", "End-of-Day Unsold", "Mouse/Pest")
        SuggestField.INWARD_NOTE -> listOf("Salem Mandi", "Omalur Market", "Local Farmer", "Morning Lot", "Direct Farm")
        SuggestField.UDHAAR_AREA -> listOf("Mecheri Bus Stand", "Bazaar St", "Temple St", "Colony", "Regular Hotel", "Tea Shop")
        SuggestField.TEMPLATE_NAME -> listOf("Daily Veg / தினசரி", "Sambar / சாம்பார்", "Sunday Special", "Weekly Grocery", "Festival / பூஜை")
        SuggestField.BUYER_AREA -> listOf("Mecheri Bus Stand", "Main Road", "Bazaar", "Nagar", "Colony")
        SuggestField.ZREPORT_NOTE -> listOf("All Tally OK", "Loose Coins Kept", "Owner Cash Handover", "Bank Deposit")
        SuggestField.POS_MISC_LABEL -> listOf("Carry Bag", "Delivery", "Kooru Pack", "Masala Mix", "Loose Item")
    }

    // Ranked: 1) Live DB History -> 2) Live Computed Math -> 3) Context Bilingual Presets
    fun buildRanked(
        field: SuggestField,
        liveHistory: List<String> = emptyList(),
        computedMath: List<SuggestChip> = emptyList(),
        query: String = "",
        maxItems: Int = 8
    ): List<SuggestChip> {
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<SuggestChip>()
        val q = query.trim().lowercase()

        fun addIfNew(label: String, value: String) {
            val cleanVal = value.trim()
            if (cleanVal.isEmpty()) return
            val key = cleanVal.lowercase()
            if (q.isNotEmpty() && !key.contains(q) && !label.lowercase().contains(q)) return
            if (seen.add(key)) out.add(SuggestChip(label, cleanVal))
        }

        liveHistory.forEach { h -> addIfNew(h.trim(), h.trim()) }
        computedMath.forEach { c -> addIfNew(c.label, c.value) }
        presetsFor(field).forEach { p -> addIfNew(p, p) }
        return out.take(maxItems.coerceAtLeast(1))
    }

    // UPI suffix completion: "mecherishop" + "@oksbi" -> "mecherishop@oksbi"
    fun applyUpiHandle(current: String, handle: String): String {
        val base = current.trim().substringBefore("@")
        return if (base.isBlank()) handle else "$base$handle"
    }

    // Live computed math suggestions for Selling Price from Cost Price (+15%, +20%, +25%, +30%).
    fun sellPriceFromCostChips(costRs: Double): List<SuggestChip> {
        if (costRs <= 0.0) return listOf(SuggestChip("₹20", "20"), SuggestChip("₹40", "40"), SuggestChip("₹60", "60"), SuggestChip("₹100", "100"))
        return listOf(15, 20, 25, 30).map { pct ->
            val v = (costRs * (1.0 + pct / 100.0)).roundToInt().coerceAtLeast(1)
            SuggestChip("+${pct}% (₹$v)", "$v")
        }
    }

    // Live computed math suggestions for Cost Price from Selling Price (-15%, -20%, -25%).
    fun costFromSellChips(sellRs: Double): List<SuggestChip> {
        if (sellRs <= 0.0) return listOf(SuggestChip("₹15", "15"), SuggestChip("₹30", "30"), SuggestChip("₹50", "50"))
        return listOf(15, 20, 25).map { pct ->
            val v = (sellRs * (1.0 - pct / 100.0)).roundToInt().coerceAtLeast(1)
            SuggestChip("Auto -${pct}% (₹$v)", "$v")
        }
    }

    // Live computed math suggestions for Bulk Price from Selling Price (-5%, -10%, -15%).
    fun bulkPriceFromSellChips(sellRs: Double): List<SuggestChip> {
        if (sellRs <= 0.0) return emptyList()
        return listOf(5, 10, 15).map { pct ->
            val v = (sellRs * (1.0 - pct / 100.0)).roundToInt().coerceAtLeast(1)
            SuggestChip("-${pct}% (₹$v)", "$v")
        }
    }
}

object PillSliderMath {
    val TEN_STOPS = listOf(10, 20, 30, 40, 50, 60, 70, 80, 90, 100)

    // Snaps to nearest 10% stop when within +/- 2% (0.02f) detent window.
    fun snapFractionToTenStop(rawFraction: Float, tolerance: Float = 0.02f): Pair<Float, Int?> {
        val f = rawFraction.coerceIn(0f, 1f)
        val pct = f * 100f
        for (stop in TEN_STOPS) {
            if (abs(pct - stop.toFloat()) <= tolerance * 100f) {
                return (stop / 100f) to stop
            }
        }
        return f to null
    }

    fun fractionToValue(fraction: Float, minVal: Double, maxVal: Double, step: Double = 1.0): Double {
        if (maxVal <= minVal) return minVal
        val raw = minVal + fraction.coerceIn(0f, 1f) * (maxVal - minVal)
        val snapped = if (step > 0.0) (raw / step).roundToLong() * step else raw
        return snapped.coerceIn(minVal, maxVal)
    }

    fun valueToFraction(value: Double, minVal: Double, maxVal: Double): Float {
        if (maxVal <= minVal) return 0f
        return ((value - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
    }

    // Linked Cash <-> UPI balance split (in paise).
    fun splitCashUpiPaise(totalPaise: Long, cashPercent: Int): Pair<Long, Long> {
        val tot = totalPaise.coerceAtLeast(0L)
        val pct = cashPercent.coerceIn(0, 100)
        val cash = ((tot * pct) + 50L) / 100L
        return cash to (tot - cash).coerceAtLeast(0L)
    }

    // Infinite horizontal ruler delta with fling step-cap (prevents accidental 10,000x corruption).
    fun applyInfiniteRulerDelta(
        current: Double,
        dragPx: Float,
        pxPerStep: Float,
        stepValue: Double,
        maxStepsPerTick: Int = 5,
        minVal: Double = 0.0
    ): Double {
        if (pxPerStep <= 0f || stepValue <= 0.0) return current
        val steps = (dragPx / pxPerStep).roundToInt().coerceIn(-maxStepsPerTick, maxStepsPerTick)
        return (current + steps * stepValue).coerceAtLeast(minVal)
    }

    fun formatCleanDecimal(value: Double): String {
        val rounded = (value * 100.0).roundToLong()
        return if (rounded % 100L == 0L) "${rounded / 100L}"
        else String.format(java.util.Locale.US, "%.2f", rounded / 100.0).trimEnd('0').trimEnd('.')
    }
}
