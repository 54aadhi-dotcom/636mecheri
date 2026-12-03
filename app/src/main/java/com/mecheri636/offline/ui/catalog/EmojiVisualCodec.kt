package com.mecheri636.offline.ui.catalog

import androidx.compose.ui.graphics.Color
import kotlin.math.roundToLong

object EmojiVisualCodec {
    data class TierState(val pct: Int, val isAvail: Boolean, val stockMilli: Long = 0L)
    data class ParsedTiers(
        val variety: String,
        val aAvail: Boolean,
        val b: TierState,
        val c: TierState,
        val d: TierState,
        val bulk2MinKg: Double,
        val bulk2Pct: Int,
        val aStockMilli: Long = 0L,
        val hasTrackedTierStock: Boolean = false
    )
    data class TierUi(val key: String, val icon: String, val bulk1Icon: String, val bulk2Icon: String, val color: Color, val taName: String, val enName: String)

    val TIER_A = TierUi("A", "🟢1", "🟩1📦", "🟩1🚚", Color(0xFF2E7D32), "முதல் தரம்", "No.1 Fresh")
    val TIER_B = TierUi("B", "🟡2", "🟨2📦", "🟨2🚚", Color(0xFFF9A825), "இரண்டாம் தரம்", "No.2 Regular")
    val TIER_C = TierUi("C", "🟠3", "🟧3📦", "🟧3🚚", Color(0xFFEF6C00), "மூன்றாம் தரம்", "No.3 Offer")
    val TIER_D = TierUi("D", "🟤4", "🟫4📦", "🟫4🚚", Color(0xFF5D4037), "நான்காம் தரம்", "No.4 Clearance")
    val ALL_TIERS = listOf(TIER_A, TIER_B, TIER_C, TIER_D)

    fun uiFor(key: String): TierUi = ALL_TIERS.firstOrNull { it.key == key } ?: TIER_A

    fun fmtKgCompact(milli: Long): String {
        val safe = milli.coerceAtLeast(0L)
        if (safe == 0L) return "0"
        return if (safe % 1000L == 0L) "${safe / 1000L}"
        else String.format(java.util.Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
    }

    fun decode(tag: String, fallbackTotalMilli: Long = 0L): ParsedTiers {
        val tokens = tag.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        val reserved = setOf("A", "B", "C", "D", "S2")
        val variety = tokens.firstOrNull { it.substringBefore(":") !in reserved } ?: ""
        val map = tokens.filter { ":" in it }.associate { it.substringBefore(":") to it.substringAfter(":") }
        var tracked = false
        val aRaw = map["A"]
        val aParts = aRaw?.split(":").orEmpty()
        val aAvail: Boolean
        val aStock: Long
        if (aParts.size >= 2) {
            tracked = true
            aStock = ((aParts[1].toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong().coerceAtLeast(0L)
            aAvail = aParts[0] != "0" && aStock > 0L
        } else {
            aAvail = aRaw != "0"
            aStock = 0L
        }
        fun parseT(k: String): TierState {
            val raw = map[k] ?: return TierState(0, false, 0L)
            val sp = raw.split(":")
            val pct = (sp.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 100)
            return if (sp.size >= 3) {
                tracked = true
                val stk = ((sp[2].toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong().coerceAtLeast(0L)
                TierState(pct, sp[1] != "0" && stk > 0L, stk)
            } else {
                val av = if (sp.size >= 2) sp[1] != "0" && sp[1] != "0.0" && sp[1].isNotBlank() else pct > 0
                TierState(pct, av, 0L)
            }
        }
        val b = parseT("B"); val c = parseT("C"); val d = parseT("D")
        val s2 = map["S2"]?.split(":")
        val resolvedAStock = if (tracked) aStock else fallbackTotalMilli.coerceAtLeast(0L)
        return ParsedTiers(variety, aAvail, b, c, d, s2?.getOrNull(0)?.toDoubleOrNull() ?: 0.0, (s2?.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 100), resolvedAStock, tracked)
    }

    fun encode(variety: String, aAvail: Boolean, b: TierState, c: TierState, d: TierState, s2MinKg: Double, s2Pct: Int): String =
        encodeWithStock(variety, aAvail, 0L, b, c, d, s2MinKg, s2Pct, false)

    fun encodeWithStock(
        variety: String, aAvail: Boolean, aStockMilli: Long,
        b: TierState, c: TierState, d: TierState,
        s2MinKg: Double, s2Pct: Int, tracked: Boolean = true
    ): String {
        val out = mutableListOf<String>()
        if (variety.isNotBlank()) out += variety.trim().replace("|", " ").replace(":", " ").take(20)
        if (tracked) {
            val aOn = aAvail && aStockMilli > 0L
            out += "A:${if (aOn) 1 else 0}:${fmtKgCompact(aStockMilli)}"
            fun addT(k: String, t: TierState) {
                val on = t.isAvail && t.stockMilli > 0L
                if (on || t.pct > 0 || t.stockMilli > 0L) out += "$k:${t.pct}:${if (on) 1 else 0}:${fmtKgCompact(t.stockMilli)}"
            }
            addT("B", b); addT("C", c); addT("D", d)
        } else {
            if (!aAvail) out += "A:0"
            if (b.isAvail || b.pct > 0) out += "B:${b.pct}:${if (b.isAvail) 1 else 0}"
            if (c.isAvail || c.pct > 0) out += "C:${c.pct}:${if (c.isAvail) 1 else 0}"
            if (d.isAvail || d.pct > 0) out += "D:${d.pct}:${if (d.isAvail) 1 else 0}"
        }
        if (s2MinKg > 0.0 && s2Pct > 0) out += "S2:${fmtKgCompact((s2MinKg * 1000.0).roundToLong())}:${s2Pct}"
        return out.joinToString("|")
    }

    fun encodeParsed(pt: ParsedTiers): String =
        encodeWithStock(pt.variety, pt.aAvail, pt.aStockMilli, pt.b, pt.c, pt.d, pt.bulk2MinKg, pt.bulk2Pct, pt.hasTrackedTierStock)

    fun isTierAvail(pt: ParsedTiers, key: String): Boolean = when (key) {
        "A" -> pt.aAvail && (!pt.hasTrackedTierStock || pt.aStockMilli > 0L)
        "B" -> pt.b.isAvail && (!pt.hasTrackedTierStock || pt.b.stockMilli > 0L)
        "C" -> pt.c.isAvail && (!pt.hasTrackedTierStock || pt.c.stockMilli > 0L)
        "D" -> pt.d.isAvail && (!pt.hasTrackedTierStock || pt.d.stockMilli > 0L)
        else -> pt.aAvail
    }

    fun anyTierAvail(pt: ParsedTiers): Boolean = listOf("A", "B", "C", "D").any { isTierAvail(pt, it) }
    fun tierDiscPct(pt: ParsedTiers, key: String): Int = when (key) { "B" -> pt.b.pct; "C" -> pt.c.pct; "D" -> pt.d.pct; else -> 0 }
    fun tierStockMilli(pt: ParsedTiers, key: String, fallbackTotalMilli: Long = 0L): Long =
        if (!pt.hasTrackedTierStock) fallbackTotalMilli.coerceAtLeast(0L)
        else when (key) { "A" -> pt.aStockMilli; "B" -> pt.b.stockMilli; "C" -> pt.c.stockMilli; "D" -> pt.d.stockMilli; else -> pt.aStockMilli }.coerceAtLeast(0L)

    fun totalTierStockMilli(pt: ParsedTiers): Long =
        (pt.aStockMilli + pt.b.stockMilli + pt.c.stockMilli + pt.d.stockMilli).coerceAtLeast(0L)

    fun firstAvailKey(pt: ParsedTiers): String = listOf("A", "B", "C", "D").firstOrNull { isTierAvail(pt, it) } ?: "A"

    fun deductTierStock(pt: ParsedTiers, key: String, soldMilli: Long): ParsedTiers {
        if (soldMilli <= 0L) return pt
        val base = if (pt.hasTrackedTierStock) pt else pt.copy(hasTrackedTierStock = true)
        return when (key) {
            "B" -> { val n = (base.b.stockMilli - soldMilli).coerceAtLeast(0L); base.copy(b = base.b.copy(stockMilli = n, isAvail = n > 0L)) }
            "C" -> { val n = (base.c.stockMilli - soldMilli).coerceAtLeast(0L); base.copy(c = base.c.copy(stockMilli = n, isAvail = n > 0L)) }
            "D" -> { val n = (base.d.stockMilli - soldMilli).coerceAtLeast(0L); base.copy(d = base.d.copy(stockMilli = n, isAvail = n > 0L)) }
            else -> { val n = (base.aStockMilli - soldMilli).coerceAtLeast(0L); base.copy(aStockMilli = n, aAvail = n > 0L) }
        }
    }

    fun addTierStock(pt: ParsedTiers, key: String, addMilli: Long): ParsedTiers {
        if (addMilli <= 0L) return pt
        val base = if (pt.hasTrackedTierStock) pt else pt.copy(hasTrackedTierStock = true)
        return when (key) {
            "B" -> { val n = base.b.stockMilli + addMilli; base.copy(b = base.b.copy(stockMilli = n, isAvail = n > 0L)) }
            "C" -> { val n = base.c.stockMilli + addMilli; base.copy(c = base.c.copy(stockMilli = n, isAvail = n > 0L)) }
            "D" -> { val n = base.d.stockMilli + addMilli; base.copy(d = base.d.copy(stockMilli = n, isAvail = n > 0L)) }
            else -> { val n = base.aStockMilli + addMilli; base.copy(aStockMilli = n, aAvail = n > 0L) }
        }
    }

    fun moveTierStock(pt: ParsedTiers, fromKey: String, toKey: String, reqMilli: Long): Pair<ParsedTiers, Long> {
        if (fromKey == toKey || reqMilli <= 0L) return pt to 0L
        val base = if (pt.hasTrackedTierStock) pt else pt.copy(hasTrackedTierStock = true)
        val avail = tierStockMilli(base, fromKey)
        val moved = reqMilli.coerceAtMost(avail)
        if (moved <= 0L) return base to 0L
        val afterOut = deductTierStock(base, fromKey, moved)
        val finalPt = if (toKey == "WASTE") afterOut else addTierStock(afterOut, toKey, moved)
        return finalPt to moved
    }

    fun extractTierKeyFromSnapshot(snapshot: String): String = when {
        "[T:B" in snapshot || "[Gr B" in snapshot -> "B"
        "[T:C" in snapshot || "[Gr C" in snapshot -> "C"
        "[T:D" in snapshot || "[Gr D" in snapshot -> "D"
        else -> "A"
    }

    fun unitPriceWithBulkPaise(basePaise: Long, pt: ParsedTiers, key: String, qtyMilli: Long, bulk1MinMilli: Long, bulk1Paise: Long): Pair<Long, String> {
        val afterTier = (basePaise * (100L - tierDiscPct(pt, key))) / 100L
        val s2MinM = (pt.bulk2MinKg * 1000.0).roundToLong()
        if (s2MinM > 0L && pt.bulk2Pct > 0 && qtyMilli >= s2MinM) return ((afterTier * (100L - pt.bulk2Pct)) / 100L) to uiFor(key).bulk2Icon
        if (bulk1MinMilli > 0L && bulk1Paise in 1L until basePaise && qtyMilli >= bulk1MinMilli) return ((afterTier * bulk1Paise) / basePaise) to uiFor(key).bulk1Icon
        return afterTier to uiFor(key).icon
    }
}
