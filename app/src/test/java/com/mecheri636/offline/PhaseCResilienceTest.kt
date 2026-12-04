package com.mecheri636.offline

import com.mecheri636.offline.qr.BinaryQrCodec
import com.mecheri636.offline.qr.MultiFrameQrAssembler
import com.mecheri636.offline.qr.QrCodec
import com.mecheri636.offline.qr.QrGateResult
import com.mecheri636.offline.qr.QrPreFilterGate
import com.mecheri636.offline.qr.QrScanMode
import com.mecheri636.offline.ui.screens.OfflineExportEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseCResilienceTest {
    @Test
    fun tamilLongNamesRoundTripWithoutUtf8OutOfBoundsCrash() {
        val tamilShop = "மேச்சேரி இயற்கை காய்கறி கடை" // 27 chars -> ~77 UTF-8 bytes
        val tamilArea = "பேருந்து நிலையம் மேச்சேரி"    // 25 chars -> ~72 UTF-8 bytes
        val tamilTag = "நாட்டு தக்காளி|A:1:5|B:10:1:4|C:20:1:3|D:30:1:2|S2:5:15"
        val board = QrCodec.SellerBoardPayload(
            catalogVersion = 3, shopId = "MCH6361", shopName = tamilShop,
            epochMinutes = 123456L,
            items = listOf(QrCodec.SellerItemQuote(1, 4000L, "A", 1, 14_000L, 5_000L, 3500L, 100L, 100L, tamilTag)),
            upiVpa = "mecheri@okaxis", shopMobile = "9876543210", shopArea = tamilArea, langCode = "ta"
        )
        val frames = BinaryQrCodec.encodeSellerS1(board)
        val decoded = BinaryQrCodec.decodeSellerS1(frames.first())
        assertEquals(tamilShop, decoded.shopName)
        assertEquals(tamilArea.take(24), decoded.shopArea)
        assertEquals(tamilTag, decoded.items.first().varietyTag)

        val tamilAlias = "முருகேசன் அண்ணா" // 15 chars -> ~43 UTF-8 bytes
        val cart = QrCodec.BuyerCartPayload("MCH6361", tamilAlias, 123456L, listOf(QrCodec.CartLine(1, 500L, "D")), "n1", "9876543210", tamilArea, "ta")
        val cFrames = BinaryQrCodec.encodeBuyerB1(cart, true)
        val cDec = BinaryQrCodec.decodeBuyerB1(cFrames.first())
        assertEquals(tamilAlias, cDec.buyerAlias)
        assertEquals("D", cDec.items.first().grade)

        val receipt = QrCodec.ReceiptPayload(
            "MCH6361", "ORD0001", 123456L, 5000L, listOf(QrCodec.ReceiptLine(1, 500L, 4000L)),
            5000L, 4000L, "SHORT_FALSE_PAYMENT", "CASH", tamilShop, 0L, "ABCD1234"
        )
        val rFrames = BinaryQrCodec.encodeReceiptR1(receipt)
        val rDec = BinaryQrCodec.decodeReceiptR1(rFrames.first())
        assertEquals(tamilShop, rDec.shopName)
        assertEquals("SHORT_FALSE_PAYMENT", rDec.varianceReason)
    }

    @Test
    fun multiFrameReceiptAssemblesCleanlyAndPreFilterClearsOnCancel() {
        val lines = (1..260).map { QrCodec.ReceiptLine(it * 3, 107L + ((it * 251L) % 4093L), 513L + ((it * 997L) % 15013L)) }
        val receipt = QrCodec.ReceiptPayload("MCH6361", "ORD0260", 123456L, 95000L, lines, 95000L, 95000L, "EXACT", "CASH", "Mecheri Mart", 0L, "1234ABCD")
        val frames = BinaryQrCodec.encodeReceiptR1(receipt)
        assertTrue("Expected multi-frame R1 QR, got ${frames.size}", frames.size >= 2)
        val asm = MultiFrameQrAssembler()
        var finalPayload: String? = null
        for (f in frames) {
            val res = asm.feed(f)
            if (res is MultiFrameQrAssembler.Result.Complete) finalPayload = res.fullPayload
        }
        assertEquals(260, BinaryQrCodec.decodeReceiptR1(finalPayload!!).lines.size)

        val gate = QrPreFilterGate()
        val cartQr = BinaryQrCodec.encodeBuyerB1(QrCodec.BuyerCartPayload("MCH6361", "B636", 1L, listOf(QrCodec.CartLine(1, 500L, "A")))).first()
        assertTrue(gate.evaluate(QrScanMode.SELLER_CART, cartQr, 1000L) is QrGateResult.Allow)
        assertTrue(gate.evaluate(QrScanMode.SELLER_CART, cartQr, 2000L) is QrGateResult.Reject)
        gate.clearRecent()
        assertTrue(gate.evaluate(QrScanMode.SELLER_CART, cartQr, 2500L) is QrGateResult.Allow)
    }

    @Test
    fun csvExportGuardsFormulaInjection() {
        val bytes = OfflineExportEngine.buildUtf8BomCsvBytes(listOf("Buyer"), listOf(listOf("=CMD()")))
        val csv = String(bytes, Charsets.UTF_8)
        assertTrue(csv.contains("'=CMD()"))
    }

    @Test
    fun backupVaultV2BundlePreservesDbAndAllSharedPreferences() {
        val fakeDb = ("SQLite format 3\u0000" + "X".repeat(200)).toByteArray(Charsets.US_ASCII)
        val prefsIn = mapOf(
            "mecheri636_prefs" to mapOf(
                "india_lang_code" to "ta",
                "india_bilingual_en" to true,
                "ui_text_scale_pct" to 115,
                "last_order_epoch_ms" to 1764800000000L,
                "buyer_held_ids_SHP1" to setOf("1", "7", "14")
            ),
            "mecheri636_multi_tier_cart" to mapOf("SHP1_1" to "A:500|D:1000"),
            "mecheri636_accounts" to mapOf("accts_SELLER" to "aadhi|SELLER|v2:salt:hash|மேச்சேரி கடை|9876543210|Mecheri|shop@okaxis")
        )
        val prefBytes = BackupVault.serializePrefStores(prefsIn)
        val bundle = BackupVault.packVaultBundle(fakeDb, prefBytes)
        val enc = BackupVault.encryptBytes(bundle, "test1234".toCharArray())
        val dec = BackupVault.decryptBytes(enc, "test1234".toCharArray())
        val (dbOut, prefOutBytes) = BackupVault.unpackVaultBundle(dec)!!
        assertEquals(fakeDb.size, dbOut.size)
        val prefsOut = BackupVault.deserializePrefStores(prefOutBytes)
        assertEquals("ta", prefsOut["mecheri636_prefs"]?.get("india_lang_code"))
        assertEquals(true, prefsOut["mecheri636_prefs"]?.get("india_bilingual_en"))
        assertEquals(115, prefsOut["mecheri636_prefs"]?.get("ui_text_scale_pct"))
        assertEquals(1764800000000L, prefsOut["mecheri636_prefs"]?.get("last_order_epoch_ms"))
        assertEquals(setOf("1", "7", "14"), prefsOut["mecheri636_prefs"]?.get("buyer_held_ids_SHP1"))
        assertEquals("A:500|D:1000", prefsOut["mecheri636_multi_tier_cart"]?.get("SHP1_1"))
        assertTrue((prefsOut["mecheri636_accounts"]?.get("accts_SELLER") as String).contains("மேச்சேரி கடை"))
    }
}
