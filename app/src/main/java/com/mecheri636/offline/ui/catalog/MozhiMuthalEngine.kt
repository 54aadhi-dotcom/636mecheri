package com.mecheri636.offline.ui.catalog

data class WheelEntry(
    val key: String,
    val label: String,
    val count: Int
)

object MozhiMuthalEngine {
    const val ALL_KEY = "__ALL__"
    const val OTHER_TA_GROUP = "பிற"

    private fun uyirmei12(base: String): List<String> = listOf(
        base,
        "$base${Char(0x0BBE)}", "$base${Char(0x0BBF)}", "$base${Char(0x0BC0)}",
        "$base${Char(0x0BC1)}", "$base${Char(0x0BC2)}", "$base${Char(0x0BC6)}",
        "$base${Char(0x0BC7)}", "$base${Char(0x0BC8)}", "$base${Char(0x0BCA)}",
        "$base${Char(0x0BCB)}", "$base${Char(0x0BCC)}"
    )

    val TAMIL_GROUPS: List<Pair<String, List<String>>> = listOf(
        "உயிர்" to listOf("அ", "ஆ", "இ", "ஈ", "உ", "ஊ", "எ", "ஏ", "ஐ", "ஒ", "ஓ", "ஔ"),
        "க" to uyirmei12("க"),
        "ச" to uyirmei12("ச"),
        "த" to uyirmei12("த"),
        "ந" to uyirmei12("ந"),
        "ப" to uyirmei12("ப"),
        "ம" to uyirmei12("ம"),
        "ய" to uyirmei12("ய"),
        "வ" to uyirmei12("வ"),
        "ஞ" to listOf("ஞ", "ஞ${Char(0x0BBE)}", "ஞ${Char(0x0BC6)}", "ஞ${Char(0x0BCA)}"),
        "ங" to listOf("ங", "ங${Char(0x0BBE)}")
    )

    private val LETTER_TO_PARENT: Map<String, String> = buildMap {
        TAMIL_GROUPS.forEach { (parent, letters) ->
            letters.forEach { ch -> put(ch, parent) }
        }
    }

    private val EN_CATEGORY_ORDER = listOf(
        "VEG" to "Veg",
        "BEAN" to "Beans",
        "TUBER" to "Tubers",
        "GREEN" to "Greens",
        "FRUIT" to "Fruits"
    )

    fun firstTamilGrapheme(raw: String): String {
        val trimmed = raw.trimStart { ch -> !ch.isLetter() && ch.code !in 0x0B80..0x0BFF }
        if (trimmed.isEmpty()) return "#"
        val first = trimmed[0]
        if (first.code !in 0x0B80..0x0BFF) {
            return first.uppercaseChar().toString()
        }
        val sb = StringBuilder().append(first)
        var i = 1
        while (i < trimmed.length) {
            val next = trimmed[i]
            if (next.code in 0x0BBE..0x0BCD || next.code == 0x0BD7 || next.code == 0x0B82) {
                sb.append(next)
                i++
            } else {
                break
            }
        }
        return sb.toString()
            .replace("${Char(0x0BC6)}${Char(0x0BBE)}", "${Char(0x0BCA)}")
            .replace("${Char(0x0BC7)}${Char(0x0BBE)}", "${Char(0x0BCB)}")
            .replace("${Char(0x0BC6)}${Char(0x0BD7)}", "${Char(0x0BCC)}")
    }

    fun parentTamilGroup(grapheme: String): String =
        LETTER_TO_PARENT[grapheme] ?: OTHER_TA_GROUP

    fun firstEnglishLetter(raw: String): String {
        val c = raw.firstOrNull { it in 'A'..'Z' || it in 'a'..'z' }
        return c?.uppercaseChar()?.toString() ?: "#"
    }

    fun scriptRangeLabel(langCode: String?): String = when (PanIndiaStrings.resolveBaseLang(langCode)) {
        "en" -> "A–Z"
        "ta" -> "அ–ஔ"
        "hi", "mr" -> "अ–ह"
        "te" -> "అ–హ"
        "kn" -> "ಅ–ಹ"
        "ml" -> "അ–ഹ"
        "gu" -> "અ–હ"
        "bn" -> "অ–হ"
        "or" -> "ଅ–ହ"
        "pa" -> "ਅ–ਹ"
        "ur" -> "ا–ے"
        else -> "A–Z"
    }

    fun firstNativeBucket(raw: String, langCode: String?): String {
        val base = PanIndiaStrings.resolveBaseLang(langCode)
        if (base == "en") return firstEnglishLetter(raw)
        if (base == "ta") return firstTamilGrapheme(raw)
        val first = raw.firstOrNull { it.isLetter() } ?: return "#"
        return if (first.code < 128) first.uppercaseChar().toString() else first.toString()
    }

    fun <T> buildTamilLeftGroups(items: List<T>, tamilLabel: (T) -> String): List<WheelEntry> {
        val counts = mutableMapOf<String, Int>()
        items.forEach { item ->
            val parent = parentTamilGroup(firstTamilGrapheme(tamilLabel(item)))
            counts[parent] = (counts[parent] ?: 0) + 1
        }
        val out = mutableListOf(WheelEntry(ALL_KEY, "அனைத்தும்", items.size))
        TAMIL_GROUPS.forEach { (parent, _) ->
            val c = counts[parent] ?: 0
            if (c > 0) out.add(WheelEntry(parent, parent, c))
        }
        val otherCount = counts[OTHER_TA_GROUP] ?: 0
        if (otherCount > 0) out.add(WheelEntry(OTHER_TA_GROUP, OTHER_TA_GROUP, otherCount))
        return out
    }

    fun <T> buildTamilRightLetters(
        items: List<T>,
        selectedParent: String,
        tamilLabel: (T) -> String
    ): List<WheelEntry> {
        val counts = mutableMapOf<String, Int>()
        var groupTotal = 0
        items.forEach { item ->
            val g = firstTamilGrapheme(tamilLabel(item))
            val p = parentTamilGroup(g)
            if (selectedParent == ALL_KEY || p == selectedParent) {
                counts[g] = (counts[g] ?: 0) + 1
                groupTotal++
            }
        }
        val out = mutableListOf(WheelEntry(ALL_KEY, "அனைத்தும்", groupTotal))
        if (selectedParent == ALL_KEY) {
            TAMIL_GROUPS.forEach { (_, letters) ->
                letters.forEach { l -> counts[l]?.let { out.add(WheelEntry(l, l, it)) } }
            }
            counts.keys.filter { it !in LETTER_TO_PARENT }.sorted().forEach { l ->
                out.add(WheelEntry(l, l, counts[l] ?: 0))
            }
        } else if (selectedParent == OTHER_TA_GROUP) {
            counts.keys.sorted().forEach { l ->
                out.add(WheelEntry(l, l, counts[l] ?: 0))
            }
        } else {
            val ordered = TAMIL_GROUPS.firstOrNull { it.first == selectedParent }?.second.orEmpty()
            ordered.forEach { l -> counts[l]?.let { out.add(WheelEntry(l, l, it)) } }
        }
        return out
    }

    fun <T> buildEnglishLeftCategories(items: List<T>, categoryCode: (T) -> String): List<WheelEntry> {
        val counts = items.groupingBy(categoryCode).eachCount()
        val out = mutableListOf(WheelEntry(ALL_KEY, "All", items.size))
        EN_CATEGORY_ORDER.forEach { (code, lbl) ->
            val c = counts[code] ?: 0
            if (c > 0) out.add(WheelEntry(code, lbl, c))
        }
        counts.keys.filter { k -> EN_CATEGORY_ORDER.none { it.first == k } }.sorted().forEach { extra ->
            out.add(WheelEntry(extra, extra, counts[extra] ?: 0))
        }
        return out
    }

    fun <T> buildEnglishRightLetters(
        items: List<T>,
        selectedCategory: String,
        categoryCode: (T) -> String,
        englishLabel: (T) -> String
    ): List<WheelEntry> {
        val counts = mutableMapOf<String, Int>()
        var total = 0
        items.forEach { item ->
            if (selectedCategory == ALL_KEY || categoryCode(item) == selectedCategory) {
                val ch = firstEnglishLetter(englishLabel(item))
                counts[ch] = (counts[ch] ?: 0) + 1
                total++
            }
        }
        val out = mutableListOf(WheelEntry(ALL_KEY, "A–Z", total))
        ('A'..'Z').forEach { c ->
            val k = c.toString()
            counts[k]?.let { out.add(WheelEntry(k, k, it)) }
        }
        counts["#"]?.let { out.add(WheelEntry("#", "#", it)) }
        return out
    }

    fun <T> buildLocalizedLeftCategories(
        items: List<T>,
        langCode: String?,
        categoryCode: (T) -> String
    ): List<WheelEntry> {
        val counts = items.groupingBy(categoryCode).eachCount()
        val allLbl = PanIndiaStrings.bi("All", "அனைத்தும்", langCode)
        val out = mutableListOf(WheelEntry(ALL_KEY, allLbl, items.size))
        counts.entries
            .sortedBy { PanIndiaStrings.categoryLabel(it.key, it.key, it.key, langCode) }
            .forEach { (code, c) ->
                if (c > 0) {
                    val catLbl = PanIndiaStrings.categoryLabel(code, code, code, langCode).ifBlank { code }
                    val localized = if (catLbl == code) PanIndiaStrings.bi(code, code, langCode) else catLbl
                    out.add(WheelEntry(code, localized, c))
                }
            }
        return out
    }

    fun <T> buildLocalizedRightLetters(
        items: List<T>,
        selectedCategory: String,
        langCode: String?,
        categoryCode: (T) -> String,
        displayLabel: (T) -> String
    ): List<WheelEntry> {
        val counts = mutableMapOf<String, Int>()
        var total = 0
        items.forEach { item ->
            if (selectedCategory == ALL_KEY || categoryCode(item) == selectedCategory) {
                val ch = firstNativeBucket(displayLabel(item), langCode)
                counts[ch] = (counts[ch] ?: 0) + 1
                total++
            }
        }
        val out = mutableListOf(WheelEntry(ALL_KEY, scriptRangeLabel(langCode), total))
        counts.keys.filter { it != "#" }.sorted().forEach { k ->
            counts[k]?.let { out.add(WheelEntry(k, k, it)) }
        }
        counts["#"]?.let { out.add(WheelEntry("#", "#", it)) }
        return out
    }

    fun <T> filterByWheel(
        items: List<T>,
        isTamilMode: Boolean,
        selectedLeft: String,
        selectedRight: String,
        tamilLabel: (T) -> String,
        englishLabel: (T) -> String,
        categoryCode: (T) -> String
    ): List<T> {
        if (selectedLeft == ALL_KEY && selectedRight == ALL_KEY) return items
        return items.filter { item ->
            if (isTamilMode) {
                val g = firstTamilGrapheme(tamilLabel(item))
                val p = parentTamilGroup(g)
                val leftOk = selectedLeft == ALL_KEY || p == selectedLeft
                val rightOk = selectedRight == ALL_KEY || g == selectedRight
                leftOk && rightOk
            } else {
                val leftOk = selectedLeft == ALL_KEY || categoryCode(item) == selectedLeft
                val rightOk = selectedRight == ALL_KEY || firstEnglishLetter(englishLabel(item)) == selectedRight
                leftOk && rightOk
            }
        }
    }

    fun <T> filterByLocalizedWheel(
        items: List<T>,
        langCode: String?,
        isTamilMode: Boolean,
        selectedLeft: String,
        selectedRight: String,
        tamilLabel: (T) -> String,
        displayLabel: (T) -> String,
        categoryCode: (T) -> String
    ): List<T> {
        if (selectedLeft == ALL_KEY && selectedRight == ALL_KEY) return items
        if (isTamilMode || langCode.equals("ta", ignoreCase = true)) {
            return filterByWheel(items, true, selectedLeft, selectedRight, tamilLabel, displayLabel, categoryCode)
        }
        return items.filter { item ->
            val leftOk = selectedLeft == ALL_KEY || categoryCode(item) == selectedLeft
            val rightOk = selectedRight == ALL_KEY || firstNativeBucket(displayLabel(item), langCode) == selectedRight
            leftOk && rightOk
        }
    }
}
