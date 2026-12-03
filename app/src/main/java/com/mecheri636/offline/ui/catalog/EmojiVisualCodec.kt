package com.mecheri636.offline.ui.catalog

import androidx.compose.ui.graphics.Color
import kotlin.math.roundToLong

object EmojiVisualCodec {
    data class TierState(val pct: Int, val isAvail: Boolean)
    data class ParsedTiers(val variety: String, val aAvail: Boolean, val b: TierState, val c: TierState, val d: TierState, val bulk2MinKg: Double, val bulk2Pct: Int)
    data class TierUi(val key: String, val icon: String, val bulk1Icon: String, val bulk2Icon: String, val color: Color, val taName: String, val enName: String)

    val TIER_A = TierUi("A", "🟢1", "🟩1📦", "🟩1🚚", Color(0xFF2E7D32), "முதல் தரம்", "No.1 Fresh")
    val TIER_B = TierUi("B", "🟡2", "🟨2📦", "🟨2🚚", Color(0xFFF9A825), "இரண்டாம் தரம்", "No.2 Regular")
    val TIER_C = TierUi("C", "🟠3", "🟧3📦", "🟧3🚚", Color(0xFFEF6C00), "மூன்றாம் தரம்", "No.3 Offer")
    val TIER_D = TierUi("D", "🟤4", "🟫4📦", "🟫4🚚", Color(0xFF5D4037), "நான்காம் தரம்", "No.4 Clearance")
    val ALL_TIERS = listOf(TIER_A, TIER_B, TIER_C, TIER_D)

    fun uiFor(key: String): TierUi = ALL_TIERS.firstOrNull { it.key == key } ?: TIER_A

    fun decode(tag: String): ParsedTiers {
        val tokens = tag.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        val reserved = setOf("A", "B", "C", "D", "S2")
        val variety = tokens.firstOrNull { it.substringBefore(":") !in reserved } ?: ""
        val map = tokens.filter { ":" in it }.associate { it.substringBefore(":") to it.substringAfter(":") }
        val aAvail = map["A"] != "0"
        fun parseT(k: String): TierState {
            val raw = map[k] ?: return TierState(0, false)
            val sp = raw.split(":")
            val pct = (sp.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 100)
            val av = if (sp.size >= 2) sp[1] != "0" && sp[1] != "0.0" && sp[1].isNotBlank() else pct > 0
            return TierState(pct, av)
        }
        val s2 = map["S2"]?.split(":")
        return ParsedTiers(variety, aAvail, parseT("B"), parseT("C"), parseT("D"), s2?.getOrNull(0)?.toDoubleOrNull() ?: 0.0, (s2?.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 100))
    }

    fun encode(variety: String, aAvail: Boolean, b: TierState, c: TierState, d: TierState, s2MinKg: Double, s2Pct: Int): String {
        val out = mutableListOf<String>()
        if (variety.isNotBlank()) out += variety.trim().replace("|", " ").replace(":", " ")
        if (!aAvail) out += "A:0"
        if (b.isAvail || b.pct > 0) out += "B:${b.pct}:${if (b.isAvail) 1 else 0}"
        if (c.isAvail || c.pct > 0) out += "C:${c.pct}:${if (c.isAvail) 1 else 0}"
        if (d.isAvail || d.pct > 0) out += "D:${d.pct}:${if (d.isAvail) 1 else 0}"
        if (s2MinKg > 0.0 && s2Pct > 0) out += "S2:${String.format(java.util.Locale.US, "%.2f", s2MinKg)}:${s2Pct}"
        return out.joinToString("|")
    }

    fun isTierAvail(pt: ParsedTiers, key: String): Boolean = when (key) { "A" -> pt.aAvail; "B" -> pt.b.isAvail; "C" -> pt.c.isAvail; "D" -> pt.d.isAvail; else -> pt.aAvail }
    fun tierDiscPct(pt: ParsedTiers, key: String): Int = when (key) { "B" -> pt.b.pct; "C" -> pt.c.pct; "D" -> pt.d.pct; else -> 0 }
    fun firstAvailKey(pt: ParsedTiers): String = listOf("A", "B", "C", "D").firstOrNull { isTierAvail(pt, it) } ?: "A"

    fun unitPriceWithBulkPaise(basePaise: Long, pt: ParsedTiers, key: String, qtyMilli: Long, bulk1MinMilli: Long, bulk1Paise: Long): Pair<Long, String> {
        val afterTier = (basePaise * (100L - tierDiscPct(pt, key))) / 100L
        val s2MinM = (pt.bulk2MinKg * 1000.0).roundToLong()
        if (s2MinM > 0L && pt.bulk2Pct > 0 && qtyMilli >= s2MinM) return ((afterTier * (100L - pt.bulk2Pct)) / 100L) to uiFor(key).bulk2Icon
        if (bulk1MinMilli > 0L && bulk1Paise in 1L until basePaise && qtyMilli >= bulk1MinMilli) return ((afterTier * bulk1Paise) / basePaise) to uiFor(key).bulk1Icon
        return afterTier to uiFor(key).icon
    }
}
