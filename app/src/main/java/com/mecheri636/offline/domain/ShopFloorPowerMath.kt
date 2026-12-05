package com.mecheri636.offline.domain

import java.util.Locale

data class NoteCount(val denomRs: Int, val count: Int)
data class MandiReorderRow(val productId: Int, val name: String, val unit: String, val stockMilli: Long, val suggestedBuyMilli: Long)
data class LoyaltyProgress(val totalReceipts: Int, val stampsInCycle: Int, val rewardsEarned: Int, val stampsToNext: Int)

enum class ChangeCalcState { SHORTFALL, EXACT, CHANGE_DUE }

data class ChangeCalcResult(
    val state: ChangeCalcState,
    val deltaPaise: Long,
    val notes: List<NoteCount>,
    val remPaise: Long
)

object ShopFloorPowerMath {
    val INDIAN_DENOMS_RS = listOf(500, 200, 100, 50, 20, 10, 5, 2, 1)

    // 1. Exact Indian note/coin breakdown for cash change return (backward-compatible).
    fun computeChangeBreakdown(billPaise: Long, receivedPaise: Long): List<NoteCount> {
        var remRs = ((receivedPaise - billPaise).coerceAtLeast(0L) / 100L).toInt()
        if (remRs <= 0) return emptyList()
        val out = mutableListOf<NoteCount>()
        for (d in INDIAN_DENOMS_RS) {
            val c = remRs / d
            if (c > 0) {
                out.add(NoteCount(d, c))
                remRs -= c * d
            }
        }
        return out
    }

    fun formatChangeBreakdown(notes: List<NoteCount>): String =
        if (notes.isEmpty()) "Exact / மாற்றம் இல்லை"
        else notes.joinToString(" + ") { if (it.count == 1) "₹${it.denomRs}" else "₹${it.denomRs}×${it.count}" }

    // 3-state exact change evaluator: distinguishes Shortfall vs Exact vs Change + Paise remainder.
    fun evaluateChange(billPaise: Long, receivedPaise: Long): ChangeCalcResult {
        val delta = receivedPaise - billPaise
        return when {
            delta < 0L -> ChangeCalcResult(ChangeCalcState.SHORTFALL, delta, emptyList(), 0L)
            delta == 0L -> ChangeCalcResult(ChangeCalcState.EXACT, 0L, emptyList(), 0L)
            else -> ChangeCalcResult(
                state = ChangeCalcState.CHANGE_DUE,
                deltaPaise = delta,
                notes = computeChangeBreakdown(billPaise, receivedPaise),
                remPaise = delta % 100L
            )
        }
    }

    fun formatChangeResult(res: ChangeCalcResult): String = when (res.state) {
        ChangeCalcState.SHORTFALL ->
            "⚠ Short / நிலுவை: ₹${String.format(Locale.US, "%.2f", (-res.deltaPaise) / 100.0)}"
        ChangeCalcState.EXACT -> "✓ Exact / மாற்றம் இல்லை"
        ChangeCalcState.CHANGE_DUE -> {
            val nStr = if (res.notes.isEmpty()) "" else formatChangeBreakdown(res.notes)
            when {
                nStr.isNotEmpty() && res.remPaise > 0L -> "$nStr + ${res.remPaise}p"
                nStr.isNotEmpty() -> nStr
                else -> "${res.remPaise}p"
            }
        }
    }

    // 2. Note-Denomination Cash Drawer Counter (15-second Z-Report tally).
    fun computeDrawerTotalPaise(noteCounts: Map<Int, Int>, coinsRs: Int = 0): Long {
        var rs = coinsRs.coerceAtLeast(0).toLong()
        noteCounts.forEach { (denom, cnt) ->
            if (denom > 0 && cnt > 0) rs += denom.toLong() * cnt.toLong()
        }
        return rs * 100L
    }

    // 3. Morning Mandi Reorder Planner (low stock + demand score -> buy qty).
    fun buildMandiReorderList(
        items: List<com.mecheri636.offline.data.db.CatalogDisplayItem>,
        scores: Map<Int, Int>,
        maxItems: Int = 15
    ): List<MandiReorderRow> = items
        .filter { it.isEnabledInShop && (it.stockStatus == 0 || it.stockStatus == 2 || it.stockQtyMilli <= 3_000L) }
        .sortedByDescending { (scores[it.productId] ?: 0) * 10 + (if (it.stockStatus == 0) 50 else 20) }
        .take(maxItems)
        .map { it ->
            val target = if (it.unit == "kg") 10_000L else 20_000L
            val buy = (target - it.stockQtyMilli.coerceAtLeast(0L)).coerceAtLeast(if (it.unit == "kg") 2_000L else 5_000L)
            MandiReorderRow(it.productId, it.nameTa.ifBlank { it.nameEn }, it.unit, it.stockQtyMilli, buy)
        }

    // 4. Offline Paperless Loyalty Stamp Card (verified signed receipts, 10 stamps = 1 reward).
    fun computeLoyaltyProgress(verifiedReceiptCount: Int, cycleSize: Int = 10): LoyaltyProgress {
        val c = verifiedReceiptCount.coerceAtLeast(0)
        val cyc = cycleSize.coerceAtLeast(1)
        val rewards = c / cyc
        val inCycle = c % cyc
        return LoyaltyProgress(c, inCycle, rewards, cyc - inCycle)
    }

    // 5. Clamp UI Text Scale (80%..150%) & QR Brightness (10%..100%).
    fun clampQrBrightnessPct(pct: Int): Int = pct.coerceIn(10, 100)
    fun clampTextScalePct(pct: Int): Int = pct.coerceIn(80, 150)
}
