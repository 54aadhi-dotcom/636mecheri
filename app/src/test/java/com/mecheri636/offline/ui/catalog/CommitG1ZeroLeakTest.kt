package com.mecheri636.offline.ui.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommitG1ZeroLeakTest {

    private val latinRegex = Regex("[A-Za-z]")

    private val all22ActiveUnits = listOf(
        "kg", "pc", "L", "bn", "set", "100g", "400g", "50g", "20ml", "20L",
        "250g", "1g", "25g", "500g", "5L", "350g", "75g", "70g", "300g",
        "200g", "10g", "tray"
    )

    private val nonEnglishLangs: List<IndiaLangSpec>
        get() = PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }

    @Test
    fun all22Units_andFutureNumericPacks_zeroLatinLeakAndPreserveDigits() {
        assertEquals(22, all22ActiveUnits.size)
        val unitsToCheck = all22ActiveUnits + listOf("g", "ml", "150ml", "750g")
        for (lang in nonEnglishLangs) {
            for (u in unitsToCheck) {
                val loc = PanIndiaUnitStrings.localizeUnit(u, lang.code)
                assertTrue("Blank unit $u for ${lang.code}", loc.isNotBlank())
                assertFalse(
                    "Latin leak in unit '$u' for ${lang.code}: '$loc'",
                    latinRegex.containsMatchIn(loc)
                )
                val expectedDigits = u.takeWhile { it.isDigit() || it == '.' }
                if (expectedDigits.isNotEmpty()) {
                    assertTrue(
                        "Lost digits '$expectedDigits' in unit '$u' for ${lang.code}: '$loc'",
                        loc.contains(expectedDigits)
                    )
                }
            }
        }
        assertEquals("250g", PanIndiaUnitStrings.localizeUnit("250g", "en"))
        assertEquals("kg", PanIndiaUnitStrings.localizeUnit("kg", "en"))
    }

    @Test
    fun all23LanguageSpecs_zeroQrLeak_andConsistentScriptsForKsAndSd() {
        assertEquals(23, PanIndiaLanguageEngine.ALL_LANGUAGES.size)
        for (spec in nonEnglishLangs) {
            val fields = listOf(spec.nativeName, spec.sellerWord, spec.buyerWord, spec.payWord, spec.saveWord, spec.qrWord)
            for (f in fields) {
                assertTrue("Blank field in ${spec.code}", f.isNotBlank())
                assertFalse("Latin leak in ${spec.code}: '$f'", latinRegex.containsMatchIn(f))
            }
            assertFalse("Raw QR leak in ${spec.code}", spec.qrWord.equals("QR", ignoreCase = true))
        }
        val ks = PanIndiaLanguageEngine.byCode("ks")
        assertTrue("ks must be RTL", ks.isRtl)
        assertFalse("ks must not contain Devanagari", ks.saveWord.any { it.code in 0x0900..0x097F })

        val sd = PanIndiaLanguageEngine.byCode("sd")
        assertTrue("Perso-Arabic sd must be RTL", sd.isRtl)
        assertFalse("sd must not contain Devanagari", sd.saveWord.any { it.code in 0x0900..0x097F })
    }

    @Test
    fun brandName_regions_andQuickPills_zeroLatinLeakAnd360dpSafe() {
        for (lang in nonEnglishLangs) {
            val brand = PanIndiaUnitStrings.brandName(lang.code)
            assertTrue("Brand must keep 636 digits in ${lang.code}", brand.contains("636"))
            assertFalse("Latin leak in brand for ${lang.code}: '$brand'", latinRegex.containsMatchIn(brand))

            for (reg in IndiaRegion.values()) {
                val rt = reg.localizedTitle(lang.code)
                assertTrue("Blank region ${reg.name} for ${lang.code}", rt.isNotBlank())
                assertFalse("Latin leak in region ${reg.name} for ${lang.code}: '$rt'", latinRegex.containsMatchIn(rt))
            }

            for (key in PanIndiaUnitStrings.allQuickKeys()) {
                val lbl = PanIndiaUnitStrings.quickLabel(key, lang.code)
                assertTrue("Blank quick label '$key' for ${lang.code}", lbl.isNotBlank())
                assertTrue("Quick label too long (${lbl.length}) for '$key' in ${lang.code}: '$lbl'", lbl.length <= 16)
                assertFalse("Latin leak in quick label '$key' for ${lang.code}: '$lbl'", latinRegex.containsMatchIn(lbl))
            }
        }
        assertEquals("636mecheri", PanIndiaUnitStrings.brandName("en"))
    }

    @Test
    fun localizedFormatQty_preservesEnglishLegacy_andProtectsRtlUrdu() {
        assertEquals("500g", TamilNaduUnitEngine.formatQty(500L, "kg", "en"))
        assertEquals("1.5 kg", TamilNaduUnitEngine.formatQty(1500L, "kg", "en"))
        assertEquals("1×250g", TamilNaduUnitEngine.formatQty(1000L, "250g", "en"))

        val hi500 = TamilNaduUnitEngine.formatQty(500L, "kg", "hi")
        assertTrue("Expected 500 in hi: $hi500", hi500.contains("500"))
        assertFalse("Latin leak in hi formatQty: $hi500", latinRegex.containsMatchIn(hi500))

        val taPack = TamilNaduUnitEngine.formatQty(2000L, "150ml", "ta")
        assertTrue("Expected 2 and 150 in ta: $taPack", taPack.contains("2") && taPack.contains("150"))
        assertFalse("Latin leak in ta formatQty: $taPack", latinRegex.containsMatchIn(taPack))

        val urQty = TamilNaduUnitEngine.formatQty(1000L, "20L", "ur")
        assertTrue("Urdu quantity must be LTR-isolated", urQty.isNotEmpty() && urQty.first().code == 0x2066 && urQty.last().code == 0x2069)
        assertFalse("Latin leak in ur formatQty: $urQty", latinRegex.containsMatchIn(urQty))
    }

    @Test
    fun englishSubtitle_staysOffWhenBilingualIsFalse() {
        assertFalse(PanIndiaProduceNames.shouldShowEnglishSubtitle("चिकन बर्गर", "Chicken Burger", "hi", false))
        assertFalse(PanIndiaProduceNames.shouldShowEnglishSubtitle("சிக்கன் பர்கர்", "Chicken Burger", "ta", false))
        assertFalse(PanIndiaProduceNames.shouldShowEnglishSubtitle("Chicken Burger", "Chicken Burger", "hi", true))
    }
}
