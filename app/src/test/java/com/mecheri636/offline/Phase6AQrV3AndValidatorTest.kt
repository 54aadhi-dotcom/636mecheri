package com.mecheri636.offline

import com.mecheri636.offline.qr.BinaryQrCodecV3
import com.mecheri636.offline.qr.QrFirewall
import com.mecheri636.offline.qr.QrFirewallVerdict
import com.mecheri636.offline.qr.QrGateResult
import com.mecheri636.offline.qr.QrPreFilterGate
import com.mecheri636.offline.qr.QrScanMode
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6AQrV3AndValidatorTest {

    @Test
    fun shopV3_roundTrip_brandDict_and_custom10001() {
        val board = BinaryQrCodecV3.ShopBoardV3(
            shopId = "SHP_MECH_01",
            shopName = "Mecheri Super Store",
            epochMinutes = 29_950_000L,
            boardKind = BinaryQrCodecV3.BoardKindV3.FULL,
            langCode = "ta",
            brandDict = listOf("Local Mill", "Mecheri Gold", "Salem Farms"),
            customDefs = listOf(
                BinaryQrCodecV3.ShopCustomDefV3(10001, "Mecheri Karupatti Halwa", "மேச்சேரி கருப்பட்டி அல்வா", "250g", "BAKERY")
            ),
            items = listOf(
                BinaryQrCodecV3.ShopItemV3(1035, slotIndex = 0, pricePaise = 4200L, brandIndex = 1, inStock = true, qualityTag = "100g"),
                BinaryQrCodecV3.ShopItemV3(1050, slotIndex = 0, pricePaise = 360000L, brandIndex = 0, inStock = true, qualityTag = "Grade A"),
                BinaryQrCodecV3.ShopItemV3(10001, slotIndex = 0, pricePaise = 12000L, brandIndex = 2, inStock = true, qualityTag = "Fresh")
            )
        )

        val frames = BinaryQrCodecV3.encodeShopV3(board)
        assertEquals(1, frames.size)
        val qr = frames.first()
        assertTrue(qr.startsWith(BinaryQrCodecV3.PREFIX_SHOP_V3))
        assertTrue(QrFirewall.inspect(qr) is QrFirewallVerdict.AllowedMecheri)
        assertTrue(QrPreFilterGate().evaluate(QrScanMode.BUYER_SHOP_BOARD, qr) is QrGateResult.Allow)

        val decoded = BinaryQrCodecV3.decodeShopV3(qr)
        assertEquals("SHP_MECH_01", decoded.shopId)
        assertEquals(3, decoded.brandDict.size)
        assertEquals("Mecheri Gold", decoded.brandDict[1])
        assertEquals(1, decoded.customDefs.size)
        assertEquals("மேச்சேரி கருப்பட்டி அல்வா", decoded.customDefs[0].nameTa)
        assertEquals(3, decoded.items.size)
        assertEquals(360000L, decoded.items[1].pricePaise)
        assertEquals(2, decoded.items[2].brandIndex)
    }

    @Test
    fun cartV3_roundTrip_rupeeTargetCardamom_and_flags() {
        val cart = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_MECH_01",
            cartNonce = "N_101",
            epochMinutes = 29_950_010L,
            serviceMode = BinaryQrCodecV3.SERVICE_PARCEL,
            buyerLang = "ta",
            items = listOf(
                BinaryQrCodecV3.CartLineV3(
                    productId = 1050,
                    slotIndex = 0,
                    qtyMilli = 0L,
                    lineFlags = BinaryQrCodecV3.FLAG_RUPEE_TARGET or BinaryQrCodecV3.FLAG_ALLOW_SUB,
                    targetPaise = 2000L // ₹20 Cardamom
                ),
                BinaryQrCodecV3.CartLineV3(
                    productId = 1102,
                    slotIndex = 1,
                    qtyMilli = 1000L,
                    lineFlags = BinaryQrCodecV3.FLAG_DISCREET_WRAP
                ),
                BinaryQrCodecV3.CartLineV3(
                    productId = 1138,
                    slotIndex = 0,
                    qtyMilli = 2000L,
                    lineFlags = BinaryQrCodecV3.FLAG_OWN_VESSEL or BinaryQrCodecV3.FLAG_HAS_MODIFIER,
                    modifierByte = BinaryQrCodecV3.MOD_NO_SUGAR or BinaryQrCodecV3.MOD_EXTRA_SALNA
                )
            )
        )

        val frames = BinaryQrCodecV3.encodeCartV3(cart)
        assertEquals(1, frames.size)
        val qr = frames.first()
        assertTrue(qr.startsWith(BinaryQrCodecV3.PREFIX_CART_V3))
        assertTrue(QrFirewall.inspect(qr) is QrFirewallVerdict.AllowedMecheri)
        assertTrue(QrPreFilterGate().evaluate(QrScanMode.SELLER_CART, qr) is QrGateResult.Allow)

        val decoded = BinaryQrCodecV3.decodeCartV3(qr)
        assertEquals(BinaryQrCodecV3.SERVICE_PARCEL, decoded.serviceMode)
        assertEquals(3, decoded.items.size)
        assertEquals(2000L, decoded.items[0].targetPaise)
        assertTrue((decoded.items[1].lineFlags and BinaryQrCodecV3.FLAG_DISCREET_WRAP) != 0)
        assertEquals(BinaryQrCodecV3.MOD_NO_SUGAR or BinaryQrCodecV3.MOD_EXTRA_SALNA, decoded.items[2].modifierByte)
    }

    @Test
    fun cartV3_autoSplits120Items_andMergesCleanly() {
        val items120 = (1..120).map { i ->
            BinaryQrCodecV3.CartLineV3(productId = 1000 + i, slotIndex = i % 4, qtyMilli = 500L)
        }
        val cart = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_BIG",
            cartNonce = "BIG_120",
            epochMinutes = 29_950_020L,
            items = items120
        )

        val frames = BinaryQrCodecV3.encodeCartV3(cart)
        assertEquals(2, frames.size)
        val p1 = BinaryQrCodecV3.decodeCartV3(frames[0])
        val p2 = BinaryQrCodecV3.decodeCartV3(frames[1])
        assertEquals(1, p1.partIndex)
        assertEquals(2, p1.partTotal)
        assertEquals(80, p1.items.size)
        assertEquals(2, p2.partIndex)
        assertEquals(2, p2.partTotal)
        assertEquals(40, p2.items.size)

        val merged = BinaryQrCodecV3.mergeCartParts(listOf(p2, p1))
        assertEquals(120, merged.items.size)
        assertEquals(1001, merged.items.first().productId)
        assertEquals(1120, merged.items.last().productId)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cartV3_rejectsCorruptedCrc16() {
        val cart = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_CRC",
            cartNonce = "CRC_1",
            epochMinutes = 29_950_030L,
            items = listOf(BinaryQrCodecV3.CartLineV3(1001, 0, 1000L))
        )
        val qr = BinaryQrCodecV3.encodeCartV3(cart).first()
        val lastChar = qr.last()
        val flipped = if (lastChar == '0') '1' else '0'
        BinaryQrCodecV3.decodeCartV3(qr.dropLast(1) + flipped)
    }

    @Test
    fun zeroTrustValidator_livePrices_rupeeTargetGrams_wrongShop_andNonceGuard() {
        val catalog = listOf(
            ZeroTrustCartValidator.SellerLiveSku(
                productId = 1050, slotIndex = 0, nameEn = "Cardamom", nameTa = "ஏலக்காய்",
                unit = "kg", livePricePaise = 360000L, inStock = true, groupId = 50
            ),
            ZeroTrustCartValidator.SellerLiveSku(
                productId = 1001, slotIndex = 0, nameEn = "Ponni Rice", nameTa = "பொன்னி அரிசி",
                unit = "kg", livePricePaise = 6800L, inStock = true, groupId = 1
            )
        )

        val cart = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_MECH_01",
            cartNonce = "ONCE_001",
            epochMinutes = 29_950_040L,
            items = listOf(
                BinaryQrCodecV3.CartLineV3(1050, 0, 0L, BinaryQrCodecV3.FLAG_RUPEE_TARGET, targetPaise = 2000L),
                BinaryQrCodecV3.CartLineV3(1001, 0, 2000L)
            )
        )

        val guard = ZeroTrustCartValidator.CartNonceGuard()
        val report = ZeroTrustCartValidator.validateAndPriceCart(
            cart = cart,
            sellerShopId = "SHP_MECH_01",
            sellerCatalog = catalog,
            nonceGuard = guard,
            buyerSnapshotPricesPaise = mapOf((1001 to 0) to 6200L), // Buyer had old ₹62; live is ₹68
            nowMs = 1_000_000L
        )
        assertEquals(ZeroTrustCartValidator.ValidationStatus.PRICE_CHANGED, report.status)
        assertEquals(1, report.priceDiffs.size)
        assertEquals(6L, report.validatedLines[0].weighGramsHint) // ₹20 at ₹3600/kg = 6g
        assertEquals(2000L + 13600L, report.grandTotalPaise)      // ₹20 + 2kg*₹68 = ₹156

        // Duplicate scan 2 minutes later must be blocked
        val dup = ZeroTrustCartValidator.validateAndPriceCart(
            cart = cart, sellerShopId = "SHP_MECH_01", sellerCatalog = catalog,
            nonceGuard = guard, nowMs = 1_120_000L
        )
        assertEquals(ZeroTrustCartValidator.ValidationStatus.DUPLICATE_NONCE, dup.status)

        // Wrong-shop scan blocks custom 10001+ but allows built-in 1..9999 re-match
        val wrongShopCart = cart.copy(
            shopId = "SHP_OTHER_99",
            items = listOf(
                BinaryQrCodecV3.CartLineV3(1001, 0, 1000L),
                BinaryQrCodecV3.CartLineV3(10001, 0, 1000L)
            )
        )
        val wrong = ZeroTrustCartValidator.validateAndPriceCart(wrongShopCart, "SHP_MECH_01", catalog)
        assertEquals(ZeroTrustCartValidator.ValidationStatus.WRONG_SHOP, wrong.status)
        assertEquals(listOf(10001), wrong.blockedForeignCustomIds)
        assertEquals(listOf(1001), wrong.rematchableBuiltInIds)
    }

    @Test
    fun safeSubstitution_ranksPackSplitAndAltBrand_andHardBlocksSafetyItems() {
        val requested100g = ZeroTrustCartValidator.SellerLiveSku(
            productId = 2001, slotIndex = 0, nameEn = "Turmeric 100g", nameTa = "மஞ்சள் 100g",
            brandName = "BrandX", unit = "100g", packSizeGramsOrMl = 100,
            livePricePaise = 4200L, inStock = false, groupId = 35,
            safetyClass = ZeroTrustCartValidator.SAFE_NONE, dietDot = ZeroTrustCartValidator.DIET_VEG
        )
        val catalog = listOf(
            requested100g,
            // Tier 2: 2x50g split
            ZeroTrustCartValidator.SellerLiveSku(
                productId = 2002, slotIndex = 0, nameEn = "Turmeric 50g", nameTa = "மஞ்சள் 50g",
                brandName = "BrandY", unit = "50g", packSizeGramsOrMl = 50,
                livePricePaise = 2200L, inStock = true, groupId = 35,
                safetyClass = ZeroTrustCartValidator.SAFE_NONE, dietDot = ZeroTrustCartValidator.DIET_VEG
            ),
            // Tier 3: Same size alt brand
            ZeroTrustCartValidator.SellerLiveSku(
                productId = 2003, slotIndex = 0, nameEn = "Turmeric 100g", nameTa = "மஞ்சள் 100g",
                brandName = "BrandZ", unit = "100g", packSizeGramsOrMl = 100,
                livePricePaise = 4000L, inStock = true, groupId = 35,
                safetyClass = ZeroTrustCartValidator.SAFE_NONE, dietDot = ZeroTrustCartValidator.DIET_VEG
            ),
            // MUST BE BLOCKED: Non-edible Pooja Turmeric
            ZeroTrustCartValidator.SellerLiveSku(
                productId = 2004, slotIndex = 0, nameEn = "Pooja Turmeric", nameTa = "பூஜை மஞ்சள்",
                brandName = "Pooja", unit = "100g", packSizeGramsOrMl = 100,
                livePricePaise = 2500L, inStock = true, groupId = 35,
                safetyClass = ZeroTrustCartValidator.SAFE_NON_EDIBLE_POOJA, dietDot = ZeroTrustCartValidator.DIET_NA
            )
        )

        val subs = ZeroTrustCartValidator.findSafeSubstitutes(requested100g, 1000L, catalog)
        assertEquals(2, subs.size)
        assertEquals(2, subs[0].tier) // 2x50g pack split
        assertEquals(2, subs[0].suggestedPackCount)
        assertEquals(3, subs[1].tier) // Same size alt brand
        assertFalse(subs.any { it.sku.productId == 2004 }) // Non-edible pooja NEVER suggested

        // HARD_BLOCK on Infant Formula Stage 1 -> Stage 2
        val stage1 = ZeroTrustCartValidator.SellerLiveSku(
            productId = 3001, slotIndex = 0, nameEn = "Formula Stage 1", nameTa = "ஸ்டேஜ் 1",
            unit = "400g", packSizeGramsOrMl = 400, livePricePaise = 52000L, inStock = false,
            groupId = 99, safetyClass = ZeroTrustCartValidator.SAFE_INFANT_STAGE, dietDot = ZeroTrustCartValidator.DIET_VEG
        )
        val stage2 = stage1.copy(productId = 3002, nameEn = "Formula Stage 2", inStock = true)
        assertTrue(ZeroTrustCartValidator.findSafeSubstitutes(stage1, 1000L, listOf(stage1, stage2)).isEmpty())
    }
}
