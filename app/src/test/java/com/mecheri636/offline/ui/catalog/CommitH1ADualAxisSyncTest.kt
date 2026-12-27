package com.mecheri636.offline.ui.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommitH1ADualAxisSyncTest {

    @Test
    fun all68ActiveSubcategories_mapInO1ToValidHorizontalShopType() {
        val validShopTypes = ShopTypeOption.values().map { it.code.uppercase() }.toSet()
        assertEquals(68, CatalogTaxonomyRegistry.ACTIVE_SUBCATEGORIES.size)
        for (spec in CatalogTaxonomyRegistry.ACTIVE_SUBCATEGORIES) {
            val parent = DualAxisNavigationEngine.parentShopTypeForCategory(spec.code)
            assertNotNull("Missing parent ShopType for ${spec.code}", parent)
            assertTrue(
                "Parent '$parent' for ${spec.code} not in ShopTypeOption: $validShopTypes",
                parent!!.uppercase() in validShopTypes
            )
            val idx = DualAxisNavigationEngine.horizontalStripIndex(parent)
            assertTrue("Expected positive LazyRow index for $parent, got $idx", idx in 1..validShopTypes.size)
        }
        assertEquals(0, DualAxisNavigationEngine.horizontalStripIndex(DualAxisNavigationEngine.ALL_SHOP_TYPE))
    }

    @Test
    fun sideRail_neverVanishesForGridOrListModes_andOnlyHidesInAccordion() {
        assertTrue(DualAxisNavigationEngine.shouldAllowSideRail(ViewMode.ADAPTIVE_GRID))
        assertTrue(DualAxisNavigationEngine.shouldAllowSideRail(ViewMode.GRID_2_COL))
        assertTrue(DualAxisNavigationEngine.shouldAllowSideRail(ViewMode.GRID_3_MINI))
        assertTrue(DualAxisNavigationEngine.shouldAllowSideRail(ViewMode.COMPACT_LIST))
        assertFalse(DualAxisNavigationEngine.shouldAllowSideRail(ViewMode.ACCORDION_HEADERS))
    }

    @Test
    fun twoWaySync_resolvesAll_singleItemFiltered_scrolledGrid_andLockedHorizontal() {
        val singleEntry = listOf(CategoryRailEntry("VEG_DAILY", "Daily Veg", "காய்", "🍅", 1, 0))
        val multiEntries = listOf(
            CategoryRailEntry("VEG_DAILY", "Daily Veg", "காய்", "🍅", 12, 0),
            CategoryRailEntry("RICE_MODERN", "Rice", "அரிசி", "🍚", 18, 12)
        )

        // Case 1: Top of full multi-category catalog stays cleanly on ALL
        val topSub = DualAxisNavigationEngine.resolveSyncedSubCategory(null, multiEntries, true, 0, "VEG_DAILY")
        assertNull(topSub)
        assertEquals(
            DualAxisNavigationEngine.ALL_SHOP_TYPE,
            DualAxisNavigationEngine.resolveHorizontalHighlight(DualAxisNavigationEngine.ALL_SHOP_TYPE, topSub)
        )

        // Case 2: Filtered down to 1 subcategory (e.g. Tomato alone in My Shop) auto-syncs Horizontal strip to its parent
        val oneSub = DualAxisNavigationEngine.resolveSyncedSubCategory(null, singleEntry, true, 0, "VEG_DAILY")
        assertEquals("VEG_DAILY", oneSub)
        assertEquals(
            "VEG_TUBER",
            DualAxisNavigationEngine.resolveHorizontalHighlight(DualAxisNavigationEngine.ALL_SHOP_TYPE, oneSub)
        )

        // Case 3: Scrolled down or tapped Vertical subcategory syncs Horizontal strip to parent category
        val scrolledSub = DualAxisNavigationEngine.resolveSyncedSubCategory(null, multiEntries, true, 14, "RICE_MODERN")
        assertEquals("RICE_MODERN", scrolledSub)
        val riceParent = DualAxisNavigationEngine.parentShopTypeForCategory("RICE_MODERN")
        assertNotNull(riceParent)
        assertEquals(
            riceParent,
            DualAxisNavigationEngine.resolveHorizontalHighlight(DualAxisNavigationEngine.ALL_SHOP_TYPE, scrolledSub)
        )

        // Case 4: Locked Horizontal selection never gets overridden by vertical subcategory
        assertEquals(
            "VEG_TUBER",
            DualAxisNavigationEngine.resolveHorizontalHighlight("VEG_TUBER", "RICE_MODERN")
        )
    }

    @Test
    fun antiLoopGuard_blocksDuringLockAndNonContiguousSort_andAcceptsAfterUnlock() {
        assertFalse(DualAxisNavigationEngine.shouldAcceptScrollSpy(1000L, 1450L, true))
        assertFalse(DualAxisNavigationEngine.shouldAcceptScrollSpy(2000L, 1450L, false))
        assertTrue(DualAxisNavigationEngine.shouldAcceptScrollSpy(1450L, 1450L, true))
        assertTrue(DualAxisNavigationEngine.shouldAcceptScrollSpy(2000L, 1450L, true))
    }

    @Test
    fun railIndex_hasAnyCategories_worksAtZeroOneAndTwo_whileLegacyHasMultiStaysIntact() {
        val emptyIdx = CategoryRailEngine.buildIndex<Pair<Int, String>>(
            items = emptyList(), idSelector = { it.first }, categoryCodeSelector = { it.second },
            categoryEnSelector = { it.second }, categoryTaSelector = { it.second }, groupContiguously = true
        )
        assertFalse(emptyIdx.hasAnyCategories())
        assertFalse(emptyIdx.hasMultiCategories())

        val oneIdx = CategoryRailEngine.buildIndex(
            items = listOf(1 to "VEG_DAILY"), idSelector = { it.first }, categoryCodeSelector = { it.second },
            categoryEnSelector = { "Daily Veg" }, categoryTaSelector = { "காய்" }, groupContiguously = true
        )
        assertTrue(oneIdx.hasAnyCategories())
        assertFalse(oneIdx.hasMultiCategories())

        val twoIdx = CategoryRailEngine.buildIndex(
            items = listOf(1 to "VEG_DAILY", 201 to "RICE_MODERN"), idSelector = { it.first }, categoryCodeSelector = { it.second },
            categoryEnSelector = { it.second }, categoryTaSelector = { it.second }, groupContiguously = true
        )
        assertTrue(twoIdx.hasAnyCategories())
        assertTrue(twoIdx.hasMultiCategories())
    }
}
