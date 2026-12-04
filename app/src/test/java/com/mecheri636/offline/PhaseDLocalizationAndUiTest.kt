package com.mecheri636.offline

import com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.ui.screens.HardwareSurvivalMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseDLocalizationAndUiTest {
    @Test
    fun all23PanIndiaLanguagesHaveCompleteUiStringsAndRtlFlags() {
        assertEquals(23, PanIndiaLanguageEngine.ALL_LANGUAGES.size)
        PanIndiaLanguageEngine.ALL_LANGUAGES.forEach { spec ->
            val str = PanIndiaStrings.MAP[spec.code]
            assertNotNull("Missing PanIndiaStrings entry for ${spec.code}", str)
            assertTrue(str!!.seller.isNotBlank())
            assertTrue(str.buyer.isNotBlank())
            assertTrue(str.catalog.isNotBlank())
            assertTrue(str.scanShop.isNotBlank())
            assertTrue(str.tierName("A").isNotBlank())
            assertTrue(str.tierName("D").isNotBlank())
        }
        assertTrue(PanIndiaLanguageEngine.byCode("ur").isRtl)
        assertTrue(PanIndiaLanguageEngine.byCode("ks").isRtl)
        assertTrue(PanIndiaLanguageEngine.byCode("sd").isRtl)
        assertFalse(PanIndiaLanguageEngine.byCode("ta").isRtl)
        assertFalse(PanIndiaLanguageEngine.byCode("en").isRtl)
        assertEquals("\u2066₹40/kg\u2069", PanIndiaLanguageEngine.ltrAmount("₹40/kg"))
    }

    @Test
    fun hardwareSurvivalBatteryAndSafeInsetRulesHold() {
        assertTrue(HardwareSurvivalMath.isCriticalBattery(5, false))
        assertFalse(HardwareSurvivalMath.isCriticalBattery(5, true))
        assertFalse(HardwareSurvivalMath.isCriticalBattery(6, false))
        assertEquals(0, HardwareSurvivalMath.clampSafeInsetDp(0))
        assertEquals(16, HardwareSurvivalMath.clampSafeInsetDp(8))
        assertEquals(48, HardwareSurvivalMath.clampSafeInsetDp(80))
    }
}
