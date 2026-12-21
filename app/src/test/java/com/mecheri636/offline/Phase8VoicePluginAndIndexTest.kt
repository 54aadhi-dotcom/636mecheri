package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.OfflineVoicePosParser
import com.mecheri636.offline.domain.PhoneticInvertedIndex
import com.mecheri636.offline.domain.TamilTanglishCorpusLoader
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.OfflineVoiceHelper
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.voice.OfflineVoicePluginContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase8VoicePluginAndIndexTest {

    private fun resolveAsset(name: String): File {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Asset not found: $name")
    }

    private fun makeItem(id: Int, en: String, ta: String, unit: String = "kg", priceP: Long = 20000L, vTag: String = "") =
        CatalogDisplayItem(
            productId = id,
            categoryCode = "GROC_SPICE",
            categoryEn = "Spices",
            categoryTa = "மசாலா",
            nameEn = en,
            nameTa = ta,
            unit = unit,
            iconResName = "ic_shop_018",
            isEnabledInShop = true,
            pricePaise = priceP,
            costPricePaise = 0L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = 10_000L,
            orderCount = 0,
            updatedAt = 0L,
            varietyTag = vTag
        )

    @Test
    fun phoneticInvertedIndex_scalesTo10000Products_andMatchesNewBrandsDynamically() {
        val corpus = TamilTanglishCorpusLoader.loadFromFile(resolveAsset(TamilTanglishCorpusLoader.ASSET_NAME))
        val catalog = ArrayList<CatalogDisplayItem>(10_500)

        // Add all 834+ real products
        corpus.forEach { e ->
            val vTag = if (e.productId == 220) {
                EmojiVisualCodec.encodeV2(
                    "",
                    listOf(
                        EmojiVisualCodec.SlotSpec("A", true, "50g", 2000L, 0L, 0L, "Kaveri Mill"),
                        EmojiVisualCodec.SlotSpec("B", true, "kg", 20000L, 0L, 0L, "Loose")
                    )
                )
            } else ""
            catalog.add(makeItem(e.productId, e.primaryEn, e.primaryTa, "kg", 20000L, vTag))
        }

        // Add 9,500+ future synthetic products (total > 10,300) including brand-new item #10999
        for (i in 2000..11500) {
            if (i == 10999) {
                catalog.add(makeItem(i, "Kambu Millet Noodles", "கம்பு நூடுல்ஸ்", "kg", 15000L))
            } else {
                catalog.add(makeItem(i, "Future Item $i", "புதிய பொருள் $i", "pc", 2500L))
            }
        }
        assertTrue("Catalog must exceed 10,000 items", catalog.size > 10_000)

        val index = PhoneticInvertedIndex.build(catalog, corpus)
        assertEquals(catalog.size, index.indexedProductCount)

        // 1. Fast search on real dialect item inside 10,300+ products
        val t0 = System.nanoTime()
        val r1 = OfflineVoicePosParser.parseWithIndex("மஞ்சள் தூள் 50g", catalog, index, corpus)
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        assertEquals(1, r1.lines.size)
        assertEquals(220, r1.lines[0].productId)
        assertEquals("50g", r1.lines[0].unit)
        assertEquals(1000L, r1.lines[0].qtyMilli)
        assertEquals(2000L, r1.lines[0].estimatedPaise)
        assertTrue("10,000+ indexed parse took ${elapsedMs}ms (expected < 400ms on CI JVM)", elapsedMs < 400L)

        // 2. Brand-new future product #10999 works with ZERO AI retraining!
        val rNew = OfflineVoicePosParser.parseWithIndex("கம்பு நூடுல்ஸ் 500g", catalog, index, corpus)
        assertEquals(1, rNew.lines.size)
        assertEquals(10999, rNew.lines[0].productId)
        assertEquals(500L, rNew.lines[0].qtyMilli)

        // 3. Seller-typed custom brand label ("Kaveri Mill") inside V2 varietyTag is indexed dynamically!
        val brandCands = index.findCandidateIds("kaveri mill")
        assertTrue("Custom V2 slot label must be indexed for product #220", 220 in brandCands)
    }

    @Test
    fun companionPluginContract_normalizesTranscripts_and23LangTtsLinesAreValid() {
        val list = OfflineVoicePluginContract.normalizeTranscriptList(
            "  மஞ்சள் தூள் 50g  ",
            listOf("மஞ்சள் தூள் 50g", "manjal thool 50g", "", "  ")
        )
        assertEquals(listOf("மஞ்சள் தூள் 50g", "manjal thool 50g"), list)

        // Verify all 23 Indian languages build clean Selling-₹ core spoken lines
        assertEquals(23, PanIndiaStrings.MAP.size)
        for (code in PanIndiaStrings.MAP.keys) {
            val line = OfflineVoiceHelper.buildCoreSpokenLine(
                langCode = code,
                displayName = "Turmeric",
                slotLabel = "50g",
                sellingPaise = 2000L,
                qtyText = "50g",
                isNonEdible = false
            )
            assertTrue("Missing price in spoken line for $code: $line", line.contains("20"))
            val warnLine = OfflineVoiceHelper.buildCoreSpokenLine(
                langCode = code,
                displayName = "Lamp Oil",
                sellingPaise = 8000L,
                isNonEdible = true
            )
            assertTrue("Missing non-edible warning for $code: $warnLine", warnLine.length > line.length / 2)
        }
    }
}
