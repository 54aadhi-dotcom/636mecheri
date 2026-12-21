package com.mecheri636.offline

import com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase7ALanguageAndUiTest {

    @Test
    fun all23Languages_haveNonEmptyUiStrings_andSimpleLabels() {
        assertEquals(23, PanIndiaLanguageEngine.ALL_LANGUAGES.size)
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES) {
            val ui = PanIndiaStrings.forCode(spec.code)
            assertTrue("Empty seller label for ${spec.code}", ui.seller.isNotBlank())
            val simple = PanIndiaStrings.simpleForCode(spec.code)
            assertTrue("Empty simple label for ${spec.code}", simple.simple.isNotBlank())
            if (spec.code != "en") {
                assertNotEquals("Simple mode fell back to English for ${spec.code}", "Simple", simple.simple)
            }
        }
    }

    @Test
    fun biText_translatesAcrossIndianLanguages_notJustTamil() {
        assertEquals("அனைத்து", PanIndiaStrings.bi("All", "அனைத்து", "ta"))
        assertEquals("सभी", PanIndiaStrings.bi("All", "அனைத்து", "hi"))
        assertEquals("అన్నీ", PanIndiaStrings.bi("All", "அனைத்து", "te"))
        assertEquals("ಎಲ್ಲಾ", PanIndiaStrings.bi("All", "அனைத்து", "kn"))
        assertEquals("എല്ലാം", PanIndiaStrings.bi("All", "அனைத்து", "ml"))
        assertEquals("সব", PanIndiaStrings.bi("All", "அனைத்து", "bn"))
        assertEquals("दुकान का नाम", PanIndiaStrings.bi("Shop Name", "கடை பெயர்", "hi"))
        assertEquals("All", PanIndiaStrings.bi("All", "அனைத்து", "en"))
    }

    @Test
    fun produceNames_translatesStarterShopItemsAcrossIndianLanguages() {
        assertEquals("तूर दाल", PanIndiaProduceNames.nameForCode("hi", 205, "Toor Dal", "துவரம் பருப்பு"))
        assertEquals("కందిపప్పు", PanIndiaProduceNames.nameForCode("te", 205, "Toor Dal", "துவரம் பருப்பு"))
        assertEquals("ತೊಗರಿ ಬೇಳೆ", PanIndiaProduceNames.nameForCode("kn", 205, "Toor Dal", "துவரம் பருப்பு"))
        assertEquals("തുവരപ്പരിപ്പ്", PanIndiaProduceNames.nameForCode("ml", 205, "Toor Dal", "துவரம் பருப்பு"))
        assertEquals("অড়হর ডাল", PanIndiaProduceNames.nameForCode("bn", 205, "Toor Dal", "துவரம் பருப்பு"))
        assertEquals("पनीर", PanIndiaProduceNames.nameForCode("hi", 806, "Paneer", "பனீர்"))
        assertEquals("பனீர்", PanIndiaProduceNames.nameForCode("ta", 806, "Paneer", "பனீர்"))
    }

    @Test
    fun core6Labels_includeLocalizedNoMoneyQrBanner() {
        val ta = PanIndiaStrings.core6ForCode("ta")
        val hi = PanIndiaStrings.core6ForCode("hi")
        val en = PanIndiaStrings.core6ForCode("en")
        assertTrue(ta.catalogOnlyBanner.contains("பணம் எடுக்காது"))
        assertTrue(hi.catalogOnlyBanner.contains("पैसे नहीं"))
        assertTrue(en.catalogOnlyBanner.contains("No Money"))
    }
}
