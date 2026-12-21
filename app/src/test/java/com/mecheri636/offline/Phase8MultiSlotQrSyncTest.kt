package com.mecheri636.offline

import com.mecheri636.offline.qr.BinaryQrCodec
import com.mecheri636.offline.qr.BinaryQrCodecV3
import com.mecheri636.offline.qr.QrCodec
import com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.LocalSlotLabelStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8MultiSlotQrSyncTest {

    @Test
    fun v2TenSlots_nonLinearPackPricingAndMixedStockSummary_zeroRoundingDrift() {
        // Brand-free 6-slot Turmeric setup: 5g sachet, 100g Option 1 (₹20), 100g Option 2 (₹17),
        // 500g pack (₹82), 1kg bulk pack (₹160 — less than 10x₹17!), Loose (₹200/kg)
        val slots = listOf(
            EmojiVisualCodec.SlotSpec("A", true, "100g", 2000L, 0L, 50_000L, "Pack 1"),
            EmojiVisualCodec.SlotSpec("B", true, "100g", 1700L, -1500L, 40_000L, "Pack 2"),
            EmojiVisualCodec.SlotSpec("C", true, "kg", 20000L, 0L, 5_000L, "Loose"),
            EmojiVisualCodec.SlotSpec("D", true, "5g", 500L, 0L, 100_000L, "Sachet"),
            EmojiVisualCodec.SlotSpec("E", true, "500g", 8200L, -353L, 12_000L, "Family"),
            EmojiVisualCodec.SlotSpec("F", true, "1kg", 16000L, -588L, 8_000L, "Bulk 1kg")
        )
        val encoded = EmojiVisualCodec.encodeV2("Cooking", slots, s2MinKg = 5.0, s2Pct = 10, tracked = true)
        assertTrue(encoded.startsWith("V2|"))

        val pt = EmojiVisualCodec.decode(encoded)
        assertTrue(pt.isV2)
        assertEquals("Cooking", pt.variety)
        assertEquals(6, pt.slots.size)
        assertEquals("1kg", EmojiVisualCodec.slotUnitFor(pt, "F", "kg"))
        assertEquals(16000L, EmojiVisualCodec.slotBasePricePaise(2000L, pt, "F"))
        assertEquals(-588L, EmojiVisualCodec.slotSignedBps(pt, "F", 2000L))

        // Non-linear cross-size comparison: Slot B (100g ₹17) vs Slot F (1kg ₹160) -> Save ₹10 (-5.88%)
        val cmp = EmojiVisualCodec.compareSlots(2000L, pt, "B", "F", "kg")
        assertEquals(1000L, cmp.savingsPaise)
        assertEquals(-588L, cmp.rateDiffBps)

        // Bulk1 from Slot A (100g) must NOT distort Slot F (1kg) mismatched pack size
        val (priceF, _) = EmojiVisualCodec.unitPriceWithBulkPaise(2000L, pt, "F", 1000L, 1000L, 1800L)
        assertEquals(16000L, priceF)

        // Mixed-unit stock summary separates packs and loose kg cleanly
        assertTrue(EmojiVisualCodec.hasMixedUnits(pt, "kg"))
        val summary = EmojiVisualCodec.mixedUnitStockSummary(pt, "kg")
        assertTrue(summary.contains("50×100g"))
        assertTrue(summary.contains("5 kg"))
        assertTrue(summary.contains("8×1kg"))

        // Deducting stock on Slot F preserves V2 slots and exact directPaise
        val afterSale = EmojiVisualCodec.deductTierStock(pt, "F", 2_000L)
        val reEncoded = EmojiVisualCodec.encodeParsed(afterSale)
        val reDecoded = EmojiVisualCodec.decode(reEncoded)
        assertTrue(reDecoded.isV2)
        assertEquals(6_000L, EmojiVisualCodec.tierStockMilli(reDecoded, "F"))
        assertEquals(16000L, EmojiVisualCodec.slotBasePricePaise(2000L, reDecoded, "F"))
    }

    @Test
    fun legacyV1Tags_stillDecodeAndPriceIdentically() {
        val v1 = "Local|A:1:10|B:15:1:5|S2:5:10"
        val pt = EmojiVisualCodec.decode(v1)
        assertFalse(pt.isV2)
        assertEquals("Local", pt.variety)
        assertTrue(EmojiVisualCodec.isTierAvail(pt, "A"))
        assertTrue(EmojiVisualCodec.isTierAvail(pt, "B"))
        assertEquals(15, EmojiVisualCodec.tierDiscPct(pt, "B"))
        val (bPrice, _) = EmojiVisualCodec.unitPriceWithBulkPaise(2000L, pt, "B", 1000L, 0L, 0L)
        assertEquals(1700L, bPrice)
    }

    @Test
    fun buyerMultiTierCartStore_supportsAll10SlotsAndExactRupeeToQty() {
        val raw = "A:1000|B:2000|E:1000|F:1000|J:500"
        val parsed = BuyerMultiTierCartStore.parseTierMap(raw)
        assertEquals(5, parsed.size)
        assertEquals(1000L, parsed["F"])
        assertEquals(500L, parsed["J"])
        assertEquals(raw, BuyerMultiTierCartStore.serializeTierMap(parsed))

        // Loose Slot C @ ₹200/kg: ₹10 -> exact 50g
        val pt = EmojiVisualCodec.decode(
            EmojiVisualCodec.encodeV2(
                "",
                listOf(
                    EmojiVisualCodec.SlotSpec("A", true, "100g", 2000L, 0L, 0L, "Pack 1"),
                    EmojiVisualCodec.SlotSpec("C", true, "kg", 20000L, 0L, 0L, "Loose")
                )
            )
        )
        assertEquals(50L, BuyerMultiTierCartStore.rupeesToTierMilliQty(1000L, 2000L, pt, "C", 0L, 0L))
    }

    @Test
    fun offlineQrCodecs_preserveTenSlotsDirectPricesAndPackUnits() {
        // 1. M636S3 Shop QR round-trip with Slots 0..9 + packUnit + signedBps
        val shopV3 = BinaryQrCodecV3.ShopBoardV3(
            shopId = "SHOP01",
            shopName = "Village Store",
            epochMinutes = 29000000L,
            brandDict = listOf("Local Mill", "Option 2"),
            items = listOf(
                BinaryQrCodecV3.ShopItemV3(220, slotIndex = 0, pricePaise = 2000L, brandIndex = 1, packUnit = "100g", signedBps = 0L),
                BinaryQrCodecV3.ShopItemV3(220, slotIndex = 1, pricePaise = 1700L, brandIndex = 2, packUnit = "100g", signedBps = -1500L),
                BinaryQrCodecV3.ShopItemV3(220, slotIndex = 5, pricePaise = 16000L, brandIndex = 2, packUnit = "1kg", signedBps = -588L),
                BinaryQrCodecV3.ShopItemV3(220, slotIndex = 9, pricePaise = 20000L, brandIndex = 0, packUnit = "kg", signedBps = 0L)
            )
        )
        val shopFrames = BinaryQrCodecV3.encodeShopV3(shopV3)
        assertEquals(1, shopFrames.size)
        val decShop = BinaryQrCodecV3.decodeShopV3(shopFrames.first())
        assertEquals(4, decShop.items.size)
        assertEquals(5, decShop.items[2].slotIndex)
        assertEquals("1kg", decShop.items[2].packUnit)
        assertEquals(-588L, decShop.items[2].signedBps)
        assertEquals(16000L, decShop.items[2].pricePaise)
        assertEquals(9, decShop.items[3].slotIndex)
        assertEquals("kg", decShop.items[3].packUnit)

        // 2. M636C3 Cart QR round-trip with Slot 5 (1kg pack) + Slot 9 (₹10 loose target)
        val cartV3 = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHOP01",
            cartNonce = "N123",
            epochMinutes = 29000001L,
            items = listOf(
                BinaryQrCodecV3.CartLineV3(220, slotIndex = 1, qtyMilli = 1000L),
                BinaryQrCodecV3.CartLineV3(220, slotIndex = 5, qtyMilli = 1000L),
                BinaryQrCodecV3.CartLineV3(220, slotIndex = 9, qtyMilli = 0L, lineFlags = BinaryQrCodecV3.FLAG_RUPEE_TARGET, targetPaise = 1000L)
            )
        )
        val cartFrames = BinaryQrCodecV3.encodeCartV3(cartV3)
        assertEquals(1, cartFrames.size)
        val decCart = BinaryQrCodecV3.decodeCartV3(cartFrames.first())
        assertEquals(3, decCart.items.size)
        assertEquals(5, decCart.items[1].slotIndex)
        assertEquals(9, decCart.items[2].slotIndex)
        assertEquals(1000L, decCart.items[2].targetPaise)

        // 3. Legacy S2 & Binary S1 Shop QR preserve full V2 varietyTag without 12-char truncation
        val v2Tag = EmojiVisualCodec.encodeV2(
            "Mill",
            listOf(
                EmojiVisualCodec.SlotSpec("A", true, "100g", 2000L, 0L, 0L, "Pack 1"),
                EmojiVisualCodec.SlotSpec("F", true, "1kg", 16000L, -588L, 0L, "Bulk 1kg")
            )
        )
        val board = QrCodec.SellerBoardPayload(
            catalogVersion = 1,
            shopId = "SHOP01",
            shopName = "Village Store",
            epochMinutes = 29000000L,
            items = listOf(QrCodec.SellerItemQuote(220, 2000L, "A", 1, varietyTag = v2Tag))
        )
        val s2Frames = QrCodec.encodeSellerBoard(board)
        val s2Decoded = QrCodec.decodeSellerBoard(s2Frames.first())
        assertEquals(v2Tag, s2Decoded.items.first().varietyTag)

        val s1Frames = BinaryQrCodec.encodeSellerS1(board)
        val s1Decoded = BinaryQrCodec.decodeSellerS1(s1Frames.first())
        assertEquals(v2Tag, s1Decoded.items.first().varietyTag)
    }

    @Test
    fun localSlotLabelStore_sanitizesAndDeduplicatesCleanly() {
        val list1 = LocalSlotLabelStore.mergeRecentLabels(emptyList(), "Local Mill|1:A")
        assertEquals(listOf("Local Mill 1 A"), list1)
        val list2 = LocalSlotLabelStore.mergeRecentLabels(list1, "Option 2")
        val list3 = LocalSlotLabelStore.mergeRecentLabels(list2, "local mill 1 a")
        assertEquals(listOf("local mill 1 a", "Option 2"), list3)
    }
}
