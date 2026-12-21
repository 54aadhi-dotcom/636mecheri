package com.mecheri636.offline

import com.mecheri636.offline.ui.catalog.ConverterStrings
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.ui.catalog.SellerSlotEditorMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8SellerConverterUiTest {

    @Test
    fun sellerBidirectionalSellingRsAndPercent_sameSizeAndNonLinearBulkPack() {
        val slotA100g = EmojiVisualCodec.SlotSpec("A", true, "100g", 2000L, 0L, 0L, "Pack 1")

        // 1. Same size: ₹20 vs ₹17 -> -15% (-1500 bps) and reverse -15% -> ₹17
        assertEquals(-1500L, SellerSlotEditorMath.priceToSlotBps(slotA100g, "100g", 1700L, "kg"))
        assertEquals(1700L, SellerSlotEditorMath.bpsToSlotPricePaise(slotA100g, "100g", -1500L, "kg"))
        // Premium option: +20% -> ₹24
        assertEquals(2400L, SellerSlotEditorMath.bpsToSlotPricePaise(slotA100g, "100g", 2000L, "kg"))

        // 2. Non-linear cross-size Copy helper: 100g ₹17 -> 1kg linear is ₹170; Seller types ₹160 -> Save ₹10 (-5.88%)
        val slotRef17 = EmojiVisualCodec.SlotSpec("A", true, "100g", 1700L, 0L, 0L, "")
        assertEquals(17000L, SellerSlotEditorMath.linearEquivalentPaise(slotRef17, "1kg", "kg"))
        assertEquals(-588L, SellerSlotEditorMath.priceToSlotBps(slotRef17, "1kg", 16000L, "kg"))
        assertEquals(1000L, SellerSlotEditorMath.savingsVsRefPaise(slotRef17, "1kg", 16000L, "kg"))
        assertEquals(16000L, SellerSlotEditorMath.bpsToSlotPricePaise(slotRef17, "1kg", -588L, "kg"))

        // 3. SimpleSellerRateDialog Pack-to-Base bridge: 100g = ₹20 -> ₹200/kg; 500ml = ₹110 -> ₹220/L
        assertEquals(20000L, SellerSlotEditorMath.effectiveBaseRatePerKgOrL(2000L, "100g", "kg"))
        assertEquals(22000L, SellerSlotEditorMath.effectiveBaseRatePerKgOrL(11000L, "500ml", "L"))
    }

    @Test
    fun legacyV1ToTenSlotUpgrade_andFreeSlotAllocation() {
        val slots = SellerSlotEditorMath.initialSlotsFor("kg", 20000L, 5000L, "Local|A:1:5|B:15:1:2")
        assertEquals(2, slots.size)
        assertEquals("A", slots[0].key)
        assertEquals(20000L, slots[0].directPaise)
        assertEquals("B", slots[1].key)
        assertEquals(17000L, slots[1].directPaise)
        assertEquals(-1500L, slots[1].signedBps)
        assertEquals("C", SellerSlotEditorMath.nextFreeSlotKey(slots))
    }

    @Test
    fun converterStrings_all23LanguagesPresentWithZeroEnglishLeaks() {
        val en = ConverterStrings.forCode("en")
        assertEquals(PanIndiaStrings.MAP.keys, ConverterStrings.MAP.keys)
        assertEquals(23, ConverterStrings.MAP.size)
        for ((code, lbl) in ConverterStrings.MAP) {
            assertTrue("Blank sellingRs for $code", lbl.sellingRs.isNotBlank())
            assertTrue("Blank byRupees for $code", lbl.byRupees.isNotBlank())
            assertTrue("Blank byQty for $code", lbl.byQty.isNotBlank())
            assertTrue("Blank saveAmt for $code", lbl.saveAmt.isNotBlank())
            if (code != "en") {
                assertNotEquals("English leak in sellingRs for $code", en.sellingRs, lbl.sellingRs)
                assertNotEquals("English leak in inStock for $code", en.inStock, lbl.inStock)
                assertNotEquals("English leak in outToday for $code", en.outToday, lbl.outToday)
            }
        }
    }
}
