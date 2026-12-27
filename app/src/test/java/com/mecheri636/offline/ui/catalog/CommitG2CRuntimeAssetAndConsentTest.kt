package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.ui.legal.RuralConsentPacks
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

class CommitG2CRuntimeAssetAndConsentTest {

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
    fun autoStreamReader_handlesBothPlainAapt2StrippedTsv_andGzippedTsv() {
        val tab = 9.toChar()
        val nl = 10.toChar()
        val plainTsv = "7501${tab}संपांगी फूल
7502${tab}सेवंती फूल
"

        // Case 1: Plain UTF-8 stream (exactly what Android AAPT2 packages as assets/i18n/items_hi.tsv inside APK!)
        val plainCount = PanIndiaI18nStore.loadFromAutoStream("hi", ByteArrayInputStream(plainTsv.toByteArray(Charsets.UTF_8)))
        assertEquals(2, plainCount)
        assertEquals("संपांगी फूल", PanIndiaI18nStore.nameOrNull("hi", 7501))
        assertEquals("सेवंती फूल", PanIndiaI18nStore.nameOrNull("hi", 7502))

        // Case 2: Konkani fallback (kok -> mr) on plain UTF-8 stream
        val mrTsv = "7501${tab}संपंगी फूल
"
        val mrCount = PanIndiaI18nStore.loadFromAutoStream("mr", ByteArrayInputStream(mrTsv.toByteArray(Charsets.UTF_8)))
        assertEquals(1, mrCount)
        assertEquals("संपंगी फूल", PanIndiaI18nStore.nameOrNull("kok", 7501))

        // Case 3: Gzipped stream (direct asset file on disk / future AGP)
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(plainTsv.toByteArray(Charsets.UTF_8)) }
        val gzCount = PanIndiaI18nStore.loadFromAutoStream("hi", ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, gzCount)
        assertEquals("संपांगी फूल", PanIndiaI18nStore.nameOrNull("hi", 7501))
    }

    @Test
    fun all22NonEnglishLanguages_haveNonEnglishMandatoryConsentPack_withZeroLatinTitles() {
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }) {
            val pack = RuralConsentPacks.forLang(spec.code)
            assertFalse("Consent fell back to English for ${spec.code}", pack.langCode == "en")
            assertEquals("Expected 5 consent clauses for ${spec.code}", 5, pack.checkboxes.size)
            assertFalse("Latin leak in consent screenTitle for ${spec.code}: '${pack.screenTitle}'", latinRegex.containsMatchIn(pack.screenTitle))
            assertFalse("Latin leak in consent CTA for ${spec.code}: '${pack.agreeCtaUnlocked}'", latinRegex.containsMatchIn(pack.agreeCtaUnlocked))
            for (cb in pack.checkboxes) {
                assertFalse("Latin leak in clause ${cb.id} title for ${spec.code}: '${cb.title}'", latinRegex.containsMatchIn(cb.title))
            }
        }
    }

    @Test
    fun odiaGzipAsset_hasZeroTrailingPipes_andValidFlowerNames() {
        val gzFile = resolveAsset("i18n/items_or.tsv.gz")
        val raw = GZIPInputStream(FileInputStream(gzFile)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val tab = 9.toChar()
        val nl = 10.toChar()
        var pipeCount = 0
        raw.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val name = line.substringAfter(tab).trim()
            if (name.endsWith("|") || name.endsWith("।")) pipeCount++
        }
        assertEquals("Stray trailing pipe/danda found in items_or.tsv.gz", 0, pipeCount)
        FileInputStream(gzFile).use { PanIndiaI18nStore.loadFromAutoStream("or", it) }
        val flower = PanIndiaI18nStore.nameOrNull("or", 7501)
        assertNotNull(flower)
        assertFalse(flower!!.endsWith("|"))
    }
}
