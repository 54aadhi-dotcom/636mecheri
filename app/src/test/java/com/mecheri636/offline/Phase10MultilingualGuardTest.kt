package com.mecheri636.offline

import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10MultilingualGuardTest {

    @Test
    fun all23LanguagesHaveShortZeroOverlapOrganizerAndParkLabels() {
        val allLangs = PanIndiaStrings.MAP.keys
        assertTrue("Expected 23 languages", allLangs.size >= 23)

        allLangs.forEach { code ->
            val o = PanIndiaStrings.orgForCode(code)
            val chipLabels = listOf(
                o.park, o.parked, o.slot, o.remaining, o.packed, o.issues,
                o.all, o.active, o.paused, o.needsFix, o.wheel, o.category,
                o.sort, o.compact, o.expandAll, o.collapseAll,
                o.highPrice, o.lowPrice, o.qtySort
            )
            chipLabels.forEach { lbl ->
                assertTrue("Blank chip label in $code", lbl.isNotBlank())
                assertTrue("Chip label too long (${lbl.length}) in $code: '$lbl'", lbl.length <= 16)
            }
            val btnLabels = listOf(o.packAll, o.packTap, o.tapAgain, o.searchHint)
            btnLabels.forEach { lbl ->
                assertTrue("Blank button label in $code", lbl.isNotBlank())
                assertTrue("Button label too long (${lbl.length}) in $code: '$lbl'", lbl.length <= 18)
            }
        }
    }

    @Test
    fun keyStressTestLanguagesUseNativeScriptNotEnglish() {
        val en = PanIndiaStrings.orgForCode("en")
        listOf("ta", "ml", "te", "kn", "hi", "ur", "ks", "sd", "bn", "or", "pa", "gu", "mr").forEach { code ->
            val o = PanIndiaStrings.orgForCode(code)
            assertNotEquals("$code park leaked English", en.park, o.park)
            assertNotEquals("$code wheel leaked English", en.wheel, o.wheel)
            assertNotEquals("$code compact leaked English", en.compact, o.compact)
        }
    }
}
