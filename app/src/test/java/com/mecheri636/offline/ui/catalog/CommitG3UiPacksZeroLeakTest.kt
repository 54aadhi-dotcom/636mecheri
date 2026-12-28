package com.mecheri636.offline.ui.catalog

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class CommitG3UiPacksZeroLeakTest {

    private val indic10 = listOf("hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur")
    private val criticalUiKeys = listOf(
        "22 India Languages + EN",
        "+ English Bilingual ON",
        "+ English Bilingual OFF",
        "Sort By",
        "Default (Shop Order)",
        "Wall Poster PDF (A4)",
        "Not set (Cash only)",
        "Offline Crash Log",
        "Offline Backup (.m636)",
        "Legal, Privacy & Data Safety",
        "Local Consent Verification Receipt",
        "Policy Version",
        "Verified Boxes",
        "Language",
        "Last Verified",
        "Gate Mode",
        "Read Full Terms & Privacy Policy",
        "Re-Verify 5 Agreement Boxes Now",
        "Erase All Local Data (DPDPA 2023)",
        "Grant Camera Permission",
        "Cam",
        "Img",
        "Torch",
        "Zoom",
        "Paste",
        "Edit",
        "Close"
    )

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
    fun all10IndicUiPacks_coverAllCriticalKeys_stayLean_andUseNativeScript() {
        var totalBytes = 0L
        val tab = 9.toChar()
        var firstKeys: Set<String>? = null

        for (lang in indic10) {
            val gzFile = resolveAsset("i18n/ui_$lang.tsv.gz")
            totalBytes += gzFile.length()
            assertTrue("Unexpected ui_$lang.tsv.gz size: ${gzFile.length()}", gzFile.length() in 500L..60_000L)

            val raw = GZIPInputStream(FileInputStream(gzFile)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val map = HashMap<String, String>(512)
            raw.lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach
                val idx = line.indexOf(tab)
                assertTrue("Malformed UI TSV line in $lang: '$line'", idx > 0)
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                assertTrue("Blank UI translation in $lang for '$k'", v.isNotEmpty())
                assertFalse("Stray trailing pipe in $lang for '$k': '$v'", v.endsWith("|"))
                map[k] = v
            }

            assertTrue("Expected >= 100 UI keys in ui_$lang.tsv.gz, got ${map.size}", map.size >= 100)
            for (ck in criticalUiKeys) {
                val tv = map[ck]
                assertNotNull("Missing critical UI key '$ck' in ui_$lang.tsv.gz", tv)
                val hasNativeChar = tv!!.any { it.code > 127 }
                assertTrue("Expected native script characters for '$ck' in $lang, got '$tv'", hasNativeChar)
            }

            if (firstKeys == null) firstKeys = map.keys
            else assertEquals("UI key set mismatch in $lang", firstKeys, map.keys)
        }

        assertTrue("Total 10 UI gzip assets too large: $totalBytes", totalBytes <= 250_000L)
    }

    @Test
    fun uiAutoStreamLoader_handlesPlainAapt2AndGzip_andWave2Fallbacks() {
        val tab = 9.toChar()
        val nl = 10.toChar()
        val sample = "Sort By${tab}क्रमबद्ध करें${nl}Grant Camera Permission${tab}कैमरा अनुमति दें${nl}"

        val nPlain = PanIndiaI18nStore.loadUiFromAutoStream("hi", ByteArrayInputStream(sample.toByteArray(Charsets.UTF_8)))
        assertEquals(2, nPlain)
        assertEquals("क्रमबद्ध करें", PanIndiaI18nStore.uiOrNull("hi", "Sort By"))
        assertEquals("कैमरा अनुमति दें", PanIndiaI18nStore.uiOrNull("brx", "Grant Camera Permission"))
        assertEquals("क्रमबद्ध करें", PanIndiaI18nStore.uiOrNull("ne", "Sort By"))

        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(sample.toByteArray(Charsets.UTF_8)) }
        val nGz = PanIndiaI18nStore.loadUiFromAutoStream("hi", ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, nGz)
        assertEquals("क्रमबद्ध करें", PanIndiaI18nStore.uiOrNull("hi", "Sort By"))
    }

    @Test
    fun all5IndiaRegions_returnNonBlankLocalizedTitlesAcrossAll23Languages() {
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES) {
            for (reg in IndiaRegion.values()) {
                val t = reg.localizedTitle(spec.code)
                assertTrue("Blank region title for ${reg.name} in ${spec.code}", t.isNotBlank())
            }
        }
    }
}
