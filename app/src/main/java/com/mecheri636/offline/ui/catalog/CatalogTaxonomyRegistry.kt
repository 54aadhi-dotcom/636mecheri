package com.mecheri636.offline.ui.catalog

data class SubCategorySpec(
    val code: String,
    val shopTypeCode: String,
    val icon: String
)

/**
 * Single data-driven taxonomy source of truth for 636mecheri.
 * Unifies:
 *  - 10 active Shop Types (9 core natural/daily + 1 optional OPTIONAL_FMCG)
 *  - 68 active Subcategories + 1 hidden ARCHIVED_LEGACY bucket (69 total)
 *  - Automatic backward-compatible bridge for legacy 5 Shop Type codes & 18 legacy category codes
 *  - Forward-compatible prefix + box-icon fallback for unlimited future categories (#70..#500+)
 */
object CatalogTaxonomyRegistry {
    const val ARCHIVED_SHOP_TYPE = "ARCHIVED"
    const val ARCHIVED_CATEGORY_CODE = "ARCHIVED_LEGACY"

    val DEFAULT_SHOP_TYPE_CODES: Set<String> = setOf("VEG_TUBER", "GREENS_HERBS", "FRUITS_NUTS")

    val LEGACY_SHOP_TYPE_ALIASES: Map<String, Set<String>> = mapOf(
        "PRODUCE" to setOf("VEG_TUBER", "GREENS_HERBS", "FRUITS_NUTS"),
        "GROCERY" to setOf("GRAINS_DALS", "SPICES_OILS", "NATURAL_USAGE"),
        "HOTEL" to setOf("COOKED_BAKERY_DRINKS"),
        "MEAT_FISH" to setOf("MEAT_SEAFOOD"),
        "DAIRY_BAKERY" to setOf("DAIRY_EGGS", "COOKED_BAKERY_DRINKS")
    )

    val LEGACY_CATEGORY_ORDER: List<String> = listOf(
        "VEG", "BEAN", "TUBER", "GREEN", "FRUIT",
        "GROC_RICE", "GROC_SPICE", "GROC_OIL", "GROC_SNACK", "GROC_HOME",
        "DAIRY", "BAKERY",
        "HOTEL_TIFFIN", "HOTEL_MEAL", "HOTEL_DRINK",
        "MEAT", "FISH", "EGG"
    )

    val ALL_SUBCATEGORIES: List<SubCategorySpec> = listOf(
        SubCategorySpec("VEG_DAILY", "VEG_TUBER", "🥬"),
        SubCategorySpec("TUBER_ROOT", "VEG_TUBER", "🥔"),
        SubCategorySpec("VEG_GOURD", "VEG_TUBER", "🎃"),
        SubCategorySpec("BEAN_POD", "VEG_TUBER", "🫛"),
        SubCategorySpec("STEM_SALAD_CUT", "VEG_TUBER", "🥒"),
        SubCategorySpec("MUSHROOM_FUNGI", "VEG_TUBER", "🍄"),
        SubCategorySpec("KEERAI_MARKET", "GREENS_HERBS", "🌿"),
        SubCategorySpec("KEERAI_TRADITIONAL", "GREENS_HERBS", "🌱"),
        SubCategorySpec("LEAF_AROMATIC_HERB", "GREENS_HERBS", "🍃"),
        SubCategorySpec("FRUIT_TROPICAL_LOCAL", "FRUITS_NUTS", "🍎"),
        SubCategorySpec("FRUIT_BANANA_MANGO", "FRUITS_NUTS", "🍌"),
        SubCategorySpec("FRUIT_HILL_BERRY", "FRUITS_NUTS", "🍓"),
        SubCategorySpec("PALM_COCONUT_EDIBLE", "FRUITS_NUTS", "🥥"),
        SubCategorySpec("DRY_FRUIT_NUT_SEED", "FRUITS_NUTS", "🥜"),
        SubCategorySpec("RICE_MODERN", "GRAINS_DALS", "🍚"),
        SubCategorySpec("RICE_HERITAGE", "GRAINS_DALS", "🌾"),
        SubCategorySpec("PULSES_DAL", "GRAINS_DALS", "🫘"),
        SubCategorySpec("MILLET_GRAIN", "GRAINS_DALS", "🌾"),
        SubCategorySpec("FLOUR_MEAL", "GRAINS_DALS", "🥣"),
        SubCategorySpec("RAVA_FLAKES_SEMIYA", "GRAINS_DALS", "🍜"),
        SubCategorySpec("OIL_FAT_EDIBLE", "SPICES_OILS", "🫗"),
        SubCategorySpec("SPICE_DAILY_CHILLI", "SPICES_OILS", "🌶️"),
        SubCategorySpec("SPICE_GARAM_AROMATIC", "SPICES_OILS", "⭐"),
        SubCategorySpec("MASALA_CURRY_POWDER", "SPICES_OILS", "🍛"),
        SubCategorySpec("PODI_INSTANT_MIX", "SPICES_OILS", "🥣"),
        SubCategorySpec("SWEETENER_HONEY", "SPICES_OILS", "🍯"),
        SubCategorySpec("SALT_LEAVENER", "SPICES_OILS", "🧂"),
        SubCategorySpec("SIDDHA_EDIBLE", "SPICES_OILS", "🌿"),
        SubCategorySpec("VATHAL_APPALAM", "SPICES_OILS", "🫓"),
        SubCategorySpec("PICKLE_CONDIMENT", "SPICES_OILS", "🫙"),
        SubCategorySpec("DAIRY_MILK_CULTURED", "DAIRY_EGGS", "🥛"),
        SubCategorySpec("DAIRY_SOLIDS_CHEESE", "DAIRY_EGGS", "🧀"),
        SubCategorySpec("PLANT_MILK_TOFU", "DAIRY_EGGS", "🥥"),
        SubCategorySpec("BATTER_FRESH_DOUGH", "DAIRY_EGGS", "🥣"),
        SubCategorySpec("EGG_SPECIALTY", "DAIRY_EGGS", "🥚"),
        SubCategorySpec("POULTRY_CUTS_OFFAL", "MEAT_SEAFOOD", "🍗"),
        SubCategorySpec("MUTTON_LAMB_OFFAL", "MEAT_SEAFOOD", "🥩"),
        SubCategorySpec("FISH_MARINE_LARGE", "MEAT_SEAFOOD", "🐟"),
        SubCategorySpec("FISH_MARINE_SMALL", "MEAT_SEAFOOD", "🐠"),
        SubCategorySpec("FISH_FRESHWATER", "MEAT_SEAFOOD", "🐡"),
        SubCategorySpec("SEAFOOD_SHELLFISH", "MEAT_SEAFOOD", "🦐"),
        SubCategorySpec("DRY_FISH_KARUVADU", "MEAT_SEAFOOD", "🐟"),
        SubCategorySpec("BEEF_PORK_DRIED", "MEAT_SEAFOOD", "🥓"),
        SubCategorySpec("TIFFIN_IDLI_DOSA", "COOKED_BAKERY_DRINKS", "🥞"),
        SubCategorySpec("TIFFIN_PUTTU_KOOZH", "COOKED_BAKERY_DRINKS", "🍲"),
        SubCategorySpec("COOKED_MEALS_GRAVIES", "COOKED_BAKERY_DRINKS", "🍛"),
        SubCategorySpec("COOKED_PAROTTA_FAST", "COOKED_BAKERY_DRINKS", "🫓"),
        SubCategorySpec("TANDOOR_REGIONAL_HOTEL", "COOKED_BAKERY_DRINKS", "🍗"),
        SubCategorySpec("COOKED_SOUPS_BROTHS", "COOKED_BAKERY_DRINKS", "🥣"),
        SubCategorySpec("BEVERAGE_HOT_BASE", "COOKED_BAKERY_DRINKS", "☕"),
        SubCategorySpec("BEVERAGE_COLD_DRINK", "COOKED_BAKERY_DRINKS", "🥤"),
        SubCategorySpec("JUICE_MILKSHAKE_FALOODA", "COOKED_BAKERY_DRINKS", "🧃"),
        SubCategorySpec("BAKERY_BREAD_PUFFS", "COOKED_BAKERY_DRINKS", "🍞"),
        SubCategorySpec("BAKERY_CAFE_FAST", "COOKED_BAKERY_DRINKS", "🍔"),
        SubCategorySpec("CAKES_ICE_CONFECTION", "COOKED_BAKERY_DRINKS", "🍰"),
        SubCategorySpec("TRADITIONAL_TN_SWEETS", "COOKED_BAKERY_DRINKS", "🍮"),
        SubCategorySpec("SWEETS_FESTIVAL_MILK", "COOKED_BAKERY_DRINKS", "🍬"),
        SubCategorySpec("STREET_CHAAT_SUNDAL", "COOKED_BAKERY_DRINKS", "🥟"),
        SubCategorySpec("SNACKS_TN_TRADITIONAL", "COOKED_BAKERY_DRINKS", "🥨"),
        SubCategorySpec("SAVOURY_CHIPS_SNACK", "COOKED_BAKERY_DRINKS", "🍪"),
        SubCategorySpec("PANTRY_FROZEN_INSTANT", "COOKED_BAKERY_DRINKS", "🧊"),
        SubCategorySpec("NUTRITION_BABY_SPECIAL", "COOKED_BAKERY_DRINKS", "🍼"),
        SubCategorySpec("HOME_BIO_UTILITY", "NATURAL_USAGE", "🧺"),
        SubCategorySpec("BIO_PERSONAL_CARE", "NATURAL_USAGE", "🧼"),
        SubCategorySpec("POOJA_BIO_ITEMS", "NATURAL_USAGE", "🪔"),
        SubCategorySpec("FLOWERS_FRESH", "NATURAL_USAGE", "🌺"),
        SubCategorySpec("BIO_FUEL_AGRO_FEED", "NATURAL_USAGE", "🌱"),
        SubCategorySpec("CONVENTIONAL_FMCG", "OPTIONAL_FMCG", "🧴"),
        SubCategorySpec("ARCHIVED_LEGACY", "ARCHIVED", "🗄️")
    )

    val ACTIVE_SUBCATEGORIES: List<SubCategorySpec> = ALL_SUBCATEGORIES.filter { it.shopTypeCode != ARCHIVED_SHOP_TYPE }

    val PREFERRED_CATEGORY_ORDER: List<String> =
        LEGACY_CATEGORY_ORDER + ACTIVE_SUBCATEGORIES.map { it.code }

    private val SUBCAT_ICON_MAP: Map<String, String> = ALL_SUBCATEGORIES.associate { it.code to it.icon }

    private val LEGACY_ICON_MAP: Map<String, String> = mapOf(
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

    fun isArchivedCategory(categoryCode: String): Boolean {
        val c = categoryCode.trim().uppercase()
        return c == ARCHIVED_CATEGORY_CODE || c == ARCHIVED_SHOP_TYPE
    }

    fun subCategoriesForShopType(shopTypeCode: String): Set<String> {
        val c = shopTypeCode.trim().uppercase()
        return ACTIVE_SUBCATEGORIES.filter { it.shopTypeCode == c }.map { it.code }.toSet()
    }

    fun iconForCategory(categoryCode: String): String {
        val code = categoryCode.trim().uppercase()
        SUBCAT_ICON_MAP[code]?.let { return it }
        LEGACY_ICON_MAP[code]?.let { return it }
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
}
