package com.mecheri636.offline

import com.mecheri636.offline.domain.OrderListOrganizer
import com.mecheri636.offline.domain.OrderSortMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10OrderOrganizerTest {

    private data class DummyLine(
        val id: Int,
        val nameEn: String,
        val nameTa: String,
        val localized: String,
        val catCode: String,
        val catLabel: String,
        val totalPaise: Long,
        val qtyMilli: Long
    )

    @Test
    fun tamilModeGroupsByTamilLettersNotEnglishAZ() {
        val items = listOf(
            DummyLine(1, "Idli", "இட்லி", "இட்லி", "HOTEL_TIFFIN", "டிபன்", 2000L, 1000L),
            DummyLine(2, "Potato", "உருளைக்கிழங்கு", "உருளைக்கிழங்கு", "TUBER", "கிழங்கு", 700L, 500L),
            DummyLine(3, "Tomato", "தக்காளி", "தக்காளி", "VEG", "காய்கறி", 4000L, 1000L),
            DummyLine(4, "Spinach", "கீரை", "கீரை", "GREEN", "கீரை வகை", 1500L, 1000L)
        )
        val buckets = OrderListOrganizer.scriptBuckets(items, "ta", { it.localized }, { it.nameEn })
        assertTrue("Expected இ bucket", buckets.containsKey("இ"))
        assertTrue("Expected உ bucket", buckets.containsKey("உ"))
        assertTrue("Expected த bucket", buckets.containsKey("த"))
        assertTrue("Expected க bucket for கீரை", buckets.containsKey("க"))
        assertFalse("English I must not appear in Tamil mode", buckets.containsKey("I"))
        assertFalse("English P must not appear in Tamil mode", buckets.containsKey("P"))
    }

    @Test
    fun indicAndRtlGraphemeExtractionNeverSplitsCombiningMarks() {
        assertEquals("कि", OrderListOrganizer.scriptBucketOf("किराना", "Grocery", "hi"))
        assertEquals("కూ", OrderListOrganizer.scriptBucketOf("కూరగాయలు", "Vegetables", "te"))
        assertEquals("പ", OrderListOrganizer.scriptBucketOf("പച്ചക്കറി", "Vegetables", "ml"))
        assertEquals("ತ", OrderListOrganizer.scriptBucketOf("ತರಕಾರಿ", "Vegetables", "kn"))
        assertEquals("س", OrderListOrganizer.scriptBucketOf("سبزیاں", "Vegetables", "ur"))
        assertEquals("P", OrderListOrganizer.scriptBucketOf("Potato", "Potato", "en"))
    }

    @Test
    fun categoryGroupingComputesAccurateCountsAndSubtotals() {
        val items = listOf(
            DummyLine(1, "Tomato", "தக்காளி", "Tomato", "VEG", "Vegetables", 4000L, 1000L),
            DummyLine(2, "Onion", "வெங்காயம்", "Onion", "VEG", "Vegetables", 3500L, 500L),
            DummyLine(3, "Idli", "இட்லி", "Idli", "HOTEL_TIFFIN", "Tiffin", 2000L, 2000L)
        )
        val groups = OrderListOrganizer.groupByCategory(
            items = items,
            langCode = "en",
            categoryCodeOf = { it.catCode },
            categoryLabelOf = { it.catLabel },
            lineTotalPaiseOf = { it.totalPaise }
        )
        assertEquals(2, groups.size)
        val tiffin = groups.first { it.categoryCode == "HOTEL_TIFFIN" }
        val veg = groups.first { it.categoryCode == "VEG" }
        assertEquals(1, tiffin.items.size)
        assertEquals(2000L, tiffin.totalPaise)
        assertEquals(2, veg.items.size)
        assertEquals(7500L, veg.totalPaise)
    }

    @Test
    fun sortModesOrderByPriceAndQtyAccurately() {
        val items = listOf(
            DummyLine(1, "Potato", "உருளைக்கிழங்கு", "Potato", "TUBER", "Tubers", 700L, 500L),
            DummyLine(2, "Rice", "அரிசி", "Rice", "GROC_RICE", "Rice", 6500L, 5000L),
            DummyLine(3, "Idli", "இட்லி", "Idli", "HOTEL_TIFFIN", "Tiffin", 2000L, 1000L)
        )
        val high = OrderListOrganizer.filterAndSort(
            items, "en", "", null, null, OrderSortMode.PRICE_DESC,
            { it.localized }, { it.nameEn }, { it.nameTa }, { it.catCode }, { it.catLabel },
            { it.totalPaise }, { it.qtyMilli }
        )
        assertEquals(listOf(2, 3, 1), high.map { it.id })

        val low = OrderListOrganizer.filterAndSort(
            items, "en", "", null, null, OrderSortMode.PRICE_ASC,
            { it.localized }, { it.nameEn }, { it.nameTa }, { it.catCode }, { it.catLabel },
            { it.totalPaise }, { it.qtyMilli }
        )
        assertEquals(listOf(1, 3, 2), low.map { it.id })
    }
}
