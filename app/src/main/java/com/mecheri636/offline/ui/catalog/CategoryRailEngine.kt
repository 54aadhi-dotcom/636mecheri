package com.mecheri636.offline.ui.catalog

data class CategoryRailEntry(
    val code: String,
    val labelEn: String,
    val labelTa: String,
    val icon: String,
    val count: Int,
    val startIndex: Int
)

data class CategoryRailIndex<T>(
    val orderedItems: List<T>,
    val railEntries: List<CategoryRailEntry>,
    val categoryStartIndex: Map<String, Int>,
    val itemCategoryCodes: List<String>
) {
    fun hasMultiCategories(): Boolean = railEntries.size >= 2

    fun categoryAtItemIndex(index: Int): String? {
        if (itemCategoryCodes.isEmpty()) return null
        val safeIdx = index.coerceIn(0, itemCategoryCodes.lastIndex)
        return itemCategoryCodes[safeIdx]
    }
}

/**
 * Pure-Kotlin data-driven engine for the collapsible Left Category Rail,
 * responsive 360dp column calculation, and bi-directional Scroll-Spy index.
 * Scales seamlessly from 18 categories today to 69 or 500+ future categories.
 */
object CategoryRailEngine {
    val PREFERRED_CATEGORY_ORDER: List<String> = listOf(
        "VEG", "BEAN", "TUBER", "GREEN", "FRUIT",
        "GROC_RICE", "GROC_SPICE", "GROC_OIL", "GROC_SNACK", "GROC_HOME",
        "DAIRY", "BAKERY",
        "HOTEL_TIFFIN", "HOTEL_MEAL", "HOTEL_DRINK",
        "MEAT", "FISH", "EGG"
    )

    private val PRIORITY_MAP: Map<String, Int> = PREFERRED_CATEGORY_ORDER
        .withIndex()
        .associate { (idx, code) -> code to idx }

    private val EXACT_ICONS: Map<String, String> = mapOf(
        "VEG" to "🥬",
        "BEAN" to "🫛",
        "TUBER" to "🥔",
        "GREEN" to "🌿",
        "FRUIT" to "🍎",
        "GROC_RICE" to "🌾",
        "GROC_SPICE" to "🌶️",
        "GROC_OIL" to "🫗",
        "GROC_SNACK" to "🍪",
        "GROC_HOME" to "🧼",
        "DAIRY" to "🥛",
        "BAKERY" to "🍞",
        "HOTEL_TIFFIN" to "🥞",
        "HOTEL_MEAL" to "🍛",
        "HOTEL_DRINK" to "☕",
        "MEAT" to "🍗",
        "FISH" to "🐟",
        "EGG" to "🥚"
    )

    fun iconForCategory(categoryCode: String): String {
        val code = categoryCode.trim().uppercase()
        EXACT_ICONS[code]?.let { return it }
        return when {
            code.contains("FISH") || code.contains("SEAFOOD") || code.contains("KARUVADU") -> "🐟"
            code.contains("EGG") -> "🥚"
            code.contains("MEAT") || code.contains("POULTRY") || code.contains("MUTTON") ||
                code.contains("CHICKEN") || code.contains("BEEF") || code.contains("PORK") -> "🍗"
            code.contains("FLOWER") -> "🌺"
            code.contains("POOJA") -> "🪔"
            code.contains("DAIRY") || code.contains("MILK") || code.contains("CURD") -> "🥛"
            code.contains("BAKERY") || code.contains("SWEET") || code.contains("ICE") -> "🍞"
            code.contains("TIFFIN") || code.contains("DOSA") || code.contains("PAROTTA") -> "🥞"
            code.contains("MEAL") || code.contains("BIRYANI") || code.contains("HOTEL") -> "🍛"
            code.contains("DRINK") || code.contains("TEA") || code.contains("COFFEE") || code.contains("JUICE") -> "☕"
            code.contains("OIL") || code.contains("GHEE") -> "🫗"
            code.contains("SPICE") || code.contains("MASALA") || code.contains("DRY_FRUIT") -> "🌶️"
            code.contains("RICE") || code.contains("DAL") || code.contains("FLOUR") || code.contains("MILLET") -> "🌾"
            code.contains("SNACK") -> "🍪"
            code.contains("HOME") || code.contains("CLEAN") || code.contains("UTILITY") -> "🧼"
            code.contains("PERSONAL") || code.contains("CARE") -> "🧴"
            code.contains("GREEN") || code.contains("KEERAI") || code.contains("LEAF") -> "🌿"
            code.contains("TUBER") || code.contains("ROOT") -> "🥔"
            code.contains("BEAN") || code.contains("POD") || code.contains("MUSHROOM") -> "🫛"
            code.contains("FRUIT") -> "🍎"
            code.contains("VEG") || code.contains("GOURD") -> "🥬"
            code.contains("AGRO") || code.contains("FEED") || code.contains("FUEL") -> "🌱"
            else -> "📦"
        }
    }

    /**
     * Computes crash-safe, overlap-free grid columns from the actual available pane width (dp).
     * Guarantees >=104dp per normal card and >=78dp per mini card across all Indian scripts:
     * - 360dp full width -> 3 normal / 4 mini
     * - 287dp with 72dp rail open -> 2 normal (~132dp/card) / 3 mini (~86dp/card)
     */
    fun computeResponsiveColumns(
        availableWidthDp: Int,
        requestedColumns: Int,
        isMini: Boolean
    ): Int {
        if (requestedColumns <= 1) return 1
        val minCardDp = if (isMini) 78 else 104
        val horizontalPaddingDp = 16
        val spacingDp = 6
        val usableDp = (availableWidthDp - horizontalPaddingDp).coerceAtLeast(minCardDp)
        val maxFitting = ((usableDp + spacingDp) / (minCardDp + spacingDp)).coerceAtLeast(1)
        return requestedColumns.coerceAtMost(maxFitting)
    }

    fun <T> buildIndex(
        items: List<T>,
        idSelector: (T) -> Int,
        categoryCodeSelector: (T) -> String,
        categoryEnSelector: (T) -> String,
        categoryTaSelector: (T) -> String,
        groupContiguously: Boolean
    ): CategoryRailIndex<T> {
        if (items.isEmpty()) {
            return CategoryRailIndex(emptyList(), emptyList(), emptyMap(), emptyList())
        }
        val uniqueItems = items.distinctBy(idSelector)
        val grouped = LinkedHashMap<String, MutableList<T>>()
        for (item in uniqueItems) {
            val code = categoryCodeSelector(item).trim().ifEmpty { "OTHER" }
            grouped.getOrPut(code) { mutableListOf() }.add(item)
        }

        val orderedCodes = grouped.keys.sortedWith(
            compareBy<String> { PRIORITY_MAP[it] ?: Int.MAX_VALUE }.thenBy { it }
        )

        if (groupContiguously) {
            val orderedItems = ArrayList<T>(uniqueItems.size)
            val itemCodes = ArrayList<String>(uniqueItems.size)
            val startMap = LinkedHashMap<String, Int>(orderedCodes.size)
            val entries = ArrayList<CategoryRailEntry>(orderedCodes.size)

            for (code in orderedCodes) {
                val bucket = grouped[code] ?: continue
                val startIdx = orderedItems.size
                startMap[code] = startIdx
                val first = bucket.first()
                val en = categoryEnSelector(first).ifBlank { code }
                val ta = categoryTaSelector(first).ifBlank { en }
                entries.add(
                    CategoryRailEntry(
                        code = code,
                        labelEn = en,
                        labelTa = ta,
                        icon = iconForCategory(code),
                        count = bucket.size,
                        startIndex = startIdx
                    )
                )
                for (it in bucket) {
                    orderedItems.add(it)
                    itemCodes.add(code)
                }
            }
            return CategoryRailIndex(orderedItems, entries, startMap, itemCodes)
        } else {
            val itemCodes = uniqueItems.map { categoryCodeSelector(it).trim().ifEmpty { "OTHER" } }
            val firstIdxByCode = HashMap<String, Int>()
            for (i in itemCodes.indices) {
                val c = itemCodes[i]
                if (c !in firstIdxByCode) firstIdxByCode[c] = i
            }
            val startMap = LinkedHashMap<String, Int>(orderedCodes.size)
            val entries = ArrayList<CategoryRailEntry>(orderedCodes.size)
            for (code in orderedCodes) {
                val bucket = grouped[code] ?: continue
                val startIdx = firstIdxByCode[code] ?: 0
                startMap[code] = startIdx
                val first = bucket.first()
                val en = categoryEnSelector(first).ifBlank { code }
                val ta = categoryTaSelector(first).ifBlank { en }
                entries.add(
                    CategoryRailEntry(
                        code = code,
                        labelEn = en,
                        labelTa = ta,
                        icon = iconForCategory(code),
                        count = bucket.size,
                        startIndex = startIdx
                    )
                )
            }
            return CategoryRailIndex(uniqueItems, entries, startMap, itemCodes)
        }
    }
}
