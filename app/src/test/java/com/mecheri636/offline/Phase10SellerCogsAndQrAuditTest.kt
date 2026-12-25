package com.mecheri636.offline

import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.qr.BinaryQrCodecV3
import com.mecheri636.offline.qr.ZeroTrustCartValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10SellerCogsAndQrAuditTest {

    @Test
    fun effectiveSlotCostScalesMasterCostDownToPackSize() {
        // Rs.40/kg (4000p) sold as 5g pack -> Rs.0.20 (20p) cost per pack (NOT Rs.40!)
        val costPer5g = SellerOperationsEngine.effectiveSlotCostPaise(4000L, "5g", "kg")
        assertEquals(20L, costPer5g)
        assertEquals(80L, SellerOperationsEngine.computeLinePaise(4000L, costPer5g)) // 4x5g = 20g = Rs.0.80 cost

        // Rs.60/L (6000p) sold as 50ml pouch -> Rs.3.00 (300p) cost per pouch
        val costPer50ml = SellerOperationsEngine.effectiveSlotCostPaise(6000L, "50ml", "L")
        assertEquals(300L, costPer50ml)
        assertEquals(600L, SellerOperationsEngine.computeLinePaise(2000L, costPer50ml)) // 2x50ml = Rs.6.00 cost

        // Rs.20/100g sold as 50g pack -> Rs.10/50g
        assertEquals(1000L, SellerOperationsEngine.effectiveSlotCostPaise(2000L, "50g", "100g"))

        // Same unit returns unchanged master cost
        assertEquals(4000L, SellerOperationsEngine.effectiveSlotCostPaise(4000L, "kg", "kg"))
    }

    @Test
    fun zeroTrustValidatorSupportsSlotsEToJ_4To9() {
        val skuSlotF = ZeroTrustCartValidator.SellerLiveSku(
            productId = 1001, slotIndex = 5, nameEn = "Ponni Rice 5kg", nameTa = "பொன்னி அரிசி 5kg",
            unit = "5kg", packSizeGramsOrMl = 5000, livePricePaise = 34000L, inStock = true, groupId = 1
        )
        val cart = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_01", cartNonce = "SLOT_F_01", epochMinutes = 29_950_100L,
            items = listOf(BinaryQrCodecV3.CartLineV3(1001, slotIndex = 5, qtyMilli = 2000L))
        )
        val report = ZeroTrustCartValidator.validateAndPriceCart(cart, "SHP_01", listOf(skuSlotF))
        assertEquals(ZeroTrustCartValidator.ValidationStatus.OK, report.status)
        assertEquals(68000L, report.grandTotalPaise)
        assertEquals(2000L, report.validatedLines[0].billableQtyMilli)
    }

    @Test
    fun zeroTrustValidatorNeverSilentlyFallsBackToSlot0WhenRequestedSlotMissing() {
        val onlySlot0 = ZeroTrustCartValidator.SellerLiveSku(
            productId = 1, slotIndex = 0, nameEn = "Tomato 5g", nameTa = "தக்காளி 5g",
            unit = "5g", packSizeGramsOrMl = 5, livePricePaise = 1000L, inStock = true, groupId = 10
        )
        val cartForMissingSlot1 = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_01", cartNonce = "NO_SWAP_01", epochMinutes = 29_950_101L,
            items = listOf(BinaryQrCodecV3.CartLineV3(1, slotIndex = 1, qtyMilli = 1000L))
        )
        val report = ZeroTrustCartValidator.validateAndPriceCart(cartForMissingSlot1, "SHP_01", listOf(onlySlot0))
        assertEquals(ZeroTrustCartValidator.ValidationStatus.OK, report.status)
        assertFalse(report.validatedLines[0].isAvailable)
        assertEquals(0L, report.validatedLines[0].lineTotalPaise)
        assertEquals(0L, report.grandTotalPaise)
    }

    @Test
    fun zeroTrustValidatorGuardsSealedPacksAgainstFractionalQtyAndRupeeTargets() {
        val pack5g = ZeroTrustCartValidator.SellerLiveSku(
            productId = 1, slotIndex = 0, nameEn = "Tomato 5g", nameTa = "தக்காளி 5g",
            unit = "5g", packSizeGramsOrMl = 5, livePricePaise = 1000L, inStock = true, groupId = 10
        )
        // Corrupted 20L in sealed 5g pack must guard to 1 pack (Rs.10), NEVER Rs.0.20
        val cartQty = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_01", cartNonce = "SEALED_QTY_1", epochMinutes = 29_950_102L,
            items = listOf(BinaryQrCodecV3.CartLineV3(1, slotIndex = 0, qtyMilli = 20L))
        )
        val qtyRep = ZeroTrustCartValidator.validateAndPriceCart(cartQty, "SHP_01", listOf(pack5g))
        assertTrue(qtyRep.validatedLines[0].isAvailable)
        assertEquals(1000L, qtyRep.validatedLines[0].billableQtyMilli)
        assertEquals(1000L, qtyRep.grandTotalPaise)

        // Rupee-target Rs.25 on Rs.10/5g sealed pack buys 2 whole packs (Rs.20), NEVER 2.5 packs
        val cartRs = BinaryQrCodecV3.CartPayloadV3(
            shopId = "SHP_01", cartNonce = "SEALED_RS_1", epochMinutes = 29_950_103L,
            items = listOf(
                BinaryQrCodecV3.CartLineV3(
                    1, slotIndex = 0, qtyMilli = 0L,
                    lineFlags = BinaryQrCodecV3.FLAG_RUPEE_TARGET, targetPaise = 2500L
                )
            )
        )
        val rsRep = ZeroTrustCartValidator.validateAndPriceCart(cartRs, "SHP_01", listOf(pack5g))
        assertEquals(2000L, rsRep.validatedLines[0].billableQtyMilli)
        assertEquals(2000L, rsRep.grandTotalPaise)
    }
}
