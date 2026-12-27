package com.mecheri636.offline.ui.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryRailEngineTest {

    private data class DummyProduct(
        val id: Int,
        val cat: String,
        val en: String,
        val ta: String
    )

    private fun indexOf(items: List<DummyProduct>, contiguous: Boolean): CategoryRailIndex<DummyProduct> =
        CategoryRailEngine.buildIndex(
            items = items,
            idSelector = { it.id },
            categoryCodeSelector = { it.cat },
            categoryEnSelector = { it.en },
            categoryTaSelector = { it.ta },
            groupContiguously = contiguous
        )

    @Test
    fun emptyInput_returnsEmptyIndex() {
        val idx = indexOf(emptyList(), contiguous = true)
        assertTrue(idx.orderedItems.isEmpty())
        assertTrue(idx.railEntries.isEmpty())
        assertFalse(idx.hasMultiCategories())
        assertNull(idx.categoryAtItemIndex(0))
    }

    @Test
    fun singleCategory_hidesRailAutomatically() {
        val idx = indexOf(
            listOf(
                DummyProduct(1, "VEG", "Vegetables", "காய்கறி"),
                DummyProduct(2, "VEG", "Vegetables", "காய்கறி")
            ),
            contiguous = true
        )
        assertEquals(2, idx.orderedItems.size)
        assertEquals(1, idx.railEntries.size)
        assertFalse(idx.hasMultiCategories())
        assertEquals("VEG", idx.categoryAtItemIndex(1))
    }

    @Test
    fun duplicateIds_areDeduplicatedSafely() {
        val idx = indexOf(
            listOf(
                DummyProduct(10, "VEG", "Vegetables", "காய்கறி"),
                DummyProduct(10, "VEG", "Vegetables", "காய்கறி"),
                DummyProduct(20, "FRUIT", "Fruits", "பழம்")
            ),
            contiguous = true
        )
        assertEquals(2, idx.orderedItems.size)
        assertEquals(2, idx.railEntries.size)
        assertEquals(1, idx.railEntries[0].count)
        assertEquals(1, idx.railEntries[1].count)
    }

    @Test
    fun contiguousGrouping_ordersCategoriesAndMapsScrollSpyIndices() {
        val scattered = listOf(
            DummyProduct(1, "FRUIT", "Fruits", "பழம்"),
            DummyProduct(2, "VEG", "Vegetables", "காய்கறி"),
            DummyProduct(3, "FRUIT", "Fruits", "பழம்"),
            DummyProduct(4, "VEG", "Vegetables", "காய்கறி"),
            DummyProduct(5, "CUSTOM_NEW", "New Section", "புதிய பிரிவு")
        )
        val idx = indexOf(scattered, contiguous = true)
        assertTrue(idx.hasMultiCategories())
        assertEquals(listOf("VEG", "FRUIT", "CUSTOM_NEW"), idx.railEntries.map { it.code })
        assertEquals(0, idx.categoryStartIndex["VEG"])
        assertEquals(2, idx.categoryStartIndex["FRUIT"])
        assertEquals(4, idx.categoryStartIndex["CUSTOM_NEW"])
        assertEquals("VEG", idx.categoryAtItemIndex(0))
        assertEquals("VEG", idx.categoryAtItemIndex(1))
        assertEquals("FRUIT", idx.categoryAtItemIndex(2))
        assertEquals("FRUIT", idx.categoryAtItemIndex(3))
        assertEquals("CUSTOM_NEW", idx.categoryAtItemIndex(4))
        assertEquals("CUSTOM_NEW", idx.categoryAtItemIndex(99))
    }

    @Test
    fun nonContiguousSort_preservesOriginalOrderWhileListingAllCategories() {
        val priceSorted = listOf(
            DummyProduct(101, "FRUIT", "Fruits", "பழம்"),
            DummyProduct(102, "VEG", "Vegetables", "காய்கறி"),
            DummyProduct(103, "FRUIT", "Fruits", "பழம்")
        )
        val idx = indexOf(priceSorted, contiguous = false)
        assertEquals(listOf(101, 102, 103), idx.orderedItems.map { it.id })
        assertEquals(2, idx.railEntries.size)
        assertEquals("VEG", idx.railEntries[0].code)
        assertEquals("FRUIT", idx.railEntries[1].code)
    }

    @Test
    fun largeFutureCatalog_1200ItemsAcross70Categories_scalesCleanly() {
        val items = (1..1200).map { id ->
            val catNum = (id % 70) + 1
            DummyProduct(id, "SUBCAT_$catNum", "Sub $catNum", "துணை $catNum")
        }
        val idx = indexOf(items, contiguous = true)
        assertEquals(1200, idx.orderedItems.size)
        assertEquals(70, idx.railEntries.size)
        assertEquals(1200, idx.railEntries.sumOf { it.count })
    }

    @Test
    fun futureCategoryIcons_coverPrefixesAndSafeFallback() {
        assertEquals("🥬", CategoryRailEngine.iconForCategory("VEG"))
        assertEquals("🐟", CategoryRailEngine.iconForCategory("FISH_MARINE_LARGE"))
        assertEquals("🪔", CategoryRailEngine.iconForCategory("POOJA_BIO_ITEMS"))
        assertEquals("🌺", CategoryRailEngine.iconForCategory("FLOWERS_FRESH"))
        assertEquals("📦", CategoryRailEngine.iconForCategory("FUTURE_UNKNOWN_2099"))
    }

    @Test
    fun responsiveColumns_360dpClosedVsOpen_preventsOverlap() {
        assertEquals(3, CategoryRailEngine.computeResponsiveColumns(360, requestedColumns = 3, isMini = false))
        assertEquals(4, CategoryRailEngine.computeResponsiveColumns(360, requestedColumns = 4, isMini = true))
        assertEquals(2, CategoryRailEngine.computeResponsiveColumns(287, requestedColumns = 3, isMini = false))
        assertEquals(3, CategoryRailEngine.computeResponsiveColumns(287, requestedColumns = 4, isMini = true))
        assertEquals(2, CategoryRailEngine.computeResponsiveColumns(287, requestedColumns = 2, isMini = false))
        assertEquals(1, CategoryRailEngine.computeResponsiveColumns(180, requestedColumns = 3, isMini = false))
    }
}
