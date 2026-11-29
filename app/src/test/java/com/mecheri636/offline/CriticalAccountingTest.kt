package com.mecheri636.offline

import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.ProfitRange
import com.mecheri636.offline.domain.StockWarningLevel
import com.mecheri636.offline.qr.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.Deflater

class CriticalAccountingTest {
    @Test
    fun expenseSyncOnlyWhenSingleUniqueMatch() {
        assertFalse(AccountingMath.shouldSyncSingleShopExpense(0))
        assertTrue(AccountingMath.shouldSyncSingleShopExpense(1))
        assertFalse(AccountingMath.shouldSyncSingleShopExpense(2))
    }

    @Test
    fun udhaarDeltaAndOverpaymentMath() {
        assertEquals(25000L, AccountingMath.computeSignedUdhaarDelta(0L, 25000L))
        assertEquals(-10000L, AccountingMath.computeSignedUdhaarDelta(25000L, 15000L))
        val over = AccountingMath.computeSettlement(10000L, "SPLIT", 6000L, 5000L)
        assertTrue(over.isOverpaid)
        assertEquals("OVERPAID", over.varianceReason)
        assertEquals("PAID", over.paymentStatus)
        val partial = AccountingMath.computeSettlement(10000L, "SPLIT", 4000L, 2000L, "SHORT_CASH")
        assertEquals(4000L, partial.variancePaise)
        assertEquals("PARTIAL", partial.paymentStatus)
        val udhaar = AccountingMath.computeSettlement(10000L, "UDHAAR", 0L, 0L)
        assertEquals("PENDING_PAYMENT", udhaar.paymentStatus)
        assertEquals("UDHAAR_DUE", udhaar.varianceReason)
    }

    @Test
    fun istMidnightRolloverProducesExactBounds() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val before = Calendar.getInstance(ist).apply { set(2026, Calendar.NOVEMBER, 29, 23, 59, 59); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val after = Calendar.getInstance(ist).apply { set(2026, Calendar.NOVEMBER, 30, 0, 0, 1); set(Calendar.MILLISECOND, 0) }.timeInMillis
        assertEquals("2026-11-29", AccountingMath.istDayKey(before))
        assertEquals("2026-11-30", AccountingMath.istDayKey(after))
        val (s, e) = AccountingMath.istDayBoundsMs(before)
        assertEquals(86_399_999L, e - s)
        assertTrue(before in s..e)
        assertFalse(after in s..e)
    }

    @Test
    fun qrCodecRejectsZipBombAndMalformedTokens() {
        val bomb = ByteArray(70_000) { 'A'.code.toByte() }
        val def = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(bomb); finish() }
        val out = ByteArrayOutputStream(); val buf = ByteArray(256)
        while (!def.finished()) out.write(buf, 0, def.deflate(buf)); def.end()
        val bombQr = "Z2:" + QrCodec.encodeBase45(out.toByteArray())
        assertThrows(IllegalArgumentException::class.java) { QrCodec.decodeBuyerCart(bombQr) }

        val badCart = "C2|MCH1|B1|100|N1|BADTOKEN"
        val crc = java.util.zip.CRC32().apply { update(badCart.toByteArray()) }.value and 0xFFFFL
        assertThrows(IllegalArgumentException::class.java) {
            QrCodec.decodeBuyerCart("$badCart|%04X".format(crc))
        }
    }

    @Test
    fun weightedAverageInwardRespectsOnHandAndManualMorningRate() {
        val avg = AccountingMath.computeWeightedAverageCostPaise(
            onHandQtyMilli = 15_000L,
            inwardsNewestFirst = listOf(10_000L to 4000L, 10_000L to 3000L),
            latestInwardEpochMs = 2000L, lastManualRateEpochMs = 1000L, currentCostPaise = 3500L
        )
        assertEquals(3667L, avg)

        val kept = AccountingMath.computeWeightedAverageCostPaise(
            onHandQtyMilli = 15_000L,
            inwardsNewestFirst = listOf(10_000L to 4000L),
            latestInwardEpochMs = 1000L, lastManualRateEpochMs = 5000L, currentCostPaise = 4200L
        )
        assertEquals(4200L, kept)
    }

    @Test
    fun crossSlotStrictStockSkipsLegacyZeroAndFlagsOverrun() {
        val reserved = AccountingMath.aggregateReservedByProduct(listOf(1 to 1500L, 1 to 1000L, 0 to 1000L))
        assertEquals(2500L, reserved[1])
        assertEquals(StockWarningLevel.OK, AccountingMath.evaluateSlotStock(0L, 2000L, 2500L, false).level)
        val over = AccountingMath.evaluateSlotStock(2000L, 1000L, 2500L, false)
        assertEquals(StockWarningLevel.EXCEEDS_STOCK, over.level)
        assertEquals(500L, over.shortfallMilli)
        val low = AccountingMath.evaluateSlotStock(3000L, 1000L, 2500L, false)
        assertEquals(StockWarningLevel.LOW_STOCK, low.level)
    }

    @Test
    fun configurableEveningDiscountAndPresets() {
        assertEquals(850L, AccountingMath.applyEveningDiscountPaise(1000L, 15))
        assertEquals(990L, AccountingMath.applyEveningDiscountPaise(1000L, 0))
        assertEquals(100L, AccountingMath.applyEveningDiscountPaise(1000L, 99))
        assertEquals(listOf(10, 20), AccountingMath.validPositivePresets(10, 0, -5, 20, 10))
    }

    @Test
    fun istProfitRangesAndMidnightTimer() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val now = Calendar.getInstance(ist).apply { set(2026, Calendar.NOVEMBER, 29, 18, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val (yS, yE) = AccountingMath.istRangeBoundsMs(now, ProfitRange.YESTERDAY)
        assertEquals("2026-11-28", AccountingMath.istDayKey(yS))
        assertEquals("2026-11-28", AccountingMath.istDayKey(yE))
        val (wS, wE) = AccountingMath.istRangeBoundsMs(now, ProfitRange.LAST_7_DAYS)
        assertEquals("2026-11-23", AccountingMath.istDayKey(wS))
        assertEquals("2026-11-29", AccountingMath.istDayKey(wE))
        assertEquals(6L * 3600L * 1000L, AccountingMath.msUntilNextIstMidnight(now))
    }

    @Test
    fun qrPreFilterBlocksWrongModeAndDuplicates() {
        val g = QrPreFilterGate(60_000L, 5)
        val c = QrCodec.encodeBuyerCart(QrCodec.BuyerCartPayload("M1", "B1", 10L, listOf(QrCodec.CartLine(1, 500L)), "N1"))
        assertTrue(g.evaluate(QrScanMode.BUYER_SHOP_BOARD, c, 1000L) is QrGateResult.Reject)
        assertTrue(g.evaluate(QrScanMode.SELLER_CART, c, 1000L) is QrGateResult.Allow)
        assertTrue(g.evaluate(QrScanMode.SELLER_CART, c, 5000L) is QrGateResult.Reject)
        assertTrue(g.evaluate(QrScanMode.SELLER_CART, c, 62_000L) is QrGateResult.Allow)
    }

    @Test
    fun adaptiveBuyerCartQrUsesPlainUnder380BytesAndCompressesAbove() {
        val small = QrCodec.BuyerCartPayload("M1", "B1", 10L, listOf(QrCodec.CartLine(1, 500L), QrCodec.CartLine(2, 1000L)), "N1")
        val smallFrames = QrCodec.encodeBuyerCartAdaptive(small, 380)
        assertEquals(1, smallFrames.size)
        assertTrue(smallFrames[0].startsWith("C2|"))
        assertEquals(2, QrCodec.decodeBuyerCart(smallFrames[0]).items.size)
        val big = QrCodec.BuyerCartPayload("M1", "B1", 10L, (1..45).map { QrCodec.CartLine(it, 1250L) }, "N2")
        assertTrue(QrCodec.encodeBuyerCart(big).toByteArray(Charsets.UTF_8).size > 380)
        val bigFrames = QrCodec.encodeBuyerCartAdaptive(big, 380)
        assertTrue(bigFrames.isNotEmpty() && !bigFrames[0].startsWith("C2|"))
    }

    @Test
    fun receiptSummaryExactIdExtractionPreventsFalsePositives() {
        val ids = com.mecheri636.offline.domain.SmartSuggestionEngine.extractReceiptProductIds("தக்காளி 1kg, வெங்காயம் 2kg |ids:1,3|")
        assertEquals(setOf(1, 3), ids)
        assertEquals("தக்காளி 1kg, வெங்காயம் 2kg", com.mecheri636.offline.domain.SmartSuggestionEngine.cleanReceiptDisplaySummary("தக்காளி 1kg, வெங்காயம் 2kg |ids:1,3|"))
    }
}
