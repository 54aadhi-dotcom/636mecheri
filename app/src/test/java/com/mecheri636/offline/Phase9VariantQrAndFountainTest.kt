package com.mecheri636.offline

import com.mecheri636.offline.data.db.MasterProductEntity
import com.mecheri636.offline.domain.CanonicalMeasure
import com.mecheri636.offline.domain.LineStatus
import com.mecheri636.offline.domain.ProductVariantSpec
import com.mecheri636.offline.domain.VariantBillingLock
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.domain.VariantPackingEngine
import com.mecheri636.offline.domain.VariantSubType
import com.mecheri636.offline.qr.BinaryQrCodec
import com.mecheri636.offline.qr.LtFountainAssembler
import com.mecheri636.offline.qr.LtFountainQrCodec
import com.mecheri636.offline.qr.MultiFrameQrAssembler
import com.mecheri636.offline.qr.VariantMatrixQrCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase9VariantQrAndFountainTest {

    private fun build104TurmericVariants(): List<ProductVariantSpec> {
        val out = ArrayList<ProductVariantSpec>(104)
        var code = 1
        val brands = (1..10).map { "Brand%02d".format(it) }
        val sizes = listOf(10L, 20L, 50L, 100L, 200L, 500L, 1000L)

        // 70 Culinary single & sachet variants across 10 brands
        for (b in brands) {
            for (sz in sizes) {
                val mode = if (sz <= 20L) VariantPackMode.SACHET_PRICE_POINT else VariantPackMode.SINGLE_PACK
                out += ProductVariantSpec(
                    variantCode = code++,
                    productId = 220,
                    subType = VariantSubType.CULINARY,
                    brandName = b,
                    variantStyle = if (sz == 100L && b == "Brand03") "Golden Yellow" else "Standard",
                    packMode = mode,
                    measure = CanonicalMeasure.WEIGHT,
                    unitNetMilli = sz,
                    packCount = 1,
                    sellingPricePaise = if (sz == 10L) 500L else if (sz == 20L) 1000L else sz * 38L,
                    stockTracked = true,
                    stockQtyMilli = 10_000L,
                    isAvailable = true,
                    sortOrder = code
                )
            }
        }
        // 10 Multipacks & 10kg Wholesale Bales
        for (i in 0 until 5) {
            out += ProductVariantSpec(
                variantCode = code++,
                productId = 220,
                subType = VariantSubType.CULINARY,
                brandName = brands[i],
                variantStyle = "Combo",
                packMode = VariantPackMode.MULTIPACK,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = 50L,
                packCount = 3,
                sellingPricePaise = 6000L,
                stockTracked = true,
                stockQtyMilli = 5_000L,
                isAvailable = true,
                sortOrder = code
            )
            out += ProductVariantSpec(
                variantCode = code++,
                productId = 220,
                subType = VariantSubType.CULINARY,
                brandName = brands[i],
                variantStyle = "Wholesale",
                packMode = VariantPackMode.WHOLESALE_BALE,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = 500L,
                packCount = 20,
                sellingPricePaise = 320_000L,
                stockTracked = true,
                stockQtyMilli = 3_000L,
                isAvailable = true,
                sortOrder = code
            )
        }
        // 2 Loose Mill variants (1 untracked, 1 tracked)
        out += ProductVariantSpec(
            variantCode = code++,
            productId = 220,
            subType = VariantSubType.CULINARY,
            brandName = "Loose Mill",
            variantStyle = "Erode",
            packMode = VariantPackMode.LOOSE_WEIGHT,
            measure = CanonicalMeasure.WEIGHT,
            unitNetMilli = 1000L,
            packCount = 1,
            sellingPricePaise = 28_000L,
            stockTracked = false,
            stockQtyMilli = 0L,
            isAvailable = true,
            sortOrder = code
        )
        out += ProductVariantSpec(
            variantCode = code++,
            productId = 220,
            subType = VariantSubType.CULINARY,
            brandName = "Loose Mill",
            variantStyle = "Salem",
            packMode = VariantPackMode.LOOSE_WEIGHT,
            measure = CanonicalMeasure.WEIGHT,
            unitNetMilli = 1000L,
            packCount = 1,
            sellingPricePaise = 30_000L,
            stockTracked = true,
            stockQtyMilli = 20_000L,
            isAvailable = true,
            sortOrder = code
        )
        // 22 Pooja / Bath / Organic variants -> total 104!
        for (i in 1..10) {
            out += ProductVariantSpec(
                variantCode = code++,
                productId = 220,
                subType = VariantSubType.POOJA_NON_EDIBLE,
                brandName = "Pooja$i",
                variantStyle = "Ritual",
                packMode = VariantPackMode.SINGLE_PACK,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = 100L,
                packCount = 1,
                sellingPricePaise = 2000L,
                stockTracked = true,
                stockQtyMilli = 8_000L,
                isAvailable = true,
                sortOrder = code
            )
        }
        for (i in 1..6) {
            out += ProductVariantSpec(
                variantCode = code++,
                productId = 220,
                subType = VariantSubType.COSMETIC_BATH,
                brandName = "Herbal$i",
                variantStyle = "Kasturi",
                packMode = VariantPackMode.SINGLE_PACK,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = 50L,
                packCount = 1,
                sellingPricePaise = 4500L,
                stockTracked = true,
                stockQtyMilli = 4_000L,
                isAvailable = true,
                sortOrder = code
            )
        }
        for (i in 1..6) {
            out += ProductVariantSpec(
                variantCode = code++,
                productId = 220,
                subType = VariantSubType.ORGANIC_SPECIALTY,
                brandName = "OrgFarm$i",
                variantStyle = "High Curcumin",
                packMode = VariantPackMode.SINGLE_PACK,
                measure = CanonicalMeasure.WEIGHT,
                unitNetMilli = 250L,
                packCount = 1,
                sellingPricePaise = 22_000L,
                stockTracked = true,
                stockQtyMilli = 6_000L,
                isAvailable = true,
                sortOrder = code
            )
        }
        return out
    }

    @Test
    fun shopBoardS2_roundTrips104VariantsCompactly_andCategorySplitWorks() {
        val variants = build104TurmericVariants()
        assertEquals(104, variants.size)

        val board = VariantMatrixQrCodec.ShopBoardS2Payload(
            catalogVersion = 12,
            shopId = "MCH6361",
            shopName = "Mecheri Kirana Mart",
            epochMinutes = 29_500_000L,
            variants = variants,
            boardValidUntil = 29_501_440L,
            upiVpa = "mecheri@okaxis",
            shopMobile = "9876543210",
            shopArea = "Mecheri Bus Stand",
            langCode = "ta"
        )

        val frames = VariantMatrixQrCodec.encodeShopS2(board)
        assertTrue("104 brand-dictionary variants should fit in <= 2 frames, got ${frames.size}", frames.size <= 2)

        val assembled = if (frames.size == 1) {
            frames.first()
        } else {
            val asm = MultiFrameQrAssembler()
            var full: String? = null
            for (f in frames) {
                val res = asm.feed(f)
                if (res is MultiFrameQrAssembler.Result.Complete) full = res.fullPayload
            }
            full!!
        }

        val decoded = VariantMatrixQrCodec.decodeShopS2(assembled)
        assertEquals("MCH6361", decoded.shopId)
        assertEquals(104, decoded.variants.size)
        assertEquals("Golden Yellow", decoded.variants.first { it.brandName == "Brand03" && it.unitNetMilli == 100L }.variantStyle)
        val bale = decoded.variants.first { it.packMode == VariantPackMode.WHOLESALE_BALE }
        assertEquals(20, bale.packCount)
        assertEquals(500L, bale.unitNetMilli)
        assertEquals(320_000L, bale.sellingPricePaise)
        val pooja = decoded.variants.first { it.subType == VariantSubType.POOJA_NON_EDIBLE }
        assertFalse(pooja.subType.isEdible)

        // Category-Split Wall Posters
        val multiCatVariants = variants.take(20) + listOf(
            ProductVariantSpec(1, 1, VariantSubType.STANDARD, "", "Naatu", VariantPackMode.LOOSE_WEIGHT, CanonicalMeasure.WEIGHT, 1000L, 1, 4000L),
            ProductVariantSpec(1, 227, VariantSubType.CULINARY, "MillOil", "ColdPressed", VariantPackMode.SINGLE_PACK, CanonicalMeasure.VOLUME, 1000L, 1, 24_000L)
        )
        val splitMap = VariantMatrixQrCodec.encodeCategorySplitBoardsS2(
            board.copy(variants = multiCatVariants),
            mapOf(220 to "GROC_SPICE", 1 to "VEG", 227 to "GROC_OIL")
        )
        assertEquals(setOf("GROC_SPICE", "VEG", "GROC_OIL"), splitMap.keys)
        assertEquals(1, splitMap.getValue("VEG").size)
        assertEquals(1, splitMap.getValue("GROC_OIL").size)
        assertEquals("GROC_OIL", VariantMatrixQrCodec.decodeShopS2(splitMap.getValue("GROC_OIL").first()).categoryScope)
    }

    @Test
    fun dailyDeltaS2D_syncs10000VariationsAnd30RateChangesInOneStaticQr() {
        val totalSkus = 10_000
        val availBits = BooleanArray(totalSkus) { true }
        // Mark 80 realistic daily out-of-stock items
        for (i in 0 until 80) {
            availBits[i * 120 + 7] = false
        }
        val overrides = (1..30).map { i ->
            VariantMatrixQrCodec.DailyDeltaOverride(
                productId = 100 + i,
                variantCode = (i % 12) + 1,
                isAvailable = true,
                stockTracked = true,
                newSellingPricePaise = 3500L + i * 150L,
                newStockQtyMilli = 5000L
            )
        }
        val delta = VariantMatrixQrCodec.ShopDailyDeltaS2DPayload(
            shopId = "MCH6361",
            baseCatalogVersion = 12,
            newCatalogVersion = 13,
            epochMinutes = 29_500_120L,
            availabilityBits = availBits,
            overrides = overrides
        )

        val frames = VariantMatrixQrCodec.encodeDailyDeltaS2D(delta)
        assertEquals("10,000-SKU bitmask + 30 rate overrides MUST fit in 1 static QR frame!", 1, frames.size)
        assertTrue(frames.first().length <= BinaryQrCodec.MAX_SINGLE_QR_CHARS)

        val decoded = VariantMatrixQrCodec.decodeDailyDeltaS2D(frames.first())
        assertEquals(10_000, decoded.availabilityBits.size)
        assertFalse(decoded.availabilityBits[7])
        assertFalse(decoded.availabilityBits[127])
        assertTrue(decoded.availabilityBits[8])
        assertEquals(30, decoded.overrides.size)
        assertEquals(3650L, decoded.overrides.first().newSellingPricePaise)
    }

    @Test
    fun buyerCartB2_andVariantPackingEngine_handleVariant104_bale_looseLockRupee_andUntracked() {
        val variants = build104TurmericVariants()
        val now = 1_700_000_000L
        val sellerEntities = variants.associate { spec ->
            (spec.productId to spec.variantCode) to VariantMigrationAndStockHelper.toSellerEntity(spec, now)
        }
        val looseUntracked = variants.first { it.packMode == VariantPackMode.LOOSE_WEIGHT && !it.stockTracked }
        val bale = variants.first { it.packMode == VariantPackMode.WHOLESALE_BALE }
        val pooja = variants.first { it.subType == VariantSubType.POOJA_NON_EDIBLE }
        val last104 = variants.last()
        assertEquals(104, last104.variantCode)

        val cart = VariantMatrixQrCodec.BuyerCartB2Payload(
            shopId = "MCH6361",
            buyerAlias = "Aadhi",
            epochMinutes = 29_500_200L,
            items = listOf(
                VariantMatrixQrCodec.CartLineB2(220, last104.variantCode, 2000L), // 2x Organic 250g (#104)
                VariantMatrixQrCodec.CartLineB2(220, bale.variantCode, 1000L),    // 1x 10kg Bale
                VariantMatrixQrCodec.CartLineB2(220, looseUntracked.variantCode, 75L, VariantBillingLock.LOCK_RUPEE, 2100L), // Exact ₹21 loose
                VariantMatrixQrCodec.CartLineB2(220, pooja.variantCode, 1000L)    // 1x Pooja Non-Edible
            ),
            cartNonce = "B2N1",
            buyerMobile = "9876543210",
            buyerArea = "Mecheri",
            langCode = "ta"
        )

        val frames = VariantMatrixQrCodec.encodeCartB2(cart, includeIdentity = true)
        assertEquals(1, frames.size)
        val decodedCart = VariantMatrixQrCodec.decodeCartB2(frames.first())
        assertEquals(4, decodedCart.items.size)
        assertEquals(104, decodedCart.items.last().variantCode)

        val master = MasterProductEntity(220, "GROC_SPICE", "Spices", "மசாலா", "Turmeric Powder", "மஞ்சள் தூள்", "kg", "ic_shop_018", 1)
        val summary = VariantPackingEngine.buildVariantPackingChecklist(
            myShopId = "MCH6361",
            cart = decodedCart,
            masterMap = mapOf(220 to master),
            sellerVariantsByKey = sellerEntities
        )

        assertFalse(summary.isWrongShop)
        assertEquals(4, summary.lines.size)
        assertEquals(0, summary.unavailableCount)
        assertTrue(summary.hasNonEdibleItems)

        val looseLine = summary.lines.first { it.variantCode == looseUntracked.variantCode }
        assertEquals(LineStatus.OK, looseLine.status)
        assertFalse(looseLine.stockTracked)
        assertEquals(2100L, looseLine.lineTotalPaise)

        val line104 = summary.lines.first { it.variantCode == 104 }
        assertEquals(44_000L, line104.lineTotalPaise)
        assertEquals(104, VariantMigrationAndStockHelper.extractVariantCode(line104.snapshotLabel, 0))
    }

    @Test
    fun ltFountainQr_recoversLargeCatalogEvenWith40PercentDroppedFramesOutOfOrder() {
        // Build a large 350-variant catalog (~3.2 KB compressed) to stress LT-Fountain animated streaming
        val bigVariants = ArrayList<ProductVariantSpec>(350)
        var code = 1
        for (pid in 1..35) {
            for (v in 1..10) {
                bigVariants += ProductVariantSpec(
                    variantCode = v,
                    productId = pid * 10,
                    subType = if (v == 10) VariantSubType.ORGANIC_SPECIALTY else VariantSubType.CULINARY,
                    brandName = "ShopBrand${(v % 6) + 1}",
                    variantStyle = "PackStyle$v",
                    packMode = VariantPackMode.SINGLE_PACK,
                    measure = CanonicalMeasure.WEIGHT,
                    unitNetMilli = (v * 50).toLong(),
                    packCount = 1,
                    sellingPricePaise = (1500 + pid * 100 + v * 250).toLong(),
                    stockTracked = true,
                    stockQtyMilli = (v * 1000).toLong(),
                    isAvailable = true,
                    sortOrder = code++
                )
            }
        }
        val board = VariantMatrixQrCodec.ShopBoardS2Payload(
            catalogVersion = 25,
            shopId = "MCH9999",
            shopName = "Mega Village Mart",
            epochMinutes = 29_500_300L,
            variants = bigVariants
        )

        val droplets = VariantMatrixQrCodec.encodeShopS2Fountain(
            board = board,
            blockSizeBytes = 120,
            explicitDropletCount = 60
        )
        assertTrue("Expected >= 25 fountain droplets, got ${droplets.size}", droplets.size >= 25)

        // Simulate shaky camera: drop ~40% of frames and feed remaining frames in reverse/shuffled order!
        val received = droplets.filterIndexed { idx, _ -> idx % 5 != 1 && idx % 5 != 3 }.reversed()
        val asm = LtFountainAssembler()
        var recoveredBytes: ByteArray? = null
        for (frame in received) {
            val res = asm.feed(frame)
            if (res is LtFountainAssembler.Result.Complete) {
                recoveredBytes = res.payload
                break
            }
        }
        assertTrue("LT-Fountain must recover 100% despite 40% dropped frames", recoveredBytes != null)

        val decodedBoard = VariantMatrixQrCodec.decodeShopS2FromFountainPacket(recoveredBytes!!)
        assertEquals(350, decodedBoard.variants.size)
        assertEquals("Mega Village Mart", decodedBoard.shopName)

        // Also verify raw byte-for-byte identity on arbitrary binary payload
        val rawBytes = ByteArray(2500) { i -> ((i * 73 + 19) and 0xFF).toByte() }
        val rawDroplets = LtFountainQrCodec.encodeDroplets(rawBytes, blockSizeBytes = 150, explicitDropletCount = 50)
        val rawAsm = LtFountainAssembler()
        var rawOut: ByteArray? = null
        for (f in rawDroplets.filterIndexed { idx, _ -> idx % 3 != 0 }) {
            val r = rawAsm.feed(f)
            if (r is LtFountainAssembler.Result.Complete) {
                rawOut = r.payload
                break
            }
        }
        assertArrayEquals(rawBytes, rawOut)
    }
}
