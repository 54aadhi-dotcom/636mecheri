package com.mecheri636.offline.ui.catalog

import androidx.compose.ui.graphics.Color
import com.mecheri636.offline.domain.UniversalConverterEngine
import kotlin.math.abs
import kotlin.math.roundToLong

object EmojiVisualCodec {

    val SLOT_KEYS: List<String> = listOf("A", "B", "C", "D", "E", "F", "G", "H", "I", "J")

    data class TierState(val pct: Int, val isAvail: Boolean, val stockMilli: Long = 0L)

    data class SlotSpec(
        val key: String,
        val isAvail: Boolean = true,
        val packUnit: String = "",
        val directPaise: Long = 0L,
        val signedBps: Long = 0L,
        val stockMilli: Long = 0L,
        val label: String = ""
    )

    data class ParsedTiers(
        val variety: String,
        val aAvail: Boolean,
        val b: TierState,
        val c: TierState,
        val d: TierState,
        val bulk2MinKg: Double,
        val bulk2Pct: Int,
        val aStockMilli: Long = 0L,
        val hasTrackedTierStock: Boolean = false,
        val slots: Map<String, SlotSpec> = emptyMap(),
        val isV2: Boolean = false
    )

    data class TierUi(
        val key: String,
        val icon: String,
        val bulk1Icon: String,
        val bulk2Icon: String,
        val color: Color,
        val taName: String,
        val enName: String
    )

    val TIER_A = TierUi("A", "🟢1", "🟩1📦", "🟩1🚚", Color(0xFF2E7D32), "முதல் தரம்", "No.1 Fresh")
    val TIER_B = TierUi("B", "🟡2", "🟨2📦", "🟨2🚚", Color(0xFFF9A825), "இரண்டாம் தரம்", "No.2 Regular")
    val TIER_C = TierUi("C", "🟠3", "🟧3📦", "🟧3🚚", Color(0xFFEF6C00), "மூன்றாம் தரம்", "No.3 Offer")
    val TIER_D = TierUi("D", "🟤4", "🟫4📦", "🟫4🚚", Color(0xFF5D4037), "நான்காம் தரம்", "No.4 Clearance")
    val TIER_E = TierUi("E", "🔵5", "🟦5📦", "🟦5🚚", Color(0xFF1565C0), "வகை 5", "Option 5")
    val TIER_F = TierUi("F", "🟣6", "🟪6📦", "🟪6🚚", Color(0xFF6A1B9A), "வகை 6", "Option 6")
    val TIER_G = TierUi("G", "🔴7", "🟥7📦", "🟥7🚚", Color(0xFFC62828), "வகை 7", "Option 7")
    val TIER_H = TierUi("H", "🩵8", "🟦8📦", "🟦8🚚", Color(0xFF00838F), "வகை 8", "Option 8")
    val TIER_I = TierUi("I", "🩷9", "🟪9📦", "🟪9🚚", Color(0xFFAD1457), "வகை 9", "Option 9")
    val TIER_J = TierUi("J", "⚪10", "⬜10📦", "⬜10🚚", Color(0xFF455A64), "வகை 10", "Option 10")

    // Kept at 4 items for existing 4-tier UI callers; use ALL_SLOTS_10 for full 10-slot flows
    val ALL_TIERS: List<TierUi> = listOf(TIER_A, TIER_B, TIER_C, TIER_D)
    val ALL_SLOTS_10: List<TierUi> = listOf(
        TIER_A, TIER_B, TIER_C, TIER_D, TIER_E, TIER_F, TIER_G, TIER_H, TIER_I, TIER_J
    )

    fun uiFor(key: String): TierUi = ALL_SLOTS_10.firstOrNull { it.key == key.uppercase() } ?: TIER_A

    fun slotIndexOf(key: String): Int = SLOT_KEYS.indexOf(key.uppercase()).coerceAtLeast(0)

    fun slotKeyForIndex(index: Int): String = SLOT_KEYS.getOrElse(index.coerceIn(0, SLOT_KEYS.lastIndex)) { "A" }

    fun fmtKgCompact(milli: Long): String {
        val safe = milli.coerceAtLeast(0L)
        if (safe == 0L) return "0"
        return if (safe % 1000L == 0L) "${safe / 1000L}"
        else String.format(java.util.Locale.US, "%.3f", safe / 1000.0).trimEnd('0').trimEnd('.')
    }

    private fun cleanTokenText(raw: String, maxLen: Int): String = raw
        .trim()
        .replace("|", " ")
        .replace(":", " ")
        .replace("=", " ")
        .replace(",", " ")
        .replace(";", " ")
        .replace("~", " ")
        .replace("^", " ")
        .filter { it >= ' ' && it != '\u007F' }
        .take(maxLen)

    private fun bpsToLegacyDiscPct(signedBps: Long): Int =
        if (signedBps < 0L) ((-signedBps + 50L) / 100L).toInt().coerceIn(0, 100) else 0

    fun decode(tag: String, fallbackTotalMilli: Long = 0L): ParsedTiers {
        val trimmed = tag.trim()
        if (trimmed.startsWith("V2|")) {
            return decodeV2(trimmed, fallbackTotalMilli)
        }
        return decodeV1(trimmed, fallbackTotalMilli)
    }

    private fun decodeV2(tag: String, fallbackTotalMilli: Long): ParsedTiers {
        val tokens = tag.removePrefix("V2|").split("|").map { it.trim() }.filter { it.isNotEmpty() }
        var variety = ""
        var tracked = false
        var s2MinKg = 0.0
        var s2Pct = 0
        val slots = LinkedHashMap<String, SlotSpec>()

        for (tok in tokens) {
            if ("=" !in tok) continue
            val k = tok.substringBefore("=").trim().uppercase()
            val v = tok.substringAfter("=")
            when {
                k == "V" -> variety = v.trim()
                k == "T" -> tracked = v.trim() == "1"
                k == "S2" -> {
                    val p = v.split(":")
                    s2MinKg = p.getOrNull(0)?.toDoubleOrNull() ?: 0.0
                    s2Pct = (p.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 100)
                }
                k in SLOT_KEYS -> {
                    val p = v.split(":")
                    val availFlag = p.getOrNull(0) != "0"
                    val packUnit = p.getOrNull(1)?.trim().orEmpty()
                    val directPaise = (p.getOrNull(2)?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    val signedBps = (p.getOrNull(3)?.toLongOrNull() ?: 0L).coerceIn(-10_000L, 500_000L)
                    val stockStr = p.getOrNull(4).orEmpty()
                    val stockMilli = ((stockStr.toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong().coerceAtLeast(0L)
                    if (stockMilli > 0L) tracked = true
                    val label = p.getOrNull(5)?.trim().orEmpty()
                    slots[k] = SlotSpec(
                        key = k,
                        isAvail = availFlag,
                        packUnit = packUnit,
                        directPaise = directPaise,
                        signedBps = signedBps,
                        stockMilli = stockMilli,
                        label = label
                    )
                }
            }
        }

        val slotA = slots["A"]
        val resolvedAStock = if (tracked) (slotA?.stockMilli ?: 0L) else fallbackTotalMilli.coerceAtLeast(0L)
        val aAvail = if (slotA != null) (slotA.isAvail && (!tracked || slotA.stockMilli > 0L)) else slots.isEmpty()

        fun legacyTier(k: String): TierState {
            val s = slots[k] ?: return TierState(0, false, 0L)
            val live = s.isAvail && (!tracked || s.stockMilli > 0L)
            return TierState(bpsToLegacyDiscPct(s.signedBps), live, s.stockMilli)
        }

        return ParsedTiers(
            variety = variety,
            aAvail = aAvail,
            b = legacyTier("B"),
            c = legacyTier("C"),
            d = legacyTier("D"),
            bulk2MinKg = s2MinKg,
            bulk2Pct = s2Pct,
            aStockMilli = resolvedAStock,
            hasTrackedTierStock = tracked,
            slots = slots,
            isV2 = true
        )
    }

    private fun decodeV1(tag: String, fallbackTotalMilli: Long): ParsedTiers {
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
        val synthSlots = LinkedHashMap<String, SlotSpec>()
        synthSlots["A"] = SlotSpec("A", aAvail, "", 0L, 0L, resolvedAStock, variety)
        if (b.isAvail || b.pct > 0 || b.stockMilli > 0L) synthSlots["B"] = SlotSpec("B", b.isAvail, "", 0L, -(b.pct * 100L), b.stockMilli, "")
        if (c.isAvail || c.pct > 0 || c.stockMilli > 0L) synthSlots["C"] = SlotSpec("C", c.isAvail, "", 0L, -(c.pct * 100L), c.stockMilli, "")
        if (d.isAvail || d.pct > 0 || d.stockMilli > 0L) synthSlots["D"] = SlotSpec("D", d.isAvail, "", 0L, -(d.pct * 100L), d.stockMilli, "")
        return ParsedTiers(
            variety = variety,
            aAvail = aAvail,
            b = b,
            c = c,
            d = d,
            bulk2MinKg = s2?.getOrNull(0)?.toDoubleOrNull() ?: 0.0,
            bulk2Pct = (s2?.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 100),
            aStockMilli = resolvedAStock,
            hasTrackedTierStock = tracked,
            slots = synthSlots,
            isV2 = false
        )
    }

    fun encodeV2(
        variety: String,
        slots: List<SlotSpec>,
        s2MinKg: Double = 0.0,
        s2Pct: Int = 0,
        tracked: Boolean = false
    ): String {
        val out = mutableListOf("V2")
        val cleanVar = cleanTokenText(variety, 24)
        if (cleanVar.isNotEmpty()) out += "V=$cleanVar"
        if (tracked) out += "T=1"
        val ordered = slots
            .filter { it.key.uppercase() in SLOT_KEYS }
            .associateBy { it.key.uppercase() }
        for (k in SLOT_KEYS) {
            val s = ordered[k] ?: continue
            val on = if (tracked) (s.isAvail && s.stockMilli > 0L) else s.isAvail
            val u = cleanTokenText(s.packUnit, 10)
            val dp = s.directPaise.coerceAtLeast(0L)
            val bps = s.signedBps.coerceIn(-10_000L, 500_000L)
            val stk = if (s.stockMilli > 0L) fmtKgCompact(s.stockMilli) else "0"
            val lbl = cleanTokenText(s.label, 18)
            out += "$k=${if (on) 1 else 0}:$u:$dp:$bps:$stk:$lbl"
        }
        if (s2MinKg > 0.0 && s2Pct > 0) {
            out += "S2=${fmtKgCompact((s2MinKg * 1000.0).roundToLong())}:${s2Pct.coerceIn(0, 100)}"
        }
        return out.joinToString("|")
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
        if (pt.isV2) encodeV2(pt.variety, SLOT_KEYS.mapNotNull { pt.slots[it] }, pt.bulk2MinKg, pt.bulk2Pct, pt.hasTrackedTierStock)
        else encodeWithStock(pt.variety, pt.aAvail, pt.aStockMilli, pt.b, pt.c, pt.d, pt.bulk2MinKg, pt.bulk2Pct, pt.hasTrackedTierStock)

    fun activeSlotKeys(pt: ParsedTiers): List<String> =
        if (pt.isV2) SLOT_KEYS.filter { it in pt.slots } else listOf("A", "B", "C", "D")

    fun isTierAvail(pt: ParsedTiers, key: String): Boolean {
        val k = key.uppercase()
        if (pt.isV2) {
            val s = pt.slots[k] ?: return false
            return s.isAvail && (!pt.hasTrackedTierStock || s.stockMilli > 0L)
        }
        return when (k) {
            "A" -> pt.aAvail && (!pt.hasTrackedTierStock || pt.aStockMilli > 0L)
            "B" -> pt.b.isAvail && (!pt.hasTrackedTierStock || pt.b.stockMilli > 0L)
            "C" -> pt.c.isAvail && (!pt.hasTrackedTierStock || pt.c.stockMilli > 0L)
            "D" -> pt.d.isAvail && (!pt.hasTrackedTierStock || pt.d.stockMilli > 0L)
            else -> false
        }
    }

    fun anyTierAvail(pt: ParsedTiers): Boolean = activeSlotKeys(pt).any { isTierAvail(pt, it) }

    fun tierDiscPct(pt: ParsedTiers, key: String): Int {
        val k = key.uppercase()
        if (pt.isV2) {
            val s = pt.slots[k] ?: return 0
            return bpsToLegacyDiscPct(s.signedBps)
        }
        return when (k) { "B" -> pt.b.pct; "C" -> pt.c.pct; "D" -> pt.d.pct; else -> 0 }
    }

    fun slotSignedBps(pt: ParsedTiers, key: String, basePaise: Long = 0L): Long {
        val k = key.uppercase()
        val s = pt.slots[k]
        if (s != null) {
            if (s.signedBps != 0L) return s.signedBps
            if (basePaise > 0L && s.directPaise > 0L) {
                return UniversalConverterEngine.priceToSignedBps(basePaise, s.directPaise)
            }
            return 0L
        }
        return -(tierDiscPct(pt, k) * 100L)
    }

    fun slotUnitFor(pt: ParsedTiers, key: String, defaultUnit: String): String =
        pt.slots[key.uppercase()]?.packUnit?.ifBlank { defaultUnit } ?: defaultUnit

    fun slotLabelFor(pt: ParsedTiers, key: String): String =
        pt.slots[key.uppercase()]?.label.orEmpty()

    fun slotBasePricePaise(basePaise: Long, pt: ParsedTiers, key: String): Long {
        val k = key.uppercase()
        val s = pt.slots[k]
        if (s != null) {
            if (s.directPaise > 0L) return s.directPaise
            if (s.signedBps != 0L) return UniversalConverterEngine.signedBpsToPricePaise(basePaise, s.signedBps)
            return basePaise.coerceAtLeast(0L)
        }
        return (basePaise * (100L - tierDiscPct(pt, k))) / 100L
    }

    /**
     * Compares two slots fairly using UniversalConverterEngine:
     * - Same pack size (e.g. 100g @ ₹20 vs 100g @ ₹17) -> exact -15%, Save ₹3.
     * - Different pack sizes (e.g. 100g @ ₹17 vs 1kg @ ₹160) -> normalized per-kg (-5.88%, Save ₹10).
     */
    fun compareSlots(
        basePaise: Long,
        pt: ParsedTiers,
        refKey: String,
        targetKey: String,
        defaultUnit: String
    ): UniversalConverterEngine.CrossSizeComparison {
        val refPrice = slotBasePricePaise(basePaise, pt, refKey)
        val tgtPrice = slotBasePricePaise(basePaise, pt, targetKey)
        val refMilli = TamilNaduUnitEngine.packUnitToMilli(slotUnitFor(pt, refKey, defaultUnit))
        val tgtMilli = TamilNaduUnitEngine.packUnitToMilli(slotUnitFor(pt, targetKey, defaultUnit))
        return UniversalConverterEngine.compareCrossSizePacks(refPrice, refMilli, tgtPrice, tgtMilli)
    }

    fun tierStockMilli(pt: ParsedTiers, key: String, fallbackTotalMilli: Long = 0L): Long {
        val k = key.uppercase()
        if (!pt.hasTrackedTierStock) return fallbackTotalMilli.coerceAtLeast(0L)
        if (pt.isV2) return (pt.slots[k]?.stockMilli ?: 0L).coerceAtLeast(0L)
        return when (k) {
            "A" -> pt.aStockMilli
            "B" -> pt.b.stockMilli
            "C" -> pt.c.stockMilli
            "D" -> pt.d.stockMilli
            else -> 0L
        }.coerceAtLeast(0L)
    }

    fun hasMixedUnits(pt: ParsedTiers, defaultUnit: String): Boolean {
        if (!pt.isV2) return false
        val units = pt.slots.values
            .filter { it.isAvail || it.stockMilli > 0L }
            .map { it.packUnit.ifBlank { defaultUnit }.trim().lowercase() }
            .toSet()
        return units.size > 1
    }

    /**
     * Safe stock display when a single product mixes packs (50x100g) and loose (5 kg):
     * never adds 50 + 5 = 55!
     */
    fun mixedUnitStockSummary(pt: ParsedTiers, defaultUnit: String): String {
        if (!pt.isV2 || !pt.hasTrackedTierStock) return ""
        val parts = SLOT_KEYS.mapNotNull { k ->
            val s = pt.slots[k] ?: return@mapNotNull null
            if (s.stockMilli <= 0L) return@mapNotNull null
            val u = s.packUnit.ifBlank { defaultUnit }
            TamilNaduUnitEngine.formatQty(s.stockMilli, u)
        }
        return parts.joinToString(" • ")
    }

    fun totalTierStockMilli(pt: ParsedTiers): Long {
        if (pt.isV2) return pt.slots.values.sumOf { it.stockMilli.coerceAtLeast(0L) }
        return (pt.aStockMilli + pt.b.stockMilli + pt.c.stockMilli + pt.d.stockMilli).coerceAtLeast(0L)
    }

    fun firstAvailKey(pt: ParsedTiers): String =
        activeSlotKeys(pt).firstOrNull { isTierAvail(pt, it) } ?: "A"

    private fun updateSlotStock(pt: ParsedTiers, key: String, newStock: Long): ParsedTiers {
        val k = key.uppercase()
        val safe = newStock.coerceAtLeast(0L)
        val base = if (pt.hasTrackedTierStock) pt else pt.copy(hasTrackedTierStock = true)
        if (base.isV2) {
            val cur = base.slots[k] ?: SlotSpec(key = k)
            val nextSlots = LinkedHashMap(base.slots)
            nextSlots[k] = cur.copy(stockMilli = safe, isAvail = safe > 0L)
            val nextA = nextSlots["A"]
            fun toLegacy(tk: String): TierState {
                val s = nextSlots[tk] ?: return TierState(0, false, 0L)
                return TierState(bpsToLegacyDiscPct(s.signedBps), s.isAvail && s.stockMilli > 0L, s.stockMilli)
            }
            return base.copy(
                aAvail = nextA?.let { it.isAvail && it.stockMilli > 0L } ?: false,
                aStockMilli = nextA?.stockMilli ?: 0L,
                b = toLegacy("B"),
                c = toLegacy("C"),
                d = toLegacy("D"),
                slots = nextSlots
            )
        }
        return when (k) {
            "B" -> base.copy(b = base.b.copy(stockMilli = safe, isAvail = safe > 0L))
            "C" -> base.copy(c = base.c.copy(stockMilli = safe, isAvail = safe > 0L))
            "D" -> base.copy(d = base.d.copy(stockMilli = safe, isAvail = safe > 0L))
            else -> base.copy(aStockMilli = safe, aAvail = safe > 0L)
        }
    }

    fun deductTierStock(pt: ParsedTiers, key: String, soldMilli: Long): ParsedTiers {
        if (soldMilli <= 0L) return pt
        val cur = tierStockMilli(pt, key)
        return updateSlotStock(pt, key, (cur - soldMilli).coerceAtLeast(0L))
    }

    fun addTierStock(pt: ParsedTiers, key: String, addMilli: Long): ParsedTiers {
        if (addMilli <= 0L) return pt
        val cur = tierStockMilli(pt, key)
        return updateSlotStock(pt, key, cur + addMilli)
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

    fun extractTierKeyFromSnapshot(snapshot: String): String {
        for (k in SLOT_KEYS) {
            if ("[T:$k" in snapshot) return k
        }
        return when {
            "[Gr B" in snapshot -> "B"
            "[Gr C" in snapshot -> "C"
            "[Gr D" in snapshot -> "D"
            else -> "A"
        }
    }

    fun unitPriceWithBulkPaise(
        basePaise: Long,
        pt: ParsedTiers,
        key: String,
        qtyMilli: Long,
        bulk1MinMilli: Long,
        bulk1Paise: Long
    ): Pair<Long, String> {
        val k = key.uppercase()
        val afterTier = slotBasePricePaise(basePaise, pt, k)
        val s2MinM = (pt.bulk2MinKg * 1000.0).roundToLong()
        if (s2MinM > 0L && pt.bulk2Pct > 0 && qtyMilli >= s2MinM) {
            val p2 = UniversalConverterEngine.mulDivRoundHalfUp(afterTier, 100L - pt.bulk2Pct, 100L)
            return p2 to uiFor(k).bulk2Icon
        }
        // Isolate Bulk1 across mismatched pack units so e.g. a 1kg pack is never scaled by a 100g bulk ratio
        val slotU = pt.slots[k]?.packUnit.orEmpty().trim()
        val aU = pt.slots["A"]?.packUnit.orEmpty().trim()
        val packMismatch = pt.isV2 && k != "A" && slotU.isNotEmpty() && !slotU.equals(aU, ignoreCase = true)
        if (!packMismatch && bulk1MinMilli > 0L && bulk1Paise in 1L until basePaise && qtyMilli >= bulk1MinMilli) {
            val p1 = if (pt.isV2 && k == "A") bulk1Paise
            else UniversalConverterEngine.mulDivRoundHalfUp(afterTier, bulk1Paise, basePaise)
            return p1 to uiFor(k).bulk1Icon
        }
        return afterTier to uiFor(k).icon
    }
}
