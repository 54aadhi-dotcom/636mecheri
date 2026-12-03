package com.mecheri636.offline

import com.mecheri636.offline.data.db.MasterProductEntity
import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.LineStatus
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.StockWarningLevel
import com.mecheri636.offline.qr.QrCodec
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.ShopFeatureConfig
import com.mecheri636.offline.ui.catalog.ShopPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PhaseBStockLockTest {
    @Test
    fun tierStockBlocksZeroAndExceededReservations() {
        val zeroChk = AccountingMath.evaluateTierStock(0L, true, 2000L, 250L)
        assertEquals(StockWarningLevel.EXCEEDS_STOCK, zeroChk.level)
        assertEquals(250L, zeroChk.shortfallMilli)

        val okUntracked = AccountingMath.evaluateTierStock(0L, false, 2000L, 5000L)
        assertEquals(StockWarningLevel.OK, okUntracked.level)

        val map = AccountingMath.aggregateReservedByProductTier(
            listOf(Triple(1, "D", 100L), Triple(1, "D", 400L), Triple(1, "A", 1000L))
        )
        assertEquals(500L, map[1 to "D"])
        assertEquals(1000L, map[1 to "A"])
    }

    @Test
    fun packingMergesDuplicateQrLinesAndSubtractsPosReservations() {
        val tag = EmojiVisualCodec.encodeWithStock(
            "", true, 5_000L,
            EmojiVisualCodec.TierState(10, true, 2_000L),
            EmojiVisualCodec.TierState(0, false, 0L),
            EmojiVisualCodec.TierState(30, true, 1_000L),
            0.0, 0, true
        )
        val master = mapOf(1 to MasterProductEntity(1, "VEG", "Veg", "காய்", "Tomato", "தக்காளி", "kg", "ic_prod_001"))
        val seller = mapOf(1 to SellerShopItemEntity(1, true, 2000L, "A", 1, 8_000L, 2000L, 1200L, varietyTag = tag))
        val cart = QrCodec.BuyerCartPayload(
            "SHP1", "B636", 100L,
            listOf(QrCodec.CartLine(1, 600L, "D"), QrCodec.CartLine(1, 500L, "D"))
        )
        // Tier D has 1000g total, POS already reserved 400g -> only 600g left for Counter Packing
        val summary = SellerOperationsEngine.buildPackingChecklist("SHP1", cart, master, seller, mapOf((1 to "D") to 400L))
        assertEquals(1, summary.lines.size)
        assertEquals(600L, summary.lines[0].qtyMilli)
        assertEquals(LineStatus.PARTIAL_CLAMPED, summary.lines[0].status)
    }

    @Test
    fun kooruDefaultsOffAcrossAllPresets() {
        assertFalse(ShopFeatureConfig().kooruButtonsEnabled)
        ShopPreset.values().forEach { p ->
            assertFalse(ShopFeatureConfig.forPreset(p).kooruButtonsEnabled)
        }
    }

    @Test
    fun buyerCapTierQtyBlocksZeroStockAndNormalizesHomeKey() {
        val store = com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore
        assertEquals("__HOME__", store.normShop("HOME_LIST"))
        assertEquals("__HOME__", store.normShop(""))
        assertEquals("__HOME__", store.normShop("__HOME__"))
        assertEquals("SHP1", store.normShop("SHP1"))

        val tag = EmojiVisualCodec.encodeWithStock(
            "", true, 0L,
            EmojiVisualCodec.TierState(10, true, 500L),
            EmojiVisualCodec.TierState(0, false, 0L),
            EmojiVisualCodec.TierState(30, false, 0L),
            0.0, 0, true
        )
        val prod = com.mecheri636.offline.data.db.CatalogDisplayItem(
            1, "VEG", "Veg", "காய்", "Tomato", "தக்காளி", "kg", "ic_prod_001",
            true, 2000L, 1200L, "B", 1, 500L, 0, 0L, varietyTag = tag
        )
        // Tier A has 0g tracked -> MUST block (0L), never unlimited
        assertEquals(0L, store.capTierQty(prod, "A", 1000L, false))
        // Tier B has 500g tracked -> caps 1000g down to 500g
        assertEquals(500L, store.capTierQty(prod, "B", 1000L, false))
        // Home list allows any quantity before scanning a shop
        assertEquals(1000L, store.capTierQty(prod, "A", 1000L, true))
    }
}
