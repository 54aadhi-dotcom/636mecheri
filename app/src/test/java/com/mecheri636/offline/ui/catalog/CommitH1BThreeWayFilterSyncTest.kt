package com.mecheri636.offline.ui.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommitH1BThreeWayFilterSyncTest {

    private val latinRegex = Regex("[A-Za-z]")

    @Test
    fun orderSubCategoryCodes_usesTaxonomyOrder_insteadOfRawAlphabetical() {
        val mixed = listOf("BEV_WATER", "BEEF_PORK", "BAKERY_BREAD_BUN", "VEG_DAILY", "RICE_MODERN")
        val ordered = DualAxisNavigationEngine.orderSubCategoryCodes(mixed)
        assertEquals(5, ordered.size)
        val vegIdx = ordered.indexOf("VEG_DAILY")
        val riceIdx = ordered.indexOf("RICE_MODERN")
        val bakeryIdx = ordered.indexOf("BAKERY_BREAD_BUN")
        assertTrue("VEG_DAILY ($vegIdx) must precede RICE_MODERN ($riceIdx)", vegIdx in 0 until riceIdx)
        assertTrue("VEG_DAILY ($vegIdx) must precede BAKERY_BREAD_BUN ($bakeryIdx)", vegIdx < bakeryIdx)
    }

    @Test
    fun filterApply_syncsHorizontalStrip_toSingleParent_orAllWhenCrossCategory() {
        // No subcategory checked -> preserves current Horizontal category
        assertEquals(
            "VEG_TUBER",
            DualAxisNavigationEngine.resolveHorizontalAfterFilterApply("VEG_TUBER", emptySet())
        )
        // Single subcategory checked while on ALL -> auto-syncs Horizontal to its parent
        assertEquals(
            "VEG_TUBER",
            DualAxisNavigationEngine.resolveHorizontalAfterFilterApply("ALL", setOf("VEG_DAILY"))
        )
        // Two subcategories under same Master Category -> locks Horizontal to that parent
        val vegSubs = CatalogTaxonomyRegistry.subCategoriesForShopType("VEG_TUBER").take(2).toSet()
        assertTrue(vegSubs.size == 2)
        assertEquals(
            "VEG_TUBER",
            DualAxisNavigationEngine.resolveHorizontalAfterFilterApply("ALL", vegSubs)
        )
        // Subcategories across two different Master Categories -> widens Horizontal to ALL so none are hidden
        val riceSub = "RICE_MODERN"
        assertEquals(
            DualAxisNavigationEngine.ALL_SHOP_TYPE,
            DualAxisNavigationEngine.resolveHorizontalAfterFilterApply("VEG_TUBER", setOf("VEG_DAILY", riceSub))
        )
    }

    @Test
    fun horizontalTap_reconcilesSelectedSubCategories_preventingZeroItemTrap() {
        val riceSub = "RICE_MODERN"
        // Tapping VEG_TUBER while a rice filter subcategory was checked drops the incompatible subcategory
        assertEquals(
            emptySet<String>(),
            DualAxisNavigationEngine.reconcileSelectedSubCategories(setOf(riceSub), "VEG_TUBER")
        )
        // Tapping VEG_TUBER keeps subcategories belonging to VEG_TUBER and drops others
        assertEquals(
            setOf("VEG_DAILY"),
            DualAxisNavigationEngine.reconcileSelectedSubCategories(setOf("VEG_DAILY", riceSub), "VEG_TUBER")
        )
        // Explicitly tapping ALL clears subcategory filter restriction so all items show
        assertEquals(
            emptySet<String>(),
            DualAxisNavigationEngine.reconcileSelectedSubCategories(setOf("VEG_DAILY"), "ALL")
        )
    }

    @Test
    fun showAndShowAll_quickLabels_zeroLatinLeaks_andCompactAcross22NonEnglish() {
        for (spec in PanIndiaLanguageEngine.ALL_LANGUAGES.filter { it.code != "en" }) {
            for (k in listOf("Show", "Show All")) {
                val lbl = PanIndiaUnitStrings.quickLabel(k, spec.code)
                assertTrue("Blank $k in ${spec.code}", lbl.isNotBlank())
                assertTrue("Too long $k (${lbl.length}) in ${spec.code}: '$lbl'", lbl.length <= 16)
                assertFalse("Latin leak in $k for ${spec.code}: '$lbl'", latinRegex.containsMatchIn(lbl))
            }
        }
    }
}
