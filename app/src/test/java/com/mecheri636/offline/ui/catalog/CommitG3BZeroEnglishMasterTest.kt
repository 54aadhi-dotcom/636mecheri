package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.ui.legal.RuralConsentPacks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream

class CommitG3BZeroEnglishMasterTest {

    private val indic11 = listOf("ta", "hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur")
    private val latinRegex = Regex("[A-Za-z]")

    @After
    fun tearDown() {
        PanIndiaI18nStore.clear()
    }

    private fun resolveAsset(relPath: String): File {
        val candidates = listOf(File("src/main/assets/$relPath"), File("app/src/main/assets/$relPath"))
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Asset not found on disk: $relPath")
    }

    @Test
    fun all11NonEnglishUiPacks_haveZeroLatinLetters_andIdenticalKeySets() {
        var totalBytes = 0L
        val tab = 9.toChar()
        var firstKeys: Set<String>? = null
        val mustHave = listOf(
            "Adaptive Grid", "Recently Updated", "Letter", "Front", "Torch",
            "Align QR in frame (100% offline)", "Bill ₹", "Given ₹", "Change",
            "Verified", "Language", "Salem, Tamil Nadu, India", "All"
        )

        for (lang in indic11) {
            val gz = resolveAsset("i18n/ui_$lang.tsv.gz")
            totalBytes += gz.length()
            val raw = GZIPInputStream(FileInputStream(gz)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val map = HashMap<String, String>(1024)
            raw.lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach
                val idx = line.indexOf(tab)
                assertTrue("Malformed UI line in $lang: '$line'", idx > 0)
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                assertTrue("Blank value in $lang for '$k'", v.isNotEmpty())
                assertFalse("Latin leak in ui_$lang.tsv.gz for '$k': '$v'", latinRegex.containsMatchIn(v))
                map[k] = v
            }
            assertTrue("Expected >= 250 keys in ui_$lang.tsv.gz, got ${map.size}", map.size >= 250)
            for (mk in mustHave) {
                assertNotNull("Missing key '$mk' in ui_$lang.tsv.gz", map[mk])
            }
            if (firstKeys == null) firstKeys = map.keys
            else assertEquals("UI key set mismatch in $lang", firstKeys, map.keys)
        }
        assertTrue("11 UI packs exceeded 280 KB budget: $totalBytes", totalBytes <= 280_000L)
    }

    @Test
    fun panIndiaStringsBi_resolvesAdaptiveGrid_RecentlyUpdated_andTamilPackNatively() {
        FileInputStream(resolveAsset("i18n/ui_hi.tsv.gz")).use { PanIndiaI18nStore.loadUiFromAutoStream("hi", it) }
        val hiGrid = PanIndiaStrings.bi("Adaptive Grid", "தானியங்கி கட்டம்", "hi")
        val hiSort = PanIndiaStrings.bi("Recently Updated", "சமீபத்தில் மாற்றியவை", "hi")
        assertFalse("Adaptive leaked in Hindi: '$hiGrid'", latinRegex.containsMatchIn(hiGrid))
        assertFalse("Recently Updated leaked in Hindi: '$hiSort'", latinRegex.containsMatchIn(hiSort))

        FileInputStream(resolveAsset("i18n/ui_ta.tsv.gz")).use { PanIndiaI18nStore.loadUiFromAutoStream("ta", it) }
        val taBill = PanIndiaStrings.bi("Bill ₹", "Bill ₹", "ta")
        assertFalse("Bill leaked in Tamil: '$taBill'", latinRegex.containsMatchIn(taBill))
    }

    @Test
    fun mozhiMuthalLocalizedWheel_hasZeroRawCategoryCodes_andZeroEnglishRangeInIndicLanguages() {
        data class Dummy(val cat: String, val disp: String)
        val hiItems = listOf(Dummy("VEG", "ताज़ा टमाटर"), Dummy("FRUIT", "केला"), Dummy("FLOWERS_FRESH", "संपांगी फूल"))
        FileInputStream(resolveAsset("i18n/ui_hi.tsv.gz")).use { PanIndiaI18nStore.loadUiFromAutoStream("hi", it) }

        val leftHi = MozhiMuthalEngine.buildLocalizedLeftCategories(hiItems, "hi") { it.cat }
        assertTrue(leftHi.isNotEmpty())
        for (e in leftHi) {
            assertFalse("Latin/code leak in Hindi left wheel: '${e.label}'", latinRegex.containsMatchIn(e.label))
        }

        val rightHi = MozhiMuthalEngine.buildLocalizedRightLetters(hiItems, MozhiMuthalEngine.ALL_KEY, "hi", { it.cat }, { it.disp })
        assertEquals("अ–ह", rightHi.first().label)
        for (e in rightHi) {
            assertFalse("Latin leak in Hindi right wheel: '${e.label}'", latinRegex.containsMatchIn(e.label))
        }
    }

    @Test
    fun all22NonEnglishConsentPacks_haveZeroLatinLettersInTitlesAndBodies() {
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }) {
            val pack = RuralConsentPacks.forLang(spec.code)
            assertFalse("Latin in consent title (${spec.code}): '${pack.screenTitle}'", latinRegex.containsMatchIn(pack.screenTitle))
            for (cb in pack.checkboxes) {
                assertFalse("Latin in clause ${cb.id} title (${spec.code}): '${cb.title}'", latinRegex.containsMatchIn(cb.title))
                assertFalse("Latin in clause ${cb.id} body (${spec.code}): '${cb.body}'", latinRegex.containsMatchIn(cb.body))
            }
        }
    }
}
