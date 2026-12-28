package com.mecheri636.offline.ui.catalog

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.data.db.MpakItemMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.util.zip.GZIPInputStream

class CatalogPackV8Test {

    private fun loadCat3JsonFromDisk(): Pair<Int, String> {
        val candidates = listOf(
            File("src/main/assets/catalog_pack_v1.mpak"),
            File("app/src/main/assets/catalog_pack_v1.mpak")
        )
        val mpakFile = candidates.firstOrNull { it.exists() }
        assertTrue("catalog_pack_v1.mpak must exist on disk", mpakFile != null)

        val raw = mpakFile!!.readBytes()
        val dis = DataInputStream(ByteArrayInputStream(raw))
        val magic = ByteArray(4)
        dis.readFully(magic)
        assertEquals("MPK3", String(magic, Charsets.US_ASCII))
        val containerVer = dis.readUnsignedShort()
        val langCount = dis.readUnsignedShort()
        val cat3Len = dis.readInt()
        val tts1Len = dis.readInt()
        val stt1Len = dis.readInt()

        assertEquals(3, containerVer)
        assertEquals(23, langCount)
        assertTrue("TTS1 chunk must remain intact", tts1Len > 50000)
        assertEquals("STT1 chunk intentionally stripped (Voice plugin removed)", 0, stt1Len)
        assertEquals(20 + cat3Len + tts1Len + stt1Len, raw.size)

        val cat3Gz = ByteArray(cat3Len)
        dis.readFully(cat3Gz)
        val json = GZIPInputStream(ByteArrayInputStream(cat3Gz)).bufferedReader(Charsets.UTF_8).readText()
        return raw.size to json
    }

    @Test
    fun mpakV8_hasAll1922ActiveItems_68Subcategories_and45ArchivedIds() {
        val (rawSize, json) = loadCat3JsonFromDisk()
        assertTrue("MPAK size must stay compact (< 1.5 MB), got $rawSize", rawSize < 1_500_000)

        val q = '"'
        val pvKey = "${q}packVersion$q:"
        val pvIdx = json.indexOf(pvKey)
        assertTrue("packVersion key missing in CAT3", pvIdx >= 0)
        val pvDigits = json.substring(pvIdx + pvKey.length).trimStart().takeWhile { it.isDigit() }
        val packVer = pvDigits.toIntOrNull() ?: 0
        assertTrue("Expected packVersion >= 8, got $packVer", packVer >= 8)

        val archKey = "${q}archivedIds$q:["
        val archStart = json.indexOf(archKey)
        assertTrue("archivedIds key missing in CAT3", archStart >= 0)
        val archEnd = json.indexOf(']', archStart + archKey.length)
        assertTrue("archivedIds closing bracket missing", archEnd > archStart)
        val archivedIds = json.substring(archStart + archKey.length, archEnd)
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
        assertTrue("Expected >= 45 archivedIds, got ${archivedIds.size}", archivedIds.size >= 45)

        assertFalse("ARCHIVED_LEGACY must not appear in CAT3", json.contains("ARCHIVED_LEGACY"))
        val activeCodes = CatalogTaxonomyRegistry.ACTIVE_SUBCATEGORIES.map { it.code }
        assertEquals(68, activeCodes.size)
        for (code in activeCodes) {
            assertTrue("Missing active subcategory $code in CAT3", json.contains("$q$code$q:["))
        }

        val itemsKey = "${q}items$q:["
        val itemsStart = json.indexOf(itemsKey)
        assertTrue("items array missing in CAT3", itemsStart > 0)
        val itemsSlice = json.substring(itemsStart + itemsKey.length)

        // Scan compact JSON item rows starting with [id,"CATEGORY",
        val activeIds = HashSet<Int>(2048)
        var pos = 0
        val len = itemsSlice.length
        while (pos < len) {
            val openIdx = itemsSlice.indexOf('[', pos)
            if (openIdx < 0) break
            var j = openIdx + 1
            while (j < len && itemsSlice[j].isDigit()) j++
            if (j > openIdx + 1 && j + 2 < len && itemsSlice[j] == ',' && itemsSlice[j + 1] == q) {
                val id = itemsSlice.substring(openIdx + 1, j).toInt()
                val catEnd = itemsSlice.indexOf(q, j + 2)
                if (catEnd > j + 2) {
                    val cat = itemsSlice.substring(j + 2, catEnd)
                    assertTrue("Duplicate active productId $id", activeIds.add(id))
                    assertFalse("Archived category $cat leaked into active item $id", CatalogTaxonomyRegistry.isArchivedCategory(cat))
                    pos = catEnd + 1
                    continue
                }
            }
            pos = openIdx + 1
        }
        assertTrue("Expected >= 1900 active items, got ${activeIds.size}", activeIds.size >= 1900)
        val overlap = activeIds.intersect(archivedIds.toSet())
        assertTrue("Active items must not overlap archivedIds: $overlap", overlap.isEmpty())
    }

    @Test
    fun fineGramAndFixedPackUnits_resolveSafelyForV8Subcategories() {
        assertEquals(
            CatalogMetadataV3.STEP_FINE_GRAMS,
            CatalogMetadataV3.resolveStepMode(3401, "kg", "SPICE_DAILY_CHILLI")
        )
        assertEquals(
            CatalogMetadataV3.STEP_FINE_GRAMS,
            CatalogMetadataV3.resolveStepMode(4001, "kg", "DRY_FRUIT_NUT_SEED")
        )
        assertEquals(
            CatalogMetadataV3.STEP_FINE_GRAMS,
            CatalogMetadataV3.resolveStepMode(5001, "kg", "DRY_FISH_KARUVADU")
        )
        assertEquals(
            CatalogMetadataV3.STEP_WHOLE_ONLY,
            CatalogMetadataV3.resolveStepMode(6001, "250g", "SAVOURY_CHIPS_SNACK")
        )
        assertEquals(
            CatalogMetadataV3.STEP_WHOLE_ONLY,
            CatalogMetadataV3.resolveStepMode(6002, "150ml", "BEVERAGE_COLD_DRINK")
        )
        assertEquals(
            CatalogMetadataV3.STEP_WHOLE_ONLY,
            CatalogMetadataV3.resolveStepMode(6003, "20L", "BEVERAGE_COLD_DRINK")
        )
        assertEquals(
            CatalogMetadataV3.STEP_WHOLE_ONLY,
            CatalogMetadataV3.resolveStepMode(6004, "tray", "EGG_SPECIALTY")
        )
    }

    @Test
    fun catalogFilterEngine_usesRegisteredDietDotAndPreservesFallback() {
        val sampleEgg = CatalogDisplayItem(
            productId = 9801,
            categoryCode = "COOKED_PAROTTA_FAST",
            categoryEn = "Parotta & Fast Food",
            categoryTa = "பரோட்டா",
            nameEn = "Special Kothu",
            nameTa = "கொத்து",
            unit = "pc",
            iconResName = "ic_shop_085",
            isEnabledInShop = true,
            pricePaise = 8000L,
            costPricePaise = 0L,
            qualityGrade = "STD",
            stockStatus = 1,
            stockQtyMilli = 0L,
            orderCount = 0,
            updatedAt = 0L
        )
        val sampleNonFood = sampleEgg.copy(productId = 9802, categoryCode = "POOJA_BIO_ITEMS", nameEn = "Camphor")
        val sampleFallback = sampleEgg.copy(productId = 9899, categoryCode = "POULTRY_CUTS_OFFAL", nameEn = "Country Bird")

        CatalogFilterEngine.registerMpakMetadata(
            mapOf(
                9801 to MpakItemMeta(dietDot = 2),
                9802 to MpakItemMeta(dietDot = 0)
            )
        )
        assertEquals(DietFilter.EGG, CatalogFilterEngine.inferDiet(sampleEgg))
        assertEquals(DietFilter.NON_FOOD, CatalogFilterEngine.inferDiet(sampleNonFood))
        assertTrue(CatalogFilterEngine.isNonEdibleOrHazard(sampleNonFood))
        assertEquals(DietFilter.NON_VEG, CatalogFilterEngine.inferDiet(sampleFallback))
    }
}
