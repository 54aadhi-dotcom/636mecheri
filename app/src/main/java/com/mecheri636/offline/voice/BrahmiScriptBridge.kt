package com.mecheri636.offline.voice

/**
 * Lightweight (< 20 KB, 0 trademarks, 0 ML) Mixed-Script Transliteration Bridge:
 * Converts Seller-typed Tamil/Indic/Latin brands & custom 10001+ names into the
 * worker's single active TTS script so Android TTS never goes silent mid-sentence.
 */
object BrahmiScriptBridge {

    enum class ScriptBlock(val base: Int) {
        DEVANAGARI(0x0900),
        BENGALI(0x0980),
        GURMUKHI(0x0A00),
        GUJARATI(0x0A80),
        ODIA(0x0B00),
        TAMIL(0x0B80),
        TELUGU(0x0C00),
        KANNADA(0x0C80),
        MALAYALAM(0x0D00),
        LATIN(0x0000)
    }

    private val ACRONYM_EN = mapOf(
        'A' to "A", 'B' to "B", 'C' to "C", 'D' to "D", 'E' to "E", 'F' to "F",
        'G' to "G", 'H' to "H", 'I' to "I", 'J' to "J", 'K' to "K", 'L' to "L",
        'M' to "M", 'N' to "N", 'O' to "O", 'P' to "P", 'Q' to "Q", 'R' to "R",
        'S' to "S", 'T' to "T", 'U' to "U", 'V' to "V", 'W' to "W", 'X' to "X",
        'Y' to "Y", 'Z' to "Z"
    )
    private val ACRONYM_TA = mapOf(
        'A' to "ஏ", 'B' to "பி", 'C' to "சி", 'D' to "டி", 'E' to "இ", 'F' to "எப்",
        'G' to "ஜி", 'H' to "எச்", 'I' to "ஐ", 'J' to "ஜே", 'K' to "கே", 'L' to "எல்",
        'M' to "எம்", 'N' to "என்", 'O' to "ஓ", 'P' to "பி", 'Q' to "க்யூ", 'R' to "ஆர்",
        'S' to "எஸ்", 'T' to "டி", 'U' to "யூ", 'V' to "வி", 'W' to "டபுள்யூ", 'X' to "எக்ஸ்",
        'Y' to "வொய்", 'Z' to "இசட்"
    )
    private val ACRONYM_HI = mapOf(
        'A' to "ए", 'B' to "बी", 'C' to "सी", 'D' to "डी", 'E' to "ई", 'F' to "एफ",
        'G' to "जी", 'H' to "एच", 'I' to "आई", 'J' to "जे", 'K' to "के", 'L' to "एल",
        'M' to "एम", 'N' to "एन", 'O' to "ओ", 'P' to "पी", 'Q' to "क्यू", 'R' to "आर",
        'S' to "एस", 'T' to "टी", 'U' to "यू", 'V' to "वी", 'W' to "डब्ल्यू", 'X' to "एक्स",
        'Y' to "वाई", 'Z' to "ज़ेड"
    )

    // Canonical Brahmi offsets (0x05..0x4D)
    private val TAMIL_COLLAPSE_MAP = mapOf(
        0x16 to 0x15, 0x17 to 0x15, 0x18 to 0x15, // kh/g/gh -> k
        0x1B to 0x1A, 0x1D to 0x1C,               // ch -> c, jh -> j
        0x20 to 0x1F, 0x21 to 0x1F, 0x22 to 0x1F, // Th/D/Dh -> T
        0x25 to 0x24, 0x26 to 0x24, 0x27 to 0x24, // th/d/dh -> t
        0x2B to 0x2A, 0x2C to 0x2A, 0x2D to 0x2A, // ph/b/bh -> p
        0x36 to 0x38                               // sh -> s
    )

    private val DEVA_FALLBACK_MAP = mapOf(
        0x0E to 0x0F, 0x12 to 0x13, // short e/o -> long e/o
        0x46 to 0x47, 0x4A to 0x4B, // short e/o matra -> long
        0x29 to 0x28, 0x31 to 0x30, // Tamil n2 -> n, R -> r
        0x34 to 0x33                 // zh -> L
    )

    // Latin -> Brahmi phonetic offset tables
    private val LATIN_VOWELS = listOf(
        "aa" to (0x06 to 0x3E),
        "ee" to (0x08 to 0x40),
        "oo" to (0x0A to 0x42),
        "ai" to (0x10 to 0x48),
        "au" to (0x14 to 0x4C),
        "a" to (0x05 to 0x00),
        "i" to (0x07 to 0x3F),
        "u" to (0x09 to 0x41),
        "e" to (0x0F to 0x47),
        "o" to (0x13 to 0x4B)
    )

    private val LATIN_CONSONANTS = listOf(
        "kh" to 0x16, "gh" to 0x18, "ch" to 0x1A, "jh" to 0x1D,
        "th" to 0x24, "dh" to 0x26, "ph" to 0x2B, "bh" to 0x2D,
        "sh" to 0x36, "zh" to 0x34, "ng" to 0x19, "nj" to 0x1E,
        "k" to 0x15, "g" to 0x17, "c" to 0x1A, "j" to 0x1C,
        "t" to 0x1F, "d" to 0x26, "n" to 0x28, "p" to 0x2A,
        "b" to 0x2C, "m" to 0x2E, "y" to 0x2F, "r" to 0x30,
        "l" to 0x32, "v" to 0x35, "w" to 0x35, "s" to 0x38,
        "h" to 0x39, "f" to 0x2A, "z" to 0x1C, "q" to 0x15, "x" to 0x15
    )

    fun targetScriptForLang(langCode: String): ScriptBlock = when (langCode.trim().lowercase()) {
        "ta" -> ScriptBlock.TAMIL
        "hi", "mr", "ne", "kok", "mai", "doi", "brx", "sa", "sat", "sd" -> ScriptBlock.DEVANAGARI
        "te" -> ScriptBlock.TELUGU
        "kn" -> ScriptBlock.KANNADA
        "ml" -> ScriptBlock.MALAYALAM
        "bn", "as", "mni" -> ScriptBlock.BENGALI
        "gu" -> ScriptBlock.GUJARATI
        "pa" -> ScriptBlock.GURMUKHI
        "or" -> ScriptBlock.ODIA
        "ur", "ks" -> ScriptBlock.DEVANAGARI
        else -> ScriptBlock.LATIN
    }

    fun detectScript(word: String): ScriptBlock {
        for (ch in word) {
            val cp = ch.code
            ScriptBlock.entries.forEach { sb ->
                if (sb != ScriptBlock.LATIN && cp in sb.base until (sb.base + 0x80)) return sb
            }
        }
        return ScriptBlock.LATIN
    }

    /**
     * Bridges any mixed-script text (e.g. Seller Brand "ஆச்சி" or "Sakthi" or "MTR" or
     * Custom 10001+ "மேச்சேரி கருப்பட்டி அல்வா") into the target active language script.
     */
    fun bridgeForTts(text: String, targetLangCode: String): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val targetLang = targetLangCode.trim().lowercase()
        val targetScript = targetScriptForLang(targetLang)

        return clean.split(Regex("\\s+")).joinToString(" ") { token ->
            bridgeWord(token, targetLang, targetScript)
        }
    }

    private fun bridgeWord(word: String, targetLang: String, targetScript: ScriptBlock): String {
        if (word.isBlank()) return word
        // Pure digits or punctuation pass through unchanged
        if (word.all { !it.isLetter() }) return word

        // 1. All-caps short acronyms (2..5 Latin letters: MTR, LG, RO, XL, XXL)
        if (word.length in 2..5 && word.all { it in 'A'..'Z' }) {
            val map = when (targetScript) {
                ScriptBlock.TAMIL -> ACRONYM_TA
                ScriptBlock.LATIN -> ACRONYM_EN
                else -> ACRONYM_HI
            }
            return word.map { map[it] ?: it.toString() }.joinToString(" ")
        }

        val srcScript = detectScript(word)
        if (srcScript == targetScript) return word

        // 2. Indic -> Latin (for English TTS reading Tamil/Hindi brands)
        if (targetScript == ScriptBlock.LATIN && srcScript != ScriptBlock.LATIN) {
            return brahmiToLatin(word, srcScript)
        }

        // 3. Latin -> Indic (e.g., "Sakthi" -> "சக்தி" for Tamil, "सक्ति" for Hindi)
        if (srcScript == ScriptBlock.LATIN && targetScript != ScriptBlock.LATIN) {
            return latinToBrahmi(word, targetScript)
        }

        // 4. Brahmi -> Brahmi offset transliteration (e.g., Tamil "ஆச்சி" -> Devanagari "आच्चि")
        return brahmiToBrahmi(word, srcScript, targetScript)
    }

    private fun brahmiToBrahmi(word: String, src: ScriptBlock, dst: ScriptBlock): String {
        val sb = StringBuilder(word.length + 4)
        for (ch in word) {
            val cp = ch.code
            if (cp in src.base until (src.base + 0x80)) {
                var off = cp - src.base
                if (dst == ScriptBlock.TAMIL) {
                    off = TAMIL_COLLAPSE_MAP[off] ?: off
                } else if (dst == ScriptBlock.DEVANAGARI || dst == ScriptBlock.BENGALI || dst == ScriptBlock.GUJARATI) {
                    off = DEVA_FALLBACK_MAP[off] ?: off
                }
                val mapped = dst.base + off
                if (isValidBrahmiOffset(off, dst)) {
                    sb.append(mapped.toChar())
                }
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun isValidBrahmiOffset(off: Int, dst: ScriptBlock): Boolean {
        if (off == 0x4D) return true // Virama / Pulli
        if (off in 0x05..0x14 || off in 0x15..0x39 || off in 0x3E..0x4C) {
            if (dst == ScriptBlock.TAMIL && off in setOf(0x0B, 0x0C, 0x0D, 0x11, 0x16, 0x17, 0x18, 0x1B, 0x1D, 0x20, 0x21, 0x22, 0x25, 0x26, 0x27, 0x2B, 0x2C, 0x2D, 0x36)) {
                return false
            }
            return true
        }
        return false
    }

    private fun latinToBrahmi(word: String, dst: ScriptBlock): String {
        val s = word.lowercase()
        val sb = StringBuilder(s.length * 2)
        var i = 0
        val n = s.length
        while (i < n) {
            val ch = s[i]
            if (!ch.isLetter()) {
                sb.append(ch)
                i++
                continue
            }
            val consMatch = LATIN_CONSONANTS.firstOrNull { (k, _) -> s.startsWith(k, i) }
            if (consMatch != null) {
                var cOff = consMatch.second
                // Everyday Tamil uses ச (0x1A) for initial 's' (e.g., Sakthi -> சக்தி)
                if (dst == ScriptBlock.TAMIL && cOff == 0x38 && i == 0) {
                    cOff = 0x1A
                } else if (dst == ScriptBlock.TAMIL) {
                    cOff = TAMIL_COLLAPSE_MAP[cOff] ?: cOff
                }
                sb.append((dst.base + cOff).toChar())
                i += consMatch.first.length

                // Check following vowel for matra; otherwise append virama/pulli
                val vowMatch = LATIN_VOWELS.firstOrNull { (k, _) -> i < n && s.startsWith(k, i) }
                if (vowMatch != null) {
                    val matra = vowMatch.second.second
                    if (matra != 0) {
                        val mOff = if (dst == ScriptBlock.DEVANAGARI) DEVA_FALLBACK_MAP[matra] ?: matra else matra
                        sb.append((dst.base + mOff).toChar())
                    }
                    i += vowMatch.first.length
                } else if (i < n && s[i].isLetter()) {
                    sb.append((dst.base + 0x4D).toChar())
                } else if (dst == ScriptBlock.TAMIL) {
                    sb.append((dst.base + 0x4D).toChar())
                }
                continue
            }

            val vowMatch = LATIN_VOWELS.firstOrNull { (k, _) -> s.startsWith(k, i) }
            if (vowMatch != null) {
                val indOff = if (dst == ScriptBlock.DEVANAGARI) DEVA_FALLBACK_MAP[vowMatch.second.first] ?: vowMatch.second.first else vowMatch.second.first
                sb.append((dst.base + indOff).toChar())
                i += vowMatch.first.length
                continue
            }
            i++
        }
        return sb.toString().ifBlank { word }
    }

    private fun brahmiToLatin(word: String, src: ScriptBlock): String {
        val sb = StringBuilder(word.length * 2)
        var i = 0
        while (i < word.length) {
            val cp = word[i].code
            if (cp in src.base until (src.base + 0x80)) {
                val off = cp - src.base
                val nextOff = if (i + 1 < word.length && word[i + 1].code in src.base until (src.base + 0x80)) {
                    word[i + 1].code - src.base
                } else -1
                val cons = OFFSET_TO_LATIN_CONS[off]
                if (cons != null) {
                    sb.append(cons)
                    if (nextOff == 0x4D) {
                        i += 2
                    } else if (nextOff in OFFSET_TO_LATIN_MATRA) {
                        sb.append(OFFSET_TO_LATIN_MATRA[nextOff])
                        i += 2
                    } else {
                        sb.append('a')
                        i++
                    }
                    continue
                }
                val vow = OFFSET_TO_LATIN_VOWEL[off]
                if (vow != null) sb.append(vow)
            } else {
                sb.append(word[i])
            }
            i++
        }
        return sb.toString().ifBlank { word }
    }

    private val OFFSET_TO_LATIN_VOWEL = mapOf(
        0x05 to "a", 0x06 to "aa", 0x07 to "i", 0x08 to "ee", 0x09 to "u", 0x0A to "oo",
        0x0E to "e", 0x0F to "e", 0x10 to "ai", 0x12 to "o", 0x13 to "o", 0x14 to "au"
    )
    private val OFFSET_TO_LATIN_MATRA = mapOf(
        0x3E to "aa", 0x3F to "i", 0x40 to "ee", 0x41 to "u", 0x42 to "oo",
        0x46 to "e", 0x47 to "e", 0x48 to "ai", 0x4A to "o", 0x4B to "o", 0x4C to "au"
    )
    private val OFFSET_TO_LATIN_CONS = mapOf(
        0x15 to "k", 0x16 to "kh", 0x17 to "g", 0x18 to "gh", 0x19 to "ng",
        0x1A to "ch", 0x1B to "ch", 0x1C to "j", 0x1D to "jh", 0x1E to "nj",
        0x1F to "t", 0x20 to "th", 0x21 to "d", 0x22 to "dh", 0x23 to "n",
        0x24 to "th", 0x25 to "th", 0x26 to "d", 0x27 to "dh", 0x28 to "n", 0x29 to "n",
        0x2A to "p", 0x2B to "ph", 0x2C to "b", 0x2D to "bh", 0x2E to "m",
        0x2F to "y", 0x30 to "r", 0x31 to "r", 0x32 to "l", 0x33 to "l", 0x34 to "zh",
        0x35 to "v", 0x36 to "sh", 0x37 to "sh", 0x38 to "s", 0x39 to "h"
    )
}
