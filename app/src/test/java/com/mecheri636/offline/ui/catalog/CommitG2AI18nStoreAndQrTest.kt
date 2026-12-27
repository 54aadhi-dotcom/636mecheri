package com.mecheri636.offline.ui.catalog

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class CommitG2AI18nStoreAndQrTest {

    private val latinRegex = Regex("[A-Za-z]")

    @After
    fun tearDown() {
        PanIndiaI18nStore.clear()
    }

    private fun gzipBytes(text: String): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return bos.toByteArray()
    }

    @Test
    fun i18nStore_loadsSingleActiveLanguageInO1_andFreesPreviousOnSwitch() {
        val t = 9.toChar()
        val nl = 10.toChar()
        val hiGz = gzipBytes("2001${t}कच्चा पपीता${nl}9425${t}भुना धनिया दाल${nl}")
        val hiCount = PanIndiaI18nStore.loadFromGzipStream("hi", ByteArrayInputStream(hiGz))
        assertEquals(2, hiCount)
        assertEquals("कच्चा पपीता", PanIndiaI18nStore.nameOrNull("hi", 2001))
        assertEquals("कच्चा पपीता", PanIndiaI18nStore.nameOrNull("mai", 2001))
        assertNull(PanIndiaI18nStore.nameOrNull("te", 2001))
        assertEquals("कच्चा पपीता", PanIndiaProduceNames.nameForCode("hi", 2001, "Raw Papaya", "பச்சை பப்பாளி"))
        assertEquals("பச்சை பப்பாளி", PanIndiaProduceNames.nameForCode("ta", 2001, "Raw Papaya", "பச்சை பப்பாளி"))
        assertEquals("Raw Papaya", PanIndiaProduceNames.nameForCode("en", 2001, "Raw Papaya", "பச்சை பப்பாளி"))

        val teGz = gzipBytes("2001${t}పచ్చి బొప్పాయి${nl}")
        val teCount = PanIndiaI18nStore.loadFromGzipStream("te", ByteArrayInputStream(teGz))
        assertEquals(1, teCount)
        assertEquals("పచ్చి బొప్పాయి", PanIndiaI18nStore.nameOrNull("te", 2001))
        assertNull("Previous hi item must be freed from RAM on switch", PanIndiaI18nStore.nameOrNull("hi", 9425))
    }

    @Test
    fun all22NonEnglishPanIndiaStringsMap_zeroQrOrLatinLeaks_andMax18Chars() {
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }) {
            val s = PanIndiaStrings.forCode(spec.code)
            val fields = listOf(
                s.seller, s.buyer, s.catalog, s.shopQr, s.profit, s.netZero,
                s.shops, s.browse, s.cart, s.pos, s.login, s.scanShop,
                s.scanCart, s.scanReceipt, s.save, s.confirm, s.cancel, s.done,
                s.reset, s.expense, s.waste, s.inward, s.item, s.bill,
                s.stock, s.staff, s.packing, s.liveBill, s.admin, s.display,
                s.tools, s.privacy, s.gradeA, s.gradeB, s.gradeC, s.gradeD
            )
            for (f in fields) {
                assertTrue("Blank field in ${spec.code}", f.isNotBlank())
                assertFalse("Latin/QR leak in ${spec.code}: '$f'", latinRegex.containsMatchIn(f))
                assertTrue("Field too long (${f.length}) in ${spec.code}: '$f'", f.length <= 18)
            }
        }
    }

    @Test
    fun extraPackingCartKeys_andDpadTags_zeroLatinLeakAcross22NonEnglish() {
        val extraKeys = listOf("Walk-in", "Clamped", "Bulk Rate", "Sold Out", "Max")
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }) {
            for (k in extraKeys) {
                val lbl = PanIndiaUnitStrings.quickLabel(k, spec.code)
                assertTrue("Blank $k in ${spec.code}", lbl.isNotBlank())
                assertTrue("Too long $k (${lbl.length}) in ${spec.code}: '$lbl'", lbl.length <= 16)
                assertFalse("Latin leak in $k for ${spec.code}: '$lbl'", latinRegex.containsMatchIn(lbl))
            }
            for (slot in listOf("LEFT", "RIGHT", "GRID")) {
                val tag = PanIndiaUnitStrings.dpadTag(slot, spec.code)
                assertTrue("Blank dpad $slot in ${spec.code}", tag.isNotBlank())
                assertTrue("Too long dpad $slot in ${spec.code}: '$tag'", tag.length <= 2)
                assertFalse("Latin leak in dpad $slot for ${spec.code}: '$tag'", latinRegex.containsMatchIn(tag))
            }
        }
        assertEquals("L", PanIndiaUnitStrings.dpadTag("LEFT", "en"))
        assertEquals("இ", PanIndiaUnitStrings.dpadTag("LEFT", "ta"))
    }
}
