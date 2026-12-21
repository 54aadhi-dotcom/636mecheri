package com.mecheri636.offline

import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class Phase7CleanSimpleUiTest {

    @Test
    fun formatRsClean_omitsZeroDecimals_andPreservesPaise() {
        assertEquals("₹0", CatalogFilterEngine.formatRsClean(0L))
        assertEquals("₹68", CatalogFilterEngine.formatRsClean(6800L))
        assertEquals("₹68.50", CatalogFilterEngine.formatRsClean(6850L))
        assertEquals("₹40.05", CatalogFilterEngine.formatRsClean(4005L))
        assertEquals("-₹12", CatalogFilterEngine.formatRsClean(-1200L))
        // Legacy formatRs remains intact for existing accounting reports
        assertEquals("₹68.00", CatalogFilterEngine.formatRs(6800L))
    }

    @Test
    fun setPriceLabel_localizedAcrossIndianLanguages() {
        assertEquals("விலை வை", PanIndiaStrings.bi("Set ₹", "விலை வை", "ta"))
        assertEquals("₹ ధర పెట్టు", PanIndiaStrings.bi("Set ₹", "விலை வை", "te"))
        assertEquals("₹ भाव रखें", PanIndiaStrings.bi("Set ₹", "விலை வை", "hi"))
        assertFalse(PanIndiaStrings.bi("Set ₹", "விலை வை", "te").contains("0.00"))
    }
}
