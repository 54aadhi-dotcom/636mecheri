package com.mecheri636.offline

import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.TierStockSyncHelper
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhaseAIntegrityTest {
    @Test
    fun safeMathGuardsRejectNaNInfinityAndOverflow() {
        assertEquals(0L, AccountingMath.safeRsToPaise(Double.NaN))
        assertEquals(0L, AccountingMath.safeRsToPaise(Double.POSITIVE_INFINITY))
        assertEquals(0L, AccountingMath.safeRsToPaise(-25.0))
        assertEquals(1250L, AccountingMath.safeRsToPaise(12.5))
        assertEquals(100_000_000L, AccountingMath.safeRsToPaise(99_999_999.0))
        assertEquals(0L, AccountingMath.safeQtyToMilli(Double.NaN))
        assertEquals(500L, AccountingMath.safeQtyToMilli(0.5))
        assertNull(AccountingMath.safeParseDecimal("."))
        assertNull(AccountingMath.safeParseDecimal("NaN"))
        assertEquals(1250.5, AccountingMath.safeParseDecimal("1,250.5")!!, 0.001)
    }

    @Test
    fun tierStockSyncCascadesWasteAndAddsInwardAtomically() {
        val tag = EmojiVisualCodec.encodeWithStock(
            "", true, 5_000L,
            EmojiVisualCodec.TierState(10, true, 5_000L),
            EmojiVisualCodec.TierState(20, true, 5_000L),
            EmojiVisualCodec.TierState(30, true, 5_000L),
            0.0, 0, true
        )
        val item = SellerShopItemEntity(
            productId = 1, isEnabled = true, pricePaise = 2000L,
            costPricePaise = 1500L, stockStatus = 1, stockQtyMilli = 20_000L,
            lowStockMilli = 2000L, varietyTag = tag
        )
        // Waste 7 kg with no tier specified -> empties Tier D (5 kg) + 2 kg from Tier C
        val afterWaste = TierStockSyncHelper.applyDelta(item, null, -7_000L)
        assertEquals(13_000L, afterWaste.stockQtyMilli)
        assertEquals(1, afterWaste.stockStatus)
        val ptW = EmojiVisualCodec.decode(afterWaste.varietyTag, afterWaste.stockQtyMilli)
        assertEquals(0L, EmojiVisualCodec.tierStockMilli(ptW, "D", 0L))
        assertEquals(3_000L, EmojiVisualCodec.tierStockMilli(ptW, "C", 0L))
        assertEquals(5_000L, EmojiVisualCodec.tierStockMilli(ptW, "A", 0L))

        // Inward +10 kg adds to Tier A cleanly
        val afterInward = TierStockSyncHelper.applyDelta(
            item.copy(varietyTag = afterWaste.varietyTag, stockQtyMilli = afterWaste.stockQtyMilli),
            "A", 10_000L
        )
        assertEquals(23_000L, afterInward.stockQtyMilli)
        val ptI = EmojiVisualCodec.decode(afterInward.varietyTag, afterInward.stockQtyMilli)
        assertEquals(15_000L, EmojiVisualCodec.tierStockMilli(ptI, "A", 0L))
    }

    @Test
    fun extractTierKeyHandlesBothPosAndCounterPackingSnapshots() {
        assertEquals("D", TierStockSyncHelper.extractTierKey("Tomato [T:D]"))
        assertEquals("B", TierStockSyncHelper.extractTierKey("Tomato [T:B -15%]"))
        assertEquals("C", TierStockSyncHelper.extractTierKey("Onion [T:C -20%]"))
        assertEquals("A", TierStockSyncHelper.extractTierKey("Potato"))
    }
}
