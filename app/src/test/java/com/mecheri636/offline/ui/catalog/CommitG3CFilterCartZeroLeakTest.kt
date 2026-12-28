package com.mecheri636.offline.ui.catalog

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream

class CommitG3CFilterCartZeroLeakTest {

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
    fun allFilterDialogDietStatusFreshnessPriceAndCartKeys_existWithZeroLatinInAll11Packs() {
        val required = listOf(
            "Egg", "Non-Veg", "Non-Food", "Veg",
            "All Prices", "All", "Scanned", "QR",
            "Packs", "Count", "Custom", "Option", "Save",
            "Type qty", "Sell Price", "List", "Matched", "picked",
            "NON-EDIBLE", "No category matches",
            "ON • Available", "OFF • Hidden", "Price Set (₹ > 0)",
            "Price Not Set", "In My Cart",
            "Fresh / Perishable", "Shelf-Stable / Dry", "Non-Edible / Caution"
        )
        val tab = 9.toChar()
        for (lang in indic11) {
            val gz = resolveAsset("i18n/ui_$lang.tsv.gz")
            val raw = GZIPInputStream(FileInputStream(gz)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val map = HashMap<String, String>(1024)
            raw.lineSequence().forEach { line ->
                val idx = line.indexOf(tab)
                if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
            for (k in required) {
                val v = map[k]
                assertNotNull("Missing G3C key '$k' in ui_$lang.tsv.gz", v)
                assertFalse("Latin leak for '$k' in ui_$lang.tsv.gz: '$v'", latinRegex.containsMatchIn(v!!))
            }
        }
    }

    @Test
    fun allFilterUnitOptions_localizeWithZeroLatinAcrossAll22NonEnglishLanguages() {
        val units = listOf("kg", "L", "pc", "bn", "set", "tray", "100g", "10g", "250g", "500ml")
        val nonEn = PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }
        assertTrue(nonEn.size >= 22)
        for (spec in nonEn) {
            for (u in units) {
                val loc = PanIndiaUnitStrings.localizeUnit(u, spec.code)
                assertTrue("Blank unit for $u in ${spec.code}", loc.isNotBlank())
                assertFalse("Latin leak in unit '$u' for ${spec.code}: '$loc'", latinRegex.containsMatchIn(loc))
            }
        }
    }
}
