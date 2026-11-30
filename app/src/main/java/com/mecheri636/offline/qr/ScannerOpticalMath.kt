package com.mecheri636.offline.qr

data class RoiRect(val left: Int, val top: Int, val width: Int, val height: Int)

object ScannerOpticalMath {
    const val THERMAL_MIN_FRAME_INTERVAL_MS = 72L // ~13.8 fps (12-15 fps target)
    const val IDLE_AUTO_PAUSE_MS = 20_000L
    const val BLACK_WATCHDOG_MS = 2_500L
    const val EV_BRACKET_STEP_MS = 900L

    // 60% center-ROI on frames 0, 1; full frame on every 3rd frame (frame % 3 == 2).
    fun computeScanRoi(width: Int, height: Int, frameIndex: Int): RoiRect {
        if (width <= 0 || height <= 0) return RoiRect(0, 0, 0, 0)
        if (frameIndex % 3 == 2) return RoiRect(0, 0, width, height)
        val roiW = ((width * 3) / 5).coerceIn(1, width)
        val roiH = ((height * 3) / 5).coerceIn(1, height)
        return RoiRect((width - roiW) / 2, (height - roiH) / 2, roiW, roiH)
    }

    fun shouldSkipForThermalFps(
        nowMs: Long,
        lastProcessedMs: Long,
        minIntervalMs: Long = THERMAL_MIN_FRAME_INTERVAL_MS
    ): Boolean = lastProcessedMs > 0L && (nowMs - lastProcessedMs) < minIntervalMs

    fun isIdleTimeoutExceeded(
        nowMs: Long,
        lastActivityMs: Long,
        timeoutMs: Long = IDLE_AUTO_PAUSE_MS
    ): Boolean = lastActivityMs > 0L && (nowMs - lastActivityMs) >= timeoutMs

    // Glare-adaptive EV bracketing: -1 EV -> -2 EV -> 0 EV every 900 ms.
    fun nextExposureIndex(elapsedMs: Long, minIdx: Int, maxIdx: Int): Int {
        if (minIdx >= maxIdx) return 0
        val phase = ((elapsedMs.coerceAtLeast(0L) / EV_BRACKET_STEP_MS) % 3L).toInt()
        val desired = when (phase) {
            0 -> -1
            1 -> -2
            else -> 0
        }
        return desired.coerceIn(minIdx, maxIdx)
    }

    // Auto-zoom assist when QR finder span < 18% of frame width.
    fun nextAutoZoomRatio(
        currentZoom: Float,
        qrSpanPx: Float,
        frameWidthPx: Int,
        maxZoom: Float
    ): Float? {
        if (frameWidthPx <= 0 || qrSpanPx <= 0f) return null
        if (qrSpanPx / frameWidthPx.toFloat() >= 0.18f) return null
        val target = when {
            currentZoom < 1.5f -> 1.8f
            currentZoom < 2.2f -> 2.5f
            else -> return null
        }
        val clamped = target.coerceAtMost(maxZoom)
        return if (clamped > currentZoom + 0.05f) clamped else null
    }

    // Detects obstructed / dead / shattered black sensor frames.
    fun isBlackFrame(yBytes: ByteArray, sampleStride: Int = 64): Boolean {
        if (yBytes.isEmpty()) return true
        val step = sampleStride.coerceAtLeast(1)
        var sum = 0L
        var count = 0
        var i = 0
        while (i < yBytes.size) {
            sum += (yBytes[i].toInt() and 0xFF)
            count++
            i += step
        }
        return count == 0 || (sum.toFloat() / count.toFloat()) < 8.0f
    }

    fun shouldTriggerBlackWatchdog(
        blackSinceMs: Long,
        nowMs: Long,
        thresholdMs: Long = BLACK_WATCHDOG_MS
    ): Boolean = blackSinceMs > 0L && (nowMs - blackSinceMs) >= thresholdMs
}
