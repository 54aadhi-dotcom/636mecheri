package com.mecheri636.offline.ui.catalog

import java.util.concurrent.ConcurrentHashMap

/**
 * Commit H1A: Pure-Kotlin Single Source of Truth (SSOT) engine for automatic 2-way
 * Horizontal Master Category Strip <-> Vertical Subcategory Side Rail <-> Product Grid sync.
 *
 * - O(1) reverse lookup from any of the 68 active subcategories (or legacy codes) to its parent ShopTypeOption.
 * - Never-vanishing Side Rail policy: stays toggleable at 0, 1, 2, or 1,922 items across Buyer & Seller.
 * - Deterministic 450ms Anti-Loop Guard prevents Horizontal <-> Vertical <-> Scroll-Spy bounce loops.
 * - Zero hardcoded enum names: automatically adapts when future categories (#11..#30) or subcategories (#69..#500) are added.
 */
object DualAxisNavigationEngine {
    const val ALL_SHOP_TYPE = "ALL"
    const val SYNC_LOCK_MS = 450L

    private val ACTIVE_SUBCAT_TO_SHOP_TYPE: Map<String, String> =
        CatalogTaxonomyRegistry.ACTIVE_SUBCATEGORIES.associate {
            it.code.trim().uppercase() to it.shopTypeCode.trim().uppercase()
        }

    private val FALLBACK_CACHE = ConcurrentHashMap<String, String>()

    fun parentShopTypeForCategory(categoryCode: String?): String? {
        val clean = categoryCode?.trim()?.uppercase().orEmpty()
        if (clean.isEmpty()) return null
        ACTIVE_SUBCAT_TO_SHOP_TYPE[clean]?.let { return it }
        FALLBACK_CACHE[clean]?.let { return it.ifEmpty { null } }
        val resolved = ShopTypeOption.values()
            .firstOrNull { ShopTypeRegistry.matchesProduct(it.code, clean, 0) }
            ?.code
            .orEmpty()
        FALLBACK_CACHE[clean] = resolved
        return resolved.ifEmpty { null }
    }

    fun shouldAllowSideRail(viewMode: ViewMode): Boolean =
        viewMode != ViewMode.ACCORDION_HEADERS

    fun horizontalStripIndex(
        activeShopType: String,
        options: List<ShopTypeOption> = ShopTypeOption.values().toList()
    ): Int {
        val clean = activeShopType.trim().uppercase()
        if (clean.isEmpty() || clean == ALL_SHOP_TYPE) return 0
        val idx = options.indexOfFirst { it.code.equals(clean, ignoreCase = true) }
        return if (idx >= 0) idx + 1 else 0
    }

    fun resolveHorizontalHighlight(
        selectedHorizontal: String,
        activeVerticalSubCategory: String?
    ): String {
        val cleanSel = selectedHorizontal.trim().uppercase().ifEmpty { ALL_SHOP_TYPE }
        if (cleanSel != ALL_SHOP_TYPE) return cleanSel
        return parentShopTypeForCategory(activeVerticalSubCategory) ?: ALL_SHOP_TYPE
    }

    fun resolveSyncedSubCategory(
        activeRailCategory: String?,
        railEntries: List<CategoryRailEntry>,
        isContiguousSort: Boolean,
        firstVisibleIndex: Int,
        categoryAtFirstVisible: String?
    ): String? {
        if (!activeRailCategory.isNullOrBlank()) return activeRailCategory
        if (railEntries.size == 1) return railEntries.first().code
        if (isContiguousSort && firstVisibleIndex > 0 && !categoryAtFirstVisible.isNullOrBlank()) {
            return categoryAtFirstVisible
        }
        return null
    }

    fun shouldAcceptScrollSpy(
        nowMs: Long,
        lockUntilMs: Long,
        isContiguousSort: Boolean
    ): Boolean = isContiguousSort && nowMs >= lockUntilMs

    private val TAXONOMY_PRIORITY: Map<String, Int> =
        CatalogTaxonomyRegistry.PREFERRED_CATEGORY_ORDER
            .withIndex()
            .associate { (idx, code) -> code.trim().uppercase() to idx }

    fun orderSubCategoryCodes(codes: Iterable<String>): List<String> =
        codes.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith(
                compareBy<String> { TAXONOMY_PRIORITY[it.uppercase()] ?: Int.MAX_VALUE }
                    .thenBy { it.uppercase() }
            )

    fun resolveHorizontalAfterFilterApply(
        currentHorizontal: String,
        selectedSubCategories: Set<String>
    ): String {
        val cleanCur = currentHorizontal.trim().uppercase().ifEmpty { ALL_SHOP_TYPE }
        if (selectedSubCategories.isEmpty()) return cleanCur
        val parents = selectedSubCategories
            .mapNotNull { parentShopTypeForCategory(it) }
            .distinct()
        return when (parents.size) {
            1 -> parents.first()
            else -> ALL_SHOP_TYPE
        }
    }

    fun reconcileSelectedSubCategories(
        selectedSubCategories: Set<String>,
        nextHorizontal: String
    ): Set<String> {
        if (selectedSubCategories.isEmpty()) return emptySet()
        val cleanNext = nextHorizontal.trim().uppercase().ifEmpty { ALL_SHOP_TYPE }
        if (cleanNext == ALL_SHOP_TYPE) return emptySet()
        return selectedSubCategories.filterTo(LinkedHashSet()) { code ->
            parentShopTypeForCategory(code).equals(cleanNext, ignoreCase = true)
        }
    }

    fun <T> computeShopTypeCounts(
        items: List<T>,
        categoryCodeSelector: (T) -> String
    ): Map<String, Int> {
        if (items.isEmpty()) return emptyMap()
        val counts = HashMap<String, Int>(16)
        for (item in items) {
            val st = parentShopTypeForCategory(categoryCodeSelector(item)) ?: continue
            counts[st] = (counts[st] ?: 0) + 1
        }
        return counts
    }
}
