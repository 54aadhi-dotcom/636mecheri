package com.mecheri636.offline

import com.mecheri636.offline.domain.CounterPackingLine
import com.mecheri636.offline.domain.LineStatus
import com.mecheri636.offline.domain.OrderListOrganizer
import com.mecheri636.offline.domain.OrderSortMode
import com.mecheri636.offline.domain.SellerPackFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10SellerPackOrganizerTest {

    private fun sampleLines(): List<CounterPackingLine> = listOf(
        CounterPackingLine(1, "Idli", "இட்லி", "pcs", 4000L, 1000L, 4000L, 2000L, LineStatus.OK, tierKey = "A"),
        CounterPackingLine(2, "Tomato", "தக்காளி", "kg", 2500L, 4000L, 10000L, 6000L, LineStatus.PARTIAL_CLAMPED, 5000L, 2500L, tierKey = "A"),
        CounterPackingLine(3, "Spinach", "கீரை", "bunch", 1000L, 1500L, 1500L, 900L, LineStatus.OK, tierKey = "B"),
        CounterPackingLine(4, "Onion", "வெங்காயம்", "kg", 0L, 5000L, 0L, 0L, LineStatus.SOLD_OUT_OR_HIDDEN, 1000L, 0L, tierKey = "A")
    )

    @Test
    fun sellerPackFiltersPartitionRemainingPackedIssuesAndAll() {
        val lines = sampleLines()
        val packedKeys = setOf("1_A")
        fun applyFilter(f: SellerPackFilter) = when (f) {
            SellerPackFilter.REMAINING -> lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && "${it.productId}_${it.tierKey}" !in packedKeys }
            SellerPackFilter.PACKED -> lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && "${it.productId}_${it.tierKey}" in packedKeys }
            SellerPackFilter.ISSUES -> lines.filter { it.status != LineStatus.OK }
            SellerPackFilter.ALL -> lines
        }
        assertEquals(listOf(2, 3), applyFilter(SellerPackFilter.REMAINING).map { it.productId })
        assertEquals(listOf(1), applyFilter(SellerPackFilter.PACKED).map { it.productId })
        assertEquals(listOf(2, 4), applyFilter(SellerPackFilter.ISSUES).map { it.productId })
        assertEquals(4, applyFilter(SellerPackFilter.ALL).size)
    }

    @Test
    fun sellerQtySortAndTamilScriptBucketsWorkOnCounterPackingLines() {
        val lines = sampleLines()
        val byQty = OrderListOrganizer.filterAndSort(
            items = lines,
            langCode = "ta",
            query = "",
            selectedBucket = null,
            selectedCategoryCode = null,
            sortMode = OrderSortMode.QTY_DESC,
            localizedNameOf = { it.nameTa },
            nameEnOf = { it.nameEn },
            nameTaOf = { it.nameTa },
            categoryCodeOf = { if (it.productId == 1) "HOTEL_TIFFIN" else "VEG" },
            categoryLabelOf = { if (it.productId == 1) "டிபன்" else "காய்கறி" },
            lineTotalPaiseOf = { it.lineTotalPaise },
            qtyMilliOf = { it.qtyMilli }
        )
        assertEquals(listOf(1, 2, 3, 4), byQty.map { it.productId })

        val buckets = OrderListOrganizer.scriptBuckets(lines, "ta", { it.nameTa }, { it.nameEn })
        assertTrue(buckets.containsKey("இ"))
        assertTrue(buckets.containsKey("த"))
        assertTrue(buckets.containsKey("க"))
        assertTrue(buckets.containsKey("வ"))
        assertFalse(buckets.containsKey("I"))
        assertFalse(buckets.containsKey("T"))
    }

    @Test
    fun sellerCategoryGroupsTrackPackedCountAndRupeeSubtotal() {
        val lines = sampleLines().filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN }
        val packedKeys = setOf("1_A", "3_B")
        val groups = OrderListOrganizer.groupByCategory(
            items = lines,
            langCode = "en",
            categoryCodeOf = { if (it.productId == 1) "HOTEL_TIFFIN" else "VEG" },
            categoryLabelOf = { if (it.productId == 1) "Tiffin" else "Vegetables" },
            lineTotalPaiseOf = { it.lineTotalPaise },
            secondaryCountPredicate = { "${it.productId}_${it.tierKey}" in packedKeys }
        )
        assertEquals(2, groups.size)
        val tiffin = groups.first { it.categoryCode == "HOTEL_TIFFIN" }
        val veg = groups.first { it.categoryCode == "VEG" }
        assertEquals(1, tiffin.secondaryCount)
        assertEquals(1, tiffin.items.size)
        assertEquals(4000L, tiffin.totalPaise)
        assertEquals(1, veg.secondaryCount)
        assertEquals(2, veg.items.size)
        assertEquals(11500L, veg.totalPaise)
    }
}
