package com.mecheri636.offline.qr
import android.graphics.*
import android.util.LruCache
import com.google.zxing.*
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
object QrBitmapGenerator {
 private val c = LruCache<String, Bitmap>(4)
 fun generate(s: String, sz: Int = 512): Bitmap {
  val k = "${s.hashCode()}_${s.length}_$sz"
  c.get(k)?.let { if (!it.isRecycled) return it }
  val h = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2)
  val m = QRCodeWriter().encode(s, BarcodeFormat.QR_CODE, sz, sz, h)
  val p = IntArray(sz * sz) { i -> if (m.get(i % sz, i / sz)) Color.BLACK else Color.WHITE }
  return Bitmap.createBitmap(sz, sz, Bitmap.Config.RGB_565).apply { setPixels(p, 0, sz, 0, 0, sz, sz); c.put(k, this) }
 }
}
