package com.mecheri636.offline

import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.data.db.MasterCatalogSeeder
import com.mecheri636.offline.data.db.MultiShopStarterCatalog
import com.mecheri636.offline.domain.UniversalConverterEngine
import com.mecheri636.offline.domain.UniversalConverterEngine.BillingLockMode
import com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8UniversalConverterTest {

    @Test
    fun formulas1And2_rupeesToQtyAndBack_withTargetLockNoDrift() {
        // Turmeric at ₹200/kg (20000p): ₹10 -> 50g, 75g -> ₹15
        assertEquals(50L, UniversalConverterEngine.rupeesToQtyMilli(1000L, 20000L))
        assertEquals(1500L, UniversalConverterEngine.qtyMilliToRupeesPaise(75L, 20000L))

        // Edible Oil at ₹400/L (40000p): ₹50 -> 125ml, 250ml -> ₹100
        assertEquals(125L, UniversalConverterEngine.rupeesToQtyMilli(5000L, 40000L))
        assertEquals(10000L, UniversalConverterEngine.qtyMilliToRupeesPaise(250L, 40000L))

        // Fix 1 (Target-Lock): Turmeric ₹370/kg, buyer asks ₹10 -> 27g, billed exact ₹10.00 (NOT ₹9.99)
        val g = UniversalConverterEngine.rupeesToQtyMilli(1000L, 37000L)
        assertEquals(27L, g)
        assertEquals(999L, UniversalConverterEngine.resolveLinePaise(g, 37000L, BillingLockMode.LOCK_QTY, 1000L))
        assertEquals(1000L, UniversalConverterEngine.resolveLinePaise(g, 37000L, BillingLockMode.LOCK_RUPEE, 1000L))

        // Rural 5g scale snap: 27g snaps cleanly to 25g
        assertEquals(25L, UniversalConverterEngine.rupeesToQtyMilli(1000L, 37000L, snapStepMilli = 5L))
    }

    @Test
    fun formulas3And4_signedPercentBidirectional_discountAndPremium() {
        // Brand A ₹20 vs Brand B ₹17 -> -15% (-1500 bps)
        assertEquals(-1500L, UniversalConverterEngine.priceToSignedBps(2000L, 1700L))
        assertEquals(1700L, UniversalConverterEngine.signedBpsToPricePaise(2000L, -1500L))
        assertEquals("-15%", UniversalConverterEngine.formatBpsAsPct(-1500L))

        // Premium brand: ₹20 vs ₹24 -> +20% (+2000 bps)
        assertEquals(2000L, UniversalConverterEngine.priceToSignedBps(2000L, 2400L))
        assertEquals(2400L, UniversalConverterEngine.signedBpsToPricePaise(2000L, 2000L))
        assertEquals("+20%", UniversalConverterEngine.formatBpsAsPct(2000L))
    }

    @Test
    fun formulas5And6_percentToQtyAndQtyToPercent() {
        // +20% Extra Free on 100g -> 120g
        assertEquals(120L, UniversalConverterEngine.percentDeltaToQtyMilli(100L, 2000L))
        // 25% of 25kg sack -> 6.25kg (6250 milli)
        assertEquals(6250L, UniversalConverterEngine.percentOfTotalQtyMilli(25000L, 2500L))
        // Shrinkflation 100g -> 85g = -15% (-1500 bps)
        assertEquals(-1500L, UniversalConverterEngine.qtyToSignedBps(100L, 85L))
        // Sold 18kg of 25kg sack = 72% (7200 bps)
        assertEquals(7200L, UniversalConverterEngine.qtyPartToBps(18000L, 25000L))
    }

    @Test
    fun formula7_sameBrandNonLinearCrossSizePackComparison_exactBpsNoDrift() {
        // 100g @ ₹17 (₹170/kg) vs 1kg @ ₹160 (₹160/kg) -> Save ₹10 (-5.88%)
        val cmp = UniversalConverterEngine.compareCrossSizePacks(
            refPackPaise = 1700L,
            refPackMilli = 100L,
            targetPackPaise = 16000L,
            targetPackMilli = 1000L
        )
        assertEquals(17000L, cmp.refRatePerBasePaise)
        assertEquals(16000L, cmp.targetRatePerBasePaise)
        assertEquals(17000L, cmp.equivalentAtRefPaise)
        assertEquals(1000L, cmp.savingsPaise)
        assertEquals(-588L, cmp.rateDiffBps)
        assertEquals("-5.88%", UniversalConverterEngine.formatBpsAsPct(cmp.rateDiffBps))
        // Fix 2: Basis-point reverse returns exact ₹160.00 (no 20-paise integer-% drift!)
        assertEquals(16000L, UniversalConverterEngine.signedBpsToPricePaise(17000L, cmp.rateDiffBps))
    }

    @Test
    fun formulas8To12_bulkPurchase_buyXGetY_markupVsMargin_yield_stackedDiscounts() {
        // Formula 8: 26kg rice sack ₹1,430 -> ₹55/kg; 30-egg tray ₹165 -> ₹5.50/egg
        assertEquals(5500L, UniversalConverterEngine.bulkPurchaseToUnitRatePaise(143000L, 26L))
        assertEquals(550L, UniversalConverterEngine.bulkPurchaseToUnitRatePaise(16500L, 30L))

        // Formula 9: Buy 3 Get 1 Free on ₹40 soap -> ₹30/each, 25% off (2500 bps)
        assertEquals(3000L, UniversalConverterEngine.buyXGetYFreeEffectiveUnitPaise(4000L, 3L, 1L))
        assertEquals(2500L, UniversalConverterEngine.buyXGetYFreeDiscountBps(3L, 1L))

        // Formula 10: Cost ₹80, Sell ₹100 -> +25% Markup, 20% Margin, ₹20 Profit
        assertEquals(2000L, UniversalConverterEngine.profitPaise(8000L, 10000L))
        assertEquals(2500L, UniversalConverterEngine.costSellToMarkupBps(8000L, 10000L))
        assertEquals(2000L, UniversalConverterEngine.costSellToMarginBps(8000L, 10000L))
        assertEquals(10000L, UniversalConverterEngine.costMarkupBpsToSellPaise(8000L, 2500L))
        assertEquals(10000L, UniversalConverterEngine.costMarginBpsToSellPaise(8000L, 2000L))
        // Fix 3: Margin = 100% never crashes (clamped safely to 99%)
        assertEquals(800000L, UniversalConverterEngine.costMarginBpsToSellPaise(8000L, 10000L))

        // Formula 11: Yield 70% on ₹200/kg raw -> ₹285.71/kg
        assertEquals(28571L, UniversalConverterEngine.yieldAdjustedRatePaise(20000L, 7000L))

        // Formula 12: Stacked 10% + 5% off ₹100 -> ₹85.50 (14.5%, NOT 15%)
        assertEquals(8550L, UniversalConverterEngine.stackedDiscountsPricePaise(10000L, listOf(1000L, 500L)))
        // 20L Water Can ₹35 + ₹150 deposit = ₹185
        assertEquals(18500L, UniversalConverterEngine.totalWithFixedAddonPaise(1000L, 3500L, 15000L))
    }

    @Test
    fun formulas13To17_units_density_gst_tare_weightedAvg_breakEven_cashRounding() {
        // Formula 13: Pack units, Oil density (0.91), Milk density (1.03), Reverse GST
        assertEquals(100L, UniversalConverterEngine.packUnitToMilli("100g"))
        assertEquals(26000L, UniversalConverterEngine.packUnitToMilli("26kg"))
        assertEquals(500L, UniversalConverterEngine.packUnitToMilli("500ml"))
        assertEquals(910L, UniversalConverterEngine.mlToGrams(1000L, UniversalConverterEngine.DENSITY_OIL_GHEE_G_PER_L))
        assertEquals(1030L, UniversalConverterEngine.mlToGrams(1000L, UniversalConverterEngine.DENSITY_MILK_G_PER_L))
        val gst = UniversalConverterEngine.extractBaseFromGstInclusive(10500L, 500L)
        assertEquals(10000L, gst.basePaise)
        assertEquals(500L, gst.taxPaise)

        // Formula 14: Tare weight 1240g gross - 240g vessel = 1000g net
        assertEquals(1000L, UniversalConverterEngine.netWeightAfterTareMilli(1240L, 240L))

        // Formula 15: Weighted Avg Cost: 5kg @ ₹50 + 25kg @ ₹56 = ₹55/kg
        assertEquals(5500L, UniversalConverterEngine.weightedAverageCostPaise(5000L, 5000L, 25000L, 5600L))

        // Formula 16: Break-Even Floor: ₹15 cost + ₹1 pack = ₹16 floor
        val floor = UniversalConverterEngine.breakEvenFloorPaise(1500L, 10000L, 100L)
        assertEquals(1600L, floor)
        assertTrue(UniversalConverterEngine.isBelowBreakEven(1500L, floor))
        assertFalse(UniversalConverterEngine.isBelowBreakEven(1700L, floor))

        // Formula 17: Rural Cash Rounding ₹47.35 -> ₹47 (-35p), ₹47.50 -> ₹48 (+50p)
        val r1 = UniversalConverterEngine.roundCashRupee(4735L)
        assertEquals(4700L, r1.cashPaise)
        assertEquals(-35L, r1.roundOffDeltaPaise)
        val r2 = UniversalConverterEngine.roundCashRupee(4750L)
        assertEquals(4800L, r2.cashPaise)
        assertEquals(50L, r2.roundOffDeltaPaise)
    }

    @Test
    fun unlockedCatalogUnits_turmericOilGheeSupportFlexibleLooseAndFineGrams() {
        val starters = MultiShopStarterCatalog.allProducts().associateBy { it.productId }
        val turmeric = starters.getValue(220)
        assertEquals("kg", turmeric.defaultUnit)
        assertEquals(CatalogMetadataV3.STEP_FINE_GRAMS, turmeric.unitStepMode)
        assertTrue(TamilNaduUnitEngine.isFractionalUnit(turmeric.defaultUnit))
        assertTrue(TamilNaduUnitEngine.coinPresetsFor(turmeric.defaultUnit, turmeric.categoryCode, turmeric.unitStepMode).contains(5))

        val coconutOil = starters.getValue(230)
        assertEquals("L", coconutOil.defaultUnit)
        assertEquals(CatalogMetadataV3.STEP_LIQUID_ML, coconutOil.unitStepMode)

        val ghee = starters.getValue(808)
        assertEquals("L", ghee.defaultUnit)

        val dates = MasterCatalogSeeder.allFixedProducts().first { it.productId == 156 }
        assertEquals("kg", dates.defaultUnit)
    }
}
