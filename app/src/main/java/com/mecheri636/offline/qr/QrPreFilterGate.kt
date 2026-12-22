package com.mecheri636.offline.qr

enum class QrScanMode { BUYER_SHOP_BOARD, BUYER_RECEIPT, SELLER_CART, SOS_RELAY }
sealed class QrGateResult {
    data class Allow(val payload: String) : QrGateResult()
    data class Reject(val message: String) : QrGateResult()
}

class QrPreFilterGate(private val dupMs: Long = 60_000L, private val maxH: Int = 5) {
    private val recent = ArrayDeque<Pair<Int, Long>>()
    fun clearRecent() { recent.clear() }
    fun evaluate(m: QrScanMode, p: String, now: Long = System.currentTimeMillis()): QrGateResult {
        val h = QrCodec.peekHeader(p)
        val ok = when (m) {
            QrScanMode.BUYER_SHOP_BOARD -> h in setOf("S1", "S2", "S1_BIN", "S2_BIN", "S2D_BIN", "LTF_BIN", "M636S3")
            QrScanMode.BUYER_RECEIPT -> h in setOf("R1", "R2", "R1_BIN")
            QrScanMode.SELLER_CART -> h in setOf("C1", "C2", "B1_BIN", "B2_BIN", "M636C3")
            QrScanMode.SOS_RELAY -> h in setOf("X1", "B1", "X3")
        }
        if (!ok) return QrGateResult.Reject("Ignored wrong QR ($h)")
        while (recent.isNotEmpty() && now - recent.first().second > dupMs) recent.removeFirst()
        val hc = p.hashCode()
        if (recent.any { it.first == hc }) return QrGateResult.Reject("Duplicate QR (60s)")
        if (recent.size >= maxH) recent.removeFirst()
        recent.addLast(hc to now)
        return QrGateResult.Allow(p)
    }
}
