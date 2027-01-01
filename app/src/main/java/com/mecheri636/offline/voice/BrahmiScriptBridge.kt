package com.mecheri636.offline.voice

/**
 * Lightweight (< 25 KB, 0 trademarks, 0 ML) Mixed-Script Transliteration Bridge:
 * Converts Seller-typed Tamil/Indic/Latin brands & custom 10001+ names into the
 * worker's single active TTS script so Android TTS never goes silent mid-sentence.
 * Preserves Arabic-script languages (Urdu, Kashmiri, Sindhi) and speaks acronyms in
 * each language's own script (zero Hindi Devanagari leak into South/East/West voices).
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
        ARABIC(0x0600),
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
    private val ACRONYM_TE = mapOf(
        'A' to "ఏ", 'B' to "బి", 'C' to "సి", 'D' to "డి", 'E' to "ఇ", 'F' to "ఎఫ్",
        'G' to "జి", 'H' to "హెచ్", 'I' to "ఐ", 'J' to "జె", 'K' to "కె", 'L' to "ఎల్",
        'M' to "ఎమ్", 'N' to "ఎన్", 'O' to "ఓ", 'P' to "పి", 'Q' to "క్యూ", 'R' to "ఆర్",
        'S' to "ఎస్", 'T' to "టి", 'U' to "యూ", 'V' to "వి", 'W' to "డబ్ల్యూ", 'X' to "ఎక్స్",
        'Y' to "వై", 'Z' to "జెడ్"
    )
    private val ACRONYM_KN = mapOf(
        'A' to "ಎ", 'B' to "ಬಿ", 'C' to "ಸಿ", 'D' to "ಡಿ", 'E' to "ಇ", 'F' to "ಎಫ್",
        'G' to "ಜಿ", 'H' to "ಎಚ್", 'I' to "ಐ", 'J' to "ಜೆ", 'K' to "ಕೆ", 'L' to "ಎಲ್",
        'M' to "ಎಂ", 'N' to "ಎನ್", 'O' to "ಓ", 'P' to "ಪಿ", 'Q' to "ಕ್ಯೂ", 'R' to "ಆರ್",
        'S' to "ಎಸ್", 'T' to "ಟಿ", 'U' to "ಯು", 'V' to "ವಿ", 'W' to "ಡಬ್ಲ್ಯೂ", 'X' to "ಎಕ್ಸ್",
        'Y' to "ವೈ", 'Z' to "ಝೆಡ್"
    )
    private val ACRONYM_ML = mapOf(
        'A' to "എ", 'B' to "ബി", 'C' to "സി", 'D' to "ഡി", 'E' to "ഇ", 'F' to "എഫ്",
        'G' to "ജി", 'H' to "എച്ച്", 'I' to "ഐ", 'J' to "ജെ", 'K' to "കെ", 'L' to "എൽ",
        'M' to "എം", 'N' to "എൻ", 'O' to "ഒ", 'P' to "പി", 'Q' to "ക്യൂ", 'R' to "ആർ",
        'S' to "എസ്", 'T' to "ടി", 'U' to "യു", 'V' to "വി", 'W' to "ഡബ്ല്യു", 'X' to "എക്സ്",
        'Y' to "വൈ", 'Z' to "സെഡ്"
    )
    private val ACRONYM_BN = mapOf(
        'A' to "এ", 'B' to "বি", 'C' to "সি", 'D' to "ডি", 'E' to "ই", 'F' to "এফ",
        'G' to "জি", 'H' to "এইচ", 'I' to "আই", 'J' to "জে", 'K' to "কে", 'L' to "এল",
        'M' to "এম", 'N' to "এন", 'O' to "ও", 'P' to "পি", 'Q' to "কিউ", 'R' to "আর",
        'S' to "এস", 'T' to "টি", 'U' to "ইউ", 'V' to "ভি", 'W' to "ডব্লিউ", 'X' to "এক্স",
        'Y' to "ওয়াই", 'Z' to "জেড"
    )
    private val ACRONYM_GU = mapOf(
        'A' to "એ", 'B' to "બી", 'C' to "સી", 'D' to "ડી", 'E' to "ઈ", 'F' to "એફ",
        'G' to "જી", 'H' to "એચ", 'I' to "આઈ", 'J' to "જે", 'K' to "કે", 'L' to "એલ",
        'M' to "એમ", 'N' to "એન", 'O' to "ઓ", 'P' to "પી", 'Q' to "ક્યુ", 'R' to "આર",
        'S' to "એસ", 'T' to "ટી", 'U' to "યુ", 'V' to "વી", 'W' to "ડબલ્યુ", 'X' to "એક્સ",
        'Y' to "વાય", 'Z' to "ઝેડ"
    )
    private val ACRONYM_PA = mapOf(
        'A' to "ਏ", 'B' to "ਬੀ", 'C' to "ਸੀ", 'D' to "ਡੀ", 'E' to "ਈ", 'F' to "ਐਫ",
        'G' to "ਜੀ", 'H' to "ਐਚ", 'I' to "ਆਈ", 'J' to "ਜੇ", 'K' to "ਕੇ", 'L' to "ਐਲ",
        'M' to "ਐਮ", 'N' to "ਐਨ", 'O' to "ਓ", 'P' to "ਪੀ", 'Q' to "ਕਿਊ", 'R' to "ਆਰ",
        'S' to "ਐਸ", 'T' to "ਟੀ", 'U' to "ਯੂ", 'V' to "ਵੀ", 'W' to "ਡਬਲਯੂ", 'X' to "ਐਕਸ",
        'Y' to "ਵਾਈ", 'Z' to "ਜ਼ੈਡ"
    )
    private val ACRONYM_OR = mapOf(
        'A' to "ଏ", 'B' to "ବି", 'C' to "ସି", 'D' to "ଡି", 'E' to "ଇ", 'F' to "ଏଫ୍",
        'G' to "ଜି", 'H' to "ଏଚ୍", 'I' to "ଆଇ", 'J' to "ଜେ", 'K' to "କେ", 'L' to "ଏଲ୍",
        'M' to "ଏମ୍", 'N' to "ଏନ୍", 'O' to "ଓ", 'P' to "ପି", 'Q' to "କ୍ୟୁ", 'R' to "ଆର୍",
        'S' to "ଏସ୍", 'T' to "ଟି", 'U' to "ୟୁ", 'V' to "ଭି", 'W' to "ଡବ୍ଲ୍ୟୁ", 'X' to "ଏକ୍ସ",
        'Y' to "ୱାଇ", 'Z' to "ଜେଡ୍"
    )
    private val ACRONYM_UR = mapOf(
        'A' to "اے", 'B' to "بی", 'C' to "سی", 'D' to "ڈی", 'E' to "ای", 'F' to "ایف",
        'G' to "جی", 'H' to "ایچ", 'I' to "آئی", 'J' to "جے", 'K' to "کے", 'L' to "ایل",
        'M' to "ایم", 'N' to "این", 'O' to "او", 'P' to "پی", 'Q' to "کیو", 'R' to "آر",
        'S' to "ایس", 'T' to "ٹی", 'U' to "یو", 'V' to "وی", 'W' to "ڈبلیو", 'X' to "ایکس",
        'Y' to "وائی", 'Z' to "زیڈ"
    )

    private val TAMIL_COLLAPSE_MAP = mapOf(
        0x16 to 0x15, 0x17 to 0x15, 0x18 to 0x15,
        0x1B to 0x1A, 0x1D to 0x1C,
        0x20 to 0x1F, 0x21 to 0x1F, 0x22 to 0x1F,
        0x25 to 0x24, 0x26 to 0x24, 0x27 to 0x24,
        0x2B to 0x2A, 0x2C to 0x2A, 0x2D to 0x2A,
        0x36 to 0x38
    )

    private val DEVA_FALLBACK_MAP = mapOf(
        0x0E to 0x0F, 0x12 to 0x13,
        0x46 to 0x47, 0x4A to 0x4B,
        0x29 to 0x28, 0x31 to 0x30,
        0x34 to 0x33
    )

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

    private fun isArabicCodePoint(cp: Int): Boolean =
        cp in 0x0600..0x06FF || cp in 0x0750..0x077F || cp in 0x08A0..0x08FF ||
            cp in 0xFB50..0xFDFF || cp in 0xFE70..0xFEFF

    fun targetScriptForLang(langCode: String): ScriptBlock {
        val norm = langCode.trim().lowercase().substringBefore('-').substringBefore('_')
        return when (norm) {
            "ta" -> ScriptBlock.TAMIL
            "hi", "mr", "ne", "kok", "mai", "doi", "brx", "sa", "sat" -> ScriptBlock.DEVANAGARI
            "te" -> ScriptBlock.TELUGU
            "kn" -> ScriptBlock.KANNADA
            "ml" -> ScriptBlock.MALAYALAM
            "bn", "as", "mni" -> ScriptBlock.BENGALI
            "gu" -> ScriptBlock.GUJARATI
            "pa" -> ScriptBlock.GURMUKHI
            "or" -> ScriptBlock.ODIA
            "ur", "ks", "sd" -> ScriptBlock.ARABIC
            else -> ScriptBlock.LATIN
        }
    }

    fun detectScript(word: String): ScriptBlock {
        for (ch in word) {
            val cp = ch.code
            if (isArabicCodePoint(cp)) return ScriptBlock.ARABIC
            ScriptBlock.entries.forEach { sb ->
                if (sb != ScriptBlock.LATIN && sb != ScriptBlock.ARABIC && cp in sb.base until (sb.base + 0x80)) {
                    return sb
                }
            }
        }
        return ScriptBlock.LATIN
    }

    fun bridgeForTts(text: String, targetLangCode: String): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val targetLang = targetLangCode.trim().lowercase().substringBefore('-').substringBefore('_')
        val targetScript = targetScriptForLang(targetLang)

        return clean.split(Regex("\\s+")).joinToString(" ") { token ->
            bridgeWord(token, targetScript)
        }
    }

    private fun acronymMapFor(targetScript: ScriptBlock): Map<Char, String> = when (targetScript) {
        ScriptBlock.TAMIL -> ACRONYM_TA
        ScriptBlock.TELUGU -> ACRONYM_TE
        ScriptBlock.KANNADA -> ACRONYM_KN
        ScriptBlock.MALAYALAM -> ACRONYM_ML
        ScriptBlock.BENGALI -> ACRONYM_BN
        ScriptBlock.GUJARATI -> ACRONYM_GU
        ScriptBlock.GURMUKHI -> ACRONYM_PA
        ScriptBlock.ODIA -> ACRONYM_OR
        ScriptBlock.ARABIC -> ACRONYM_UR
        ScriptBlock.LATIN -> ACRONYM_EN
        ScriptBlock.DEVANAGARI -> ACRONYM_HI
    }

    private fun isWordChar(ch: Char): Boolean =
        ch.isLetterOrDigit() ||
            ch.category == CharCategory.NON_SPACING_MARK ||
            ch.category == CharCategory.COMBINING_SPACING_MARK ||
            ch.category == CharCategory.ENCLOSING_MARK

    private fun bridgeWord(word: String, targetScript: ScriptBlock): String {
        if (word.isBlank()) return word
        if (word.all { !it.isLetter() }) return word

        var lead = 0
        while (lead < word.length && !isWordChar(word[lead])) lead++
        var trail = word.length
        while (trail > lead && !isWordChar(word[trail - 1])) trail--
        if (lead >= trail) return word
        val prefix = word.substring(0, lead)
        val core = word.substring(lead, trail)
        val suffix = word.substring(trail)

        if (core.length in 2..5 && core.all { it in 'A'..'Z' }) {
            val map = acronymMapFor(targetScript)
            val spoken = core.map { map[it] ?: it.toString() }.joinToString(" ")
            return "$prefix$spoken$suffix"
        }

        val srcScript = detectScript(core)
        if (srcScript == targetScript) return word

        if (srcScript == ScriptBlock.ARABIC || targetScript == ScriptBlock.ARABIC) {
            return word
        }

        if (targetScript == ScriptBlock.LATIN && srcScript != ScriptBlock.LATIN) {
            return "$prefix${brahmiToLatin(core, srcScript)}$suffix"
        }

        if (srcScript == ScriptBlock.LATIN && targetScript != ScriptBlock.LATIN) {
            return "$prefix${latinToBrahmi(core, targetScript)}$suffix"
        }

        return "$prefix${brahmiToBrahmi(core, srcScript, targetScript)}$suffix"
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
        if (off == 0x4D) return true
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
                if (dst == ScriptBlock.TAMIL && cOff == 0x38 && i == 0) {
                    cOff = 0x1A
                } else if (dst == ScriptBlock.TAMIL) {
                    cOff = TAMIL_COLLAPSE_MAP[cOff] ?: cOff
                }
                sb.append((dst.base + cOff).toChar())
                i += consMatch.first.length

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
