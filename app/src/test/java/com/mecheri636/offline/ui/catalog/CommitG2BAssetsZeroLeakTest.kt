package com.mecheri636.offline.ui.catalog

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream

class CommitG2BAssetsZeroLeakTest {

    private val latinRegex = Regex("[A-Za-z]")
    private val indic10 = listOf("hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur")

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
    fun all10IndicGzipAssets_cover1922Items_stayLean_andHaveZeroLatinLeaks() {
        var totalBytes = 0L
        val tab = 9.toChar()
        var firstIds: Set<Int>? = null

        for (lang in indic10) {
            val gzFile = resolveAsset("i18n/items_$lang.tsv.gz")
            totalBytes += gzFile.length()
            assertTrue("Asset items_$lang.tsv.gz unexpected size: ${gzFile.length()}", gzFile.length() in 5_000L..150_000L)

            val rawText = GZIPInputStream(FileInputStream(gzFile)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val seenIds = HashSet<Int>(2048)
            var badBlank = 0
            var badLatin = 0
            var badOver44 = 0

            rawText.lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach
                val idx = line.indexOf(tab)
                assertTrue("Malformed TSV line in $lang: '$line'", idx > 0)
                val id = line.substring(0, idx).trim().toInt()
                val name = line.substring(idx + 1).trim()
                assertTrue("Duplicate ID $id in $lang", seenIds.add(id))
                if (name.isEmpty()) badBlank++
                if (latinRegex.containsMatchIn(name)) badLatin++
                if (name.length > 44) badOver44++
            }

            assertEquals("Expected 1922 items in items_$lang.tsv.gz", 1922, seenIds.size)
            assertEquals("Blank names found in $lang", 0, badBlank)
            assertEquals("Latin letters found in $lang", 0, badLatin)
            assertEquals("Names > 44 chars found in $lang", 0, badOver44)

            if (firstIds == null) firstIds = seenIds
            else assertEquals("ID set mismatch in $lang", firstIds, seenIds)

            val loadedCount = FileInputStream(gzFile).use { PanIndiaI18nStore.loadFromGzipStream(lang, it) }
            assertEquals("PanIndiaI18nStore load count mismatch for $lang", 1922, loadedCount)
            assertNotNull("Sample lookup failed for $lang id=1", PanIndiaI18nStore.nameOrNull(lang, 1))
            assertNotNull("Sample lookup failed for $lang id=2001", PanIndiaI18nStore.nameOrNull(lang, 2001))
            assertNotNull("Sample lookup failed for $lang id=9425", PanIndiaI18nStore.nameOrNull(lang, 9425))
        }

        assertTrue("Total 10 gzip assets too big for 5.5 MB APK budget: $totalBytes", totalBytes <= 750_000L)
    }

    @Test
    fun all20FallbackAndCoreIndicLanguages_resolveToLoadedAsset() {
        val baseToAliases = mapOf(
            "hi" to listOf("hi", "mai", "doi", "ne", "sa", "brx", "sat"),
            "mr" to listOf("mr", "kok"),
            "bn" to listOf("bn", "as", "mni"),
            "ur" to listOf("ur", "ks", "sd"),
            "te" to listOf("te"),
            "kn" to listOf("kn"),
            "ml" to listOf("ml"),
            "gu" to listOf("gu"),
            "or" to listOf("or"),
            "pa" to listOf("pa")
        )
        for ((base, codes) in baseToAliases) {
            val gzFile = resolveAsset("i18n/items_$base.tsv.gz")
            FileInputStream(gzFile).use { PanIndiaI18nStore.loadFromGzipStream(base, it) }
            for (c in codes) {
                val nm = PanIndiaI18nStore.nameOrNull(c, 2001)
                assertTrue("Expected non-blank translated name for $c (via $base)", !nm.isNullOrBlank())
                assertFalse("Latin leak for $c id=2001: '$nm'", latinRegex.containsMatchIn(nm!!))
            }
        }
    }
}
