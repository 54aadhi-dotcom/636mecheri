package com.mecheri636.offline

import com.mecheri636.offline.data.db.SellerProductVariantEntity
import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.domain.CanonicalMeasure
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.ProductVariantSpec
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.domain.VariantSubType
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase9VariantDbAndStockTest {

    @Test
    fun legacyVarietyTagMigration_preservesAllSlotsPricesAndStockLosslessly() {
        val vTag = EmojiVisualCodec.encodeV2(
            variety = "Erode",
            slots = listOf(
                EmojiVisualCodec.SlotSpec(key = "A", isAvail = true, packUnit = "100g", directPaise = 3780L, signedBps = 0L, stockMilli = 8000L, label = "BrandA"),
                EmojiVisualCodec.SlotSpec(key = "B", isAvail = true, packUnit = "500g", directPaise = 17500L, signedBps = 0L, stockMilli = 4000L, label = "BrandB"),
                EmojiVisualCodec.SlotSpec(key = "E", isAvail = true, packUnit = "kg", directPaise = 28000L, signedBps = 0L, stockMilli = 12000L, label = "Loose")
            ),
            tracked = true
        )
        val legacyItem = SellerShopItemEntity(
            productId = 220,
            isEnabled = true,
            pricePaise = 3780L,
            qualityGrade = "A",
            stockStatus = 1,
            stockQtyMilli = 24_000L,
            lowStockMilli = 2000L,
            costPricePaise = 3000L,
            orderCount = 5,
            updatedAt = 1000L,
            varietyTag = vTag
        )

        val migrated = VariantMigrationAndStockHelper.migrateLegacyItemToVariants(legacyItem, "kg", 2000L, VariantSubType.CULINARY)
        assertEquals(3, migrated.size)

        assertEquals(1, migrated[0].variantCode)
        assertEquals("BrandA", migrated[0].brandName)
        assertEquals(100L, migrated[0].unitNetMilli)
        assertEquals(3780L, migrated[0].sellingPricePaise)
        assertEquals(8000L, migrated[0].stockQtyMilli)
        assertTrue(migrated[0].stockTracked)

        assertEquals(2, migrated[1].variantCode)
        assertEquals("BrandB", migrated[1].brandName)
        assertEquals(500L, migrated[1].unitNetMilli)
        assertEquals(17500L, migrated[1].sellingPricePaise)

        assertEquals(3, migrated[2].variantCode)
        assertEquals(VariantPackMode.LOOSE_WEIGHT.code, migrated[2].packModeCode)
        assertEquals(28000L, migrated[2].sellingPricePaise)
        assertEquals(12000L, migrated[2].stockQtyMilli)
    }

    @Test
    fun hundredTwentyVariants_singleStockDeduction_voidRestore_andUntrackedSafety() {
        val now = 1_700_000_000L
        val rows = (1..120).map { code ->
            val spec = ProductVariantSpec(
                variantCode = code,
                productId = 220,
                subType = if (code <= 100) VariantSubType.CULINARY else VariantSubType.POOJA_NON_EDIBLE,
                brandName = "Brand${(code % 15) + 1}",
                variantStyle = if (code % 3 == 0) "Golden" else "Standard",
                packMode = if (code == 120) VariantPackMode.LOOSE_WEIGHT else VariantPackMode.SINGLE_PACK,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = if (code == 120) 1000L else listOf(10L, 50L, 100L, 200L, 500L, 1000L)[code % 6],
                packCount = 1,
                sellingPricePaise = 2000L + code * 100L,
                costPricePaise = 1500L + code * 80L,
                stockTracked = code != 120,
                stockQtyMilli = if (code == 120) 0L else 5_000L,
                isAvailable = true,
                sortOrder = code
            )
            VariantMigrationAndStockHelper.toSellerEntity(spec, now)
        }
        assertEquals(120, rows.size)

        // Deduct 2 packs strictly from variant #47 -> ONLY #47 drops 5 -> 3
        val target47 = rows[46]
        val afterSale47 = VariantMigrationAndStockHelper.applyVariantDelta(target47, -2000L, now + 10L)
        assertEquals(3_000L, afterSale47.stockQtyMilli)
        assertTrue(afterSale47.isAvailable)

        // Void restores exact 2 packs -> #47 returns to 5
        val afterVoid47 = VariantMigrationAndStockHelper.applyVariantDelta(afterSale47, 2000L, now + 20L)
        assertEquals(5_000L, afterVoid47.stockQtyMilli)

        // Untracked loose variant #120 stays available after sale
        val untracked120 = rows[119]
        val afterUntrackedSale = VariantMigrationAndStockHelper.applyVariantDelta(untracked120, -750L, now + 30L)
        assertFalse(afterUntrackedSale.stockTracked)
        assertTrue(afterUntrackedSale.isAvailable)
        assertEquals(0L, afterUntrackedSale.stockQtyMilli)

        // Buyer entity round-trip preserves exact fields for variant #115 (> 100)
        val buyer115 = VariantMigrationAndStockHelper.toBuyerEntity("SHP1", VariantMigrationAndStockHelper.toSpec(rows[114]), now)
        val spec115 = VariantMigrationAndStockHelper.toSpec(buyer115)
        assertEquals(115, spec115.variantCode)
        assertEquals(VariantSubType.POOJA_NON_EDIBLE, spec115.subType)
        assertEquals(rows[114].sellingPricePaise, spec115.sellingPricePaise)

        // Snapshot & explicit variantCode extraction
        assertEquals(47, VariantMigrationAndStockHelper.extractVariantCode("Turmeric [V:47]", 0))
        assertEquals(99, VariantMigrationAndStockHelper.extractVariantCode("Turmeric [V:47]", 99))
        assertEquals(0, VariantMigrationAndStockHelper.extractVariantCode("Tomato [T:B]", 0))
    }

    @Test
    fun atomicBaleEntityBreak_andParentRollup_behaveCorrectly() {
        val now = 1_700_000_000L
        val baleEntity = SellerProductVariantEntity(
            variantId = 10L,
            productId = 220,
            variantCode = 10,
            subTypeCode = VariantSubType.CULINARY.code,
            brandName = "Brand01",
            variantStyle = "Bulk Bale",
            packModeCode = VariantPackMode.WHOLESALE_BALE.code,
            measureCode = CanonicalMeasure.WEIGHT.code,
            unitNetMilli = 500L,
            packCount = 20,
            displayLabel = "10kg Bale (500g×20)",
            sellingPricePaise = 320_000L,
            costPricePaise = 280_000L,
            stockTracked = true,
            stockQtyMilli = 2_000L,
            isAvailable = true,
            sortOrder = 10,
            updatedAt = now
        )
        val single500Entity = SellerProductVariantEntity(
            variantId = 6L,
            productId = 220,
            variantCode = 6,
            subTypeCode = VariantSubType.CULINARY.code,
            brandName = "Brand01",
            variantStyle = "Standard",
            packModeCode = VariantPackMode.SINGLE_PACK.code,
            measureCode = CanonicalMeasure.WEIGHT.code,
            unitNetMilli = 500L,
            packCount = 1,
            displayLabel = "500g",
            sellingPricePaise = 18_000L,
            costPricePaise = 15_000L,
            stockTracked = true,
            stockQtyMilli = 3_000L,
            isAvailable = true,
            sortOrder = 6,
            updatedAt = now
        )

        val broken = VariantMigrationAndStockHelper.breakBaleEntities(baleEntity, single500Entity, 1, now + 5L).getOrThrow()
        assertEquals(1_000L, broken.updatedBale.stockQtyMilli)
        assertEquals(20, broken.singlePacksAdded)
        assertEquals(23_000L, broken.updatedSinglePack.stockQtyMilli)

        val rollup = VariantMigrationAndStockHelper.computeParentRollup(
            listOf(broken.updatedBale, broken.updatedSinglePack),
            lowStockMilli = 2_000L
        )
        assertEquals(18_000L, rollup.minLivePricePaise)
        assertEquals(24_000L, rollup.totalTrackedStockMilli)
        assertEquals(1, rollup.stockStatus)
    }
}
