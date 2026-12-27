package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.data.db.CatalogDisplayItem

enum class UserRole { SELLER, BUYER }
enum class AppLanguage { TAMIL, ENGLISH, BILINGUAL }
enum class AppThemeMode { SUNLIGHT_LIGHT, OLED_DARK }

enum class ViewMode(val labelEn: String, val labelTa: String) {
    ADAPTIVE_GRID("Adaptive Grid", "தானியங்கி கட்டம்"),
    ACCORDION_HEADERS("Headers (▲/▼)", "தலைப்புகள் (▲/▼)"),
    COMPACT_LIST("Compact List", "சுருக்கப் பட்டியல்"),
    GRID_2_COL("2-Col Grid", "2-நிரல் கட்டம்"),
    GRID_3_MINI("3-Col Mini", "3-நிரல் சிறிய ஐகான்")
}

enum class SortOption(
    val labelEn: String,
    val labelTa: String,
    val sellerOnly: Boolean = false
) {
    CATALOG_ID_ASC("Default (Shop Order)", "இயல்பு (கடை வரிசை)"),
    PRICE_LOW_HIGH("Price: Low → High", "விலை: குறைவு → அதிகம்"),
    PRICE_HIGH_LOW("Price: High → Low", "விலை: அதிகம் → குறைவு"),
    NAME_EN_ASC("Name: A → Z", "பெயர்: A → Z"),
    NAME_EN_DESC("Name: Z → A", "பெயர்: Z → A"),
    NAME_TA_ASC("Tamil: அ → ஃ", "தமிழ்: அ → ஃ"),
    ACTIVE_FIRST("ON / Available First", "உள்ளவை முதலில்", sellerOnly = true),
    RECENTLY_UPDATED("Recently Updated", "சமீபத்தில் மாற்றியவை")
}

enum class IconDensity(val iconDp: Int, val rowDp: Int) {
    SMALL(28, 56),
    MEDIUM(40, 68)
}

enum class ExpandStyle { INLINE_EXPAND, ZOOM_PREVIEW_CARD }

enum class PriceBracket(val label: String, val minPaise: Long, val maxPaise: Long) {
    ALL("All ₹", 0L, Long.MAX_VALUE),
    UNDER_20("≤ ₹20", 1L, 2000L),
    FROM_20_TO_50("₹20–₹50", 2001L, 5000L),
    FROM_50_TO_100("₹50–₹100", 5001L, 10000L),
    FROM_100_TO_250("₹100–₹250", 10001L, 25000L),
    FROM_250_TO_500("₹250–₹500", 25001L, 50000L),
    ABOVE_500("> ₹500", 50001L, Long.MAX_VALUE)
}

enum class DietFilter(val code: Int, val icon: String, val labelEn: String, val labelTa: String) {
    VEG(1, "🟢", "Veg", "சைவம்"),
    EGG(2, "🟡", "Egg", "முட்டை"),
    NON_VEG(3, "🔴", "Non-Veg", "அசைவம்"),
    NON_FOOD(0, "⚪", "Non-Food", "உணவல்லாதவை")
}

enum class AvailabilityFilter(val labelEn: String, val labelTa: String) {
    ALL("All Items", "அனைத்தும்"),
    ON_ONLY("ON • Available", "ON • உள்ளது"),
    OFF_ONLY("OFF • Hidden", "OFF • மறைவு"),
    PRICED_ONLY("Price Set (₹ > 0)", "விலை உள்ளவை"),
    NO_PRICE_ONLY("Price Not Set", "விலை இல்லாதவை"),
    IN_CART_ONLY("In My Cart", "பையில் உள்ளவை")
}

enum class FreshnessFilter(val labelEn: String, val labelTa: String) {
    ALL("All Types", "அனைத்தும்"),
    FRESH_DAILY("Fresh / Perishable", "புதிய / அழுகக்கூடியவை"),
    SHELF_STABLE("Shelf-Stable / Dry", "நெடுநாள் / உலர்"),
    NON_EDIBLE_HAZARD("Non-Edible / Caution", "உண்ணாதவை / எச்சரிக்கை")
}

data class CatalogFilterState(
    val searchQuery: String = "",
    val selectedCategories: Set<String> = emptySet(),
    val selectedGrades: Set<String> = emptySet(),
    val selectedUnits: Set<String> = emptySet(),
    val priceBracket: PriceBracket = PriceBracket.ALL,
    val sellerShowAddedOnly: Boolean = true,
    val buyerHidePersonalHidden: Boolean = true,
    val sortOption: SortOption = SortOption.CATALOG_ID_ASC,
    val viewMode: ViewMode = ViewMode.ADAPTIVE_GRID,
    val selectedDiets: Set<DietFilter> = emptySet(),
    val availabilityFilter: AvailabilityFilter = AvailabilityFilter.ALL,
    val freshnessFilter: FreshnessFilter = FreshnessFilter.ALL,
    val customMinPricePaise: Long? = null,
    val customMaxPricePaise: Long? = null
) {
    fun hasCustomPrice(): Boolean = customMinPricePaise != null || customMaxPricePaise != null

    fun hasPriceFilter(): Boolean = hasCustomPrice() || priceBracket != PriceBracket.ALL

    fun activeFacetCount(): Int =
        (if (selectedCategories.isNotEmpty()) 1 else 0) +
            (if (selectedDiets.isNotEmpty()) 1 else 0) +
            (if (selectedUnits.isNotEmpty()) 1 else 0) +
            (if (hasPriceFilter()) 1 else 0) +
            (if (availabilityFilter != AvailabilityFilter.ALL) 1 else 0) +
            (if (freshnessFilter != FreshnessFilter.ALL) 1 else 0)

    fun resetFacets(): CatalogFilterState = copy(
        selectedCategories = emptySet(),
        selectedGrades = emptySet(),
        selectedUnits = emptySet(),
        priceBracket = PriceBracket.ALL,
        selectedDiets = emptySet(),
        availabilityFilter = AvailabilityFilter.ALL,
        freshnessFilter = FreshnessFilter.ALL,
        customMinPricePaise = null,
        customMaxPricePaise = null
    )
}

data class VisualCustomization(
    val language: AppLanguage = AppLanguage.BILINGUAL,
    val themeMode: AppThemeMode = AppThemeMode.SUNLIGHT_LIGHT,
    val iconDensity: IconDensity = IconDensity.SMALL,
    val expandStyle: ExpandStyle = ExpandStyle.INLINE_EXPAND
)

data class CategorySection(
    val code: String,
    val titleEn: String,
    val titleTa: String,
    val items: List<CatalogDisplayItem>
)

object CatalogFilterEngine {
    private val CATEGORY_ORDER = listOf("VEG", "BEAN", "TUBER", "GREEN", "FRUIT")

    private val NON_FOOD_CATS = setOf(
        "GROC_HOME", "NATURAL_USAGE", "OPTIONAL_FMCG", "CONVENTIONAL_FMCG",
        "BIO_PERSONAL_CARE", "HOME_BIO_UTILITY", "POOJA_BIO_ITEMS",
        "FLOWERS_FRESH", "BIO_FUEL_AGRO_FEED"
    )
    private val NON_VEG_CATS = setOf(
        "MEAT", "FISH", "MEAT_SEAFOOD", "POULTRY_CUTS_OFFAL", "MUTTON_LAMB_OFFAL",
        "FISH_MARINE_LARGE", "FISH_MARINE_SMALL", "FISH_FRESHWATER",
        "SEAFOOD_SHELLFISH", "DRY_FISH_KARUVADU", "BEEF_PORK_DRIED"
    )
    private val EGG_CATS = setOf("EGG", "EGG_SPECIALTY")

    @Volatile
    private var mpakMetaById: Map<Int, com.mecheri636.offline.data.db.MpakItemMeta> = emptyMap()

    fun registerMpakMetadata(meta: Map<Int, com.mecheri636.offline.data.db.MpakItemMeta>) {
        if (meta.isNotEmpty()) mpakMetaById = meta
    }

    fun inferDiet(item: CatalogDisplayItem): DietFilter {
        mpakMetaById[item.productId]?.let { meta ->
            when (meta.dietDot) {
                0 -> return DietFilter.NON_FOOD
                1 -> return DietFilter.VEG
                2 -> return DietFilter.EGG
                3 -> return DietFilter.NON_VEG
                else -> Unit
            }
        }
        val cat = item.categoryCode.uppercase()
        val nm = item.nameEn.lowercase()
        if (cat in NON_FOOD_CATS) {
            if (nm.contains("infant formula") || nm.contains("baby cereal")) return DietFilter.VEG
            return DietFilter.NON_FOOD
        }
        if (nm.contains("non-edible") || nm.contains("lamp oil") || nm.contains("garland") ||
            nm.contains("jasmine") || nm.contains("mullai flower") || nm.contains("kanakambaram") ||
            nm.contains("marigold") || nm.contains("lotus flower") || nm.contains("tulasi garland")
        ) return DietFilter.NON_FOOD
        if (cat in EGG_CATS) return DietFilter.EGG
        if (!nm.contains("eggless") && (
                nm.contains("egg ") || nm.endsWith(" egg") || nm.contains("omelette") ||
                nm.contains("kalakki") || nm.contains("half-boil")
            )
        ) return DietFilter.EGG
        if (cat in NON_VEG_CATS) return DietFilter.NON_VEG
        if (nm.contains("chicken") || nm.contains("mutton") || nm.contains("fish") ||
            nm.contains("prawn") || nm.contains("crab") || nm.contains("kari dosa") ||
            nm.contains("karuvadu") || nm.contains("quail") || nm.contains("duck") ||
            nm.contains("squid") || nm.contains("shark") || nm.contains("tuna") ||
            nm.contains("beef") || nm.contains("pork")
        ) return DietFilter.NON_VEG
        return DietFilter.VEG
    }

    fun isNonEdibleOrHazard(item: CatalogDisplayItem): Boolean {
        if (item.nameEn.contains("⚠") || item.nameTa.contains("⚠")) return true
        val nm = item.nameEn.lowercase()
        if (nm.contains("non-edible") || nm.contains("poison") || nm.contains("acid") ||
            nm.contains("bleach") || nm.contains("mosquito") || nm.contains("cockroach") ||
            nm.contains("rat bait") || nm.contains("naphthalene") || nm.contains("phenyl") ||
            nm.contains("cleaner") || nm.contains("detergent") || nm.contains("lamp oil") ||
            nm.contains("drain pipe") || nm.contains("ant killer")
        ) return true
        return inferDiet(item) == DietFilter.NON_FOOD
    }

    fun snapPriceRupees(rawRs: Float): Long {
        val v = rawRs.toLong().coerceAtLeast(0L)
        return when {
            v <= 100L -> ((v + 2L) / 5L) * 5L
            v <= 500L -> ((v + 12L) / 25L) * 25L
            else -> ((v + 25L) / 50L) * 50L
        }
    }

    fun apply(
        raw: List<CatalogDisplayItem>,
        role: UserRole,
        filter: CatalogFilterState
    ): List<CatalogDisplayItem> {
        val q = filter.searchQuery.trim().lowercase()
        val filtered = raw.filter { item ->
            val roleOk = if (role == UserRole.SELLER && filter.sellerShowAddedOnly && filter.availabilityFilter != AvailabilityFilter.OFF_ONLY) item.isEnabledInShop else true
            val queryOk = com.mecheri636.offline.domain.SmartSuggestionEngine.matchesQuery(item, q) ||
                MultiLangEngine.matchesPhoneticQuery(q, item.nameEn, item.nameTa)
            val catOk = filter.selectedCategories.isEmpty() || item.categoryCode in filter.selectedCategories
            val unitOk = filter.selectedUnits.isEmpty() || item.unit in filter.selectedUnits
            val dietOk = filter.selectedDiets.isEmpty() || inferDiet(item) in filter.selectedDiets
            val availOk = when (filter.availabilityFilter) {
                AvailabilityFilter.ALL -> true
                AvailabilityFilter.ON_ONLY -> item.isEnabledInShop && item.stockStatus > 0
                AvailabilityFilter.OFF_ONLY -> !item.isEnabledInShop || item.stockStatus == 0
                AvailabilityFilter.PRICED_ONLY -> item.pricePaise > 0L
                AvailabilityFilter.NO_PRICE_ONLY -> item.pricePaise <= 0L
                AvailabilityFilter.IN_CART_ONLY -> item.buyerCartQtyMilli > 0L
            }
            val freshOk = when (filter.freshnessFilter) {
                FreshnessFilter.ALL -> true
                FreshnessFilter.FRESH_DAILY -> item.isPerishable
                FreshnessFilter.SHELF_STABLE -> !item.isPerishable && !isNonEdibleOrHazard(item)
                FreshnessFilter.NON_EDIBLE_HAZARD -> isNonEdibleOrHazard(item)
            }
            val priceOk = when {
                filter.hasCustomPrice() -> {
                    val minP = filter.customMinPricePaise ?: 1L
                    val maxP = filter.customMaxPricePaise ?: Long.MAX_VALUE
                    item.pricePaise > 0L && item.pricePaise in minP..maxP
                }
                filter.priceBracket != PriceBracket.ALL -> {
                    item.pricePaise in filter.priceBracket.minPaise..filter.priceBracket.maxPaise
                }
                else -> true
            }
            roleOk && queryOk && catOk && unitOk && dietOk && availOk && freshOk && priceOk
        }
        return when (filter.sortOption) {
            SortOption.CATALOG_ID_ASC -> filtered.sortedBy { it.productId }
            SortOption.NAME_EN_ASC -> filtered.sortedBy { it.nameEn.lowercase() }
            SortOption.NAME_EN_DESC -> filtered.sortedByDescending { it.nameEn.lowercase() }
            SortOption.NAME_TA_ASC -> filtered.sortedBy { it.nameTa }
            SortOption.PRICE_LOW_HIGH -> filtered.sortedWith(
                compareBy<CatalogDisplayItem> { if (it.pricePaise > 0L) 0 else 1 }
                    .thenBy { it.pricePaise }
                    .thenBy { it.productId }
            )
            SortOption.PRICE_HIGH_LOW -> filtered.sortedWith(
                compareByDescending<CatalogDisplayItem> { it.pricePaise }.thenBy { it.productId }
            )
            SortOption.ACTIVE_FIRST -> filtered.sortedWith(
                compareBy<CatalogDisplayItem> { if (it.isEnabledInShop && it.stockStatus > 0) 0 else 1 }
                    .thenBy { it.productId }
            )
            SortOption.RECENTLY_UPDATED -> filtered.sortedByDescending { it.updatedAt }
        }
    }

    fun groupByCategory(items: List<CatalogDisplayItem>): List<CategorySection> {
        val grouped = items.groupBy { it.categoryCode }
        return (CATEGORY_ORDER + listOf("GROC_RICE", "GROC_SPICE", "GROC_OIL", "GROC_SNACK", "GROC_HOME", "HOTEL_TIFFIN", "HOTEL_MEAL", "HOTEL_DRINK", "MEAT", "FISH", "EGG", "DAIRY", "BAKERY") + grouped.keys.sorted()).distinct().mapNotNull { code ->
            val list = grouped[code]
            if (list.isNullOrEmpty()) null else {
                val f = list.first()
                CategorySection(code, f.categoryEn, f.categoryTa, list)
            }
        }
    }

    fun formatRs(paise: Long): String = "₹${"%.2f".format(paise / 100.0)}"

    fun formatRsClean(paise: Long): String {
        val neg = paise < 0L
        val absP = kotlin.math.abs(paise)
        val rs = absP / 100L
        val rem = absP % 100L
        val sign = if (neg) "-" else ""
        return if (rem == 0L) "${sign}₹$rs" else "${sign}₹$rs.%02d".format(java.util.Locale.US, rem)
    }

    fun formatQty(milli: Long, unit: String): String =
        TamilNaduUnitEngine.formatQty(milli, unit)
}
