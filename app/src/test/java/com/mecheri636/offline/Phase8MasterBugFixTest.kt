package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.data.db.MasterProductEntity
import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.domain.LineStatus
import com.mecheri636.offline.domain.OfflineVoicePosParser
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.TierStockSyncHelper
import com.mecheri636.offline.qr.BinaryQrCodec
import com.mecheri636.offline.qr.QrCodec
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8MasterBugFixTest {

    @Test
    fun voiceParser_neverSplitsSealed100gPackIntoFractional0_05() {
        val vTagOnly100g = EmojiVisualCodec.encodeV2(
            variety = "",
            slots = listOf(
                EmojiVisualCodec.SlotSpec(key = "A", isAvail = true, packUnit = "100g", directPaise = 3780L, signedBps = 0L, stockMilli = 10_000L, label = "sakthi"),
                EmojiVisualCodec.SlotSpec(key = "B", isAvail = true, packUnit = "100g", directPaise = 4700L, signedBps = 0L, stockMilli = 10_000L, label = "eastern")
            ),
            tracked = true
        )
        val prod = CatalogDisplayItem(
            productId = 220,
            categoryCode = "GROC_SPICE",
            categoryEn = "Spices",
            categoryTa = "மசாலா",
            nameEn = "Turmeric Powder",
            nameTa = "மஞ்சள் தூள்",
            unit = "kg",
            iconResName = "ic_shop_018",
            isEnabledInShop = true,
            pricePaise = 3780L,
            costPricePaise = 0L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = 20_000L,
            orderCount = 0,
            updatedAt = 0L,
            varietyTag = vTagOnly100g
        )
        // Speaking 50g when shop only sells 100g sealed packs MUST pick 1 whole 100g pack (₹37.80), NEVER 0.05 (₹1.89)
        val res = OfflineVoicePosParser.parse("மஞ்சள் தூள் 50g", listOf(prod))
        assertEquals(1, res.lines.size)
        assertEquals("100g", res.lines[0].unit)
        assertEquals(1000L, res.lines[0].qtyMilli)
        assertEquals(3780L, res.lines[0].estimatedPaise)
        assertEquals("1×100g", TamilNaduUnitEngine.formatQty(res.lines[0].qtyMilli, res.lines[0].unit))

        // formatQty must never lie by rounding 0.05 up to 0.1
        assertEquals("0.05×100g", TamilNaduUnitEngine.formatQty(50L, "100g"))
    }

    @Test
    fun tierStockSync_supportsAll10Slots_deductsExactlyOnce_andProtectsUntrackedStock() {
        val vTag8Slots = EmojiVisualCodec.encodeV2(
            variety = "",
            slots = listOf(
                EmojiVisualCodec.SlotSpec(key = "A", isAvail = true, packUnit = "100g", directPaise = 3780L, signedBps = 0L, stockMilli = 5000L, label = "sakthi"),
                EmojiVisualCodec.SlotSpec(key = "B", isAvail = true, packUnit = "100g", directPaise = 4700L, signedBps = 0L, stockMilli = 5000L, label = "eastern"),
                EmojiVisualCodec.SlotSpec(key = "E", isAvail = true, packUnit = "200g", directPaise = 7200L, signedBps = 0L, stockMilli = 4000L, label = "aachi"),
                EmojiVisualCodec.SlotSpec(key = "H", isAvail = true, packUnit = "50g", directPaise = 2000L, signedBps = 0L, stockMilli = 3000L, label = "local")
            ),
            tracked = true
        )
        val si = SellerShopItemEntity(
            productId = 220,
            isEnabled = true,
            pricePaise = 3780L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = 17_000L,
            lowStockMilli = 1000L,
            costPricePaise = 3000L,
            orderCount = 0,
            updatedAt = 0L,
            varietyTag = vTag8Slots
        )

        // Deduct 1 pack from Slot E (slot 5) -> ONLY Slot E drops 4 -> 3, total drops 17 -> 16!
        val afterSale = TierStockSyncHelper.applyDelta(si, "E", -1000L)
        val ptAfter = EmojiVisualCodec.decode(afterSale.varietyTag, afterSale.stockQtyMilli)
        assertEquals(5000L, EmojiVisualCodec.tierStockMilli(ptAfter, "A", 0L))
        assertEquals(3000L, EmojiVisualCodec.tierStockMilli(ptAfter, "E", 0L))
        assertEquals(3000L, EmojiVisualCodec.tierStockMilli(ptAfter, "H", 0L))
        assertEquals(16_000L, afterSale.stockQtyMilli)
        assertEquals(1, afterSale.stockStatus)

        // Restore 1 pack on Void -> Slot E returns to 4, total returns to 17!
        val siAfter = si.copy(varietyTag = afterSale.varietyTag, stockQtyMilli = afterSale.stockQtyMilli)
        val afterVoid = TierStockSyncHelper.applyDelta(siAfter, "E", 1000L)
        assertEquals(17_000L, afterVoid.stockQtyMilli)

        // Untracked stock (stockQtyMilli == 0, no tier stock) MUST stay stockStatus == 1 after sale!
        val untrackedSi = SellerShopItemEntity(
            productId = 1,
            isEnabled = true,
            pricePaise = 4000L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = 0L,
            lowStockMilli = 2000L,
            costPricePaise = 0L,
            orderCount = 0,
            updatedAt = 0L,
            varietyTag = ""
        )
        val untrackedAfter = TierStockSyncHelper.applyDelta(untrackedSi, "A", -1000L)
        assertEquals(1, untrackedAfter.stockStatus)
        assertEquals(0L, untrackedAfter.stockQtyMilli)
    }

    @Test
    fun binaryCartQr_andPackingChecklist_preserveSlotsAtoJ_slotUnits_andUntrackedItems() {
        val cart = QrCodec.BuyerCartPayload(
            shopId = "MCH1234",
            buyerAlias = "Aadhi",
            epochMinutes = 29_000_000L,
            items = listOf(
                QrCodec.CartLine(220, 2000L, "E"),
                QrCodec.CartLine(221, 1000L, "J")
            ),
            cartNonce = "N1"
        )
        val frames = BinaryQrCodec.encodeBuyerB1(cart, includeIdentity = true)
        assertEquals(1, frames.size)
        val decoded = BinaryQrCodec.decodeBuyerB1(frames.first())
        assertEquals("E", decoded.items.first { it.productId == 220 }.grade)
        assertEquals("J", decoded.items.first { it.productId == 221 }.grade)

        val vTag = EmojiVisualCodec.encodeV2(
            variety = "",
            slots = listOf(
                EmojiVisualCodec.SlotSpec(key = "A", isAvail = true, packUnit = "100g", directPaise = 3780L, signedBps = 0L, stockMilli = 0L, label = "sakthi"),
                EmojiVisualCodec.SlotSpec(key = "E", isAvail = true, packUnit = "200g", directPaise = 7200L, signedBps = 0L, stockMilli = 0L, label = "aachi")
            ),
            tracked = false
        )
        val master = MasterProductEntity(
            productId = 220,
            categoryCode = "GROC_SPICE",
            categoryEn = "Spices",
            categoryTa = "மசாலா",
            nameEn = "Turmeric Powder",
            nameTa = "மஞ்சள் தூள்",
            defaultUnit = "kg",
            iconResName = "ic_shop_018",
            catalogVersion = 1
        )
        val shopItem = SellerShopItemEntity(
            productId = 220,
            isEnabled = true,
            pricePaise = 3780L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = 0L,
            lowStockMilli = 2000L,
            costPricePaise = 0L,
            orderCount = 0,
            updatedAt = 0L,
            varietyTag = vTag
        )
        val summary = SellerOperationsEngine.buildPackingChecklist(
            myShopId = "MCH1234",
            cart = decoded.copy(items = listOf(QrCodec.CartLine(220, 2000L, "E"))),
            masterMap = mapOf(220 to master),
            sellerItemsMap = mapOf(220 to shopItem)
        )
        assertEquals(1, summary.lines.size)
        assertEquals(LineStatus.OK, summary.lines[0].status)
        assertEquals("200g", summary.lines[0].unit)
        assertEquals("E", summary.lines[0].tierKey)
        assertEquals(14400L, summary.lines[0].lineTotalPaise)
        assertTrue(TierStockSyncHelper.extractTierKey(summary.lines[0].nameEn) == "E")
    }
}
