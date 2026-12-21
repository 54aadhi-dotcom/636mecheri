package com.mecheri636.offline

import com.mecheri636.offline.domain.CanonicalMeasure
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.ProductVariantSpec
import com.mecheri636.offline.domain.VariantBillingLock
import com.mecheri636.offline.domain.VariantFilterState
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.domain.VariantSubType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Gate 0 stress test for Variant Matrix v3:
 * Proves 100+ variations on a single product (#220 Turmeric Powder) across 10 synthetic brands,
 * 9 weight tiers (8g sachets -> 10kg bales), multipacks, 4 sub-types, and loose weight
 * with zero character/slot caps and exact math.
 */
class Phase9VariantMatrixMathTest {

    private fun build100PlusTurmericMatrix(): List<ProductVariantSpec> {
        val out = ArrayList<ProductVariantSpec>(110)
        var code = 1

        fun add(
            subType: VariantSubType,
            brand: String,
            style: String,
            mode: VariantPackMode,
            unitMilli: Long,
            packCount: Int,
            pricePaise: Long,
            tracked: Boolean = true,
            stockMilli: Long = 10_000L
        ) {
            out += ProductVariantSpec(
                variantCode = code++,
                productId = 220,
                subType = subType,
                brandName = brand,
                variantStyle = style,
                packMode = mode,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = unitMilli,
                packCount = packCount,
                sellingPricePaise = pricePaise,
                costPricePaise = (pricePaise * 85L) / 100L,
                stockTracked = tracked,
                stockQtyMilli = stockMilli,
                isAvailable = true,
                sortOrder = code
            )
        }

        // 1. Brand01 (10 SKUs: 7 single + 3 multipack/bale)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SACHET_PRICE_POINT, 8L, 1, 500L)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SACHET_PRICE_POINT, 18L, 1, 1000L)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SINGLE_PACK, 50L, 1, 2200L)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 4000L)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SINGLE_PACK, 200L, 1, 7600L)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 18000L, true, 5_000L)
        add(VariantSubType.CULINARY, "Brand01", "Standard", VariantPackMode.SINGLE_PACK, 1000L, 1, 34000L)
        add(VariantSubType.CULINARY, "Brand01", "Multipack", VariantPackMode.MULTIPACK, 50L, 3, 6000L)       // 150g
        add(VariantSubType.CULINARY, "Brand01", "Combo", VariantPackMode.MULTIPACK, 100L, 2, 7400L)          // 200g
        add(VariantSubType.CULINARY, "Brand01", "Bulk Bale", VariantPackMode.WHOLESALE_BALE, 500L, 20, 320_000L, true, 3_000L) // 10kg

        // 2. Brand02 (8 SKUs: includes 5kg bulk)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SACHET_PRICE_POINT, 10L, 1, 500L)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SACHET_PRICE_POINT, 20L, 1, 1000L)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SINGLE_PACK, 50L, 1, 2000L)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 3780L)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SINGLE_PACK, 200L, 1, 7400L)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 17500L)
        add(VariantSubType.CULINARY, "Brand02", "Standard", VariantPackMode.SINGLE_PACK, 1000L, 1, 33500L)
        add(VariantSubType.CULINARY, "Brand02", "Food Service", VariantPackMode.SINGLE_PACK, 5000L, 1, 155_000L)

        // 3. Brand03 (9 SKUs: includes 2 distinct 100g styles + 50gx10 multipack)
        add(VariantSubType.CULINARY, "Brand03", "Standard", VariantPackMode.SACHET_PRICE_POINT, 10L, 1, 500L)
        add(VariantSubType.CULINARY, "Brand03", "Standard", VariantPackMode.SACHET_PRICE_POINT, 20L, 1, 1000L)
        add(VariantSubType.CULINARY, "Brand03", "Box", VariantPackMode.SINGLE_PACK, 50L, 1, 2400L)
        add(VariantSubType.CULINARY, "Brand03", "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 4500L)
        add(VariantSubType.CULINARY, "Brand03", "Golden Yellow", VariantPackMode.SINGLE_PACK, 100L, 1, 4800L)
        add(VariantSubType.CULINARY, "Brand03", "Standard", VariantPackMode.SINGLE_PACK, 200L, 1, 8600L)
        add(VariantSubType.CULINARY, "Brand03", "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 20500L)
        add(VariantSubType.CULINARY, "Brand03", "Standard", VariantPackMode.SINGLE_PACK, 1000L, 1, 39000L)
        add(VariantSubType.CULINARY, "Brand03", "Strip", VariantPackMode.MULTIPACK, 50L, 10, 21000L)         // 500g

        // 4. Brand04 (7 SKUs) & 5. Brand05 (7 SKUs)
        listOf("Brand04", "Brand05").forEach { b ->
            add(VariantSubType.CULINARY, b, "Standard", VariantPackMode.SACHET_PRICE_POINT, 10L, 1, 500L)
            add(VariantSubType.CULINARY, b, "Standard", VariantPackMode.SACHET_PRICE_POINT, 20L, 1, 1000L)
            add(VariantSubType.CULINARY, b, "Grade-A", VariantPackMode.SINGLE_PACK, 50L, 1, 2100L)
            add(VariantSubType.CULINARY, b, "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 4100L)
            add(VariantSubType.CULINARY, b, "Standard", VariantPackMode.SINGLE_PACK, 200L, 1, 7900L)
            add(VariantSubType.CULINARY, b, "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 18800L)
            add(VariantSubType.CULINARY, b, "Combo", VariantPackMode.MULTIPACK, 100L, 2, 7700L)
        }

        // 6. Brand06 (6 SKUs: Rs10..500g + 10kg bale)
        add(VariantSubType.CULINARY, "Brand06", "Standard", VariantPackMode.SACHET_PRICE_POINT, 18L, 1, 1000L)
        add(VariantSubType.CULINARY, "Brand06", "Standard", VariantPackMode.SINGLE_PACK, 50L, 1, 2300L)
        add(VariantSubType.CULINARY, "Brand06", "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 4400L)
        add(VariantSubType.CULINARY, "Brand06", "Standard", VariantPackMode.SINGLE_PACK, 200L, 1, 8400L)
        add(VariantSubType.CULINARY, "Brand06", "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 19500L)
        add(VariantSubType.CULINARY, "Brand06", "Bulk Bale", VariantPackMode.WHOLESALE_BALE, 500L, 20, 350_000L)

        // 7. Brand07 (6 SKUs: unique 250g mid-size + 10kg bale)
        add(VariantSubType.CULINARY, "Brand07", "Standard", VariantPackMode.SINGLE_PACK, 50L, 1, 2400L)
        add(VariantSubType.CULINARY, "Brand07", "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 4700L)
        add(VariantSubType.CULINARY, "Brand07", "Standard", VariantPackMode.SINGLE_PACK, 250L, 1, 10500L)
        add(VariantSubType.CULINARY, "Brand07", "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 20000L)
        add(VariantSubType.CULINARY, "Brand07", "Standard", VariantPackMode.SINGLE_PACK, 1000L, 1, 38500L)
        add(VariantSubType.CULINARY, "Brand07", "Bulk Bale", VariantPackMode.WHOLESALE_BALE, 500L, 20, 360_000L)

        // 8. Brand08 (6 SKUs: 500gx3 = 1.5kg multipack)
        add(VariantSubType.CULINARY, "Brand08", "Standard", VariantPackMode.SINGLE_PACK, 50L, 1, 2500L)
        add(VariantSubType.CULINARY, "Brand08", "Standard", VariantPackMode.SINGLE_PACK, 100L, 1, 4900L)
        add(VariantSubType.CULINARY, "Brand08", "Standard", VariantPackMode.SINGLE_PACK, 200L, 1, 9200L)
        add(VariantSubType.CULINARY, "Brand08", "Standard", VariantPackMode.SINGLE_PACK, 500L, 1, 21500L)
        add(VariantSubType.CULINARY, "Brand08", "Standard", VariantPackMode.SINGLE_PACK, 1000L, 1, 41000L)
        add(VariantSubType.CULINARY, "Brand08", "Value Pack", VariantPackMode.MULTIPACK, 500L, 3, 60000L)     // 1.5kg

        // 9. Brand09 (5 SKUs)
        listOf(50L to 2100L, 100L to 3900L, 200L to 7500L, 500L to 17800L, 1000L to 34500L).forEach { (w, p) ->
            add(VariantSubType.CULINARY, "Brand09", "Standard", VariantPackMode.SINGLE_PACK, w, 1, p)
        }

        // 10. Brand10 (4 SKUs) -> Total Culinary Packaged = exactly 68!
        listOf(50L to 2000L, 100L to 3800L, 200L to 7300L, 500L to 17200L).forEach { (w, p) ->
            add(VariantSubType.CULINARY, "Brand10", "Standard", VariantPackMode.SINGLE_PACK, w, 1, p)
        }

        // Extra Culinary Loose + Mill-Fresh varieties (10 SKUs)
        add(VariantSubType.CULINARY, "Loose Mill", "Erode Finger", VariantPackMode.LOOSE_WEIGHT, 1000L, 1, 28000L, tracked = false, stockMilli = 0L)
        add(VariantSubType.CULINARY, "Loose Mill", "Salem Grade-A", VariantPackMode.LOOSE_WEIGHT, 1000L, 1, 30000L, tracked = true, stockMilli = 15_000L)
        for (i in 1..8) {
            add(VariantSubType.CULINARY, "LocalMill$i", "Fresh", VariantPackMode.SINGLE_PACK, 100L, 1, 3500L + i * 100L)
        }

        // Sub-Type 2: Bath / Cosmetic Wild Turmeric (8 SKUs, non-edible)
        for (i in 1..4) {
            add(VariantSubType.COSMETIC_BATH, "Herbal$i", "Kasturi Wild", VariantPackMode.SINGLE_PACK, 50L, 1, 4500L + i * 200L)
            add(VariantSubType.COSMETIC_BATH, "Herbal$i", "Kasturi Wild", VariantPackMode.SINGLE_PACK, 100L, 1, 8200L + i * 300L)
        }

        // Sub-Type 3: Pooja / Ritual Turmeric (10 SKUs, strictly non-edible!)
        for (i in 1..5) {
            add(VariantSubType.POOJA_NON_EDIBLE, "Pooja$i", "Ritual", VariantPackMode.SACHET_PRICE_POINT, 15L, 1, 500L)
            add(VariantSubType.POOJA_NON_EDIBLE, "Pooja$i", "Ritual", VariantPackMode.SINGLE_PACK, 100L, 1, 1800L + i * 100L)
        }

        // Sub-Type 4: Organic / High-Curcumin Specialty (8 SKUs)
        for (i in 1..4) {
            add(VariantSubType.ORGANIC_SPECIALTY, "OrgFarm$i", "High Curcumin", VariantPackMode.SINGLE_PACK, 100L, 1, 9500L + i * 500L)
            add(VariantSubType.ORGANIC_SPECIALTY, "OrgFarm$i", "High Curcumin", VariantPackMode.SINGLE_PACK, 250L, 1, 22000L + i * 1000L)
        }

        return out
    }

    @Test
    fun hundredPlusVariants_exactNetWeight_normalizedRates_andSubTypeIsolation() {
        val all = build100PlusTurmericMatrix()
        assertTrue("Expected 100+ variations on product #220, got ${all.size}", all.size >= 104)
        assertEquals(all.size, all.map { it.variantCode }.toSet().size)
        assertTrue(all.all { ProductVariantEngine.isValidVariantCode(it.variantCode) })

        // Verify multipack & bale totalNetMilli math
        val mp50x3 = all.first { it.brandName == "Brand01" && it.packMode == VariantPackMode.MULTIPACK && it.packCount == 3 }
        assertEquals(150L, ProductVariantEngine.totalNetMilli(mp50x3))
        assertEquals("50g×3 (150g)", ProductVariantEngine.formatPackSpecLabel(mp50x3))

        val bale10kg = all.first { it.brandName == "Brand01" && it.packMode == VariantPackMode.WHOLESALE_BALE }
        assertEquals(10_000L, ProductVariantEngine.totalNetMilli(bale10kg))
        assertEquals(32_000L, ProductVariantEngine.normalizedPerBasePaise(bale10kg)) // ₹3200 / 10kg = ₹320/kg
        assertEquals("10kg Bale (500g×20)", ProductVariantEngine.formatPackSpecLabel(bale10kg))

        val mp500x3 = all.first { it.brandName == "Brand08" && it.packMode == VariantPackMode.MULTIPACK }
        assertEquals(1_500L, ProductVariantEngine.totalNetMilli(mp500x3))
        assertEquals(40_000L, ProductVariantEngine.normalizedPerBasePaise(mp500x3)) // ₹600 / 1.5kg = ₹400/kg

        // Verify fair Save Rs & Best Value strictly isolated by Sub-Type!
        // Notice Pooja 100g is ₹19 (₹190/kg) — cheaper than Culinary Loose ₹280/kg,
        // but MUST NOT steal "Best Value" inside CULINARY!
        val evaluated = ProductVariantEngine.evaluateComparisons(all)
        val culinaryBest = evaluated.filter { it.variant.subType == VariantSubType.CULINARY && it.isBestValueInGroup }
        assertEquals(1, culinaryBest.size)
        assertEquals("Loose Mill", culinaryBest.first().variant.brandName)
        assertEquals(28_000L, culinaryBest.first().normalizedPerBasePaise)

        val poojaBest = evaluated.filter { it.variant.subType == VariantSubType.POOJA_NON_EDIBLE && it.isBestValueInGroup }
        assertEquals(1, poojaBest.size)
        assertFalse(poojaBest.first().variant.subType.isEdible)
        assertEquals(19_000L, poojaBest.first().normalizedPerBasePaise)

        // Culinary 5kg bulk (₹310/kg) vs 8g ₹5 sachet (₹625/kg) shows genuine positive savings
        val bulk5kgEval = evaluated.first { it.variant.brandName == "Brand02" && it.variant.unitNetMilli == 5000L }
        assertTrue("5kg bulk must show substantial savings vs smallest sachet", bulk5kgEval.savingsVsRefPaise > 100_000L)
    }

    @Test
    fun wholePackGuard_blocksFractionalSealedPacks_andLooseRupeeLockIsExact() {
        val all = build100PlusTurmericMatrix()
        val pack100g = all.first { it.brandName == "Brand02" && it.unitNetMilli == 100L } // ₹37.80/100g
        val looseMill = all.first { it.brandName == "Loose Mill" && !it.stockTracked }      // ₹280/kg untracked

        // 1. Passing 50L (0.05) into sealed 100g pack MUST sanitize to 1 whole pack (1000L = ₹37.80), NEVER ₹1.89!
        val bill = ProductVariantEngine.computeLineBill(pack100g, 50L)
        assertEquals(1000L, bill.sanitizedQtyMilli)
        assertEquals(3780L, bill.lineTotalPaise)
        assertTrue(bill.wasAdjustedToWholePack)
        assertEquals("1×100g", ProductVariantEngine.formatOrderQty(bill.sanitizedQtyMilli, pack100g))

        // 2. Spoken 50g against 100g sealed pack -> 1 whole pack, isExactMatch = false
        val spoken50 = ProductVariantEngine.resolveSpokenWeightToQtyMilli(50L, pack100g)
        assertEquals(1000L, spoken50.qtyMilli)
        assertEquals(100L, spoken50.totalDeliveredNetMilli)
        assertFalse(spoken50.isExactMatch)

        // 3. Spoken 200g against 100g sealed pack -> 2 whole packs, isExactMatch = true
        val spoken200 = ProductVariantEngine.resolveSpokenWeightToQtyMilli(200L, pack100g)
        assertEquals(2000L, spoken200.qtyMilli)
        assertEquals(2L, spoken200.wholePacksCount)
        assertTrue(spoken200.isExactMatch)

        // 4. By-Rupee ₹100 on ₹37.80 sealed 100g pack -> 2 whole packs (₹75.60), never 2.64 packs
        val rsPackBill = ProductVariantEngine.computeLineBill(pack100g, 0L, VariantBillingLock.LOCK_RUPEE, 10_000L)
        assertEquals(2000L, rsPackBill.sanitizedQtyMilli)
        assertEquals(7560L, rsPackBill.lineTotalPaise)

        // 5. By-Rupee ₹21 on Loose Mill ₹280/kg -> exact 75g and exact ₹21.00 (LOCK_RUPEE, zero drift)
        val rsLooseBill = ProductVariantEngine.computeLineBill(looseMill, 0L, VariantBillingLock.LOCK_RUPEE, 2100L)
        assertEquals(75L, rsLooseBill.sanitizedQtyMilli)
        assertEquals(2100L, rsLooseBill.lineTotalPaise)
        assertEquals("75g", ProductVariantEngine.formatOrderQty(rsLooseBill.sanitizedQtyMilli, looseMill))

        // 6. Honest formatter never rounds 50L (0.05) into 0.1
        assertEquals("0.05×100g", ProductVariantEngine.formatOrderQty(50L, pack100g))
    }

    @Test
    fun stockTrackedGuard_baleToPackBreak_and3LevelFilter_workCleanly() {
        val all = build100PlusTurmericMatrix()

        // 1. Untracked loose item MUST stay available after sale deduction
        val untracked = all.first { it.brandName == "Loose Mill" && !it.stockTracked }
        val afterSaleUntracked = ProductVariantEngine.applyStockDelta(untracked, -500L)
        assertTrue(afterSaleUntracked.isAvailable)
        assertEquals(0L, afterSaleUntracked.stockQtyMilli)

        // 2. Bale-to-Pack break: break 1 x Brand01 10kg bale (500g x 20) from 3 bales -> 2 bales, 500g single 5 -> 25 packs!
        val bale = all.first { it.brandName == "Brand01" && it.packMode == VariantPackMode.WHOLESALE_BALE }
        val single500 = all.first { it.brandName == "Brand01" && it.packMode == VariantPackMode.SINGLE_PACK && it.unitNetMilli == 500L }
        val breakRes = ProductVariantEngine.breakBaleToSinglePacks(bale, single500, balesToBreak = 1)
        assertTrue(breakRes.isSuccess)
        val br = breakRes.getOrThrow()
        assertEquals(2_000L, br.updatedBale.stockQtyMilli)
        assertEquals(20, br.singlePacksAdded)
        assertEquals(25_000L, br.updatedSinglePack.stockQtyMilli)
        assertTrue(br.updatedSinglePack.isAvailable)

        // Cross-brand bale break MUST be rejected
        val otherBrand500 = all.first { it.brandName == "Brand02" && it.packMode == VariantPackMode.SINGLE_PACK && it.unitNetMilli == 500L }
        assertTrue(ProductVariantEngine.breakBaleToSinglePacks(bale, otherBrand500, 1).isFailure)

        // 3. 3-Level Matrix Filter: Culinary -> Brand03 -> 100g returns both Standard & Golden Yellow 100g!
        val filtered = ProductVariantEngine.filterVariants(
            all,
            VariantFilterState(
                subType = VariantSubType.CULINARY,
                brandName = "Brand03",
                unitNetMilli = 100L
            )
        )
        assertEquals(2, filtered.items.size)
        assertTrue(filtered.items.any { it.variantStyle == "Standard" })
        assertTrue(filtered.items.any { it.variantStyle == "Golden Yellow" })
        assertEquals(4, filtered.availableSubTypes.size)
    }
}
