package com.mecheri636.offline.qr

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.net.Uri
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

data class ScannerLensOption(
    val key: String,
    val label: String,
    val cameraId: String?,
    val isFront: Boolean,
    val targetZoom: Float = 1.0f
)

object ScannerCameraHelper {
    private const val PREF_FILE = "mecheri636_scanner"
    private const val KEY_LAST_LENS = "last_working_lens"

    fun loadSavedLensKey(context: Context): String =
        context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .getString(KEY_LAST_LENS, "BACK_1X") ?: "BACK_1X"

    fun saveWorkingLensKey(context: Context, key: String) {
        context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_LENS, key).apply()
    }

    fun recommendedAnalysisSize(context: Context): Size {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return if (am?.isLowRamDevice == true) Size(640, 480) else Size(1280, 720)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun discoverLenses(provider: ProcessCameraProvider): List<ScannerLensOption> {
        val out = mutableListOf<ScannerLensOption>()
        var backAdded = false
        var backMinZoom = 1.0f
        var backMaxZoom = 1.0f
        var backMainId: String? = null
        var frontId: String? = null
        var extraBackCount = 0

        for (info in provider.availableCameraInfos) {
            val c2 = runCatching { Camera2CameraInfo.from(info) }.getOrNull() ?: continue
            val cid = c2.cameraId
            val facing = c2.getCameraCharacteristic(CameraCharacteristics.LENS_FACING)
            val minFocus = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val zs = info.zoomState.value
            when (facing) {
                CameraCharacteristics.LENS_FACING_BACK -> {
                    if (!backAdded) {
                        backAdded = true
                        backMainId = cid
                        backMinZoom = zs?.minZoomRatio ?: 1.0f
                        backMaxZoom = zs?.maxZoomRatio ?: 2.0f
                        out.add(ScannerLensOption("BACK_1X", "1x", cid, false, 1.0f))
                    } else {
                        extraBackCount++
                        val lbl = if (minFocus >= 15f) "Macro" else "Cam$extraBackCount"
                        out.add(ScannerLensOption("BACK_ID_$cid", lbl, cid, false, 1.0f))
                    }
                }
                CameraCharacteristics.LENS_FACING_FRONT -> {
                    if (frontId == null) frontId = cid
                }
            }
        }
        // Layer 2: Logical Zoom-Bridge Bypass for OEM ROMs that hide physical sensors
        if (backAdded && backMinZoom < 0.9f) {
            out.add(0, ScannerLensOption("BACK_WIDE", "0.6x", backMainId, false, backMinZoom.coerceAtLeast(0.5f)))
        }
        if (backAdded && backMaxZoom >= 2.0f) {
            out.add(ScannerLensOption("BACK_2X", "2x", backMainId, false, 2.0f))
        }
        if (frontId != null) {
            out.add(ScannerLensOption("FRONT", "Front", frontId, true, 1.0f))
        }
        if (out.isEmpty()) {
            out.add(ScannerLensOption("BACK_1X", "1x", null, false, 1.0f))
        }
        return out
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun selectorForLens(lens: ScannerLensOption): CameraSelector {
        val cid = lens.cameraId
        if (cid != null) {
            return CameraSelector.Builder()
                .addCameraFilter { infos ->
                    val exact = infos.filter { runCatching { Camera2CameraInfo.from(it).cameraId == cid }.getOrDefault(false) }
                    exact.ifEmpty { infos }
                }
                .build()
        }
        return if (lens.isFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    }

    fun setWindowBrightness(context: Context, brightness: Float) {
        val act = findActivity(context) ?: return
        runCatching {
            val lp = act.window.attributes
            lp.screenBrightness = brightness
            act.window.attributes = lp
        }
    }

    private fun findActivity(context: Context): Activity? {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    // Zero-permission gallery/screenshot QR fallback (ACTION_OPEN_DOCUMENT).
    fun decodeQrFromImageUri(context: Context, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null
        try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true,
                        DecodeHintType.ALSO_INVERTED to true
                    )
                )
            }
            val src = RGBLuminanceSource(w, h, pixels)
            try {
                reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))).text
            } catch (_: Exception) {
                reader.reset()
                reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(src))).text
            } finally {
                reader.reset()
            }
        } finally {
            bmp.recycle()
        }
    }.getOrNull()
}
