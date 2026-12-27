package com.mecheri636.offline.ui.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTaxonomyRegistryTest {

    private val baseIndicLangs = listOf("ta", "hi", "te", "kn", "ml", "bn", "mr", "gu", "pa", "or", "ur")

    @Test
    fun taxonomyCounts_matchGoldenMasterV2_1() {
        assertEquals(10, ShopTypeOption.values().size)
        assertEquals(69, CatalogTaxonomyRegistry.ALL_SUBCATEGORIES.size)
        assertEquals(68, CatalogTaxonomyRegistry.ACTIVE_SUBCATEGORIES.size)
        assertTrue(CatalogTaxonomyRegistry.isArchivedCategory("ARCHIVED_LEGACY"))
        assertFalse(CatalogTaxonomyRegistry.isArchivedCategory("VEG_DAILY"))
    }

    @Test
    fun everyActiveSubcategory_belongsToExactlyOneShopType() {
        val seen = HashSet<String>()
        for (sub in CatalogTaxonomyRegistry.ACTIVE_SUBCATEGORIES) {
            val owners = ShopTypeOption.values().filter { sub.code in it.categoryCodes }
            assertEquals("Subcategory ${sub.code} must belong to exactly 1 ShopTypeOption", 1, owners.size)
            assertTrue("Duplicate subcategory ${sub.code}", seen.add(sub.code))
        }
        assertEquals(68, seen.size)
    }

    @Test
    fun archivedCategory_isNeverMatchedByAnyActiveShopType() {
        for (opt in ShopTypeOption.values()) {
            assertFalse(ShopTypeRegistry.matchesProduct(opt.code, "ARCHIVED_LEGACY", 999))
        }
        assertTrue(ShopTypeRegistry.matchesProduct("VEG_TUBER", "CUSTOM", 10001))
    }

    @Test
    fun legacy5ShopTypes_upgradeCleanlyWithoutLosingItems() {
        assertEquals(setOf("VEG_TUBER", "GREENS_HERBS", "FRUITS_NUTS"), ShopTypeRegistry.parseCodes("PRODUCE"))
        assertEquals(setOf("GRAINS_DALS", "SPICES_OILS", "NATURAL_USAGE"), ShopTypeRegistry.parseCodes("GROCERY"))
        assertEquals(setOf("COOKED_BAKERY_DRINKS"), ShopTypeRegistry.parseCodes("HOTEL"))
        assertEquals(setOf("MEAT_SEAFOOD"), ShopTypeRegistry.parseCodes("MEAT_FISH"))
        assertEquals(setOf("DAIRY_EGGS", "COOKED_BAKERY_DRINKS"), ShopTypeRegistry.parseCodes("DAIRY_BAKERY"))

        // Legacy 18 category codes stay matched under upgraded shop types
        assertTrue(ShopTypeRegistry.matchesProduct("PRODUCE", "VEG", 1))
        assertTrue(ShopTypeRegistry.matchesProduct("PRODUCE", "GREEN", 50))
        assertTrue(ShopTypeRegistry.matchesProduct("PRODUCE", "FRUIT", 100))
        assertTrue(ShopTypeRegistry.matchesProduct("GROCERY", "GROC_RICE", 1001))
        assertTrue(ShopTypeRegistry.matchesProduct("MEAT_FISH", "FISH", 1200))
    }

    @Test
    fun all10ShopTypesAnd68Subcategories_haveZeroEnglishLeakAcrossAll12Languages() {
        for (opt in ShopTypeOption.values()) {
            val en = PanIndiaStrings.shopTypeLabel(opt.code, "en")
            assertTrue("Blank EN for ${opt.code}", en.isNotBlank())
            for (lg in baseIndicLangs) {
                val loc = PanIndiaStrings.shopTypeLabel(opt.code, lg)
                assertTrue("Blank $lg for ${opt.code}", loc.isNotBlank())
                assertNotEquals("English leak on shopType ${opt.code} for $lg", en, loc)
            }
        }
        for (sub in CatalogTaxonomyRegistry.ALL_SUBCATEGORIES) {
            val en = PanIndiaStrings.categoryLabel(sub.code, sub.code, sub.code, "en")
            assertTrue("Blank EN for ${sub.code}", en.isNotBlank())
            assertNotEquals("Missing EN entry for ${sub.code}", sub.code, en)
            for (lg in baseIndicLangs) {
                val loc = PanIndiaStrings.categoryLabel(sub.code, en, en, lg)
                assertTrue("Blank $lg for ${sub.code}", loc.isNotBlank())
                assertNotEquals("English leak on subCategory ${sub.code} for $lg", en, loc)
            }
        }
    }

    @Test
    fun futureUnknownCategories_fallbackSafelyWithoutCrashing() {
        assertEquals("📦", CatalogTaxonomyRegistry.iconForCategory("FUTURE_SPACE_CAT_999"))
        assertEquals("🥬", CatalogTaxonomyRegistry.iconForCategory("VEG_DAILY"))
        assertEquals("🪔", CatalogTaxonomyRegistry.iconForCategory("POOJA_BIO_ITEMS"))
        assertEquals("Future Item", PanIndiaStrings.categoryLabel("FUTURE_CAT_999", "Future Item", "எதிர்காலம்", "en"))
        assertEquals("எதிர்காலம்", PanIndiaStrings.categoryLabel("FUTURE_CAT_999", "Future Item", "எதிர்காலம்", "ta"))
    }
}
