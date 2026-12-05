package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToLong

data class VoicePosLine(
    val productId: Int,
    val displayName: String,
    val unit: String,
    val tierKey: String,
    val qtyMilli: Long,
    val overridePaise: Long?,
    val estimatedPaise: Long
)

data class VoicePosParseResult(
    val lines: List<VoicePosLine>,
    val unmatchedTokens: List<String>
)

object OfflineVoicePosParser {
    private val PLU_RX = Regex("""^#?(\d+)(?:#([1-4a-dA-D]))?([*@])(\d+(?:\.\d+)?)([kKgGpP]?)$""")

    private val TAMIL_DIGITS = mapOf(
        '௦' to '0', '௧' to '1', '௨' to '2', '௩' to '3', '௪' to '4',
        '௫' to '5', '௬' to '6', '௭' to '7', '௮' to '8', '௯' to '9'
    )

    private val NUMBER_WORDS = mapOf(
        "kaal" to "0.25", "kal" to "0.25", "கால்" to "0.25", "quarter" to "0.25",
        "arai" to "0.5", "half" to "0.5", "அரை" to "0.5",
        "mukkaal" to "0.75", "mukkal" to "0.75", "முக்கால்" to "0.75",
        "onnarai" to "1.5", "ஒன்னரை" to "1.5", "ஒன்றரை" to "1.5",
        "oru" to "1", "one" to "1", "ஒரு" to "1", "ஒன்று" to "1",
        "rendu" to "2", "two" to "2", "ரெண்டு" to "2", "இரண்டு" to "2",
        "moonu" to "3", "three" to "3", "மூணு" to "3", "மூன்று" to "3",
        "naalu" to "4", "nalu" to "4", "four" to "4", "நாலு" to "4", "நான்கு" to "4",
        "anju" to "5", "five" to "5", "அஞ்சு" to "5", "ஐந்து" to "5",
        "aaru" to "6", "six" to "6", "ஆறு" to "6",
        "ezhu" to "7", "seven" to "7", "ஏழு" to "7",
        "ettu" to "8", "eight" to "8", "எட்டு" to "8",
        "pathu" to "10", "ten" to "10", "பத்து" to "10",
        "irupathu" to "20", "twenty" to "20", "இருபது" to "20",
        "aimbathu" to "50", "fifty" to "50", "ஐம்பது" to "50",
        "nooru" to "100", "hundred" to "100", "நூறு" to "100"
    )

    private val UNIT_KG = setOf("kg", "kgs", "kilo", "kilos", "கிலோ", "கி")
    private val UNIT_G = setOf("g", "gm", "gms", "gram", "grams", "கிராம்")
    private val UNIT_PC = setOf("pc", "pcs", "piece", "pieces", "no", "nos", "பீஸ்", "எண்ணிக்கை")
    private val UNIT_BN = setOf("bn", "bunch", "bunches", "kattu", "கட்டு")
    private val UNIT_DOZ = setOf("dozen", "doz", "டஜன்")
    private val UNIT_RS = setOf("rs", "inr", "rupee", "rupees", "rooba", "roobai", "ரூபாய்", "ரூபா", "ரூ")

    private val TANGLISH_ALIASES = mapOf(
        "thakkali" to "tomato", "takkali" to "tomato", "தக்காளி" to "tomato",
        "vengayam" to "onion", "venkayam" to "onion", "வெங்காயம்" to "onion",
        "chinnavengayam" to "small onion", "sambarvengayam" to "small onion",
        "urulai" to "potato", "urulakizhangu" to "potato", "உருளை" to "potato", "உருளைக்கிழங்கு" to "potato",
        "vendakkai" to "ladies finger", "வெண்டைக்காய்" to "ladies finger",
        "kathirikkai" to "brinjal", "kathiri" to "brinjal", "கத்திரிக்காய்" to "brinjal",
        "kothamalli" to "coriander", "கொத்தமல்லி" to "coriander",
        "karuveppilai" to "curry leaves", "கறிவேப்பிலை" to "curry leaves",
        "pachaimilagai" to "green chilli", "milagai" to "green chilli", "பச்சைமிளகாய்" to "green chilli",
        "inji" to "ginger", "இஞ்சி" to "ginger",
        "poondu" to "garlic", "பூண்டு" to "garlic",
        "murungakkai" to "drumstick", "முருங்கைக்காய்" to "drumstick",
        "keerai" to "spinach", "கீரை" to "spinach",
        "vazhaipazham" to "banana", "வாழைப்பழம்" to "banana",
        "elumichai" to "lemon", "எலுமிச்சை" to "lemon",
        "thengai" to "coconut", "தேங்காய்" to "coconut",
        "muttaikos" to "cabbage", "முட்டைகோஸ்" to "cabbage",
        "pudalangai" to "snake gourd", "புடலங்காய்" to "snake gourd",
        "sorakkai" to "bottle gourd", "சுரைக்காய்" to "bottle gourd",
        "pavakkai" to "bitter gourd", "பாகற்காய்" to "bitter gourd",
        "kovakkai" to "ivy gourd", "கோவக்காய்" to "ivy gourd",
        "mullangi" to "radish", "முள்ளங்கி" to "radish"
    )

    private enum class UnitKind { KG, G, PC, BN, DOZEN, RS, DEFAULT }
    private sealed class Tok {
        data class Qty(val amount: Double, val unit: UnitKind) : Tok()
        data class Word(val text: String) : Tok()
    }

    fun parse(rawInput: String, catalog: List<CatalogDisplayItem>): VoicePosParseResult {
        if (rawInput.isBlank() || catalog.isEmpty()) return VoicePosParseResult(emptyList(), emptyList())
        val lines = ArrayList<VoicePosLine>()
        val unmatched = ArrayList<String>()
        val catMap = catalog.associateBy { it.productId }

        val clauses = rawInput.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        clauses.forEach { clause ->
            val pluMatch = PLU_RX.matchEntire(clause.replace(" ", ""))
            if (pluMatch != null) {
                parsePlu(pluMatch, catMap)?.let { lines.add(it) } ?: unmatched.add(clause)
            } else {
                val (cLines, cMiss) = parseNaturalClause(clause, catalog)
                lines.addAll(cLines)
                unmatched.addAll(cMiss)
            }
        }
        return VoicePosParseResult(lines, unmatched)
    }

    private fun parsePlu(m: MatchResult, catMap: Map<Int, CatalogDisplayItem>): VoicePosLine? {
        val pid = m.groupValues[1].toIntOrNull() ?: return null
        val prod = catMap[pid] ?: return null
        val rawTier = m.groupValues[2].uppercase(Locale.US)
        val tierKey = when (rawTier) {
            "2", "B" -> "B"; "3", "C" -> "C"; "4", "D" -> "D"; else -> "A"
        }
        val op = m.groupValues[3]
        val num = m.groupValues[4].toDoubleOrNull() ?: return null
        val suffix = m.groupValues[5].lowercase(Locale.US)
        if (num <= 0.0) return null
        return if (op == "@") {
            buildLine(prod, tierKey, num, UnitKind.RS)
        } else {
            val uKind = when {
                suffix == "k" -> UnitKind.KG
                suffix == "g" -> UnitKind.G
                suffix == "p" -> UnitKind.PC
                prod.unit == "kg" && num >= 50.0 -> UnitKind.G
                prod.unit == "kg" -> UnitKind.KG
                else -> UnitKind.PC
            }
            buildLine(prod, tierKey, num, uKind)
        }
    }

    private fun normalizeText(raw: String): List<String> {
        val sb = StringBuilder(raw.length + 16)
        raw.forEach { ch ->
            when {
                ch in TAMIL_DIGITS -> sb.append(TAMIL_DIGITS[ch])
                ch == '₹' -> sb.append(" rs ")
                ch == '/' || ch == '-' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        val spaced = sb.toString()
            .replace(Regex("""(\d+(?:\.\d+)?)([^\d.\s]+)"""), "$1 $2")
            .replace(Regex("""([^\d.\s]+)(\d+(?:\.\d+)?)"""), "$1 $2")
            .lowercase(Locale.US)
        return spaced.split(Regex("""\s+""")).filter { it.isNotBlank() }.map { tok ->
            NUMBER_WORDS[tok] ?: tok
        }
    }

    private fun unitKindOf(tok: String): UnitKind? = when (tok) {
        in UNIT_KG -> UnitKind.KG
        in UNIT_G -> UnitKind.G
        in UNIT_PC -> UnitKind.PC
        in UNIT_BN -> UnitKind.BN
        in UNIT_DOZ -> UnitKind.DOZEN
        in UNIT_RS -> UnitKind.RS
        else -> null
    }

    private fun parseNaturalClause(clause: String, catalog: List<CatalogDisplayItem>): Pair<List<VoicePosLine>, List<String>> {
        val rawToks = normalizeText(clause)
        val tokens = ArrayList<Tok>()
        var i = 0
        while (i < rawToks.size) {
            val t = rawToks[i]
            val num = t.toDoubleOrNull()
            val uHere = unitKindOf(t)
            if (uHere == UnitKind.RS && i + 1 < rawToks.size && rawToks[i + 1].toDoubleOrNull() != null) {
                tokens.add(Tok.Qty(rawToks[i + 1].toDouble(), UnitKind.RS))
                i += 2
            } else if (num != null && num > 0.0) {
                val nextU = if (i + 1 < rawToks.size) unitKindOf(rawToks[i + 1]) else null
                if (nextU != null) {
                    tokens.add(Tok.Qty(num, nextU))
                    i += 2
                } else {
                    tokens.add(Tok.Qty(num, UnitKind.DEFAULT))
                    i += 1
                }
            } else if (uHere != null) {
                i += 1 // ignore stray unit
            } else {
                tokens.add(Tok.Word(t))
                i += 1
            }
        }
        if (tokens.isEmpty()) return emptyList<VoicePosLine>() to emptyList()

        val pairs = ArrayList<Pair<String, Tok.Qty>>()
        val misses = ArrayList<String>()
        val qtyFirst = tokens.first() is Tok.Qty
        if (qtyFirst) {
            var idx = 0
            while (idx < tokens.size) {
                val cur = tokens[idx]
                if (cur is Tok.Qty) {
                    idx++
                    val words = ArrayList<String>()
                    while (idx < tokens.size && tokens[idx] is Tok.Word) {
                        words.add((tokens[idx] as Tok.Word).text); idx++
                    }
                    if (words.isNotEmpty()) pairs.add(words.joinToString(" ") to cur)
                } else {
                    misses.add((cur as Tok.Word).text); idx++
                }
            }
        } else {
            var idx = 0
            while (idx < tokens.size) {
                val words = ArrayList<String>()
                while (idx < tokens.size && tokens[idx] is Tok.Word) {
                    words.add((tokens[idx] as Tok.Word).text); idx++
                }
                val q = if (idx < tokens.size && tokens[idx] is Tok.Qty) {
                    val found = tokens[idx] as Tok.Qty; idx++; found
                } else Tok.Qty(1.0, UnitKind.DEFAULT)
                if (words.isNotEmpty()) pairs.add(words.joinToString(" ") to q)
            }
        }

        val outLines = ArrayList<VoicePosLine>()
        pairs.forEach { (phrase, qtyTok) ->
            val prod = matchProduct(phrase, catalog)
            if (prod != null) outLines.add(buildLine(prod, "A", qtyTok.amount, qtyTok.unit))
            else misses.add(phrase)
        }
        return outLines to misses
    }

    private fun buildLine(prod: CatalogDisplayItem, tierKey: String, amount: Double, unitKind: UnitKind): VoicePosLine {
        val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
        val disp = prod.nameTa.ifBlank { prod.nameEn }
        if (unitKind == UnitKind.RS) {
            val targetP = (amount * 100.0).roundToLong().coerceAtLeast(1L)
            val tierP = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, tierKey, 1000L, prod.bulkMinQtyMilli, prod.bulkPricePaise).first
                .coerceAtLeast(prod.pricePaise.coerceAtLeast(100L))
            val qtyM = SellerOperationsEngine.rupeesToMilliQty(targetP, tierP).coerceAtLeast(1L)
            return VoicePosLine(prod.productId, disp, prod.unit, tierKey, qtyM, targetP, targetP)
        }
        val qtyMilli = when (unitKind) {
            UnitKind.KG -> (amount * 1000.0).roundToLong()
            UnitKind.G -> amount.roundToLong()
            UnitKind.DOZEN -> (amount * 12_000.0).roundToLong()
            UnitKind.PC, UnitKind.BN -> (amount * 1000.0).roundToLong()
            UnitKind.DEFAULT -> if (prod.unit == "kg" && amount >= 50.0) amount.roundToLong() else (amount * 1000.0).roundToLong()
            UnitKind.RS -> 1000L
        }.coerceAtLeast(1L)
        val effUnitP = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, tierKey, qtyMilli, prod.bulkMinQtyMilli, prod.bulkPricePaise).first
        val estP = SellerOperationsEngine.computeLinePaise(qtyMilli, effUnitP)
        return VoicePosLine(prod.productId, disp, prod.unit, tierKey, qtyMilli, null, estP)
    }

    private fun matchProduct(phrase: String, catalog: List<CatalogDisplayItem>): CatalogDisplayItem? {
        val clean = phrase.trim().lowercase(Locale.US)
        val compact = clean.replace(" ", "")
        val enabledFirst = catalog.sortedByDescending { it.isEnabledInShop }

        // 1. Direct Tanglish / Tamil alias table (exact or edit distance <= 1 for typos like "takali")
        val mappedEn = TANGLISH_ALIASES[clean]
            ?: TANGLISH_ALIASES[compact]
            ?: TANGLISH_ALIASES.entries.firstOrNull { (k, _) ->
                k.all { it in 'a'..'z' } && compact.all { it in 'a'..'z' } && k.length >= 4 && levenshtein(compact, k) <= 2
            }?.value

        val queryTerms = listOfNotNull(mappedEn, clean)
        for (q in queryTerms) {
            enabledFirst.firstOrNull { it.nameEn.equals(q, true) || it.nameTa.equals(q, true) }?.let { return it }
            enabledFirst.firstOrNull {
                it.nameEn.lowercase(Locale.US).contains(q) ||
                    it.nameTa.lowercase(Locale.US).contains(q) ||
                    it.searchKeywords.lowercase(Locale.US).contains(q)
            }?.let { return it }
        }
        // 2. Bounded Levenshtein <= 2 on ASCII names
        if (clean.length >= 4 && clean.all { it in 'a'..'z' || it == ' ' }) {
            return enabledFirst.minByOrNull { levenshtein(clean, it.nameEn.lowercase(Locale.US)) }
                ?.takeIf { levenshtein(clean, it.nameEn.lowercase(Locale.US)) <= 2 }
        }
        return null
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
