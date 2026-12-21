package com.mecheri636.offline

import com.mecheri636.offline.ui.catalog.ShopVectorRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.util.zip.GZIPInputStream

class Phase5CatalogAndIconIntegrityTest {

    @Test
    fun wordBoundaryIconMatcher_fixesBoiledRiceAndAllSubstringTraps() {
        // Boiled Rice must NEVER trigger Oil Bottle (ic_shop_025)
        assertEquals("ic_shop_001", ShopVectorRegistry.resolveKeywordKey("ADT-43 Boiled Rice", "ஏடிடி 43 அரிசி", "GROC_RICE"))
        assertEquals("ic_shop_001", ShopVectorRegistry.resolveKeywordKey("Ponni Boiled Rice", "பொன்னி புழுங்கல் அரிசி", "GROC_RICE"))
        // Steam Rice must NEVER trigger Tea (ic_shop_042)
        assertEquals("ic_shop_001", ShopVectorRegistry.resolveKeywordKey("Sona Masoori Steam Rice", "சோனா மசூரி அரிசி", "GROC_RICE"))
        // Grated Coconut & Marathi Moggu must NEVER trigger Rat Poison (ic_shop_068)
        assertNotEquals("ic_shop_068", ShopVectorRegistry.resolveKeywordKey("Fresh Grated Coconut Pack", "தேங்காய் துருவல்", "VEG"))
        assertEquals("ic_shop_018", ShopVectorRegistry.resolveKeywordKey("Marathi Moggu (Kapok Buds)", "மராட்டி மொக்கு", "GROC_SPICE"))
        // Papad must NEVER trigger Sanitary Pad (ic_shop_058)
        assertEquals("ic_shop_050", ShopVectorRegistry.resolveKeywordKey("Urad Appalam (Papad)", "அப்பளம்", "GROC_SPICE"))
        // Matchbox Bundle must NEVER trigger Bakery Bun (ic_shop_037)
        assertEquals("ic_shop_069", ShopVectorRegistry.resolveKeywordKey("Matchbox Bundle", "தீப்பெட்டி கட்டு", "GROC_HOME"))
        // Half-Boil Egg must return Egg (ic_shop_080), NOT Oil
        assertEquals("ic_shop_080", ShopVectorRegistry.resolveKeywordKey("Half-Boil Egg", "ஹாப் பாயில் முட்டை", "HOTEL_TIFFIN"))
        // Real oils still match accurately
        assertEquals("ic_shop_071", ShopVectorRegistry.resolveKeywordKey("Deepam Lamp Oil (Non-Edible)", "விளக்கு தீப எண்ணெய்", "GROC_HOME"))
        assertEquals("ic_shop_024", ShopVectorRegistry.resolveKeywordKey("Chekku Gingelly Oil", "மரச்செக்கு நல்லெண்ணெய்", "GROC_OIL"))
        assertEquals("ic_shop_025", ShopVectorRegistry.resolveKeywordKey("Refined Sunflower Oil", "சூரியகாந்தி எண்ணெய்", "GROC_OIL"))
        // Direct Room iconResName takes priority
        assertEquals("ic_prod_125", ShopVectorRegistry.resolveIconKey("ic_prod_125", "Poovan Banana", "பூவன் வாழைப்பழம்", "FRUIT"))
        assertEquals("ic_shop_001", ShopVectorRegistry.resolveIconKey("ic_shop_001", "ADT-43 Boiled Rice", "ஏடிடி 43 அரிசி", "GROC_RICE"))
    }

    @Test
    fun mpakAssetOnDisk_isPackV5_zeroSizeDuplicates_zeroPk() {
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
        dis.readUnsignedShort() // container ver
        val langCount = dis.readUnsignedShort()
        assertEquals(23, langCount)
        val cat3Len = dis.readInt()
        dis.readInt() // tts1Len
        dis.readInt() // stt1Len
        val cat3Gz = ByteArray(cat3Len)
        dis.readFully(cat3Gz)
        val json = GZIPInputStream(ByteArrayInputStream(cat3Gz)).bufferedReader(Charsets.UTF_8).readText()

        val packVer = Regex("\"packVersion\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected packVersion >= 6 in CAT3 (got $packVer)", packVer >= 6)
        assertFalse("Size-suffix padding like (10kg) must not exist", Regex("\\(\\d+(?:g|kg|ml|L)\\)").containsMatchIn(json))
        assertFalse("Legacy pk unit must not exist", json.contains(",\"pk\","))
        val adtMatches = Regex("ADT-43 Boiled Rice").findAll(json).count()
        assertEquals("ADT-43 Boiled Rice must appear exactly once", 1, adtMatches)
    }
}
