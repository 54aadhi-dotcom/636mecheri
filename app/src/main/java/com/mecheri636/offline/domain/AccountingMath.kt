package com.mecheri636.offline.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SettlementCalc(
    val collectedPaise: Long,
    val variancePaise: Long,
    val isOverpaid: Boolean,
    val paymentStatus: String,
    val varianceReason: String
)

object AccountingMath {
    private val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun istDayKey(epochMs: Long, compact: Boolean = false): String {
        val pattern = if (compact) "yyyyMMdd" else "yyyy-MM-dd"
        return SimpleDateFormat(pattern, Locale.US).apply { timeZone = IST }.format(Date(epochMs))
    }

    fun istDayBoundsMs(epochMs: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance(IST).apply { timeInMillis = epochMs }
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
        return start to cal.timeInMillis
    }

    fun shouldSyncSingleShopExpense(matchCount: Int): Boolean = matchCount == 1

    fun computeSettlement(
        totalPaise: Long,
        mode: String,
        cashPaise: Long,
        upiPaise: Long,
        requestedReason: String = "EXACT"
    ): SettlementCalc {
        val safeTotal = totalPaise.coerceAtLeast(0L)
        val collected = when (mode) {
            "UDHAAR" -> 0L
            "CASH" -> cashPaise.coerceAtLeast(0L)
            "UPI" -> upiPaise.coerceAtLeast(0L)
            else -> cashPaise.coerceAtLeast(0L) + upiPaise.coerceAtLeast(0L)
        }
        val variance = safeTotal - collected
        val overpaid = collected > safeTotal
        val status = when {
            mode == "UDHAAR" -> "PENDING_PAYMENT"
            requestedReason == "FAKE_UPI" -> "UPI_PENDING"
            collected >= safeTotal -> "PAID"
            else -> "PARTIAL"
        }
        val reason = when {
            mode == "UDHAAR" -> "UDHAAR_DUE"
            overpaid -> "OVERPAID"
            variance == 0L -> "EXACT"
            requestedReason == "EXACT" || requestedReason == "NONE" -> "SHORT_CASH"
            else -> requestedReason
        }
        return SettlementCalc(collected, variance, overpaid, status, reason)
    }

    fun computeSignedUdhaarDelta(oldDuePaise: Long, newDuePaise: Long): Long =
        newDuePaise.coerceAtLeast(0L) - oldDuePaise.coerceAtLeast(0L)
}
