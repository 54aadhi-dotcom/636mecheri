package com.mecheri636.offline

import com.mecheri636.offline.data.db.AuditLogEntity
import com.mecheri636.offline.data.db.SellerOrderEntity
import com.mecheri636.offline.data.db.StaffOrderItemJoinedRow
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.domain.BataConfig
import com.mecheri636.offline.domain.LeakageRiskLevel
import com.mecheri636.offline.domain.StaffBataAndRadarEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PhaseFStaffBataRadarTest {
    @Test
    fun antiCheatStaffBlocksDuplicatesOwnerHijackAndEnforcesOwnerPin() {
        val initial = listOf("Owner" to "")
        // Cannot add staff before Owner sets a PIN
        val noOwnerPin = StaffBataAndRadarEngine.addStaffByOwner(initial, "", "Ravi", "1234")
        assertFalse(noOwnerPin.ok)

        // Setup Owner PIN & rename Owner
        val ownRes = StaffBataAndRadarEngine.setupOrUpdateOwner(initial, "", "Aadhi", "9988")
        assertTrue(ownRes.ok)
        val r1 = ownRes.updatedRoster!!
        assertTrue(StaffBataAndRadarEngine.isHashedPin(r1[0].second))
        assertTrue(StaffBataAndRadarEngine.verifyPin("9988", r1[0].second))
        assertFalse(StaffBataAndRadarEngine.verifyPin("1111", r1[0].second))

        // Add staff with wrong Owner PIN fails
        assertFalse(StaffBataAndRadarEngine.addStaffByOwner(r1, "0000", "Ravi", "1234").ok)
        // Add staff with blank PIN fails
        assertFalse(StaffBataAndRadarEngine.addStaffByOwner(r1, "9988", "Ravi", "").ok)

        // Add staff cleanly
        val addRes = StaffBataAndRadarEngine.addStaffByOwner(r1, "9988", "Ravi", "1234")
        assertTrue(addRes.ok)
        val r2 = addRes.updatedRoster!!

        // Duplicate / lookalike overwrite is strictly blocked
        assertFalse(StaffBataAndRadarEngine.addStaffByOwner(r2, "9988", " ravi ", "5555").ok)
        assertFalse(StaffBataAndRadarEngine.addStaffByOwner(r2, "9988", "AADHI", "5555").ok)

        // Staff self-PIN change requires old PIN
        assertFalse(StaffBataAndRadarEngine.changeOwnStaffPin(r2, "Ravi", "0000", "4321").ok)
        val selfRes = StaffBataAndRadarEngine.changeOwnStaffPin(r2, "Ravi", "1234", "4321")
        assertTrue(selfRes.ok)
        assertTrue(StaffBataAndRadarEngine.verifyPin("4321", selfRes.updatedRoster!![1].second))

        // Cannot delete Owner (index 0)
        assertFalse(StaffBataAndRadarEngine.removeStaffByOwner(selfRes.updatedRoster!!, "9988", "Aadhi").ok)

        // 5-strike brute-force lockout
        assertTrue(StaffBataAndRadarEngine.checkLockoutRemainingMs(5, 50_000L, 40_000L) == 10_000L)
        assertEquals(0L, StaffBataAndRadarEngine.checkLockoutRemainingMs(4, 50_000L, 40_000L))
    }

    @Test
    fun collectionBataExcludesVoidReturnUdhaarAndGstWithPrecedenceAndSlabs() {
        val cfg = BataConfig(
            enabled = true,
            basePct = 2.0,
            excludeUnpaidUdhaar = true,
            excludeShortPaid = true,
            excludeOwnerFromPayroll = true,
            taxGstPct = 5.0,
            slab1ThresholdRs = 100L,
            slab1BonusPct = 1.0,
            categoryPctMap = mapOf("FRUIT" to 3.0),
            productPctMap = mapOf(14 to 4.0)
        )
        val now = 1764830000000L
        val orders = listOf(
            // Paid cash bill of ₹105 (incl 5% GST -> ₹100 excl tax)
            SellerOrderEntity(1, "ORD1", "W", 10500L, 6000L, 1, now, 10500L, 10500L, 10500L, 0L, 0L, "EXACT", "PAID", "CASH", "[Staff: Ravi]", "", "COMPLETED"),
            // Unpaid Udhaar bill of ₹200 -> ₹0 eligible when excludeUnpaidUdhaar=true
            SellerOrderEntity(2, "ORD2", "U", 20000L, 10000L, 1, now, 20000L, 0L, 0L, 0L, 20000L, "UDHAAR_DUE", "PENDING", "UDHAAR", "[Staff: Ravi]", "", "COMPLETED"),
            // Voided bill of ₹500 -> ₹0 eligible
            SellerOrderEntity(3, "ORD3", "W", 50000L, 20000L, 1, now, 50000L, 50000L, 50000L, 0L, 0L, "EXACT", "VOID", "CASH", "[Staff: Ravi]", "", "VOIDED")
        )
        val lines = listOf(
            // Product #14 has 4% override + 1% slab bonus = 5% on ₹100 excl tax = ₹5.00 (500 paise)
            StaffOrderItemJoinedRow(1, "ORD1", now, 10500L, 10500L, 10500L, 0L, 0L, "EXACT", "CASH", "PAID", "COMPLETED", "[Staff: Ravi]", 14, "Mushroom", "Mushroom", "VEG", "kg", 2000L, 1000L, 10500L, 21000L, 6000L, false),
            StaffOrderItemJoinedRow(2, "ORD2", now, 20000L, 0L, 0L, 0L, 20000L, "UDHAAR_DUE", "UDHAAR", "PENDING", "COMPLETED", "[Staff: Ravi]", 1, "Tomato", "Tomato", "VEG", "kg", 1000L, 0L, 20000L, 20000L, 10000L, false)
        )
        val itemRows = StaffBataAndRadarEngine.computeStaffItemBataRows(lines, cfg, "Owner")
        val mushroom = itemRows.first { it.productId == 14 }
        assertEquals(1000L, mushroom.netQtyMilli)
        assertEquals(10000L, mushroom.netExclTaxPaise)
        assertEquals(5.0, mushroom.appliedBataPct, 0.01)
        assertEquals(500L, mushroom.bataPayablePaise)

        val summaries = StaffBataAndRadarEngine.computeStaffSummaries(orders, itemRows, listOf("Owner" to "", "Ravi" to "1234"), cfg)
        val ravi = summaries.first { it.staffName == "Ravi" }
        assertEquals(500L, ravi.bataPayablePaise)
        assertEquals(20000L, ravi.unpaidUdhaarPaise)
        val owner = summaries.first { it.staffName == "Owner" }
        assertFalse(owner.payableInPayroll)
        assertEquals(0L, owner.bataPayablePaise)
    }

    @Test
    fun leakageRadarHourlyIstAndAZGroupingWorkAccurately() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            set(2026, Calendar.DECEMBER, 4, 9, 15, 0)
        }
        val t9am = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 18)
        val t6pm = cal.timeInMillis

        val orders = listOf(
            SellerOrderEntity(1, "ORD1", "W", 10000L, 5000L, 1, t9am, 10000L, 8000L, 8000L, 0L, 2000L, "SHORT_FALSE_PAYMENT", "PARTIAL", "CASH", "[Staff: d]", "", "COMPLETED"),
            SellerOrderEntity(2, "ORD2", "W", 25000L, 12000L, 2, t6pm, 25000L, 25000L, 25000L, 0L, 0L, "EXACT", "PAID", "CASH", "[Staff: a]", "", "COMPLETED")
        )
        val audits = listOf(
            AuditLogEntity(1, "STAFF_PIN_FAIL", "d", "Wrong PIN", 0L, "SELLER", t9am)
        )
        val radar = StaffBataAndRadarEngine.computeLeakageRadar(orders, emptyList(), audits, emptyMap(), "Owner")
        val staffD = radar.staffRows.first { it.staffName == "d" }
        assertEquals(LeakageRiskLevel.HIGH, staffD.risk)
        assertEquals(2000L, staffD.shortPayPaise)
        assertEquals(1, staffD.pinFailCount)

        val hourly = StaffBataAndRadarEngine.computeHourlyHeatmap(orders)
        assertEquals(2, hourly.size)
        assertEquals(9, hourly[0].hour24)
        assertFalse(hourly[0].isPeak)
        assertEquals(18, hourly[1].hour24)
        assertTrue(hourly[1].isPeak)

        // A-Z grouping falls back cleanly from Tamil to English letter
        assertEquals("T", AZIndexHelper.bucketLetterOf("தக்காளி", "Tomato"))
        assertEquals("O", AZIndexHelper.bucketLetterOf("வெங்காயம்", "Onion"))
        val counts = AZIndexHelper.letterCounts(listOf("தக்காளி" to "Tomato", "வெங்காயம்" to "Onion", "உருளை" to "Potato"), { it.first }, { it.second })
        assertEquals(listOf("O", "P", "T"), counts.keys.toList())
    }
}
