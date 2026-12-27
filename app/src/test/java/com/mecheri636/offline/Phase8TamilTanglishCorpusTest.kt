package com.mecheri636.offline

import com.mecheri636.offline.data.db.MasterCatalogSeeder
import com.mecheri636.offline.data.db.MultiShopStarterCatalog
import com.mecheri636.offline.domain.TamilDialectLexicon
import com.mecheri636.offline.domain.TamilTanglishCorpusLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.util.zip.GZIPInputStream

class Phase8TamilTanglishCorpusTest {

    private fun resolveAsset(name: String): File {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Asset not found on disk: $name")
    }

    @Test
    fun sttCorpusAsset_coversAll834PlusProducts_isLean_andMpakIsPackVersion7() {
        val gzFile = resolveAsset(TamilTanglishCorpusLoader.ASSET_NAME)
        assertTrue("STT corpus must stay compact (< 250 KB), was ${gzFile.length()}", gzFile.length() in 5_000L..250_000L)

        val entries = TamilTanglishCorpusLoader.loadFromFile(gzFile)
        assertTrue("Expected >= 830 unique products in STT corpus, got ${entries.size}", entries.size >= 830)
        val byId = entries.associateBy { it.productId }
        assertEquals("Product IDs must be 100% unique", entries.size, byId.size)

        // Verify 100% of MasterCatalogSeeder & MultiShopStarterCatalog items are covered
        MasterCatalogSeeder.allFixedProducts().forEach { p ->
            assertTrue("Missing starter1 product #${p.productId} (${p.nameEn})", p.productId in byId)
        }
        MultiShopStarterCatalog.allProducts().forEach { p ->
            assertTrue("Missing starter2 product #${p.productId} (${p.nameEn})", p.productId in byId)
        }

        // Verify every single product has Tamil/Tanglish aliases & phonetic skeletons
        entries.forEach { e ->
            assertTrue("Product #${e.productId} needs >= 2 aliases", e.aliases.size >= 2)
            assertTrue("Product #${e.productId} needs >= 1 skeleton", e.skeletons.isNotEmpty())
        }

        // Verify catalog_pack_v1.mpak is packVersion 7
        val raw = resolveAsset("catalog_pack_v1.mpak").readBytes()
        val dis = DataInputStream(ByteArrayInputStream(raw))
        dis.skipBytes(8)
        val cat3Len = dis.readInt()
        dis.skipBytes(8)
        val cat3Gz = ByteArray(cat3Len)
        dis.readFully(cat3Gz)
        val json = GZIPInputStream(ByteArrayInputStream(cat3Gz)).bufferedReader(Charsets.UTF_8).readText()
        val pvKey = "\"packVersion\":"
        val pvIdx = json.indexOf(pvKey)
        val packVer = if (pvIdx >= 0) json.substring(pvIdx + pvKey.length).trimStart().takeWhile { it.isDigit() }.toIntOrNull() ?: 0 else 0
        assertTrue("Expected packVersion >= 7 in CAT3 (got $packVer)", packVer >= 7)
    }

    @Test
    fun fiveTamilNaduDialects_andNonEdibleSafetyFlags_areVerified() {
        val entries = TamilTanglishCorpusLoader.loadFromFile(resolveAsset(TamilTanglishCorpusLoader.ASSET_NAME))
        val byId = entries.associateBy { it.productId }

        fun hasAlias(predicate: (String) -> Boolean): Boolean =
            entries.any { e -> e.aliases.any { a -> predicate(a.lowercase()) } }

        // 5-dialect coverage checks (Nellai seeni, Kongu manda vellam, Chennai poodu, Madurai molaga/vayapayam, Delta thooram/malli)
        assertTrue("Nellai dialect seeni/சீனி missing", hasAlias { it == "சீனி" || it == "seeni" })
        assertTrue("Kongu dialect manda vellam missing", hasAlias { it == "மண்ட வெல்லம்" || it == "manda vellam" })
        assertTrue("Chennai/Kongu dialect poodu/பூடு missing", hasAlias { it == "பூடு" || it == "poodu" })
        assertTrue("Madurai dialect molaga/மொளகா missing", hasAlias { it == "மொளகா" || it == "molaga" })
        assertTrue("Madurai dialect vayapayam missing", hasAlias { it == "வாயப்பயம்" || it == "vayapayam" })
        assertTrue("Delta dialect thooram/தோரம் missing", hasAlias { it.contains("தோரம்") || it.contains("thooram") })
        assertTrue("Delta dialect malli/மல்லி missing", hasAlias { it == "மல்லி" || it == "malli" })
        assertTrue("Uneducated manja/மஞ்ச missing", hasAlias { it == "மஞ்ச" || it == "manja" })

        // Non-edible safety separation: Cooking Turmeric (#220) & Coconut Oil (#230) MUST be edible
        assertFalse("Cooking Turmeric #220 must be edible", byId.getValue(220).isNonEdible)
        assertFalse("Coconut Oil #230 must be edible", byId.getValue(230).isNonEdible)
        val nonEdibleCount = entries.count { it.isNonEdible }
        assertTrue("Expected non-edible Pooja/Home items tagged (> 20), got $nonEdibleCount", nonEdibleCount > 20)
        // Lamp Oil / Pooja items must be flagged non-edible
        val lampOils = entries.filter { it.primaryEn.contains("Lamp Oil", ignoreCase = true) || it.primaryEn.contains("Pooja", ignoreCase = true) }
        assertTrue("Lamp Oil / Pooja items must exist", lampOils.isNotEmpty())
        assertTrue("Every Lamp Oil / Pooja item must be marked non-edible", lampOils.all { it.isNonEdible })
    }

    @Test
    fun tamilDialectLexicon_resolvesColloquialNumbersFractionsAndUnits() {
        assertEquals(0.25, TamilDialectLexicon.resolveNumberOrFraction("கால்")!!, 0.001)
        assertEquals(0.25, TamilDialectLexicon.resolveNumberOrFraction("kaal")!!, 0.001)
        assertEquals(0.5, TamilDialectLexicon.resolveNumberOrFraction("அர")!!, 0.001)
        assertEquals(0.75, TamilDialectLexicon.resolveNumberOrFraction("முக்கா")!!, 0.001)
        assertEquals(1.5, TamilDialectLexicon.resolveNumberOrFraction("ஒன்னரை")!!, 0.001)
        assertEquals(5.0, TamilDialectLexicon.resolveNumberOrFraction("அஞ்சு")!!, 0.001)
        assertEquals(20.0, TamilDialectLexicon.resolveNumberOrFraction("இருவது")!!, 0.001)
        assertEquals(50.0, TamilDialectLexicon.resolveNumberOrFraction("அம்பது")!!, 0.001)
        assertEquals(75.0, TamilDialectLexicon.resolveNumberOrFraction("எழுவத்தஞ்சு")!!, 0.001)
        assertEquals(100.0, TamilDialectLexicon.resolveNumberOrFraction("நூறு")!!, 0.001)
        assertTrue("ml unit missing", "ml" in TamilDialectLexicon.UNIT_ML && "மில்லி" in TamilDialectLexicon.UNIT_ML)
        assertTrue("L unit missing", "லிட்டரு" in TamilDialectLexicon.UNIT_L && "litru" in TamilDialectLexicon.UNIT_L)
        assertTrue("Rupee dialect roova missing", "ரூவா" in TamilDialectLexicon.UNIT_RS && "roova" in TamilDialectLexicon.UNIT_RS)
    }
}
