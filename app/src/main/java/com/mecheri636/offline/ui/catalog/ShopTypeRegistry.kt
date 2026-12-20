package com.mecheri636.offline.ui.catalog

enum class ShopTypeOption(
    val code: String,
    val icon: String,
    val labelEn: String,
    val labelTa: String,
    val categoryCodes: Set<String>
) {
    PRODUCE("PRODUCE", "🥬", "Veg & Fruit", "காய்கறி & பழம்", setOf("VEG", "FRUIT", "GREEN", "TUBER", "BEAN")),
    GROCERY("GROCERY", "🛒", "Grocery", "மளிகை", setOf("GROC_RICE", "GROC_SPICE", "GROC_OIL", "GROC_SNACK", "GROC_HOME")),
    HOTEL("HOTEL", "🍛", "Hotel & Tea", "ஹோட்டல் & டீ", setOf("HOTEL_TIFFIN", "HOTEL_MEAL", "HOTEL_DRINK")),
    MEAT_FISH("MEAT_FISH", "🐟", "Meat & Fish", "மீன் & இறைச்சி", setOf("MEAT", "FISH", "EGG")),
    DAIRY_BAKERY("DAIRY_BAKERY", "🥛", "Dairy & Bakery", "பால் & பேக்கரி", setOf("DAIRY", "BAKERY"))
}

object ShopTypeRegistry {
    fun parseCodes(raw: String?): Set<String> {
        val parts = raw.orEmpty().split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        val valid = ShopTypeOption.values().map { it.code }.toSet()
        val clean = parts.intersect(valid)
        return if (clean.isEmpty()) setOf(ShopTypeOption.PRODUCE.code) else clean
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
        if (productId >= 10001) return true
        return categoryCode in allowedCategories(rawShopType)
    }
}
