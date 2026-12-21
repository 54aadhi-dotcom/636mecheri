package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.UniversalConverterEngine
import com.mecheri636.offline.ui.catalog.BuyerSlotPickerMath
import com.mecheri636.offline.ui.catalog.ConverterStrings
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8BuyerConverterUiTest {

    private fun fakeItem(id: Int, name: String, unit: String, pricePaise: Long, varietyTag: String, stockMilli: Long = 0L) =
        CatalogDisplayItem(
            productId = id,
            categoryCode = "GROC_SPICE",
            categoryEn = "Spices",
            categoryTa = "மசாலா",
            nameEn = name,
            nameTa = name,
            unit = unit,
            iconResName = "ic_shop_018",
            isEnabledInShop = true,
            pricePaise = pricePaise,
            costPricePaise = 0L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = stockMilli,
            orderCount = 0,
            updatedAt = 0L,
            varietyTag = varietyTag
        )

    @Test
    fun realWorld75RupeeThreePowderScenario_bestValue_saveBadge_stockCap_andTargetLock() {
        // 1. Coriander: 50g ₹22 vs 100g ₹29 -> 100g saves ₹15 and is Best Value
        val corTag = EmojiVisualCodec.encodeV2(
            "",
            listOf(
                EmojiVisualCodec.SlotSpec("A", false, "50g", 2000L, 0L, 0L, "Out"),
                EmojiVisualCodec.SlotSpec("B", true, "50g", 2200L, 0L, 0L, "Pack 1"),
                EmojiVisualCodec.SlotSpec("C", true, "100g", 2900L, 0L, 0L, "Pack 2")
            )
        )
        val corItem = fakeItem(223, "Coriander Powder", "kg", 2200L, corTag)
        val corSlots = BuyerSlotPickerMath.visibleShopSlots(corItem, EmojiVisualCodec.decode(corTag))
        val cor100 = corSlots.first { it.key == "C" }
        assertEquals(1500L, cor100.savingsVsRefPaise)
        assertTrue(cor100.isBestPerUnitValue)

        // 2. Turmeric reverse anomaly: 50g ₹14 (₹280/kg) vs 100g ₹33 (₹330/kg) -> 50g is Best Value, 100g has 0 savings!
        val turTag = EmojiVisualCodec.encodeV2(
            "",
            listOf(
                EmojiVisualCodec.SlotSpec("A", true, "50g", 1400L, 0L, 0L, "50g"),
                EmojiVisualCodec.SlotSpec("B", true, "100g", 3300L, 0L, 0L, "100g"),
                EmojiVisualCodec.SlotSpec("C", true, "kg", 24000L, 0L, 0L, "Loose")
            )
        )
        val turItem = fakeItem(220, "Turmeric Powder", "kg", 1400L, turTag)
        val turSlots = BuyerSlotPickerMath.visibleShopSlots(turItem, EmojiVisualCodec.decode(turTag))
        val tur50 = turSlots.first { it.key == "A" }
        val tur100 = turSlots.first { it.key == "B" }
        val turLoose = turSlots.first { it.key == "C" }
        assertEquals(0L, tur100.savingsVsRefPaise)
        assertFalse(tur100.isBestPerUnitValue)
        assertTrue(turLoose.isBestPerUnitValue) // ₹240/kg beats ₹280/kg!
        assertEquals("₹14–₹240 (3)", BuyerSlotPickerMath.cardPriceSummary(turItem, EmojiVisualCodec.decode(turTag)))

        // 3. Budget ₹75 with ₹54 spent (₹21 left) -> Loose Turmeric @ ₹240/kg gives 88g billed at EXACT ₹21.00 (no ₹21.12 drift)
        val rem = BuyerSlotPickerMath.computeRemainingBudgetPaise(budgetPaise = 7500L, currentCartTotalPaise = 5400L, currentItemTotalPaise = 0L)
        assertEquals(2100L, rem)
        val fillTur = BuyerSlotPickerMath.fillRemainingRupeesForSlot(rem, 24000L, "kg", maxStockMilli = 5000L, trackedStock = true)
        assertEquals(88L, fillTur.qtyMilli)
        assertEquals(2100L, fillTur.billedPaise)
        assertEquals(UniversalConverterEngine.BillingLockMode.LOCK_RUPEE, fillTur.lockMode)
        assertFalse(fillTur.wasStockCapped)

        // 4. Loose Chilli ₹30 requested @ ₹320/kg (94g), but jar only has 80g left -> safely capped at 80g (₹25.60)
        val fillChilli = BuyerSlotPickerMath.fillRemainingRupeesForSlot(3000L, 32000L, "kg", maxStockMilli = 80L, trackedStock = true)
        assertEquals(80L, fillChilli.qtyMilli)
        assertEquals(2560L, fillChilli.billedPaise)
        assertTrue(fillChilli.wasStockCapped)
    }

    @Test
    fun nonLinearSameBrandPack_100gRs17Vs1kgRs160_showsSaveRs10AndMixedSummary() {
        val tag = EmojiVisualCodec.encodeV2(
            "",
            listOf(
                EmojiVisualCodec.SlotSpec("A", true, "100g", 1700L, 0L, 0L, "Pack"),
                EmojiVisualCodec.SlotSpec("B", true, "1kg", 16000L, -588L, 0L, "Bulk"),
                EmojiVisualCodec.SlotSpec("C", true, "kg", 20000L, 0L, 0L, "Loose")
            )
        )
        val pt = EmojiVisualCodec.decode(tag)
        val item = fakeItem(220, "Turmeric Powder", "kg", 1700L, tag)
        val slots = BuyerSlotPickerMath.visibleShopSlots(item, pt)
        val bulk1kg = slots.first { it.key == "B" }
        assertEquals(1000L, bulk1kg.savingsVsRefPaise)
        assertTrue(bulk1kg.isBestPerUnitValue)

        // Mixed cart summary separates 1x100g pack + 50g loose cleanly
        val summary = BuyerSlotPickerMath.formatMixedDraftSummary(mapOf("A" to 1000L, "C" to 50L), pt, "kg")
        assertEquals("1×100g + 50g", summary)
    }

    @Test
    fun newBuyerConverterStrings_all23LanguagesPresentWithZeroEnglishLeaks() {
        val en = ConverterStrings.forCode("en")
        assertEquals(23, ConverterStrings.MAP.size)
        for ((code, lbl) in ConverterStrings.MAP) {
            assertTrue("Blank fillRemaining for $code", lbl.fillRemaining.isNotBlank())
            assertTrue("Blank bestValue for $code", lbl.bestValue.isNotBlank())
            assertTrue("Blank budgetCap for $code", lbl.budgetCap.isNotBlank())
            if (code != "en") {
                assertNotEquals("English leak in fillRemaining for $code", en.fillRemaining, lbl.fillRemaining)
                assertNotEquals("English leak in bestValue for $code", en.bestValue, lbl.bestValue)
                assertNotEquals("English leak in budgetCap for $code", en.budgetCap, lbl.budgetCap)
            }
        }
    }
}
