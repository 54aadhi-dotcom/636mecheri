package com.mecheri636.offline.qr

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrBitmapGenerator {
    private val cache = LruCache<String, Bitmap>(24)

    internal fun isQrAlphanumeric(s: String): Boolean {
        if (s.isEmpty()) return false
        for (i in s.indices) {
            val ch = s[i]
            val ok = (ch in '0'..'9') ||
                (ch in 'A'..'Z') ||
                ch == ' ' || ch == '$' || ch == '%' || ch == '*' ||
                ch == '+' || ch == '-' || ch == '.' || ch == '/' || ch == ':'
            if (!ok) return false
        }
        return true
    }

    fun generate(s: String, sz: Int = 512): Bitmap {
        val key = "${sz}_$s"
        cache.get(key)?.let { if (!it.isRecycled) return it }
        val hints = mutableMapOf<EncodeHintType, Any>(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4
        )
        // Omit UTF-8 for pure RFC 9285 Base45 payloads so ZXing uses compact QR Alphanumeric mode.
        if (!isQrAlphanumeric(s)) {
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
        }
        val m = QRCodeWriter().encode(s, BarcodeFormat.QR_CODE, sz, sz, hints)
        val pixels = IntArray(sz * sz) { i ->
            if (m.get(i % sz, i / sz)) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(sz, sz, Bitmap.Config.RGB_565).apply {
            setPixels(pixels, 0, sz, 0, 0, sz, sz)
            cache.put(key, this)
        }
    }
}
