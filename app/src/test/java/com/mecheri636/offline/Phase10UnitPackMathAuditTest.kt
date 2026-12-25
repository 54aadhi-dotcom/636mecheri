package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine
import com.mecheri636.offline.ui.catalog.TnUnitKind
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase10UnitPackMathAuditTest {

    @Test
    fun fixedPackPriorityBeatsFineGramAndLiquidStepModes() {
        assertEquals(
            TnUnitKind.PACK_FIXED,
            TamilNaduUnitEngine.kindFor("5g", "GROC_SPICE", CatalogMetadataV3.STEP_FINE_GRAMS)
        )
        assertEquals(
            1000L,
            TamilNaduUnitEngine.stepMilliFor("5g", "GROC_SPICE", CatalogMetadataV3.STEP_FINE_GRAMS)
        )
        assertEquals(
            TnUnitKind.PACK_FIXED,
            TamilNaduUnitEngine.kindFor("50ml", "DAIRY", CatalogMetadataV3.STEP_LIQUID_ML)
        )
        assertEquals(
            1000L,
            TamilNaduUnitEngine.stepMilliFor("50ml", "DAIRY", CatalogMetadataV3.STEP_LIQUID_ML)
        )
    }

    @Test
    fun wholePackGuardPreventsFractionalSealedPacks() {
        assertEquals(1000L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(20L, "5g"))
        assertEquals(1000L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(500L, "5g"))
        assertEquals(4000L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(4000L, "5g"))
        assertEquals(1000L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(500L, "pc"))
        assertEquals(500L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(500L, "pc", "", CatalogMetadataV3.STEP_HALF_ALLOWED_PC))
        assertEquals(20L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(20L, "kg"))
        assertEquals(100L, TamilNaduUnitEngine.sanitizeQtyMilliForUnit(100L, "L"))
    }

    @Test
    fun convertQtyAcrossUnitsFixes20gTo5gAnd100mlTo50ml() {
        // 20g loose -> 4 x 5g packs (4000L)
        assertEquals(4000L, TamilNaduUnitEngine.convertQtyAcrossUnits(20L, "kg", "5g"))
        // 100ml loose -> 2 x 50ml packs (2000L)
        assertEquals(2000L, TamilNaduUnitEngine.convertQtyAcrossUnits(100L, "L", "50ml"))
        // 2 x 100g packs (200g) -> 4 x 50g packs (4000L)
        assertEquals(4000L, TamilNaduUnitEngine.convertQtyAcrossUnits(2000L, "100g", "50g"))
        // 2 x 50g packs -> 100g loose (100L)
        assertEquals(100L, TamilNaduUnitEngine.convertQtyAcrossUnits(2000L, "50g", "kg"))
        // Unrelated unit families (kg -> pc) safely reset to 1 pc (1000L)
        assertEquals(1000L, TamilNaduUnitEngine.convertQtyAcrossUnits(250L, "kg", "pc"))
    }

    @Test
    fun multiTierTotalNeverChargesFractionalPackPaise() {
        val tag = EmojiVisualCodec.encodeV2(
            variety = "",
            slots = listOf(
                EmojiVisualCodec.SlotSpec(
                    key = "A",
                    isAvail = true,
                    packUnit = "5g",
                    directPaise = 1000L
                )
            )
        )
        val pt = EmojiVisualCodec.decode(tag, 0L)
        // 4 x 5g at Rs.10/5g = Rs.40.00 (4000p)
        assertEquals(
            4000L,
            BuyerMultiTierCartStore.computeMultiTierTotalPaise(1000L, pt, mapOf("A" to 4000L), 0L, 0L)
        )
        // Legacy corrupted 20L in a 5g slot must guard to 1 pack (Rs.10.00), NEVER Rs.0.20 (20p)
        assertEquals(
            1000L,
            BuyerMultiTierCartStore.computeMultiTierTotalPaise(1000L, pt, mapOf("A" to 20L), 0L, 0L)
        )
    }

    @Test
    fun rupeesToTierMilliQtyNeverReturnsFractionalSealedPack() {
        val tag = EmojiVisualCodec.encodeV2(
            variety = "",
            slots = listOf(
                EmojiVisualCodec.SlotSpec(key = "A", isAvail = true, packUnit = "5g", directPaise = 1000L),
                EmojiVisualCodec.SlotSpec(key = "B", isAvail = true, packUnit = "kg", directPaise = 10000L)
            )
        )
        val pt = EmojiVisualCodec.decode(tag, 0L)
        // Rs.5 cannot buy half a Rs.10/5g packet -> 0L
        assertEquals(0L, BuyerMultiTierCartStore.rupeesToTierMilliQty(500L, 1000L, pt, "A", 0L, 0L, "kg"))
        // Rs.25 buys 2 whole Rs.10/5g packets -> 2000L (never 2500L)
        assertEquals(2000L, BuyerMultiTierCartStore.rupeesToTierMilliQty(2500L, 1000L, pt, "A", 0L, 0L, "kg"))
        // Rs.40 buys 4 whole packets -> 4000L
        assertEquals(4000L, BuyerMultiTierCartStore.rupeesToTierMilliQty(4000L, 1000L, pt, "A", 0L, 0L, "kg"))
        // Loose kg slot B at Rs.100/kg for Rs.25 still returns exact 250g (250L)
        assertEquals(250L, BuyerMultiTierCartStore.rupeesToTierMilliQty(2500L, 1000L, pt, "B", 0L, 0L, "kg"))
    }
}
