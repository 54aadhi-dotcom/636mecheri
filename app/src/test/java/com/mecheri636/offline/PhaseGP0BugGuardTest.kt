package com.mecheri636.offline

import com.mecheri636.offline.domain.ChangeCalcState
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.ShopFloorPowerMath
import com.mecheri636.offline.domain.StaffBataAndRadarEngine
import com.mecheri636.offline.ui.screens.OfflineAccountStore
import com.mecheri636.offline.ui.screens.OfflineUserAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseGP0BugGuardTest {
    @Test
    fun cashChangeDetectsShortfallExactAndPaiseRemainder() {
        // Real test case: Bill ₹8,688, Given ₹4,774 -> Short ₹3,914.00 (never Exact!)
        val shortRes = ShopFloorPowerMath.evaluateChange(868_800L, 477_400L)
        assertEquals(ChangeCalcState.SHORTFALL, shortRes.state)
        assertEquals(-391_400L, shortRes.deltaPaise)
        assertTrue(ShopFloorPowerMath.formatChangeResult(shortRes).contains("3914.00"))

        val exactRes = ShopFloorPowerMath.evaluateChange(10_000L, 10_000L)
        assertEquals(ChangeCalcState.EXACT, exactRes.state)
        assertTrue(ShopFloorPowerMath.formatChangeResult(exactRes).contains("Exact"))

        // Fractional paise change must never be silently dropped
        val paiseRes = ShopFloorPowerMath.evaluateChange(4_950L, 5_000L)
        assertEquals(ChangeCalcState.CHANGE_DUE, paiseRes.state)
        assertEquals(50L, paiseRes.remPaise)
        assertEquals("50p", ShopFloorPowerMath.formatChangeResult(paiseRes))
    }

    @Test
    fun reversePricingEliminates2002DriftAndIndianRoundOffWorks() {
        // ₹20 @ ₹21.25/kg -> 941g gives ₹20.00 exact (not 942g = ₹20.02)
        val qTier4 = SellerOperationsEngine.rupeesToMilliQty(2_000L, 2_125L)
        assertEquals(941L, qTier4)
        assertEquals(2_000L, SellerOperationsEngine.computeLinePaise(qTier4, 2_125L))

        // ₹20 @ ₹70/kg -> 286g
        assertEquals(286L, SellerOperationsEngine.rupeesToMilliQty(2_000L, 7_000L))

        // Indian Round-Off: ₹80.01 -> ₹80.00 (-1p), ₹80.50 -> ₹81.00 (+50p)
        assertEquals(8_000L to -1L, SellerOperationsEngine.computeIndianRoundOff(8_001L, 100L))
        assertEquals(8_000L to -49L, SellerOperationsEngine.computeIndianRoundOff(8_049L, 100L))
        assertEquals(8_100L to 50L, SellerOperationsEngine.computeIndianRoundOff(8_050L, 100L))
    }

    @Test
    fun offlineAccountsBlockDuplicateAndInvalidMobileNumbers() {
        assertTrue(OfflineAccountStore.isValidIndianMobileOrBlank(""))
        assertTrue(OfflineAccountStore.isValidIndianMobileOrBlank("7092586855"))
        assertFalse(OfflineAccountStore.isValidIndianMobileOrBlank("1234567890")) // invalid prefix
        assertFalse(OfflineAccountStore.isValidIndianMobileOrBlank("70925"))      // too short

        val existing = listOf(
            OfflineUserAccount("a", "BUYER", "h1", "A", "7092586855", "Mecheri", "")
        )
        // Account 'b' trying to use 'a's mobile is blocked
        val conflict = OfflineAccountStore.findMobileConflict(existing, "7092586855", excludeLoginId = null)
        assertNotNull(conflict)
        assertEquals("a", conflict!!.loginId)

        // Account 'a' editing its own profile keeps its own mobile cleanly
        assertNull(OfflineAccountStore.findMobileConflict(existing, "7092586855", excludeLoginId = "a"))
    }

    @Test
    fun staffAttributionTagCannotBeRewrittenViaBillNote() {
        val original = "[Staff: a] early morning"
        assertEquals("early morning", StaffBataAndRadarEngine.stripStaffTag(original))

        // Dishonest attempt to overwrite [Staff: a] -> [Staff: b] is neutralized
        val tampered = StaffBataAndRadarEngine.preserveStaffTag(original, "[Staff: b] cash verified")
        assertEquals("[Staff: a] cash verified", tampered)
        assertEquals("a", StaffBataAndRadarEngine.extractStaffName(tampered))
    }
}
