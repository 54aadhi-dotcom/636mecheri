package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import java.util.Locale
import kotlin.math.roundToLong

enum class VoiceConfidenceTier {
    HIGH,
    MEDIUM,
    LOW
}

data class VoiceProductCandidate(
    val productId: Int,
    val displayName: String,
    val nameEn: String,
    val unit: String,
    val pricePaise: Long,
    val score: Int,
    val isNonEdible: Boolean,
    val matchedViaPersonalMemory: Boolean = false
)

data class VoiceCandidateGroup(
    val spokenPhrase: String,
    val qtyAmount: Double,
    val unitKindName: String,
    val confidenceTier: VoiceConfidenceTier,
    val topCandidates: List<VoiceProductCandidate>,
    val hasNonEdibleConflict: Boolean = false,
    val preferLoose: Boolean = false
)

data class VoicePosLine(
    val productId: Int,
    val displayName: String,
    val unit: String,
    val tierKey: String,
    val qtyMilli: Long,
    val overridePaise: Long?,
    val estimatedPaise: Long,
    val confidence: Int = 100,
    val isNonEdible: Boolean = false,
    val matchedViaPersonalMemory: Boolean = false
)

data class VoicePosParseResult(
    val lines: List<VoicePosLine>,
    val unmatchedTokens: List<String>,
    val suggestions: List<VoiceCandidateGroup> = emptyList()
)

object OfflineVoicePosParser {
    const val HIGH_CONFIDENCE_THRESHOLD = 85
    const val MEDIUM_CONFIDENCE_THRESHOLD = 55

    private val PLU_RX = Regex("""^#?(\d+)(?:#([1-9a-jA-J]))?([*@])(\d+(?:\.\d+)?)([kKgGlLmMpP]?)$""")

    private val NON_EDIBLE_INTENT_KEYWORDS: Set<String> = setOf(
        "pooja", "puja", "lamp", "deepam", "camphor", "karpooram", "soodam", "choodam",
        "incense", "agarbatti", "oodhubathi", "bathi", "vibhuti", "kumkum", "sandalwood",
        "soap", "soppu", "sop", "shampoo", "sampu", "saampu", "detergent", "surf", "sarf",
        "dishwash", "phenyl", "bleach", "acid", "cleaner", "mosquito", "coil", "rat", "poison",
        "toothpaste", "paste", "pest", "parpasai", "toothbrush", "brush", "napkin", "sanitary",
        "diaper", "matchbox", "theepetti", "theepatti", "candle", "broom", "mop", "battery",
        "bulb", "pen", "pencil", "notebook", "blade", "razor", "non-edible", "hair",
        "பூஜை", "விளக்கு", "தீபம்", "கற்பூரம்", "சூடம்", "ஊதுபத்தி", "பத்தி", "விபூதி", "குங்குமம்",
        "சோப்பு", "சோப்", "ஷாம்பு", "சாம்பு", "சர்ப்", "பேஸ்ட்", "பற்பசை", "தீப்பெட்டி",
        "தீப்பட்டி", "மெழுகுவர்த்தி", "துடைப்பம்", "கொசு"
    )

    private val NON_EDIBLE_CATS: Set<String> = setOf(
        "POOJA", "POOJ", "GROC_HOME", "HOME", "CLEAN", "CHEM", "PERSONAL", "STATIONERY", "HARDWARE", "PET"
    )

    // Built-in fallback dialect roots when corpusEntries is omitted by 2-arg callers
    private val FALLBACK_DIALECT_ALIASES: Map<String, String> = mapOf(
        "thakkali" to "tomato", "takkali" to "tomato", "தக்காளி" to "tomato", "தக்காலி" to "tomato",
        "vengayam" to "onion", "venkayam" to "onion", "வெங்காயம்" to "onion", "வெங்காயோ" to "onion",
        "chinnavengayam" to "small onion", "sambarvengayam" to "small onion",
        "urulai" to "potato", "urula" to "potato", "urulakizhangu" to "potato", "உருளை" to "potato", "உருளைக்கிழங்கு" to "potato",
        "vendakkai" to "ladies finger", "vendakka" to "ladies finger", "வெண்டைக்காய்" to "ladies finger",
        "kathirikkai" to "brinjal", "kathiri" to "brinjal", "கத்திரிக்காய்" to "brinjal",
        "kothamalli" to "coriander", "kothumalli" to "coriander", "கொத்தமல்லி" to "coriander",
        "karuveppilai" to "curry leaves", "karuvapla" to "curry leaves", "கறிவேப்பிலை" to "curry leaves", "கருவேப்பிலை" to "curry leaves",
        "pachaimilagai" to "green chilli", "pachamolaga" to "green chilli", "பச்சைமிளகாய்" to "green chilli",
        "inji" to "ginger", "இஞ்சி" to "ginger",
        "poondu" to "garlic", "poodu" to "garlic", "பூண்டு" to "garlic", "பூடு" to "garlic",
        "murungakkai" to "drumstick", "முருங்கைக்காய்" to "drumstick",
        "keerai" to "spinach", "கீரை" to "spinach",
        "vazhaipazham" to "banana", "valapazham" to "banana", "vayapayam" to "banana", "வாழைப்பழம்" to "banana", "வாயப்பயம்" to "banana",
        "elumichai" to "lemon", "எலுமிச்சை" to "lemon",
        "thengai" to "coconut", "thenga" to "coconut", "தேங்காய்" to "coconut",
        "muttaikos" to "cabbage", "முட்டைகோஸ்" to "cabbage",
        "pudalangai" to "snake gourd", "புடலங்காய்" to "snake gourd",
        "sorakkai" to "bottle gourd", "சுரைக்காய்" to "bottle gourd",
        "pavakkai" to "bitter gourd", "பாகற்காய்" to "bitter gourd",
        "kovakkai" to "ivy gourd", "கோவக்காய்" to "ivy gourd",
        "mullangi" to "radish", "முள்ளங்கி" to "radish",
        "manjal" to "turmeric powder", "manja" to "turmeric powder", "மஞ்சள்" to "turmeric powder", "மஞ்ச" to "turmeric powder",
        "molaga podi" to "chilli powder", "milagai thool" to "chilli powder", "மொளகா பொடி" to "chilli powder",
        "malli thool" to "coriander powder", "மல்லி தூள்" to "coriander powder",
        "seeni" to "sugar", "சீனி" to "sugar", "சக்கர" to "sugar",
        "vellam" to "jaggery", "manda vellam" to "jaggery", "மண்ட வெல்லம்" to "jaggery",
        "nallennai" to "gingelly oil", "nallenne" to "gingelly oil", "நல்லெண்ணெ" to "gingelly oil",
        "kadalai ennai" to "groundnut oil", "kadalenne" to "groundnut oil", "கடலெண்ணெ" to "groundnut oil",
        "thooram paruppu" to "toor dal", "தோரம் பருப்பு" to "toor dal"
    )

    private enum class UnitKind { KG, G, L, ML, PC, BN, DOZEN, PACK, RS, DEFAULT }

    private sealed class Tok {
        data class Qty(val amount: Double, val unit: UnitKind) : Tok()
        data class Word(val text: String) : Tok()
    }

    private data class ClauseItem(
        val phrase: String,
        val qty: Tok.Qty,
        val preferLoose: Boolean
    )

    fun parseWithIndex(
        rawInput: String,
        catalog: List<CatalogDisplayItem>,
        index: PhoneticInvertedIndex,
        corpusEntries: List<SttProductEntry> = emptyList(),
        personalAliases: Map<String, Int> = emptyMap()
    ): VoicePosParseResult {
        if (rawInput.isBlank() || catalog.isEmpty()) return VoicePosParseResult(emptyList(), emptyList(), emptyList())
        if (catalog.size <= 400) return parse(rawInput, catalog, corpusEntries, personalAliases)
        val catMap = catalog.associateBy { it.productId }
        val candIds = LinkedHashSet<Int>()
        rawInput.split(',', ';', '\n').forEach { clause ->
            val clean = clause.trim()
            if (clean.isNotEmpty()) {
                candIds.addAll(index.findCandidateIds(clean, 80))
                // Also include any personally learned product IDs so personal memory always hits
                candIds.addAll(personalAliases.values)
            }
        }
        val narrowed = if (candIds.isEmpty()) catalog else candIds.mapNotNull { catMap[it] }
        return parse(rawInput, narrowed, corpusEntries, personalAliases)
    }

    fun buildLineForCandidate(
        prod: CatalogDisplayItem,
        amount: Double,
        unitKindName: String,
        preferLoose: Boolean = false,
        isNonEdible: Boolean = false
    ): VoicePosLine {
        val uKind = UnitKind.entries.firstOrNull { it.name == unitKindName } ?: UnitKind.DEFAULT
        val slotKey = pickPreferredSlotKey(prod, preferLoose, amount, uKind)
        return buildLine(prod, slotKey, amount.coerceAtLeast(0.01), uKind, 100, isNonEdible, true)
    }

    fun parse(
        rawInput: String,
        catalog: List<CatalogDisplayItem>,
        corpusEntries: List<SttProductEntry> = emptyList(),
        personalAliases: Map<String, Int> = emptyMap()
    ): VoicePosParseResult {
        if (rawInput.isBlank() || catalog.isEmpty()) return VoicePosParseResult(emptyList(), emptyList(), emptyList())
        val lines = ArrayList<VoicePosLine>()
        val unmatched = ArrayList<String>()
        val suggestions = ArrayList<VoiceCandidateGroup>()
        val catMap = catalog.associateBy { it.productId }
        val corpusMap = corpusEntries.associateBy { it.productId }

        val clauses = rawInput.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        clauses.forEach { clause ->
            val pluMatch = PLU_RX.matchEntire(clause.replace(" ", ""))
            if (pluMatch != null) {
                parsePlu(pluMatch, catMap, corpusMap)?.let { lines.add(it) } ?: unmatched.add(clause)
            } else {
                val (cLines, cMiss, cSugg) = parseNaturalClause(clause, catalog, catMap, corpusMap, personalAliases)
                lines.addAll(cLines)
                unmatched.addAll(cMiss)
                suggestions.addAll(cSugg)
            }
        }
        return VoicePosParseResult(lines, unmatched, suggestions)
    }

    private fun parsePlu(
        m: MatchResult,
        catMap: Map<Int, CatalogDisplayItem>,
        corpusMap: Map<Int, SttProductEntry>
    ): VoicePosLine? {
        val pid = m.groupValues[1].toIntOrNull() ?: return null
        val prod = catMap[pid] ?: return null
        val rawTier = m.groupValues[2].uppercase(Locale.US)
        val tierKey = when (rawTier) {
            "2", "B" -> "B"; "3", "C" -> "C"; "4", "D" -> "D"
            "5", "E" -> "E"; "6", "F" -> "F"; "7", "G" -> "G"
            "8", "H" -> "H"; "9", "I" -> "I"; "J" -> "J"
            else -> "A"
        }
        val op = m.groupValues[3]
        val num = m.groupValues[4].toDoubleOrNull() ?: return null
        val suffix = m.groupValues[5].lowercase(Locale.US)
        if (num <= 0.0) return null
        val nonEd = isProductNonEdible(prod, corpusMap[prod.productId])
        return if (op == "@") {
            buildLine(prod, tierKey, num, UnitKind.RS, 100, nonEd, false)
        } else {
            val uKind = when {
                suffix == "k" -> UnitKind.KG
                suffix == "g" -> UnitKind.G
                suffix == "l" -> UnitKind.L
                suffix == "m" -> UnitKind.ML
                suffix == "p" -> UnitKind.PC
                prod.unit == "kg" && num >= 50.0 -> UnitKind.G
                prod.unit == "kg" -> UnitKind.KG
                prod.unit == "L" && num >= 50.0 -> UnitKind.ML
                prod.unit == "L" -> UnitKind.L
                else -> UnitKind.PC
            }
            buildLine(prod, tierKey, num, uKind, 100, nonEd, false)
        }
    }

    private fun normalizeTokens(raw: String): List<String> {
        val sb = StringBuilder(raw.length + 16)
        raw.forEach { ch ->
            when {
                ch in TamilDialectLexicon.TAMIL_DIGITS -> sb.append(TamilDialectLexicon.TAMIL_DIGITS[ch])
                ch == '₹' -> sb.append(" rs ")
                ch == '/' || ch == '-' || ch == '?' || ch == '!' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        val spaced = sb.toString()
            .replace(Regex("""(\d+(?:\.\d+)?)([^\d.\s]+)"""), "$1 $2")
            .replace(Regex("""([^\d.\s]+)(\d+(?:\.\d+)?)"""), "$1 $2")
            .lowercase(Locale.US)
        val rawSplit = spaced.split(Regex("""\s+""")).filter { it.isNotBlank() }

        // Resolve spoken Tamil & Tanglish number/fraction words first
        val mapped = rawSplit.map { tok ->
            val numVal = TamilDialectLexicon.resolveNumberOrFraction(tok)
                ?: TamilDialectLexicon.resolveNumberOrFraction(TamilPhoneticNormalizer.stripTamilCaseSuffix(tok))
            if (numVal != null) numVal.toString() else tok
        }

        // Fold compound spoken numbers (e.g., 20 + 5 -> 25, 100 + 50 -> 150, 1 + 0.5 -> 1.5)
        val folded = ArrayList<String>(mapped.size)
        var i = 0
        while (i < mapped.size) {
            val curD = mapped[i].toDoubleOrNull()
            if (curD != null && i + 1 < mapped.size) {
                val nxtD = mapped[i + 1].toDoubleOrNull()
                if (nxtD != null && canFoldCompoundNumber(curD, nxtD)) {
                    var sum = curD + nxtD
                    i += 2
                    if (i < mapped.size) {
                        val thirdD = mapped[i].toDoubleOrNull()
                        if (thirdD != null && canFoldCompoundNumber(sum, thirdD)) {
                            sum += thirdD
                            i++
                        }
                    }
                    folded.add(sum.toString())
                    continue
                }
            }
            folded.add(mapped[i])
            i++
        }
        return folded
    }

    private fun canFoldCompoundNumber(a: Double, b: Double): Boolean = when {
        a >= 100.0 && a % 100.0 == 0.0 && b > 0.0 && b < 100.0 -> true
        a in setOf(20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0) && b in 1.0..9.0 -> true
        a >= 1.0 && a % 1.0 == 0.0 && b in setOf(0.25, 0.5, 0.75) -> true
        else -> false
    }

    private fun unitKindOf(tok: String): UnitKind? {
        val t = tok.trim().lowercase(Locale.US)
        val stripped = TamilPhoneticNormalizer.stripTamilCaseSuffix(t)
        return when {
            t in TamilDialectLexicon.UNIT_KG || stripped in TamilDialectLexicon.UNIT_KG -> UnitKind.KG
            t in TamilDialectLexicon.UNIT_G || stripped in TamilDialectLexicon.UNIT_G -> UnitKind.G
            t in TamilDialectLexicon.UNIT_L || stripped in TamilDialectLexicon.UNIT_L -> UnitKind.L
            t in TamilDialectLexicon.UNIT_ML || stripped in TamilDialectLexicon.UNIT_ML -> UnitKind.ML
            t in TamilDialectLexicon.UNIT_RS || stripped in TamilDialectLexicon.UNIT_RS -> UnitKind.RS
            t in TamilDialectLexicon.UNIT_DOZ || stripped in TamilDialectLexicon.UNIT_DOZ -> UnitKind.DOZEN
            t in TamilDialectLexicon.UNIT_BN || stripped in TamilDialectLexicon.UNIT_BN -> UnitKind.BN
            t in TamilDialectLexicon.UNIT_PACK || stripped in TamilDialectLexicon.UNIT_PACK -> UnitKind.PACK
            t in TamilDialectLexicon.UNIT_PC || stripped in TamilDialectLexicon.UNIT_PC -> UnitKind.PC
            else -> null
        }
    }

    private fun parseNaturalClause(
        clause: String,
        catalog: List<CatalogDisplayItem>,
        catMap: Map<Int, CatalogDisplayItem>,
        corpusMap: Map<Int, SttProductEntry>,
        personalAliases: Map<String, Int>
    ): Triple<List<VoicePosLine>, List<String>, List<VoiceCandidateGroup>> {
        val rawToks = normalizeTokens(clause)
        val tokens = ArrayList<Tok>()
        var preferLoose = false
        var i = 0
        while (i < rawToks.size) {
            val t = rawToks[i]
            if (t in TamilDialectLexicon.FILLER_WORDS) {
                i++
                continue
            }
            if (t in TamilDialectLexicon.LOOSE_HINTS) {
                preferLoose = true
                i++
                continue
            }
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
                i += 1 // ignore stray unit word like "packet" without number
            } else {
                tokens.add(Tok.Word(t))
                i += 1
            }
        }
        if (tokens.isEmpty()) return Triple(emptyList(), emptyList(), emptyList())

        // Fold compound weight/volume quantities: e.g. [2 KG, 500 G] -> [2.5 KG], [1 L, 500 ML] -> [1.5 L]
        val mergedTokens = ArrayList<Tok>(tokens.size)
        var k = 0
        while (k < tokens.size) {
            val cur = tokens[k]
            val nxt = tokens.getOrNull(k + 1)
            if (cur is Tok.Qty && nxt is Tok.Qty && cur.unit == UnitKind.KG && nxt.unit == UnitKind.G) {
                mergedTokens.add(Tok.Qty(cur.amount + nxt.amount / 1000.0, UnitKind.KG))
                k += 2
            } else if (cur is Tok.Qty && nxt is Tok.Qty && cur.unit == UnitKind.L && nxt.unit == UnitKind.ML) {
                mergedTokens.add(Tok.Qty(cur.amount + nxt.amount / 1000.0, UnitKind.L))
                k += 2
            } else {
                mergedTokens.add(cur)
                k++
            }
        }

        // Pair words and quantities supporting all 4 orders: [Prod+Qty], [Qty+Prod], [Prod+Rs], [Rs+Prod]
        val items = ArrayList<ClauseItem>()
        val misses = ArrayList<String>()
        val qtyFirst = mergedTokens.first() is Tok.Qty
        if (qtyFirst) {
            var idx = 0
            while (idx < mergedTokens.size) {
                val cur = mergedTokens[idx]
                if (cur is Tok.Qty) {
                    idx++
                    val words = ArrayList<String>()
                    while (idx < mergedTokens.size && mergedTokens[idx] is Tok.Word) {
                        words.add((mergedTokens[idx] as Tok.Word).text)
                        idx++
                    }
                    if (words.isNotEmpty()) items.add(ClauseItem(words.joinToString(" "), cur, preferLoose))
                } else {
                    misses.add((cur as Tok.Word).text)
                    idx++
                }
            }
        } else {
            var idx = 0
            while (idx < mergedTokens.size) {
                val words = ArrayList<String>()
                while (idx < mergedTokens.size && mergedTokens[idx] is Tok.Word) {
                    words.add((mergedTokens[idx] as Tok.Word).text)
                    idx++
                }
                val q = if (idx < mergedTokens.size && mergedTokens[idx] is Tok.Qty) {
                    val found = mergedTokens[idx] as Tok.Qty
                    idx++
                    found
                } else {
                    Tok.Qty(1.0, UnitKind.DEFAULT)
                }
                if (words.isNotEmpty()) items.add(ClauseItem(words.joinToString(" "), q, preferLoose))
            }
        }

        val outLines = ArrayList<VoicePosLine>()
        val outSuggestions = ArrayList<VoiceCandidateGroup>()
        items.forEach { ci ->
            val (top3, hasNonEdConflict) = rankCandidates(ci.phrase, catalog, catMap, corpusMap, personalAliases)
            val best = top3.firstOrNull()
            val tier = when {
                best == null || best.score < MEDIUM_CONFIDENCE_THRESHOLD -> VoiceConfidenceTier.LOW
                best.score >= HIGH_CONFIDENCE_THRESHOLD -> VoiceConfidenceTier.HIGH
                else -> VoiceConfidenceTier.MEDIUM
            }
            outSuggestions.add(
                VoiceCandidateGroup(
                    spokenPhrase = ci.phrase,
                    qtyAmount = ci.qty.amount,
                    unitKindName = ci.qty.unit.name,
                    confidenceTier = tier,
                    topCandidates = top3,
                    hasNonEdibleConflict = hasNonEdConflict,
                    preferLoose = ci.preferLoose
                )
            )
            if (tier == VoiceConfidenceTier.HIGH && best != null) {
                val prod = catMap[best.productId]
                if (prod != null) {
                    val slotKey = pickPreferredSlotKey(prod, ci.preferLoose, ci.qty.amount, ci.qty.unit)
                    outLines.add(
                        buildLine(
                            prod = prod,
                            tierKey = slotKey,
                            amount = ci.qty.amount,
                            unitKind = ci.qty.unit,
                            confidence = best.score,
                            isNonEdible = best.isNonEdible,
                            matchedViaPersonalMemory = best.matchedViaPersonalMemory
                        )
                    )
                }
            } else {
                misses.add(ci.phrase)
            }
        }
        return Triple(outLines, misses, outSuggestions)
    }

    private fun requestedBaseMilli(amount: Double, unitKind: UnitKind): Long = when (unitKind) {
        UnitKind.KG, UnitKind.L -> (amount * 1000.0).roundToLong()
        UnitKind.G, UnitKind.ML -> amount.roundToLong()
        else -> 0L
    }

    private fun pickPreferredSlotKey(
        prod: CatalogDisplayItem,
        preferLoose: Boolean,
        amount: Double = 0.0,
        unitKind: UnitKind = UnitKind.DEFAULT
    ): String {
        val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
        if (!pt.isV2) return EmojiVisualCodec.firstAvailKey(pt)
        val avail = EmojiVisualCodec.activeSlotKeys(pt).filter { EmojiVisualCodec.isTierAvail(pt, it) }
        if (avail.isEmpty()) return EmojiVisualCodec.firstAvailKey(pt)
        val looseKey = avail.firstOrNull { k ->
            val u = EmojiVisualCodec.slotUnitFor(pt, k, prod.unit)
            com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFractionalUnit(u)
        }
        if (preferLoose && looseKey != null) return looseKey
        if (unitKind == UnitKind.RS && looseKey != null) return looseKey
        val reqBase = requestedBaseMilli(amount, unitKind)
        if (reqBase > 0L) {
            val isVolReq = unitKind == UnitKind.L || unitKind == UnitKind.ML
            // 1. Exact matching sealed pack (e.g. 50g spoken -> 50g pack slot)
            val exactPack = avail.firstOrNull { k ->
                val u = EmojiVisualCodec.slotUnitFor(pt, k, prod.unit)
                com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(u) &&
                    (com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isVolumePackUnit(u) == isVolReq) &&
                    com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(u) == reqBase
            }
            if (exactPack != null) return exactPack
            // 2. Loose kg/L slot handles arbitrary grams/ml cleanly
            if (looseKey != null) return looseKey
            // 3. Exact divisor pack (e.g. 200g -> 2x100g)
            val divPack = avail.firstOrNull { k ->
                val u = EmojiVisualCodec.slotUnitFor(pt, k, prod.unit)
                val pm = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(u)
                com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(u) && pm > 0L && reqBase % pm == 0L
            }
            if (divPack != null) return divPack
        }
        return avail.first()
    }

    private fun hasExplicitNonEdibleIntent(phrase: String): Boolean {
        val lower = phrase.lowercase(Locale.US)
        val rawTokens = lower.split(Regex("\\s+"))
        return rawTokens.any { it in NON_EDIBLE_INTENT_KEYWORDS || TamilPhoneticNormalizer.stripTamilCaseSuffix(it) in NON_EDIBLE_INTENT_KEYWORDS } ||
            NON_EDIBLE_INTENT_KEYWORDS.any { it.length >= 4 && lower.contains(it) }
    }

    private fun isProductNonEdible(prod: CatalogDisplayItem, entry: SttProductEntry?): Boolean {
        if (entry != null) return entry.isNonEdible
        val enL = " ${prod.nameEn.lowercase(Locale.US)} "
        if ("pooja" in enL || "lamp oil" in enL || "non-edible" in enL || "பூஜை" in prod.nameTa || "விளக்கு" in prod.nameTa) return true
        if (prod.categoryCode.uppercase(Locale.US) in NON_EDIBLE_CATS) return true
        return false
    }

    private fun rankCandidates(
        phrase: String,
        catalog: List<CatalogDisplayItem>,
        catMap: Map<Int, CatalogDisplayItem>,
        corpusMap: Map<Int, SttProductEntry>,
        personalAliases: Map<String, Int>
    ): Pair<List<VoiceProductCandidate>, Boolean> {
        val clean = phrase.trim().lowercase(Locale.US)
        val compact = clean.replace(" ", "")
        val nonEdibleIntent = hasExplicitNonEdibleIntent(clean)

        // 1. Personal 1-tap voice memory takes instant priority (100% personal accuracy!)
        val learnedPid = LocalVoiceAliasStore.lookupInMap(personalAliases, clean)
        if (learnedPid != null) {
            val learnedProd = catMap[learnedPid]
            if (learnedProd != null) {
                val nonEd = isProductNonEdible(learnedProd, corpusMap[learnedPid])
                val top = VoiceProductCandidate(
                    productId = learnedProd.productId,
                    displayName = learnedProd.nameTa.ifBlank { learnedProd.nameEn },
                    nameEn = learnedProd.nameEn,
                    unit = learnedProd.unit,
                    pricePaise = learnedProd.pricePaise,
                    score = 100,
                    isNonEdible = nonEd,
                    matchedViaPersonalMemory = true
                )
                return listOf(top) to false
            }
        }

        // Fallback English alias hint when corpusEntries wasn't supplied
        val fallbackEn = FALLBACK_DIALECT_ALIASES[clean] ?: FALLBACK_DIALECT_ALIASES[compact]

        val scored = ArrayList<Pair<VoiceProductCandidate, Int>>(16)
        var edibleHighHit = false
        var nonEdibleRawHit = false

        for (prod in catalog) {
            val entry = corpusMap[prod.productId]
            val nonEd = isProductNonEdible(prod, entry)
            val aliases = entry?.aliases ?: emptyList()
            val skeletons = entry?.skeletons ?: emptyList()

            var rawScore = TamilPhoneticNormalizer.scorePhraseAgainstProduct(
                queryRaw = clean,
                primaryTa = prod.nameTa,
                primaryEn = prod.nameEn,
                aliases = aliases,
                skeletons = skeletons,
                searchKeywords = prod.searchKeywords
            )
            if (fallbackEn != null && rawScore < 95) {
                val fbScore = TamilPhoneticNormalizer.scorePhraseAgainstProduct(
                    queryRaw = fallbackEn,
                    primaryTa = prod.nameTa,
                    primaryEn = prod.nameEn,
                    aliases = aliases,
                    skeletons = skeletons,
                    searchKeywords = prod.searchKeywords
                )
                if (fbScore > rawScore) rawScore = fbScore
            }

            if (rawScore < MEDIUM_CONFIDENCE_THRESHOLD) continue

            if (!nonEd && rawScore >= 75) edibleHighHit = true
            if (nonEd && rawScore >= 75) nonEdibleRawHit = true

            // Non-edible safety guard: without explicit pooja/soap/lamp words, push non-edible items below cooking items
            val safeScore = if (nonEd && !nonEdibleIntent) {
                (rawScore - 28).coerceAtLeast(0)
            } else if (nonEd && nonEdibleIntent) {
                minOf(100, rawScore + 4)
            } else {
                rawScore
            }
            if (safeScore < MEDIUM_CONFIDENCE_THRESHOLD) continue

            // Tie-breaker priority: enabled in shop > starter staple (id < 1000) > shorter primary name
            val tieBonus = (if (prod.isEnabledInShop) 40 else 0) +
                (if (prod.productId < 1000) 20 else 0) +
                (20 - prod.nameEn.length.coerceAtMost(20))

            scored.add(
                VoiceProductCandidate(
                    productId = prod.productId,
                    displayName = prod.nameTa.ifBlank { prod.nameEn },
                    nameEn = prod.nameEn,
                    unit = prod.unit,
                    pricePaise = prod.pricePaise,
                    score = safeScore,
                    isNonEdible = nonEd,
                    matchedViaPersonalMemory = false
                ) to tieBonus
            )
        }

        val top3 = scored
            .sortedWith(
                compareByDescending<Pair<VoiceProductCandidate, Int>> { it.first.score }
                    .thenByDescending { it.second }
                    .thenBy { it.first.productId }
            )
            .take(3)
            .map { it.first }

        val hasNonEdConflict = !nonEdibleIntent && edibleHighHit && nonEdibleRawHit
        return top3 to hasNonEdConflict
    }

    private fun buildLine(
        prod: CatalogDisplayItem,
        tierKey: String,
        amount: Double,
        unitKind: UnitKind,
        confidence: Int,
        isNonEdible: Boolean,
        matchedViaPersonalMemory: Boolean
    ): VoicePosLine {
        val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
        val disp = prod.nameTa.ifBlank { prod.nameEn }
        val slotUnit = EmojiVisualCodec.slotUnitFor(pt, tierKey, prod.unit)
        val slotBaseP = EmojiVisualCodec.slotBasePricePaise(prod.pricePaise, pt, tierKey)
        val isFixedPack = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(slotUnit)
        val packBaseMilli = if (isFixedPack) com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(slotUnit) else 0L
        if (unitKind == UnitKind.RS) {
            val targetP = (amount * 100.0).roundToLong().coerceAtLeast(1L)
            val rateP = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, tierKey, 1000L, prod.bulkMinQtyMilli, prod.bulkPricePaise).first
                .coerceAtLeast(slotBaseP.coerceAtLeast(100L))
            if (isFixedPack) {
                val packs = (targetP / rateP).coerceAtLeast(1L)
                val billedP = packs * rateP
                return VoicePosLine(prod.productId, disp, slotUnit, tierKey, packs * 1000L, null, billedP, confidence, isNonEdible, matchedViaPersonalMemory)
            }
            val qtyM = UniversalConverterEngine.rupeesToQtyMilli(targetP, rateP).coerceAtLeast(1L)
            return VoicePosLine(prod.productId, disp, slotUnit, tierKey, qtyM, targetP, targetP, confidence, isNonEdible, matchedViaPersonalMemory)
        }
        val qtyMilli = if (isFixedPack && packBaseMilli > 0L) {
            when (unitKind) {
                UnitKind.KG, UnitKind.L -> {
                    val reqM = (amount * 1000.0).roundToLong().coerceAtLeast(1L)
                    ((reqM + packBaseMilli - 1L) / packBaseMilli).coerceAtLeast(1L) * 1000L
                }
                UnitKind.G, UnitKind.ML -> {
                    val reqM = amount.roundToLong().coerceAtLeast(1L)
                    ((reqM + packBaseMilli - 1L) / packBaseMilli).coerceAtLeast(1L) * 1000L
                }
                UnitKind.DOZEN -> (amount * 12.0).roundToLong().coerceAtLeast(1L) * 1000L
                else -> amount.roundToLong().coerceAtLeast(1L) * 1000L
            }
        } else {
            when (unitKind) {
                UnitKind.KG, UnitKind.L -> (amount * 1000.0).roundToLong()
                UnitKind.G, UnitKind.ML -> amount.roundToLong()
                UnitKind.DOZEN -> (amount * 12_000.0).roundToLong()
                UnitKind.PC, UnitKind.BN, UnitKind.PACK -> (amount * 1000.0).roundToLong()
                UnitKind.DEFAULT -> when {
                    (slotUnit == "kg" || slotUnit == "L") && amount >= 50.0 -> amount.roundToLong()
                    else -> (amount * 1000.0).roundToLong()
                }
                UnitKind.RS -> 1000L
            }
        }.coerceAtLeast(1L)
        val effUnitP = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, tierKey, qtyMilli, prod.bulkMinQtyMilli, prod.bulkPricePaise).first
        val estP = UniversalConverterEngine.qtyMilliToRupeesPaise(qtyMilli, effUnitP)
        return VoicePosLine(prod.productId, disp, slotUnit, tierKey, qtyMilli, null, estP, confidence, isNonEdible, matchedViaPersonalMemory)
    }
}
