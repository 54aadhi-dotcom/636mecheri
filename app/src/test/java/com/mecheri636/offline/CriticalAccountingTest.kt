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
        val big = QrCodec.BuyerCartPayload("M1", "B1", 10L, (1..60).map { QrCodec.CartLine(it, 1250L) }, "N2")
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

    @Test
    fun binaryQrB1S1R1RoundTripAndSingleScanCeiling() {
        val m5 = com.mecheri636.offline.qr.BinaryQrCodec.packMobile5Bytes("+91 98422-12345")
        assertEquals(5, m5.size)
        assertEquals("9842212345", com.mecheri636.offline.qr.BinaryQrCodec.unpackMobile5Bytes(m5))
        assertTrue(com.mecheri636.offline.qr.BinaryQrCodec.ZLIB_DICT.size <= 2048)

        val cart = QrCodec.BuyerCartPayload("SHP1", "Aadhi", 29_000_000L, (1..40).map { QrCodec.CartLine(it * 2, 250L * (it % 4 + 1)) }, "N40", "9842212345", "Mecheri Bus Stand", "ta")
        val b1Frames = QrCodec.encodeBuyerCartBinary(cart, includeIdentity = true)
        assertEquals(1, b1Frames.size)
        assertTrue(b1Frames[0].startsWith("B1:") && b1Frames[0].length <= 640)
        val decB1 = QrCodec.decodeBuyerCart(b1Frames[0])
        assertEquals("9842212345", decB1.buyerMobile)
        assertEquals("Mecheri Bus Stand", decB1.buyerArea)
        assertEquals("ta", decB1.langCode)
        assertEquals(40, decB1.items.size)
        val privB1 = QrCodec.decodeBuyerCart(QrCodec.encodeBuyerCartBinary(cart, includeIdentity = false)[0])
        assertEquals("", privB1.buyerAlias)
        assertEquals("", privB1.buyerMobile)

        val board = QrCodec.SellerBoardPayload(3, "SHP1", "Mecheri Fresh Veg", 29_000_000L, (1..100).map { QrCodec.SellerItemQuote(it, 2000L + (it % 12) * 500L, if (it % 3 == 0) "B" else "A", 1) }, 29_001_440L, "mecherishop@oksbi", "9842299999", "Mecheri", "ta")
        val s1Frames = QrCodec.encodeSellerBoardBinary(board)
        assertEquals(1, s1Frames.size)
        assertTrue(s1Frames[0].startsWith("S1:") && s1Frames[0].length <= 640)
        val decS1 = QrCodec.decodeSellerBoard(s1Frames[0])
        assertEquals(100, decS1.items.size)
        assertEquals("9842299999", decS1.shopMobile)
        assertEquals("mecherishop@oksbi", decS1.upiVpa)

        val rcpt = QrCodec.ReceiptPayload("SHP1", "ORD-101", 29_000_010L, 45000L, (1..25).map { QrCodec.ReceiptLine(it, 500L, 4000L) }, 45000L, 40000L, "ROUNDING", "UPI", "Mecheri Fresh Veg", 5000L, "A1B2C3D4")
        val r1Frames = QrCodec.encodeReceiptBinary(rcpt)
        assertEquals(1, r1Frames.size)
        assertTrue(r1Frames[0].startsWith("R1:") && r1Frames[0].length <= 640)
        val decR1 = QrCodec.decodeReceipt(r1Frames[0])
        assertEquals(25, decR1.lines.size)
        assertEquals(5000L, decR1.udhaarBalancePaise)
        assertEquals("A1B2C3D4", decR1.receiptHash)

        assertTrue(com.mecheri636.offline.qr.QrFirewall.inspect(b1Frames[0]) is com.mecheri636.offline.qr.QrFirewallVerdict.AllowedMecheri)
        val gate = QrPreFilterGate()
        assertTrue(gate.evaluate(QrScanMode.SELLER_CART, b1Frames[0], 1000L) is QrGateResult.Allow)
        assertTrue(gate.evaluate(QrScanMode.SOS_RELAY, b1Frames[0], 1000L) is QrGateResult.Reject)
        assertTrue(gate.evaluate(QrScanMode.BUYER_SHOP_BOARD, s1Frames[0], 1000L) is QrGateResult.Allow)
        assertTrue(gate.evaluate(QrScanMode.BUYER_RECEIPT, r1Frames[0], 1000L) is QrGateResult.Allow)
    }

    @Test
    fun binaryQrRejectsCorruptedCrcAndMalformedLegacyNumbers() {
        val b1 = QrCodec.encodeBuyerCartBinary(QrCodec.BuyerCartPayload("S1", "A", 10L, listOf(QrCodec.CartLine(1, 500L))))[0]
        val tampered = b1.dropLast(1) + if (b1.last() == 'A') 'B' else 'A'
        assertThrows(IllegalArgumentException::class.java) { QrCodec.decodeBuyerCart(tampered) }
        val badC2Body = "C2|S1|A|NOT_A_NUM|N1|1:500"
        assertThrows(IllegalArgumentException::class.java) { QrCodec.decodeBuyerCart("$badC2Body|0000") }
    }

    @Test
    fun udhaarAutoMatchByNormalizedMobileWorksAcrossFormats() {
        val list = listOf(
            com.mecheri636.offline.data.db.CustomerUdhaarEntity(1L, "Ravi", "Mecheri 98422-12345", 15000L, "NORMAL", 10L, false),
            com.mecheri636.offline.data.db.CustomerUdhaarEntity(2L, "Old", "9842212345", 5000L, "NORMAL", 5L, true)
        )
        val matched = com.mecheri636.offline.domain.SellerOperationsEngine.matchUdhaarByMobile("+91 98422 12345", list)
        org.junit.Assert.assertNotNull(matched)
        assertEquals(1L, matched!!.customerId)
        assertEquals(15000L, matched.balancePaise)
        org.junit.Assert.assertNull(com.mecheri636.offline.domain.SellerOperationsEngine.matchUdhaarByMobile("12345", list))
    }

    @Test
    fun scannerOpticalMathRoiThermalEvAutoZoomAndWatchdog() {
        val m = com.mecheri636.offline.qr.ScannerOpticalMath
        val r0 = m.computeScanRoi(1000, 500, 0)
        org.junit.Assert.assertEquals(600, r0.width)
        org.junit.Assert.assertEquals(300, r0.height)
        val r2 = m.computeScanRoi(1000, 500, 2)
        org.junit.Assert.assertEquals(1000, r2.width)
        org.junit.Assert.assertTrue(m.shouldSkipForThermalFps(1050L, 1000L))
        org.junit.Assert.assertFalse(m.shouldSkipForThermalFps(1080L, 1000L))
        org.junit.Assert.assertTrue(m.isIdleTimeoutExceeded(25_000L, 1_000L))
        org.junit.Assert.assertEquals(-1, m.nextExposureIndex(0L, -4, 4))
        org.junit.Assert.assertEquals(-2, m.nextExposureIndex(950L, -4, 4))
        org.junit.Assert.assertEquals(0, m.nextExposureIndex(1900L, -4, 4))
        org.junit.Assert.assertEquals(1.8f, m.nextAutoZoomRatio(1.0f, 100f, 1000, 4.0f)!!, 0.01f)
        org.junit.Assert.assertNull(m.nextAutoZoomRatio(1.0f, 250f, 1000, 4.0f))
        org.junit.Assert.assertTrue(m.isBlackFrame(ByteArray(256) { 2 }))
        org.junit.Assert.assertFalse(m.isBlackFrame(ByteArray(256) { 80 }))
        org.junit.Assert.assertTrue(m.shouldTriggerBlackWatchdog(1000L, 3600L))
    }

    @Test
    fun hardwareSurvivalMathClampsInsetsDetectsDoubleTapAndCriticalBattery() {
        val m = com.mecheri636.offline.ui.screens.HardwareSurvivalMath
        org.junit.Assert.assertEquals(0, m.clampSafeInsetDp(0))
        org.junit.Assert.assertEquals(16, m.clampSafeInsetDp(8))
        org.junit.Assert.assertEquals(48, m.clampSafeInsetDp(72))
        org.junit.Assert.assertTrue(m.isDoubleTapWake(1000L, 1300L))
        org.junit.Assert.assertFalse(m.isDoubleTapWake(1000L, 1700L))
        org.junit.Assert.assertTrue(m.isCriticalBattery(4, false))
        org.junit.Assert.assertFalse(m.isCriticalBattery(4, true))
        org.junit.Assert.assertFalse(m.isCriticalBattery(12, false))
        val sms = m.buildEmergencySmsSummary("Mecheri Veg", 12, 10000L, 5000L, 3000L, 4)
        org.junit.Assert.assertTrue(sms.contains("4% bat") && sms.contains("Orders=12"))
    }

    @Test
    fun autoSuggestRankingAndTenStopPillSliderPhysics() {
        val cat = com.mecheri636.offline.ui.catalog.AutoSuggestCatalog
        val r = cat.buildRanked(
            com.mecheri636.offline.ui.catalog.SuggestField.VARIETY_TAG,
            listOf("Salem Special"),
            listOf(com.mecheri636.offline.ui.catalog.SuggestChip("+20%", "48"))
        )
        org.junit.Assert.assertEquals("Salem Special", r[0].value)
        org.junit.Assert.assertEquals("48", r[1].value)
        org.junit.Assert.assertEquals("mecherishop@oksbi", cat.applyUpiHandle("mecherishop@ybl", "@oksbi"))
        org.junit.Assert.assertEquals("48", cat.sellPriceFromCostChips(40.0)[1].value)
        val sm = com.mecheri636.offline.ui.catalog.PillSliderMath
        val (sn, st) = sm.snapFractionToTenStop(0.515f)
        org.junit.Assert.assertEquals(50, st)
        org.junit.Assert.assertEquals(0.5f, sn, 0.001f)
        org.junit.Assert.assertNull(sm.snapFractionToTenStop(0.55f).second)
        val (c, u) = sm.splitCashUpiPaise(10000L, 60)
        org.junit.Assert.assertEquals(6000L, c)
        org.junit.Assert.assertEquals(4000L, u)
        org.junit.Assert.assertEquals(350.0, sm.applyInfiniteRulerDelta(100.0, 9999f, 24f, 50.0, 5), 0.01)
    }

    @Test
    fun shopFloorPowerMathChangeDrawerAndLoyaltyWork() {
        val m = com.mecheri636.offline.domain.ShopFloorPowerMath
        val ch = m.computeChangeBreakdown(13700L, 50000L) // Rs 363
        org.junit.Assert.assertEquals("₹200 + ₹100 + ₹50 + ₹10 + ₹2 + ₹1", m.formatChangeBreakdown(ch))
        val drawer = m.computeDrawerTotalPaise(mapOf(500 to 2, 200 to 1, 50 to 3), coinsRs = 15)
        org.junit.Assert.assertEquals(136500L, drawer)
        val loy = m.computeLoyaltyProgress(23, 10)
        org.junit.Assert.assertEquals(2, loy.rewardsEarned)
        org.junit.Assert.assertEquals(3, loy.stampsInCycle)
        org.junit.Assert.assertEquals(7, loy.stampsToNext)
    }

    @Test
    fun multiLangEngineModesPhoneticSearchAndCounterFlipWork() {
        val e = com.mecheri636.offline.ui.catalog.MultiLangEngine
        org.junit.Assert.assertEquals(15, com.mecheri636.offline.ui.catalog.LangMode.values().size)
        org.junit.Assert.assertTrue(e.matchesPhoneticQuery("pyaz", "Onion", "வெங்காயம்"))
        org.junit.Assert.assertTrue(e.matchesPhoneticQuery("ullipaya", "Onion", "வெங்காயம்"))
        org.junit.Assert.assertTrue(e.matchesPhoneticQuery("eerulli", "Onion", "வெங்காயம்"))
        org.junit.Assert.assertTrue(e.matchesPhoneticQuery("thakkali", "Tomato", "தக்காளி"))
        org.junit.Assert.assertFalse(e.matchesPhoneticQuery("potato", "Onion", "வெங்காயம்"))
        val hiBill = e.formatCounterFlipSummary("Mecheri", 3, 12500L, com.mecheri636.offline.ui.catalog.LangMode.HI)
        org.junit.Assert.assertTrue(hiBill.contains("बिल रसीद") && hiBill.contains("कुल"))
    }

    @Test
    fun offlineSmsFormatterSegmentsTamperHashAndHtmlWork() {
        val m = com.mecheri636.offline.domain.OfflineSmsAndPrintMath
        val sms = m.formatSmartSms("Mecheri Mart", "Tomato 1kg ₹40 🍅 " + "x".repeat(180), 4000L, com.mecheri636.offline.domain.SmsFormatMode.GSM7_1SMS)
        org.junit.Assert.assertTrue(sms.length <= 160)
        org.junit.Assert.assertTrue(m.isPureGsm7(sms))
        org.junit.Assert.assertTrue(sms.contains("Rs.40"))
        org.junit.Assert.assertEquals(1, m.measureSmsSegments(sms).segments)
        val taSeg = m.measureSmsSegments("தக்காளி 1kg Rs.40")
        org.junit.Assert.assertTrue(taSeg.isUcs2)
        org.junit.Assert.assertEquals(70, taSeg.perSegmentLimit)
        val html = m.buildOfflineHtmlDossier("Shop Rates", "Mecheri", listOf("Tomato" to "Rs.40"), inkSaverBw = true)
        org.junit.Assert.assertTrue(html.startsWith("<!DOCTYPE html>") && !html.contains("http://") && !html.contains("https://"))
    }

    @Test
    fun perTier50KgBagAutoOffMoveAndBinaryQrPreservation() {
        val c = com.mecheri636.offline.ui.catalog.EmojiVisualCodec
        val tag = c.encodeWithStock(
            "Naatu", true, 40_000L,
            com.mecheri636.offline.ui.catalog.EmojiVisualCodec.TierState(10, true, 7_000L), com.mecheri636.offline.ui.catalog.EmojiVisualCodec.TierState(25, true, 2_000L), com.mecheri636.offline.ui.catalog.EmojiVisualCodec.TierState(50, true, 1_000L),
            5.0, 10, tracked = true
        )
        val dec = c.decode(tag)
        assertTrue(dec.hasTrackedTierStock)
        assertEquals(50_000L, c.totalTierStockMilli(dec))
        assertEquals(40_000L, c.tierStockMilli(dec, "A"))
        assertEquals(7_000L, c.tierStockMilli(dec, "B"))

        // Selling all 40kg of Tier 1 auto-turns Tier 1 OFF without manual tap
        val afterSoldA = c.deductTierStock(dec, "A", 40_000L)
        assertFalse(c.isTierAvail(afterSoldA, "A"))
        assertEquals(0L, c.tierStockMilli(afterSoldA, "A"))
        assertEquals("B", c.firstAvailKey(afterSoldA))
        assertEquals(10_000L, c.totalTierStockMilli(afterSoldA))

        // Move 2kg from Tier 1 -> Tier 2 keeps total balanced at 50kg
        val (afterMove, moved) = c.moveTierStock(dec, "A", "B", 2_000L)
        assertEquals(2_000L, moved)
        assertEquals(38_000L, c.tierStockMilli(afterMove, "A"))
        assertEquals(9_000L, c.tierStockMilli(afterMove, "B"))
        assertEquals(50_000L, c.totalTierStockMilli(afterMove))

        // S1: Binary QR preserves | and : inside varietyTag, and B1: preserves Tier D
        val s1 = QrCodec.encodeSellerBoardBinary(QrCodec.SellerBoardPayload(1, "SHP1", "Mecheri", 100L, listOf(QrCodec.SellerItemQuote(4, 4000L, "A", 1, 50_000L, 5_000L, 3600L, 100L, 100L, tag))))[0]
        val decS1 = QrCodec.decodeSellerBoard(s1)
        assertEquals(tag, decS1.items[0].varietyTag)
        val b1 = QrCodec.encodeBuyerCartBinary(QrCodec.BuyerCartPayload("SHP1", "Aadhi", 100L, listOf(QrCodec.CartLine(4, 1_000L, "D"))))[0]
        assertEquals("D", QrCodec.decodeBuyerCart(b1).items[0].grade)
    }

    @Test
    fun panIndia22ScheduledLanguagesAndEnglishSafety() {
        val eng = com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine
        assertEquals(23, eng.ALL_LANGUAGES.size)
        assertEquals(23, eng.ALL_LANGUAGES.map { it.code }.toSet().size)
        assertTrue(eng.ALL_LANGUAGES.all { it.nativeName.isNotBlank() && it.sellerWord.isNotBlank() && it.buyerWord.isNotBlank() })
        assertTrue(eng.byCode("ur").isRtl)
        assertEquals("ta", eng.byCode("unknown").code)
        assertEquals("te", eng.stepCode("ta", 1).code)
        assertEquals("en", eng.stepCode("ta", -1).code)
    }

    @Test
    fun multiQualitySameProductBuyerCartAndB1QrRoundtrip() {
        val store = com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore
        val raw = store.serializeTierMap(mapOf("A" to 1_000L, "B" to 500L, "C" to 2_000L, "D" to 0L))
        assertEquals("A:1000|B:500|C:2000", raw)
        val parsed = store.parseTierMap(raw)
        assertEquals(3, parsed.size)
        assertEquals(3_500L, parsed.values.sum())

        // Same productId=1 with 3 different quality tiers encodes and decodes cleanly in single B1: QR
        val lines = listOf(
            QrCodec.CartLine(1, 1_000L, "A"),
            QrCodec.CartLine(1, 500L, "B"),
            QrCodec.CartLine(1, 2_000L, "C")
        )
        val b1 = QrCodec.encodeBuyerCartBinary(QrCodec.BuyerCartPayload("SHP1", "Aadhi", 100L, lines))[0]
        val dec = QrCodec.decodeBuyerCart(b1)
        assertEquals(3, dec.items.size)
        assertEquals("A", dec.items[0].grade)
        assertEquals("B", dec.items[1].grade)
        assertEquals("C", dec.items[2].grade)
        assertEquals(1_000L, dec.items[0].qtyMilli)
        assertEquals(500L, dec.items[1].qtyMilli)
        assertEquals(2_000L, dec.items[2].qtyMilli)
    }

    @Test
    fun buyer4TierBatchTotalAndBulkRupeesToQty() {
        val store = com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore
        val codec = com.mecheri636.offline.ui.catalog.EmojiVisualCodec
        val tag = codec.encodeWithStock(
            "", true, 10_000L,
            com.mecheri636.offline.ui.catalog.EmojiVisualCodec.TierState(10, true, 10_000L),
            com.mecheri636.offline.ui.catalog.EmojiVisualCodec.TierState(20, true, 10_000L),
            com.mecheri636.offline.ui.catalog.EmojiVisualCodec.TierState(30, true, 10_000L),
            0.0, 0, true
        )
        val pt = codec.decode(tag, 40_000L)
        // Base ₹20/kg: 1kg Tier1 (₹20) + 1kg Tier2 (₹18) + 1kg Tier3 (₹16) + 1kg Tier4 (₹14) = ₹68.00
        val totP = store.computeMultiTierTotalPaise(2_000L, pt, mapOf("A" to 1_000L, "B" to 1_000L, "C" to 1_000L, "D" to 1_000L), 5_000L, 1_600L)
        assertEquals(6_800L, totP)
        // ₹100 on Tier1 with Bulk1 >=5kg @ ₹16/kg triggers bulk slab -> 6.25kg (6250g)
        val bulkQ = store.rupeesToTierMilliQty(10_000L, 2_000L, pt, "A", 5_000L, 1_600L)
        assertEquals(6_250L, bulkQ)
    }

    @Test
    fun all23PanIndiaUiStringsCompleteAndDistinct() {
        val all = com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.ALL_LANGUAGES
        assertEquals(23, all.size)
        all.forEach { spec ->
            val u = com.mecheri636.offline.ui.catalog.PanIndiaStrings.forCode(spec.code)
            assertTrue(u.seller.isNotBlank() && u.buyer.isNotBlank() && u.catalog.isNotBlank() && u.cart.isNotBlank() && u.save.isNotBlank())
            assertTrue(u.tierName("A").isNotBlank() && u.tierName("D").isNotBlank())
        }
        assertEquals("दुकानदार", com.mecheri636.offline.ui.catalog.PanIndiaStrings.forCode("hi").seller)
        assertEquals("వிற்பனையாளர்".replace("వ", "வ"), com.mecheri636.offline.ui.catalog.PanIndiaStrings.forCode("ta").seller)
        assertEquals("বিক্রেতা", com.mecheri636.offline.ui.catalog.PanIndiaStrings.forCode("bn").seller)
    }

    @Test
    fun all160ProduceTranslatedAcrossAll23PanIndiaLanguages() {
        val f = listOf(java.io.File("src/main/assets/produce_i18n.tsv"), java.io.File("app/src/main/assets/produce_i18n.tsv")).first { it.exists() }
        com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.loadFromText(f.readText(Charsets.UTF_8))
        val all = com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.ALL_LANGUAGES
        for (pid in 1..160) {
            all.forEach { spec ->
                val nm = com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode(spec.code, pid, "ItemEn", "பொருள்")
                assertTrue("Missing name for pid=$pid lang=${spec.code}", nm.isNotBlank() && nm != "ItemEn" || spec.code == "en")
            }
        }
        assertEquals("देसी टमाटर", com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode("hi", 1, "Tomato", "நாட்டு தக்காளி"))
        assertEquals("నాటు టమాటా", com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode("te", 1, "Tomato", "நாட்டு தக்காளி"))
        assertEquals("দেশি টমেটো", com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode("bn", 1, "Tomato", "நாட்டு தக்காளி"))
    }

    @Test
    fun systemCameraQrDownsampleMathCovers2MpTo64Mp() {
        val m = com.mecheri636.offline.qr.SystemCameraQrMath
        assertEquals(1, m.computeSampleSize(1600, 1200))
        assertEquals(2, m.computeSampleSize(3280, 2464))
        assertEquals(4, m.computeSampleSize(4624, 3472))
        assertEquals(8, m.computeSampleSize(9248, 6944))
        assertEquals(1, m.computeSampleSize(0, 0))
    }
}
