package com.mecheri636.offline.ui.catalog

enum class ShopTypeOption(
    val code: String,
    val icon: String,
    val labelEn: String,
    val labelTa: String,
    val categoryCodes: Set<String>
) {
    VEG_TUBER("VEG_TUBER", "🥬", "Veg & Tubers", "காய்கறி & கிழங்கு", setOf("VEG_DAILY", "TUBER_ROOT", "VEG_GOURD", "BEAN_POD", "STEM_SALAD_CUT", "MUSHROOM_FUNGI", "VEG", "TUBER", "BEAN")),
    GREENS_HERBS("GREENS_HERBS", "🌿", "Greens & Herbs", "கீரை & மூலிகை", setOf("KEERAI_MARKET", "KEERAI_TRADITIONAL", "LEAF_AROMATIC_HERB", "GREEN")),
    FRUITS_NUTS("FRUITS_NUTS", "🍎", "Fruits & Nuts", "பழம் & உலர் பழம்", setOf("FRUIT_TROPICAL_LOCAL", "FRUIT_BANANA_MANGO", "FRUIT_HILL_BERRY", "PALM_COCONUT_EDIBLE", "DRY_FRUIT_NUT_SEED", "FRUIT")),
    GRAINS_DALS("GRAINS_DALS", "🌾", "Grains & Dals", "அரிசி & பருப்பு", setOf("RICE_MODERN", "RICE_HERITAGE", "PULSES_DAL", "MILLET_GRAIN", "FLOUR_MEAL", "RAVA_FLAKES_SEMIYA", "GROC_RICE")),
    SPICES_OILS("SPICES_OILS", "🌶️", "Spices & Oils", "மசாலா & எண்ணெய்", setOf("OIL_FAT_EDIBLE", "SPICE_DAILY_CHILLI", "SPICE_GARAM_AROMATIC", "MASALA_CURRY_POWDER", "PODI_INSTANT_MIX", "SWEETENER_HONEY", "SALT_LEAVENER", "SIDDHA_EDIBLE", "VATHAL_APPALAM", "PICKLE_CONDIMENT", "GROC_OIL", "GROC_SPICE")),
    DAIRY_EGGS("DAIRY_EGGS", "🥛", "Dairy & Eggs", "பால் & முட்டை", setOf("DAIRY_MILK_CULTURED", "DAIRY_SOLIDS_CHEESE", "PLANT_MILK_TOFU", "BATTER_FRESH_DOUGH", "EGG_SPECIALTY", "DAIRY", "EGG")),
    MEAT_SEAFOOD("MEAT_SEAFOOD", "🐟", "Meat & Fish", "மீன் & இறைச்சி", setOf("POULTRY_CUTS_OFFAL", "MUTTON_LAMB_OFFAL", "FISH_MARINE_LARGE", "FISH_MARINE_SMALL", "FISH_FRESHWATER", "SEAFOOD_SHELLFISH", "DRY_FISH_KARUVADU", "BEEF_PORK_DRIED", "MEAT", "FISH")),
    COOKED_BAKERY_DRINKS("COOKED_BAKERY_DRINKS", "🍛", "Hotel & Bakery", "ஹோட்டல் & பேக்கரி", setOf("TIFFIN_IDLI_DOSA", "TIFFIN_PUTTU_KOOZH", "COOKED_MEALS_GRAVIES", "COOKED_PAROTTA_FAST", "TANDOOR_REGIONAL_HOTEL", "COOKED_SOUPS_BROTHS", "BEVERAGE_HOT_BASE", "BEVERAGE_COLD_DRINK", "JUICE_MILKSHAKE_FALOODA", "BAKERY_BREAD_PUFFS", "BAKERY_CAFE_FAST", "CAKES_ICE_CONFECTION", "TRADITIONAL_TN_SWEETS", "SWEETS_FESTIVAL_MILK", "STREET_CHAAT_SUNDAL", "SNACKS_TN_TRADITIONAL", "SAVOURY_CHIPS_SNACK", "PANTRY_FROZEN_INSTANT", "NUTRITION_BABY_SPECIAL", "HOTEL_TIFFIN", "HOTEL_MEAL", "HOTEL_DRINK", "BAKERY", "GROC_SNACK")),
    NATURAL_USAGE("NATURAL_USAGE", "🪔", "Natural & Pooja", "இயற்கை & பூஜை", setOf("HOME_BIO_UTILITY", "BIO_PERSONAL_CARE", "POOJA_BIO_ITEMS", "FLOWERS_FRESH", "BIO_FUEL_AGRO_FEED", "GROC_HOME")),
    OPTIONAL_FMCG("OPTIONAL_FMCG", "🧴", "Cleaners (Opt)", "சுத்தம் (விருப்பம்)", setOf("CONVENTIONAL_FMCG"));
}

object ShopTypeRegistry {
    fun parseCodes(raw: String?): Set<String> {
        val parts = raw.orEmpty()
            .split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
        val valid = ShopTypeOption.values().map { it.code }.toSet()
        val resolved = LinkedHashSet<String>()
        for (p in parts) {
            if (p in valid) {
                resolved.add(p)
            } else {
                CatalogTaxonomyRegistry.LEGACY_SHOP_TYPE_ALIASES[p]?.let { resolved.addAll(it) }
            }
        }
        return if (resolved.isEmpty()) CatalogTaxonomyRegistry.DEFAULT_SHOP_TYPE_CODES else resolved
    }

    fun encodeCodes(codes: Set<String>): String {
        val clean = parseCodes(codes.joinToString(","))
        return ShopTypeOption.values().map { it.code }.filter { it in clean }.joinToString(",")
    }

    fun allowedCategories(rawShopType: String?): Set<String> {
        val selected = parseCodes(rawShopType)
        return ShopTypeOption.values().filter { it.code in selected }.flatMap { it.categoryCodes }.toSet()
    }

    fun matchesProduct(rawShopType: String?, categoryCode: String, productId: Int): Boolean {
        if (CatalogTaxonomyRegistry.isArchivedCategory(categoryCode)) return false
        if (productId >= 10001) return true
        return categoryCode.trim().uppercase() in allowedCategories(rawShopType)
    }
}
