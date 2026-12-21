package com.mecheri636.offline

import com.mecheri636.offline.data.db.MultiShopStarterCatalog
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.ui.catalog.ShopTypeOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6I18nZeroLeakageTest {

    private val majorIndicLangs = listOf("ta", "hi", "te", "kn", "ml", "bn", "mr", "gu", "pa", "or", "ur")

    @Test
    fun shopTypes_neverLeakEnglishInAnyIndicLanguage() {
        assertEquals("కూరగాయలు & పండ్లు", PanIndiaStrings.shopTypeLabel("PRODUCE", "te"))
        assertEquals("सब्जी और फल", PanIndiaStrings.shopTypeLabel("PRODUCE", "hi"))
        for (lang in majorIndicLangs) {
            for (opt in ShopTypeOption.values()) {
                val lbl = PanIndiaStrings.shopTypeLabel(opt.code, lang)
                assertTrue("Blank shop type ${opt.code} for $lang", lbl.isNotBlank())
                assertNotEquals("English leak on shopType ${opt.code} for $lang", opt.labelEn, lbl)
            }
        }
    }

    @Test
    fun all18Categories_neverLeakEnglishInAnyIndicLanguage() {
        assertEquals("బియ్యం, పప్పు & పిండి", PanIndiaStrings.categoryLabel("GROC_RICE", "Rice, Dal & Flour", "அரிசி, பருப்பு & மாவு", "te"))
        val cats = listOf(
            "VEG", "GREEN", "BEAN", "TUBER", "FRUIT",
            "GROC_RICE", "GROC_SPICE", "GROC_OIL", "GROC_SNACK", "GROC_HOME",
            "DAIRY", "BAKERY", "MEAT", "FISH", "EGG",
            "HOTEL_TIFFIN", "HOTEL_MEAL", "HOTEL_DRINK", "CUSTOM"
        )
        for (lang in majorIndicLangs) {
            for (cat in cats) {
                val enLbl = PanIndiaStrings.categoryLabel(cat, cat, cat, "en")
                val locLbl = PanIndiaStrings.categoryLabel(cat, enLbl, cat, lang)
                assertTrue("Blank category $cat for $lang", locLbl.isNotBlank())
                assertNotEquals("English leak on category $cat for $lang", enLbl, locLbl)
            }
        }
    }

    @Test
    fun toolbarAndCardPhrases_translateCleanly_andCategoriesDiffersFromItems() {
        val phrases = listOf(
            "My Shop" to "என் கடை",
            "All Items" to "அனைத்தும்",
            "Items" to "பொருட்கள்",
            "Categories" to "பிரிவுகள்",
            "+ Add" to "+ சேர்",
            "Hide" to "மறை",
            "Sort" to "வரிசை",
            "Filter" to "வடிகட்டி",
            "▼ Wheel" to "▼ சக்கரம்",
            "Shape" to "வடிவம்",
            "Vol" to "ஒலி",
            "▼ Open" to "▼ திற",
            "▲ Fold" to "▲ மடி",
            "Headers (▲/▼)" to "பிரிவுகள் (▲/▼)"
        )
        for (lang in majorIndicLangs) {
            for ((en, ta) in phrases) {
                val loc = PanIndiaStrings.bi(en, ta, lang)
                assertNotEquals("English leak on '$en' for $lang", en, loc)
            }
            val itemsW = PanIndiaStrings.bi("Items", "பொருட்கள்", lang)
            val catsW = PanIndiaStrings.bi("Categories", "பிரிவுகள்", lang)
            assertNotEquals("Items and Categories must be distinct in $lang", itemsW, catsW)
        }
    }

    @Test
    fun all105StarterProducts_haveNativeTranslationsInTeluguAndHindi() {
        val starters = MultiShopStarterCatalog.allProducts()
        assertEquals(105, starters.size)
        for (item in starters) {
            val te = PanIndiaProduceNames.nameForCode("te", item.productId, item.nameEn, item.nameTa)
            val hi = PanIndiaProduceNames.nameForCode("hi", item.productId, item.nameEn, item.nameTa)
            assertNotEquals("Missing Telugu name for #${item.productId} ${item.nameEn}", item.nameEn, te)
            assertNotEquals("Missing Hindi name for #${item.productId} ${item.nameEn}", item.nameEn, hi)
        }
    }

    @Test
    fun duplicateEnglishSubtitle_isBlockedWhenPrimaryEqualsEnglish() {
        assertFalse(PanIndiaProduceNames.shouldShowEnglishSubtitle("ADT-43 Boiled Rice", "ADT-43 Boiled Rice", "te", true))
        assertTrue(PanIndiaProduceNames.shouldShowEnglishSubtitle("ఏడిటి 43 ఉప్పుడు బియ్యం", "ADT-43 Boiled Rice", "te", true))
        assertFalse(PanIndiaProduceNames.shouldShowEnglishSubtitle("ఏడిటి 43 ఉప్పుడు బియ్యం", "ADT-43 Boiled Rice", "te", false))
        assertFalse(PanIndiaProduceNames.shouldShowEnglishSubtitle("ADT-43 Boiled Rice", "ADT-43 Boiled Rice", "en", true))
    }
}
