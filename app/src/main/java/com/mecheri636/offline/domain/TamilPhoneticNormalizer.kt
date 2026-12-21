package com.mecheri636.offline.domain

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-JVM Articulatory Tamil & Tanglish Phonetic Normalizer:
 * - Mirrors tools/build_tamil_tanglish_stt_corpus.py exactly.
 * - Collapses rural & uneducated sound swaps: ழ/ள/ல/ய -> l, ண/ன/ந -> n, ற/ர -> r,
 *   stops (k/g -> k, s/c/j/z -> s, t/d -> t, p/b/v/f/w -> p), and internal vowels.
 * - Zero internet, zero hardcoded brand names.
 */
object TamilPhoneticNormalizer {

    private val UYIR: Map<Char, String> = mapOf(
        '\u0B85' to "a",   // அ
        '\u0B86' to "aa",  // ஆ
        '\u0B87' to "i",   // இ
        '\u0B88' to "ee",  // ஈ
        '\u0B89' to "u",   // உ
        '\u0B8A' to "oo",  // ஊ
        '\u0B8E' to "e",   // எ
        '\u0B8F' to "ae",  // ஏ
        '\u0B90' to "ai",  // ஐ
        '\u0B92' to "o",   // ஒ
        '\u0B93' to "oa",  // ஓ
        '\u0B94' to "au",  // ஔ
        '\u0B83' to "h"    // ஃ
    )

    private val MEI: Map<Char, String> = mapOf(
        '\u0B95' to "k",   // க
        '\u0B99' to "ng",  // ங
        '\u0B9A' to "ch",  // ச
        '\u0B9E' to "nj",  // ஞ
        '\u0B9F' to "t",   // ட
        '\u0BA3' to "n",   // ண
        '\u0BA4' to "th",  // த
        '\u0BA8' to "n",   // ந
        '\u0BA9' to "n",   // ன
        '\u0BAA' to "p",   // ப
        '\u0BAE' to "m",   // ம
        '\u0BAF' to "y",   // ய
        '\u0BB0' to "r",   // ர
        '\u0BB1' to "r",   // ற
        '\u0BB2' to "l",   // ல
        '\u0BB3' to "l",   // ள
        '\u0BB4' to "zh",  // ழ
        '\u0BB5' to "v",   // வ
        '\u0B9C' to "j",   // ஜ
        '\u0BB7' to "sh",  // ஷ
        '\u0BB8' to "s",   // ஸ
        '\u0BB9' to "h"    // ஹ
    )

    private val VOWEL_SIGNS: Map<Char, String> = mapOf(
        '\u0BBE' to "aa",  // ா
        '\u0BBF' to "i",   // ி
        '\u0BC0' to "ee",  // ீ
        '\u0BC1' to "u",   // ு
        '\u0BC2' to "oo",  // ூ
        '\u0BC6' to "e",   // ெ
        '\u0BC7' to "ae",  // ே
        '\u0BC8' to "ai",  // ை
        '\u0BCA' to "o",   // ொ
        '\u0BCB' to "oa",  // ோ
        '\u0BCC' to "au",  // ௌ
        '\u0BCD' to ""     // ்
    )

    private val MULTI_NORM: List<Pair<String, String>> = listOf(
        "zh" to "l", "sh" to "s", "ch" to "s", "th" to "t", "dh" to "t",
        "bh" to "p", "ph" to "p", "kh" to "k", "gh" to "k", "ng" to "n",
        "nj" to "n", "aa" to "a", "ee" to "i", "ii" to "i", "oo" to "u",
        "uu" to "u", "ae" to "e", "oa" to "o", "ai" to "e", "au" to "o",
        "ou" to "o", "ow" to "o"
    )

    private val GENERIC_QUALIFIER_SKELETONS: Set<String> = setOf(
        "pt", "tl", "ptr", "pptr", "en", "enl", "al", "ol", "prp", "tl", "ars", "rs", "msl"
    )

    fun stripTamilCaseSuffix(word: String): String {
        val w = word.trim()
        if (w.length < 5) return w
        return when {
            w.endsWith("வுக்கு") && w.length >= 7 -> w.dropLast(5)
            w.endsWith("க்கு") && w.length >= 6 -> w.dropLast(4)
            w.endsWith("கு") && w.length >= 5 -> w.dropLast(2)
            else -> w
        }
    }

    fun tamilToTanglish(text: String): String {
        val out = StringBuilder(text.length * 2)
        var i = 0
        val n = text.length
        while (i < n) {
            val ch = text[i]
            val u = UYIR[ch]
            val m = MEI[ch]
            val vs = VOWEL_SIGNS[ch]
            when {
                u != null -> {
                    out.append(u)
                    i++
                }
                m != null -> {
                    if (i + 1 < n && text[i + 1] in VOWEL_SIGNS) {
                        out.append(m).append(VOWEL_SIGNS[text[i + 1]])
                        i += 2
                    } else {
                        out.append(m).append('a')
                        i++
                    }
                }
                vs != null -> {
                    out.append(vs)
                    i++
                }
                ch.code < 128 && (ch.isLetterOrDigit() || ch == ' ' || ch == '-') -> {
                    out.append(ch.lowercaseChar())
                    i++
                }
                else -> {
                    out.append(' ')
                    i++
                }
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun collapseToken(rawAscii: String): String {
        if (rawAscii.isEmpty()) return ""
        val dedup = StringBuilder(rawAscii.length)
        var prev = '\u0000'
        for (c in rawAscii) {
            if (c != prev) {
                dedup.append(c)
                prev = c
            }
        }
        val d = dedup.toString()
        if (d.length <= 2) return d
        val skel = StringBuilder(d.length)
        skel.append(d[0])
        for (idx in 1 until d.length) {
            val ch = d[idx]
            if (ch != 'a' && ch != 'e' && ch != 'i' && ch != 'o' && ch != 'u') {
                skel.append(ch)
            }
        }
        val built = if (skel.length > 1) skel.toString() else d
        val finalDedup = StringBuilder(built.length)
        var p2 = '\u0000'
        for (c in built) {
            if (c != p2) {
                finalDedup.append(c)
                p2 = c
            }
        }
        return finalDedup.toString()
    }

    fun toSkeleton(text: String): String {
        if (text.isBlank()) return ""
        var s = tamilToTanglish(text).lowercase(Locale.US)
        val clean = StringBuilder(s.length)
        for (ch in s) {
            clean.append(if (ch in 'a'..'z' || ch in '0'..'9' || ch == ' ') ch else ' ')
        }
        s = clean.toString()
        for ((old, rep) in MULTI_NORM) {
            if (old in s) s = s.replace(old, rep)
        }
        val mapped = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                'g' -> mapped.append('k')
                'c', 'j', 'z' -> mapped.append('s')
                'd' -> mapped.append('t')
                'b', 'v', 'f', 'w' -> mapped.append('p')
                'y' -> mapped.append('l')
                'h' -> Unit
                else -> mapped.append(ch)
            }
        }
        return mapped.toString()
            .split(' ')
            .map { collapseToken(it) }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    fun compactSkeleton(text: String): String = toSkeleton(text).replace(" ", "")

    fun levenshtein(a: String, b: String): Int {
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

    fun tokenSimilarity(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        if (a == b) return 100
        val maxLen = max(a.length, b.length)
        val minLen = min(a.length, b.length)
        if (minLen >= 3 && (b.startsWith(a) || a.startsWith(b))) {
            val ratio = (minLen * 100) / maxLen
            return (78 + (ratio * 16) / 100).coerceIn(78, 94)
        }
        val dist = levenshtein(a, b)
        if (maxLen <= 2) return if (dist == 0) 100 else 0
        val sim = ((maxLen - dist) * 100) / maxLen
        return sim.coerceIn(0, 96)
    }

    fun isGenericModifierSkeleton(skel: String): Boolean = skel in GENERIC_QUALIFIER_SKELETONS

    /**
     * Scores a spoken Tamil/Tanglish phrase against one product's names, corpus aliases, and skeletons (0..100).
     * Requires multi-word query coverage so e.g. "மொளகா பொடி" matches Chilli Powder (not Turmeric Powder).
     */
    fun scorePhraseAgainstProduct(
        queryRaw: String,
        primaryTa: String,
        primaryEn: String,
        aliases: List<String>,
        skeletons: List<String>,
        searchKeywords: String = ""
    ): Int {
        val qClean = queryRaw.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        if (qClean.isEmpty()) return 0
        val qStripped = qClean.split(' ').joinToString(" ") { stripTamilCaseSuffix(it) }
        val qSkel = toSkeleton(qStripped)
        val qCompact = qSkel.replace(" ", "")
        if (qCompact.isEmpty()) return 0
        val qTokens = qSkel.split(' ').filter { it.isNotEmpty() }

        val enLower = primaryEn.trim().lowercase(Locale.US)
        val enNoParen = enLower.replace(Regex("\\([^)]*\\)"), "").trim()
        val taLower = primaryTa.trim().lowercase(Locale.US)

        // 1. Direct exact primary name match -> 100
        if (qClean == enLower || qClean == enNoParen || qClean == taLower || qStripped == taLower) {
            return 100
        }

        // 2. Direct exact alias match (only when alias matches full phrase, not a stray generic word on a multi-word query)
        for (a in aliases) {
            val al = a.trim().lowercase(Locale.US)
            if (al == qClean || al == qStripped) {
                return if (qTokens.size == 1 && isGenericModifierSkeleton(qCompact)) 82 else 98
            }
        }

        // 3. Build candidate skeleton pool (corpus skeletons + live computed skeletons from primary names & keywords)
        val candSkelSet = LinkedHashSet<String>(skeletons.size + 6)
        candSkelSet.addAll(skeletons)
        val taSkel = toSkeleton(primaryTa)
        val enSkel = toSkeleton(enNoParen)
        if (taSkel.isNotEmpty()) candSkelSet.add(taSkel)
        if (enSkel.isNotEmpty()) candSkelSet.add(enSkel)
        if (searchKeywords.isNotBlank()) {
            searchKeywords.split(',', ';', '/').forEach { kw ->
                val ks = toSkeleton(kw)
                if (ks.isNotEmpty()) candSkelSet.add(ks)
            }
        }

        // 4. Exact full-phrase skeleton match -> 94..96
        for (cs in candSkelSet) {
            if (cs == qSkel || cs.replace(" ", "") == qCompact) {
                return if (qTokens.size == 1 && isGenericModifierSkeleton(qCompact)) 80 else 95
            }
        }

        // 5. Token-by-token articulatory coverage across ALL candidate skeletons of this product
        val prodWordTokens = LinkedHashSet<String>()
        candSkelSet.forEach { cs ->
            cs.split(' ').forEach { t -> if (t.isNotEmpty()) prodWordTokens.add(t) }
        }
        val primaryWordCount = max(enNoParen.split(Regex("\\s+")).filter { it.isNotEmpty() }.size, 1)

        var bestScore = 0
        if (qTokens.size >= 2) {
            var sumSim = 0
            var minTokenSim = 100
            for (qt in qTokens) {
                var bestTok = 0
                for (pt in prodWordTokens) {
                    val s = tokenSimilarity(qt, pt)
                    if (s > bestTok) bestTok = s
                    if (bestTok == 100) break
                }
                sumSim += bestTok
                if (bestTok < minTokenSim) minTokenSim = bestTok
            }
            val avgSim = sumSim / qTokens.size
            // Multi-word strictness: if a core word is completely missing (< 55), cap score low!
            bestScore = if (minTokenSim < 55) {
                min(avgSim, 52)
            } else {
                // Blend average with minimum token confidence so all words must genuinely fit
                val blended = (avgSim * 7 + minTokenSim * 3) / 10
                val specificityBonus = if (primaryWordCount <= qTokens.size) 2 else 0
                min(95, blended + specificityBonus)
            }
        } else {
            // Single-word query: compare against full compact skeletons and individual word skeletons
            val qt = qTokens.first()
            for (cs in candSkelSet) {
                val cCompact = cs.replace(" ", "")
                val fullSim = tokenSimilarity(qt, cCompact)
                if (fullSim > bestScore) bestScore = fullSim
                val parts = cs.split(' ')
                if (parts.size > 1) {
                    for (pt in parts) {
                        val partSim = tokenSimilarity(qt, pt)
                        // Slight penalty when matching only 1 word of a multi-word product unless it is the primary head word
                        val adjusted = if (partSim == 100) {
                            if (isGenericModifierSkeleton(qt)) 76 else 90
                        } else {
                            (partSim - 6).coerceAtLeast(0)
                        }
                        if (adjusted > bestScore) bestScore = adjusted
                    }
                }
            }
        }

        return bestScore.coerceIn(0, 100)
    }
}
