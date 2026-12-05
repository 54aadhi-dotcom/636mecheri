package com.mecheri636.offline

import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseGOfflineBiAndZReportTest {
    private val nowMs = 1_796_438_400_000L // Fixed deterministic IST timestamp (Dec 2026)

    private fun sampleCatalog(): List<CatalogDisplayItem> = listOf(
        CatalogDisplayItem(1, "VEG", "Vegetables", "காய்கறிகள்", "Tomato", "தக்காளி", "kg", "ic", true, 3000L, 2000L, "A", 1, 5000L, 10, nowMs),
        CatalogDisplayItem(2, "VEG", "Vegetables", "காய்கறிகள்", "Onion", "வெங்காயம்", "kg", "ic", true, 4000L, 3500L, "A", 1, 8000L, 12, nowMs),
        CatalogDisplayItem(3, "GREEN", "Greens", "கீரை", "Coriander", "கொத்தமல்லி", "bn", "ic", true, 2000L, 800L, "A", 1, 2000L, 8, nowMs),
        CatalogDisplayItem(4, "FRUIT", "Fruits", "பழங்கள்", "Banana", "வாழைப்பழம்", "kg", "ic", true, 5000L, 4200L, "A", 1, 1000L, 4, nowMs)
    )

    private fun sampleOrders(): List<SellerOrderEntity> = listOf(
        SellerOrderEntity(1L, "ORD0001", "Karthik", 10_000L, 6_000L, 2, nowMs - 3_600_000L, 10_000L, 10_000L, 10_000L, 0L, 0L, "EXACT", "PAID", "CASH", "[Staff: Ravi]", "N1", "COMPLETED", 0L, "", 10L),
        SellerOrderEntity(2L, "ORD0002", "Karthik", 8_000L, 5_000L, 1, nowMs - 7_200_000L, 8_000L, 8_000L, 0L, 8_000L, 0L, "EXACT", "PAID", "UPI", "[Staff: Ravi]", "N2", "COMPLETED", 0L, "4821", 10L),
        SellerOrderEntity(3L, "ORD0003", "Suresh", 5_000L, 3_000L, 1, nowMs - 35L * 86_400_000L, 5_000L, 0L, 0L, 0L, 5_000L, "UDHAAR_DUE", "PENDING_PAYMENT", "UDHAAR", "[Staff: Owner]", "N3", "COMPLETED", 0L, "", 11L),
        SellerOrderEntity(4L, "ORD0004", "WALKIN", 4_000L, 2_500L, 1, nowMs - 1_800_000L, 4_000L, 4_000L, 4_000L, 0L, 0L, "EXACT", "VOID", "CASH", "[Staff: Ravi]", "N4", "VOIDED", 0L, "", 0L)
    )

    private fun sampleLines(): List<StaffOrderItemJoinedRow> = listOf(
        StaffOrderItemJoinedRow(1L, "ORD0001", nowMs - 3_600_000L, 10_000L, 10_000L, 10_000L, 0L, 0L, "EXACT", "CASH", "PAID", "COMPLETED", "[Staff: Ravi]", 1, "Tomato [T:A]", "Tomato", "VEG", "kg", 2000L, 0L, 3000L, 6_000L, 2000L, false),
        StaffOrderItemJoinedRow(1L, "ORD0001", nowMs - 3_600_000L, 10_000L, 10_000L, 10_000L, 0L, 0L, "EXACT", "CASH", "PAID", "COMPLETED", "[Staff: Ravi]", 3, "Coriander [T:C]", "Coriander", "GREEN", "bn", 2000L, 0L, 2000L, 4_000L, 800L, false),
        StaffOrderItemJoinedRow(2L, "ORD0002", nowMs - 7_200_000L, 8_000L, 8_000L, 0L, 8_000L, 0L, "EXACT", "UPI", "PAID", "COMPLETED", "[Staff: Ravi]", 2, "Onion [T:B]", "Onion", "VEG", "kg", 2000L, 0L, 4000L, 8_000L, 3500L, false),
        StaffOrderItemJoinedRow(3L, "ORD0003", nowMs - 35L * 86_400_000L, 5_000L, 0L, 0L, 0L, 5_000L, "UDHAAR_DUE", "UDHAAR", "PENDING_PAYMENT", "COMPLETED", "[Staff: Owner]", 4, "Banana [T:D]", "Banana", "FRUIT", "kg", 1000L, 0L, 5000L, 5_000L, 4200L, false)
    )

    @Test
    fun profitWaterfallPaymentDonutAndTierMixReconcileExactly() {
        val orders = sampleOrders()
        val lines = sampleLines()
        val wf = OfflineBiInsightsEngine.computeProfitWaterfall(orders, lines, expensesPaise = 1_000L, wasteLossPaise = 500L, staffBataPaise = 360L)
        assertEquals(18_000L, wf.netSalesPaise)
        assertEquals(14_000L, wf.cogsPaise)
        assertEquals(4_000L, wf.grossProfitPaise)
        assertEquals(4_000L - 1_000L - 500L - 360L, wf.trueNetProfitPaise)

        val pm = OfflineBiInsightsEngine.computePaymentMix(orders)
        assertEquals(23_000L, pm.totalPaise) // 10k Cash + 8k UPI + 5k Udhaar
        assertEquals(10_000L, pm.slices.first { it.key == "CASH" }.amountPaise)
        assertEquals(8_000L, pm.slices.first { it.key == "UPI" }.amountPaise)
        assertEquals(5_000L, pm.slices.first { it.key == "UDHAAR" }.amountPaise)

        val tm = OfflineBiInsightsEngine.computeTierMix(lines)
        assertEquals(23_000L, tm.totalRevenuePaise)
        assertEquals(6_000L, tm.buckets.first { it.tierKey == "A" }.revenuePaise)
        assertEquals(8_000L, tm.buckets.first { it.tierKey == "B" }.revenuePaise)
        assertEquals(4_000L, tm.buckets.first { it.tierKey == "C" }.revenuePaise)
        assertEquals(5_000L, tm.buckets.first { it.tierKey == "D" }.revenuePaise)
    }

    @Test
    fun buyerLtvAnd8FilterExplorerWorkAccurately() {
        val customers = listOf(
            CustomerUdhaarEntity(10L, "Karthik", "Bus Stand", 0L, "NORMAL", nowMs),
            CustomerUdhaarEntity(11L, "Suresh", "Market Rd", 15_000L, "HIGH", nowMs - 35L * 86_400_000L)
        )
        val buyers = OfflineBiInsightsEngine.computeBuyerLtvDirectory(sampleOrders(), sampleLines(), customers, nowMs)
        val karthik = buyers.first { it.customerId == 10L }
        assertEquals(2, karthik.visitCount)
        assertEquals(18_000L, karthik.totalSpendPaise)
        assertEquals(9_000L, karthik.avgBasketPaise)

        val suresh = buyers.first { it.customerId == 11L }
        assertEquals(BuyerStatusTag.HIGH_DUE, suresh.status)

        val exp = OfflineBiInsightsEngine.runTransactionExplorer(
            orders = sampleOrders(),
            joinedLines = sampleLines(),
            customers = customers,
            filter = TxExplorerFilter(staffFilter = "Ravi", paymentMode = "UPI", tierKey = "B")
        )
        assertEquals(1, exp.totalBills)
        assertEquals("ORD0002", exp.rows.first().order.receiptCode)
    }

    @Test
    fun abcMatrixMandiAlertsAndUpsellEngineScoreCorrectly() {
        val waste = listOf(SellerWasteEntity(1L, 4, 800L, 3_360L, "Spoiled", nowMs))
        val abc = OfflineBiInsightsEngine.computeAbcMatrix(sampleLines(), waste, sampleCatalog())
        assertEquals(AbcQuadrant.WASTE_BLEEDER, abc.first { it.productId == 4 }.quadrant)

        val inwards = listOf(
            SellerStockLedgerEntity(1L, 1, "INWARD", 10_000L, 3_200L, "Mandi", nowMs),      // Cost 32 >= Sell 30 -> LOSS_ALERT
            SellerStockLedgerEntity(2L, 1, "INWARD", 10_000L, 2_000L, "Old", nowMs - 5L * 86_400_000L)
        )
        val alerts = OfflineBiInsightsEngine.computeMandiRateAlerts(inwards, sampleCatalog())
        assertEquals(1, alerts.size)
        assertEquals(MandiAlertSeverity.LOSS_ALERT, alerts.first().severity)

        val upsells = OfflineBiInsightsEngine.computeUpsellSuggestions(
            cartProductIds = setOf(1),
            pairs = listOf(CoOccurrencePairRow(1, 3, 18)),
            productOrderCounts = mapOf(1 to 25, 3 to 30),
            totalSampledOrders = 100,
            catalog = sampleCatalog()
        )
        assertEquals(1, upsells.size)
        assertEquals(3, upsells.first().productId)
        assertEquals(72, upsells.first().confidencePct)
    }

    @Test
    fun nineBlockZReportAndMasterCsvContainAllAuditSections() {
        val customers = listOf(CustomerUdhaarEntity(10L, "Karthik", "Mecheri", 0L, "NORMAL", nowMs))
        val inp = ZReportInput(
            shopName = "Mecheri Fresh", shopId = "MCH636", shopArea = "Mecheri", shopMobile = "7092586855",
            periodLabel = "TODAY", generatedBy = "Owner", openingFloatPaise = 50_000L, countedCashPaise = 59_000L,
            cashExpensesPaise = 1_000L, totalExpensesPaise = 1_000L, wasteLossPaise = 500L,
            orders = sampleOrders(), joinedLines = sampleLines(), auditLogs = emptyList(),
            customers = customers, roster = listOf("Owner" to "", "Ravi" to ""),
            bataConfig = BataConfig(enabled = true, basePct = 2.0),
            catalogPriceByProduct = sampleCatalog().associate { it.productId to it.pricePaise },
            nowMs = nowMs
        )
        val z48 = OfflineBiInsightsEngine.build9BlockZReportText(inp, 48)
        listOf(
            "DAILY Z-REPORT", "2. SALES & REVENUE BRIDGE", "3. CASH DRAWER TALLY",
            "4. DIGITAL & CREDIT SETTLEMENT", "5. TRUE PROFIT & MARGIN P&L",
            "6. STAFF HANDOVER & BATA", "7. LEAKAGE & SECURITY WATCH",
            "8. TOP ITEMS, TIERS & BUYERS", "9. HANDOVER SIGN-OFF"
        ).forEach { section ->
            assertTrue("Missing section: $section", z48.contains(section))
        }
        val z32 = OfflineBiInsightsEngine.build9BlockZReportText(inp, 32)
        assertTrue(z32.lines().all { it.length <= 42 })

        val (headers, rows) = OfflineBiInsightsEngine.buildMasterTransactionCsvTable(sampleOrders(), sampleLines(), customers)
        assertEquals(18, headers.size)
        assertEquals(4, rows.size)
        assertEquals("Ravi", rows.first { it[0] == "ORD0001" }[2])
    }
}
