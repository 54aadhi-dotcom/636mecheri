package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.OfflineVoicePosParser
import com.mecheri636.offline.domain.ScaleBarcodeKind
import com.mecheri636.offline.domain.ScaleBarcodeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseGVoiceScaleAndPluTest {
    private val catalog = listOf(
        CatalogDisplayItem(1, "VEG", "Vegetables", "காய்கறிகள்", "Tomato", "தக்காளி", "kg", "ic", true, 3000L, 2000L, "A", 1, 10_000L, 10, 0L),
        CatalogDisplayItem(2, "VEG", "Vegetables", "காய்கறிகள்", "Onion", "வெங்காயம்", "kg", "ic", true, 4000L, 3000L, "A", 1, 10_000L, 10, 0L),
        CatalogDisplayItem(3, "VEG", "Vegetables", "காய்கறிகள்", "Potato", "உருளைக்கிழங்கு", "kg", "ic", true, 3500L, 2500L, "A", 1, 10_000L, 10, 0L),
        CatalogDisplayItem(4, "GREEN", "Greens", "கீரை", "Coriander", "கொத்தமல்லி", "bn", "ic", true, 1500L, 600L, "A", 1, 5_000L, 10, 0L)
    )

    @Test
    fun ean13WeighingScaleWeightAndPriceBarcodesDecodeWithChecksum() {
        // Weight barcode: prefix 21 + PLU 00001 (Tomato) + 00850 (850g) + check digit
        val bodyW = "210000100850"
        val codeW = bodyW + ScaleBarcodeParser.computeEan13CheckDigit(bodyW)
        assertTrue(ScaleBarcodeParser.isValidEan13Checksum(codeW))
        val resW = ScaleBarcodeParser.parse(codeW, catalog)
        assertNotNull(resW)
        assertEquals(ScaleBarcodeKind.SCALE_WEIGHT_EAN13, resW!!.kind)
        assertEquals(1, resW.productId)
        assertEquals(850L, resW.qtyMilli)

        // Price barcode: prefix 26 + PLU 00001 (Tomato @ ₹30/kg) + 01500 (₹15.00) + check digit
        val bodyP = "260000101500"
        val codeP = bodyP + ScaleBarcodeParser.computeEan13CheckDigit(bodyP)
        val resP = ScaleBarcodeParser.parse(codeP, catalog)
        assertNotNull(resP)
        assertEquals(ScaleBarcodeKind.SCALE_PRICE_EAN13, resP!!.kind)
        assertEquals(1500L, resP.targetPaise)
        assertEquals(500L, resP.qtyMilli)

        // Corrupted checksum must be rejected
        val badCode = bodyW + ((ScaleBarcodeParser.computeEan13CheckDigit(bodyW) + 1) % 10)
        assertFalse(ScaleBarcodeParser.isValidEan13Checksum(badCode))
        assertNull(ScaleBarcodeParser.parse(badCode, catalog))
    }

    @Test
    fun pluShortCodesParseWeightsTiersAndExactRupees() {
        val res = OfflineVoicePosParser.parse("1*500, 2*2k, 1@30, 1#3*250", catalog)
        assertEquals(4, res.lines.size)
        assertEquals(500L, res.lines[0].qtyMilli)
        assertEquals(2000L, res.lines[1].qtyMilli)
        assertEquals(3000L, res.lines[2].overridePaise)
        assertEquals("C", res.lines[3].tierKey)
        assertEquals(250L, res.lines[3].qtyMilli)
    }

    @Test
    fun multilingualTamilEnglishTanglishVoiceParsesAccurately() {
        val taRes = OfflineVoicePosParser.parse("2 கிலோ தக்காளி, 500g வெங்காயம், 100 ரூபாய் உருளை", catalog)
        assertEquals(3, taRes.lines.size)
        assertEquals(1, taRes.lines[0].productId)
        assertEquals(2000L, taRes.lines[0].qtyMilli)
        assertEquals(2, taRes.lines[1].productId)
        assertEquals(500L, taRes.lines[1].qtyMilli)
        assertEquals(3, taRes.lines[2].productId)
        assertEquals(10_000L, taRes.lines[2].overridePaise)

        // No-comma mixed Tanglish + spoken fraction + typo ("takali")
        val mixRes = OfflineVoicePosParser.parse("half kg takali 2 kattu kothamalli", catalog)
        assertEquals(2, mixRes.lines.size)
        assertEquals(1, mixRes.lines[0].productId)
        assertEquals(500L, mixRes.lines[0].qtyMilli)
        assertEquals(4, mixRes.lines[1].productId)
        assertEquals(2000L, mixRes.lines[1].qtyMilli)
    }
}
