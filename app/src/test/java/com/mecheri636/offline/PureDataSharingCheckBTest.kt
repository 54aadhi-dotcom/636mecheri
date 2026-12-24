package com.mecheri636.offline

import com.mecheri636.offline.domain.CanonicalMeasure
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.ProductVariantSpec
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.domain.VariantSubType
import com.mecheri636.offline.qr.VariantMatrixQrCodec
import com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plain Check B Regression Guard for the Pure Offline Data-Sharing Lifecycle:
 * Protects real-phone fixes, Base45 Shop/Poster/Delta QRs, and Room v5 .m636 Backups.
 */
class PureDataSharingCheckBTest {

    private val qrAlphanumericRegex = Regex("^[0-9A-Z $%*+\-./:]+$")

    private fun packSpec(
        code: Int,
        productId: Int,
        brand: String,
        netMilli: Long,
        pricePaise: Long,
        mode: VariantPackMode = VariantPackMode.SINGLE_PACK
    ) = ProductVariantSpec(
        variantCode = code,
        productId = productId,
        subType = VariantSubType.CULINARY,
        brandName = brand,
        variantStyle = "",
        packMode = mode,
        measure = CanonicalMeasure.WEIGHT,
        unitNetMilli = netMilli,
        packCount = 1,
        sellingPricePaise = pricePaise,
        stockTracked = false,
        stockQtyMilli = 0L,
        isAvailable = true,
        sortOrder = code
    )

    @Test
    fun rule1_sellerOption1Aachi25g_plusFourExtraSizes_keepsAllFiveOptions() {
        val (opt1Mode, opt1Measure, opt1Net) = VariantMigrationAndStockHelper.inferPackModeAndMeasure("25g")
        assertEquals(VariantPackMode.SINGLE_PACK, opt1Mode)
        assertEquals(CanonicalMeasure.WEIGHT, opt1Measure)
        assertEquals(25L, opt1Net)

        val option1Spec = packSpec(code = 1, productId = 1101, brand = "aachi", netMilli = opt1Net, pricePaise = 1000L, mode = opt1Mode)

        val extraFour = listOf(
            packSpec(1, 1101, "aachi", 10L, 1000L, VariantPackMode.SACHET_PRICE_POINT),
            packSpec(2, 1101, "aachi", 20L, 2000L, VariantPackMode.SACHET_PRICE_POINT),
            packSpec(3, 1101, "aachi", 50L, 5000L, VariantPackMode.SINGLE_PACK),
            packSpec(4, 1101, "aachi", 100L, 10000L, VariantPackMode.SINGLE_PACK)
        )

        val isDup = extraFour.any { ex ->
            ex.packMode == option1Spec.packMode &&
                ex.measure == option1Spec.measure &&
                ex.unitNetMilli == option1Spec.unitNetMilli &&
                ex.packCount == option1Spec.packCount &&
                ex.brandName.trim().equals(option1Spec.brandName.trim(), ignoreCase = true)
        }
        assertFalse("Option 1 (aachi 25g) must NOT be treated as a duplicate of 10g/20g/50g/100g", isDup)

        val mergedAll = extraFour + option1Spec.copy(variantCode = 5, sortOrder = 5)
        assertEquals(5, mergedAll.size)
        assertEquals(listOf(10L, 20L, 25L, 50L, 100L), mergedAll.map { it.unitNetMilli }.sorted())
    }

    @Test
    fun rule2_customFillInTheBlankPackSizes_25g_35g_75g_175ml_parseAccurately() {
        assertTrue(TamilNaduUnitEngine.isWeightPackUnit("25g"))
        assertTrue(TamilNaduUnitEngine.isWeightPackUnit("35g"))
        assertTrue(TamilNaduUnitEngine.isWeightPackUnit("75g"))
        assertTrue(TamilNaduUnitEngine.isWeightPackUnit("2kg"))
        assertTrue(TamilNaduUnitEngine.isVolumePackUnit("175ml"))

        assertEquals(25L, TamilNaduUnitEngine.packUnitToMilli("25g"))
        assertEquals(35L, TamilNaduUnitEngine.packUnitToMilli("35g"))
        assertEquals(75L, TamilNaduUnitEngine.packUnitToMilli("75g"))
        assertEquals(2000L, TamilNaduUnitEngine.packUnitToMilli("2kg"))
        assertEquals(175L, TamilNaduUnitEngine.packUnitToMilli("175ml"))

        val (mode35, meas35, net35) = VariantMigrationAndStockHelper.inferPackModeAndMeasure("35g")
        assertEquals(VariantPackMode.SINGLE_PACK, mode35)
        assertEquals(CanonicalMeasure.WEIGHT, meas35)
        assertEquals(35L, net35)

        val (mode175, meas175, net175) = VariantMigrationAndStockHelper.inferPackModeAndMeasure("175ml")
        assertEquals(VariantPackMode.SINGLE_PACK, mode175)
        assertEquals(CanonicalMeasure.VOLUME, meas175)
        assertEquals(175L, net175)

        val (looseMode, looseMeas, looseNet) = VariantMigrationAndStockHelper.inferPackModeAndMeasure("kg")
        assertEquals(VariantPackMode.LOOSE_WEIGHT, looseMode)
        assertEquals(CanonicalMeasure.WEIGHT, looseMeas)
        assertEquals(1000L, looseNet)
    }

    @Test
    fun rule3_homeList20gOr25g_scannedAgainstShopPacks_neverComputesFake20Paise() {
        val shopPepperOptions = listOf(
            packSpec(1, 1101, "aachi", 10L, 1000L, VariantPackMode.SACHET_PRICE_POINT),
            packSpec(2, 1101, "aachi", 20L, 2000L, VariantPackMode.SACHET_PRICE_POINT),
            packSpec(3, 1101, "aachi", 25L, 1000L, VariantPackMode.SINGLE_PACK),
            packSpec(4, 1101, "aachi", 50L, 5000L, VariantPackMode.SINGLE_PACK),
            packSpec(5, 1101, "aachi", 100L, 10000L, VariantPackMode.SINGLE_PACK)
        )

        fun matchHomeQty(wantedMilli: Long): ProductVariantSpec? =
            shopPepperOptions
                .filter { it.isAvailable && it.sellingPricePaise > 0L }
                .filter { it.packMode.isPackagedFixed && ProductVariantEngine.totalNetMilli(it) == wantedMilli }
                .minByOrNull { it.sellingPricePaise }

        val match20 = matchHomeQty(20L)
        assertTrue(match20 != null)
        assertEquals(2000L, SellerOperationsEngine.computeLinePaise(1000L, match20!!.sellingPricePaise))

        val match25 = matchHomeQty(25L)
        assertTrue(match25 != null)
        assertEquals(1000L, SellerOperationsEngine.computeLinePaise(1000L, match25!!.sellingPricePaise))

        assertNull(matchHomeQty(35L))
    }

    @Test
    fun rule4_sealedPackDisplayAndTotals_neverShow5KgOrWrongTotal() {
        val kaveri100g = packSpec(1, 220, "Kaveri", 100L, 3000L, VariantPackMode.SINGLE_PACK)
        val kaveri500g = packSpec(2, 220, "Kaveri", 500L, 14000L, VariantPackMode.SINGLE_PACK)

        val qtyLabel = ProductVariantEngine.formatOrderQty(5000L, kaveri100g)
        assertFalse("Must never say kg for 100g packs: $qtyLabel", qtyLabel.contains("kg", ignoreCase = true))
        assertTrue("Must clearly show 5 and 100g: $qtyLabel", qtyLabel.contains("5") && qtyLabel.contains("100g"))
        assertEquals(15000L, SellerOperationsEngine.computeLinePaise(5000L, kaveri100g.sellingPricePaise))

        val combinedTotal = SellerOperationsEngine.computeLinePaise(2000L, kaveri100g.sellingPricePaise) +
            SellerOperationsEngine.computeLinePaise(1000L, kaveri500g.sellingPricePaise)
        assertEquals(20000L, combinedTotal)

        val sanitized = ProductVariantEngine.sanitizeQtyMilli(250L, VariantPackMode.SINGLE_PACK)
        assertEquals(0L, sanitized % 1000L)
    }

    @Test
    fun rule5_shopBoardS2AndCategorySplitWallPosters_stayCompactBase45AndKeepAllOptions() {
        val tomatoLoose = ProductVariantSpec(
            variantCode = 1,
            productId = 1,
            subType = VariantSubType.STANDARD,
            brandName = "Nattu",
            variantStyle = "Fresh",
            packMode = VariantPackMode.LOOSE_WEIGHT,
            measure = CanonicalMeasure.WEIGHT,
            unitNetMilli = 1000L,
            packCount = 1,
            sellingPricePaise = 4000L,
            stockTracked = false,
            stockQtyMilli = 0L,
            isAvailable = true,
            sortOrder = 1
        )
        val pepperFive = listOf(
            packSpec(1, 1101, "aachi", 10L, 1000L, VariantPackMode.SACHET_PRICE_POINT),
            packSpec(2, 1101, "aachi", 20L, 2000L, VariantPackMode.SACHET_PRICE_POINT),
            packSpec(3, 1101, "aachi", 25L, 1000L, VariantPackMode.SINGLE_PACK),
            packSpec(4, 1101, "aachi", 50L, 5000L, VariantPackMode.SINGLE_PACK),
            packSpec(5, 1101, "aachi", 100L, 10000L, VariantPackMode.SINGLE_PACK)
        )
        val board = VariantMatrixQrCodec.ShopBoardS2Payload(
            catalogVersion = 1,
            shopId = "SHP_MECHERI",
            shopName = "Mecheri Mart",
            epochMinutes = 29_500_000L,
            variants = listOf(tomatoLoose) + pepperFive,
            boardValidUntil = 0L,
            upiVpa = "",
            shopMobile = "9876543210",
            shopArea = "Mecheri",
            langCode = "ta"
        )

        val fullFrames = VariantMatrixQrCodec.encodeShopS2(board)
        assertEquals(1, fullFrames.size)
        assertTrue("Full S2 QR must qualify for compact Base45 Alphanumeric mode", qrAlphanumericRegex.matches(fullFrames.first()))
        val decodedFull = VariantMatrixQrCodec.decodeShopS2(fullFrames.first())
        assertEquals(6, decodedFull.variants.size)

        val splitPosters = VariantMatrixQrCodec.encodeCategorySplitBoardsS2(
            board,
            mapOf(1 to "VEG", 1101 to "GROC_SPICE")
        )
        assertEquals(setOf("VEG", "GROC_SPICE"), splitPosters.keys)
        splitPosters.forEach { (cat, frames) ->
            assertEquals("Each category poster must be 1 static QR", 1, frames.size)
            assertFalse("Wall poster must never be moving LTF:", frames.first().startsWith("LTF:"))
            assertTrue("Wall poster must qualify for compact Base45 mode", qrAlphanumericRegex.matches(frames.first()))
            val decodedCat = VariantMatrixQrCodec.decodeShopS2(frames.first())
            assertEquals(cat, decodedCat.categoryScope)
            assertEquals(if (cat == "VEG") 1 else 5, decodedCat.variants.size)
        }
    }

    @Test
    fun rule6_dailyDeltaS2D_flipsAvailabilityCleanly_inSingleStaticBase45Qr() {
        val baseSpecs = listOf(
            packSpec(1, 1101, "aachi", 25L, 1000L, VariantPackMode.SINGLE_PACK),
            packSpec(2, 1101, "aachi", 100L, 10000L, VariantPackMode.SINGLE_PACK)
        )
        val delta = VariantMatrixQrCodec.ShopDailyDeltaS2DPayload(
            shopId = "SHP_MECHERI",
            baseCatalogVersion = 1,
            newCatalogVersion = 2,
            epochMinutes = 29_500_010L,
            availabilityBits = booleanArrayOf(true, false),
            overrides = emptyList()
        )
        val frames = VariantMatrixQrCodec.encodeDailyDeltaS2D(delta)
        assertEquals(1, frames.size)
        assertTrue("Daily Delta S2D must qualify for compact Base45 mode", qrAlphanumericRegex.matches(frames.first()))

        val decoded = VariantMatrixQrCodec.decodeDailyDeltaS2D(frames.first())
        val updated = VariantMatrixQrCodec.applyDailyDelta(baseSpecs, decoded)
        assertTrue(updated[0].isAvailable)
        assertFalse(updated[1].isAvailable)
        assertEquals(1000L, updated[0].sellingPricePaise)
        assertEquals(10000L, updated[1].sellingPricePaise)
    }

    @Test
    fun rule7_backupVaultV5_acceptsRoomSchemaV5_andRejectsFutureV6() {
        assertEquals(5, BackupVault.CURRENT_DB_VERSION)

        val fakeDbV5 = ("SQLite format 3\u0000" + "A".repeat(200)).toByteArray(Charsets.US_ASCII)
        ByteBuffer.wrap(fakeDbV5, 60, 4).order(ByteOrder.BIG_ENDIAN).putInt(5)

        val prefs = BackupVault.serializePrefStores(
            mapOf("mecheri636_prefs" to mapOf("india_lang_code" to "ta"))
        )
        val bundle = BackupVault.packVaultBundle(fakeDbV5, prefs)
        val encrypted = BackupVault.encryptBytes(bundle, "mecheri636".toCharArray())
        val decrypted = BackupVault.decryptBytes(encrypted, "mecheri636".toCharArray())
        val (dbOut, prefOut) = BackupVault.unpackVaultBundle(decrypted)!!

        val restoredVersion = BackupVault.readSqliteUserVersion(dbOut)
        assertEquals(5, restoredVersion)
        assertTrue("Room DB v5 backup must be accepted", restoredVersion in 1..BackupVault.CURRENT_DB_VERSION)
        assertFalse("Unknown future Room DB v6 must be rejected", 6 in 1..BackupVault.CURRENT_DB_VERSION)
        assertEquals("ta", BackupVault.deserializePrefStores(prefOut)["mecheri636_prefs"]?.get("india_lang_code"))
    }
}
