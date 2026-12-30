package com.mecheri636.offline.qr

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.mecheri636.offline.ui.theme.rememberAdaptiveLayout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.Result as ZxingResult
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@Composable
fun OfflineQrScannerScreen(
    title: String = "Offline QR Scanner",
    onQrComplete: (String) -> Unit,
    onCancel: () -> Unit,
    preFilter: ((String) -> String?)? = null,
    allowBarcodes: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCam by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchOn by remember { mutableStateOf(false) }
    var glareOn by remember { mutableStateOf(false) }
    var zoomVal by remember { mutableFloatStateOf(1.0f) }
    var camRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var lenses by remember { mutableStateOf<List<ScannerLensOption>>(emptyList()) }
    var activeLensKey by remember { mutableStateOf(ScannerCameraHelper.loadSavedLensKey(context)) }
    var isPaused by remember { mutableStateOf(false) }
    var watchdogAlert by remember { mutableStateOf(false) }
    var alertText by remember { mutableStateOf<String?>(null) }
    var upiInfo by remember { mutableStateOf<ParsedUpiPayment?>(null) }
    var statusMsg by remember { mutableStateOf("Align QR in frame (100% offline)") }
    var frameProgress by remember { mutableStateOf<MultiFrameQrAssembler.Result.Progress?>(null) }
    var manualText by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }

    val assembler = remember { MultiFrameQrAssembler() }
    val ltfAssembler = remember { LtFountainAssembler() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val isDisposed = remember { AtomicBoolean(false) }
    val lastActivityMs = remember { AtomicLong(System.currentTimeMillis()) }
    var ltfActive by remember { mutableStateOf(false) }
    val lastMultiFrameMs = remember { AtomicLong(0L) }

    val activeLens = remember(lenses, activeLensKey) {
        lenses.firstOrNull { it.key == activeLensKey }
            ?: lenses.firstOrNull()
            ?: ScannerLensOption("BACK_1X", "1x", null, false, 1.0f)
    }

    fun touchActivity() { lastActivityMs.set(System.currentTimeMillis()) }

    fun switchToFallbackLens() {
        val next = lenses.firstOrNull { it.key != activeLens.key && it.isFront }
            ?: lenses.firstOrNull { it.key != activeLens.key && it.key == "BACK_WIDE" }
            ?: lenses.firstOrNull { it.key != activeLens.key }
        if (next != null) {
            watchdogAlert = false
            activeLensKey = next.key
            zoomVal = next.targetZoom
            touchActivity()
            statusMsg = "Switched to ${next.label} lens"
        }
    }

    fun handleRaw(raw: String) {
        touchActivity()
        if (allowBarcodes && com.mecheri636.offline.domain.ScaleBarcodeParser.looksLikeProductBarcode(raw)) {
            ScannerCameraHelper.saveWorkingLensKey(context, activeLens.key)
            statusMsg = "Barcode: $raw"
            onQrComplete(raw.trim())
            return
        }
        val nowMs = System.currentTimeMillis()
        val inActiveLtf = ltfActive && frameProgress != null && (nowMs - lastMultiFrameMs.get() < 6_000L)
        val inActiveMulti = !ltfActive && frameProgress != null && (nowMs - lastMultiFrameMs.get() < 6_000L)
        when (val v = QrFirewall.inspect(raw)) {
            is QrFirewallVerdict.AllowedMecheri -> {
                alertText = null
                upiInfo = null
                if (v.payload.startsWith(LtFountainQrCodec.PREFIX_LTF)) {
                    assembler.reset()
                    when (val ltfRes = ltfAssembler.feed(v.payload)) {
                        is LtFountainAssembler.Result.Progress -> {
                            ltfActive = true
                            lastMultiFrameMs.set(nowMs)
                            frameProgress = MultiFrameQrAssembler.Result.Progress(
                                received = ltfRes.solvedBlocks.coerceAtMost(ltfRes.totalBlocks),
                                total = ltfRes.totalBlocks.coerceAtLeast(1)
                            )
                            statusMsg = "Fountain ${ltfRes.solvedBlocks}/${ltfRes.totalBlocks} (${ltfRes.receivedDroplets} scans) — hold steady"
                        }
                        is LtFountainAssembler.Result.Complete -> {
                            ltfActive = false
                            frameProgress = null
                            val rebuiltS2 = VariantMatrixQrCodec.PREFIX_S2 + QrCodec.encodeBase45(ltfRes.payload)
                            val rej = preFilter?.invoke(rebuiltS2)
                            if (rej != null) {
                                alertText = rej; statusMsg = rej
                            } else {
                                ScannerCameraHelper.saveWorkingLensKey(context, activeLens.key)
                                statusMsg = "Verified Fountain (${ltfRes.payload.size} B)"
                                onQrComplete(rebuiltS2)
                            }
                        }
                        else -> {
                            if (ltfActive) lastMultiFrameMs.set(nowMs)
                            statusMsg = "Reading fountain frames..."
                        }
                    }
                    return
                }
                if (inActiveLtf) {
                    statusMsg = "Ignored stray QR — hold steady on moving QR (${frameProgress?.received ?: 0}/${frameProgress?.total ?: 0})"
                    return
                }
                ltfActive = false
                ltfAssembler.reset()
                when (val assembled = assembler.feed(v.payload)) {
                    is MultiFrameQrAssembler.Result.Progress -> {
                        lastMultiFrameMs.set(nowMs)
                        frameProgress = assembled
                        statusMsg = "Frame ${assembled.received} of ${assembled.total} — hold steady"
                    }
                    is MultiFrameQrAssembler.Result.Complete -> {
                        frameProgress = null
                        when (val finalVerdict = QrFirewall.inspect(assembled.fullPayload)) {
                            is QrFirewallVerdict.AllowedMecheri -> {
                                val rej = preFilter?.invoke(finalVerdict.payload)
                                if (rej != null) {
                                    alertText = rej; statusMsg = rej
                                } else {
                                    ScannerCameraHelper.saveWorkingLensKey(context, activeLens.key)
                                    statusMsg = "Verified (${finalVerdict.payload.length} chars)"
                                    onQrComplete(finalVerdict.payload)
                                }
                            }
                            is QrFirewallVerdict.AllowedUpi -> {
                                upiInfo = finalVerdict.upi
                                statusMsg = "UPI: ${finalVerdict.upi.vpa}"
                            }
                            is QrFirewallVerdict.Blocked -> {
                                alertText = "${finalVerdict.reason}: ${finalVerdict.preview}"
                                statusMsg = "Blocked unsafe QR"
                            }
                        }
                    }
                }
            }
            is QrFirewallVerdict.AllowedUpi -> {
                if (inActiveLtf || inActiveMulti) {
                    statusMsg = "Ignored nearby UPI QR — hold steady (${frameProgress?.received ?: 0}/${frameProgress?.total ?: 0})"
                    return
                }
                ltfActive = false; alertText = null; frameProgress = null; assembler.reset(); ltfAssembler.reset()
                upiInfo = v.upi; statusMsg = "UPI: ${v.upi.vpa}"
            }
            is QrFirewallVerdict.Blocked -> {
                if (inActiveLtf || inActiveMulti) {
                    statusMsg = "Ignored stray QR — hold steady (${frameProgress?.received ?: 0}/${frameProgress?.total ?: 0})"
                    return
                }
                upiInfo = null
                alertText = "${v.reason}: ${v.preview}"
                statusMsg = "Blocked unsafe QR"
            }
        }
    }

    val reqCam = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> hasCam = ok }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            touchActivity()
            statusMsg = "Scanning image..."
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { ScannerCameraHelper.decodeQrFromImageUri(context, uri) }
                if (!decoded.isNullOrBlank()) handleRaw(decoded)
                else { alertText = "No QR found in image"; statusMsg = "Try a clearer screenshot" }
            }
        }
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = File(context.cacheDir, SystemCameraQrMath.CACHE_FILE_NAME)
        if (!ok || !f.exists() || f.length() <= 0L) {
            runCatching { if (f.exists()) f.delete() }
            statusMsg = "Align QR in frame (100% offline)"
            scope.launch { delay(250L); isPaused = false }
        } else {
            touchActivity()
            statusMsg = "Scanning photo..."
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { decodeQrFromFileDownsampled(f) }
                if (!decoded.isNullOrBlank()) {
                    handleRaw(decoded)
                    isPaused = false
                } else {
                    delay(250L); isPaused = false
                    alertText = "No QR found in photo"
                    statusMsg = "Try closer or clearer photo"
                }
            }
        }
    }

    fun launchSystemCamera() {
        touchActivity()
        isPaused = true
        runCatching { camRef?.cameraControl?.enableTorch(false) }
        runCatching { cameraProviderRef?.unbindAll() }
        camRef = null
        runCatching {
            val f = File(context.cacheDir, SystemCameraQrMath.CACHE_FILE_NAME)
            if (f.exists()) f.delete()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
            statusMsg = "Opening phone camera..."
            takePhoto.launch(uri)
        }.onFailure {
            isPaused = false
            alertText = "System camera unavailable — use Live or Img"
            statusMsg = "Align QR in frame (100% offline)"
        }
    }

    LaunchedEffect(Unit) { if (!hasCam) reqCam.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(alertText) { if (alertText != null) { delay(2200L); alertText = null } }

    LaunchedEffect(hasCam, previewViewRef) {
        if (!hasCam || previewViewRef == null || cameraProviderRef != null) return@LaunchedEffect
        val fut = ProcessCameraProvider.getInstance(context)
        fut.addListener({
            if (isDisposed.get()) return@addListener
            val prov = runCatching { fut.get() }.getOrNull() ?: return@addListener
            cameraProviderRef = prov
            val found = ScannerCameraHelper.discoverLenses(prov)
            lenses = found
            val chosen = found.firstOrNull { it.key == activeLensKey } ?: found.firstOrNull()
            if (chosen != null) { activeLensKey = chosen.key; zoomVal = chosen.targetZoom }
        }, ContextCompat.getMainExecutor(context))
    }

    LaunchedEffect(cameraProviderRef, previewViewRef, activeLensKey, isPaused, hasCam, lenses.size) {
        val prov = cameraProviderRef ?: return@LaunchedEffect
        val pv = previewViewRef ?: return@LaunchedEffect
        if (!hasCam || isPaused) {
            runCatching { camRef?.cameraControl?.enableTorch(false) }
            runCatching { prov.unbindAll() }
            camRef = null
            return@LaunchedEffect
        }
        val lens = lenses.firstOrNull { it.key == activeLensKey } ?: activeLens
        watchdogAlert = false
        val prev = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
        val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to if (allowBarcodes) listOf(
                        BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
                        BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.RSS_EXPANDED,
                        BarcodeFormat.QR_CODE
                    ) else listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.ALSO_INVERTED to true
                )
            )
        }
        val frameCounter = AtomicInteger(0)
        val lastProcMs = AtomicLong(0L)
        val blackSinceMs = AtomicLong(0L)
        val watchdogSent = AtomicBoolean(false)
        var reusableYuv = ByteArray(0)
        var lastDecodeMs = 0L
        var lastText = ""

        @Suppress("DEPRECATION")
        val ana = ImageAnalysis.Builder()
            .setTargetResolution(ScannerCameraHelper.recommendedAnalysisSize(context))
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build().also { a ->
                a.setAnalyzer(analysisExecutor) { proxy ->
                    try {
                        if (isDisposed.get()) return@setAnalyzer
                        val now = System.currentTimeMillis()
                        if (ScannerOpticalMath.shouldSkipForThermalFps(now, lastProcMs.get())) return@setAnalyzer
                        lastProcMs.set(now)
                        val plane = proxy.planes[0]
                        val w = proxy.width; val h = proxy.height
                        reusableYuv = extractLuminanceInto(plane, w, h, reusableYuv)
                        if (ScannerOpticalMath.isBlackFrame(reusableYuv)) {
                            blackSinceMs.compareAndSet(0L, now)
                            if (ScannerOpticalMath.shouldTriggerBlackWatchdog(blackSinceMs.get(), now) && watchdogSent.compareAndSet(false, true)) {
                                ContextCompat.getMainExecutor(context).execute { if (!isDisposed.get()) watchdogAlert = true }
                            }
                            return@setAnalyzer
                        } else {
                            blackSinceMs.set(0L)
                        }
                        val roi = ScannerOpticalMath.computeScanRoi(w, h, frameCounter.getAndIncrement())
                        val res = decodeYuvRoi(reader, reusableYuv, w, h, roi, false)
                            ?: if (lens.isFront) decodeYuvRoi(reader, reusableYuv, w, h, roi, true) else null
                        if (res != null) {
                            val pts = res.resultPoints?.filterNotNull().orEmpty()
                            if (pts.size >= 2) {
                                val span = pts.maxOf { it.x } - pts.minOf { it.x }
                                val maxZ = camRef?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 3.0f
                                val nextZ = ScannerOpticalMath.nextAutoZoomRatio(zoomVal, span, w, maxZ)
                                if (nextZ != null) ContextCompat.getMainExecutor(context).execute { if (!isDisposed.get()) zoomVal = nextZ }
                            }
                            val txt = res.text ?: ""
                            if (txt.isNotBlank() && (txt != lastText || now - lastDecodeMs > 700L)) {
                                lastText = txt; lastDecodeMs = now
                                ContextCompat.getMainExecutor(context).execute { if (!isDisposed.get()) handleRaw(txt) }
                            }
                        }
                    } catch (_: Exception) {
                    } finally {
                        proxy.close()
                    }
                }
            }
        runCatching {
            prov.unbindAll()
            camRef = prov.bindToLifecycle(lifecycleOwner, ScannerCameraHelper.selectorForLens(lens), prev, ana)
            zoomVal = lens.targetZoom
        }.onFailure {
            alertText = "Lens ${lens.label} unavailable — switching"
            switchToFallbackLens()
        }
    }

    LaunchedEffect(torchOn, camRef, activeLens.isFront) {
        if (activeLens.isFront) {
            ScannerCameraHelper.setWindowBrightness(
                context,
                if (torchOn) 0.95f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            )
        } else {
            ScannerCameraHelper.setWindowBrightness(context, WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            val cam = camRef ?: return@LaunchedEffect
            if (cam.cameraInfo.hasFlashUnit()) runCatching { cam.cameraControl.enableTorch(torchOn) }
        }
    }

    LaunchedEffect(zoomVal, camRef) {
        val cam = camRef ?: return@LaunchedEffect
        val zs = cam.cameraInfo.zoomState.value
        val clamped = zoomVal.coerceIn(zs?.minZoomRatio ?: 1.0f, zs?.maxZoomRatio ?: 3.0f)
        runCatching { cam.cameraControl.setZoomRatio(clamped) }
    }

    LaunchedEffect(glareOn, camRef, isPaused) {
        val cam = camRef ?: return@LaunchedEffect
        val exp = cam.cameraInfo.exposureState
        if (!exp.isExposureCompensationSupported) return@LaunchedEffect
        if (!glareOn || isPaused) {
            runCatching { cam.cameraControl.setExposureCompensationIndex(0) }
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (isActive) {
            val idx = ScannerOpticalMath.nextExposureIndex(
                System.currentTimeMillis() - start,
                exp.exposureCompensationRange.lower,
                exp.exposureCompensationRange.upper
            )
            runCatching { cam.cameraControl.setExposureCompensationIndex(idx) }
            delay(ScannerOpticalMath.EV_BRACKET_STEP_MS)
        }
    }

    LaunchedEffect(isPaused, hasCam) {
        if (!hasCam || isPaused) return@LaunchedEffect
        while (isActive) {
            delay(1000L)
            if (ScannerOpticalMath.isIdleTimeoutExceeded(System.currentTimeMillis(), lastActivityMs.get())) {
                isPaused = true
                statusMsg = "Paused (Thermal Shield) — Tap preview to resume"
                break
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            isDisposed.set(true)
            ScannerCameraHelper.setWindowBrightness(context, WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            runCatching { camRef?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            camRef = null; cameraProviderRef = null
            runCatching { analysisExecutor.shutdown() }
        }
    }

    val adaptive = rememberAdaptiveLayout()
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(if (adaptive.isCompactHeight) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (adaptive.isCompactHeight) 4.dp else 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            OutlinedButton({ launchSystemCamera() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text("📸 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cam", "கேமரா"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            OutlinedButton({ pickImage.launch(arrayOf("image/*")) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text("🖼️ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Img", "படம்"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            TextButton(onClick = onCancel, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) { Text("✕", fontWeight = FontWeight.Bold) }
        }

        if (lenses.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                lenses.forEach { l ->
                    FilterChip(
                        selected = activeLens.key == l.key,
                        onClick = { activeLensKey = l.key; zoomVal = l.targetZoom; isPaused = false; touchActivity() },
                        label = {
                            val dispLens = when {
                                l.label.equals("Front", ignoreCase = true) -> com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Front", "முன்பக்கம்")
                                l.label.equals("Macro", ignoreCase = true) -> com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Macro", "மேக்ரோ")
                                else -> l.label.replace("x", "×")
                            }
                            Text(dispLens, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    )
                }
                FilterChip(
                    selected = glareOn,
                    onClick = { glareOn = !glareOn; touchActivity() },
                    label = { Text(if (glareOn) "☀ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Glare ON", "ஒளி ஆன்") else "☀ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Glare", "ஒளி"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                )
            }
        }

        if (watchdogAlert) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Dark/blocked lens (>2.5s)", "இருட்டான/மறைக்கப்பட்ட லென்ஸ் (>2.5s)"), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Button({ switchToFallbackLens() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Switch Lens", "லென்ஸ் மாற்று"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
            }
        }

        frameProgress?.let { fp ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Frame ${fp.received} of ${fp.total} / பிரேம் ${fp.received}/${fp.total}", fontWeight = FontWeight.Bold)
                        TextButton({ assembler.reset(); ltfAssembler.reset(); frameProgress = null; statusMsg = "Align QR in frame (100% offline)" }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Reset", "மீட்டமை")) }
                    }
                    LinearProgressIndicator(progress = { fp.received.toFloat() / fp.total.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (alertText != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(alertText!!, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
            }
        }

        upiInfo?.let { u ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${u.payeeName} (${u.vpa})", fontWeight = FontWeight.Bold)
                    u.amountPaise?.let { Text("Amt: Rs. ${"%.2f".format(it / 100.0)}") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Payments disabled (offline note tool only)", "பணப் பரிமாற்றம் இல்லை (ஆஃப்லைன் குறிப்பேடு மட்டும்)"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        OutlinedButton({
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("UPI", u.vpa))
                        }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Copy ID", "ஐடி நகலெடு"), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                    }
                }
            }
        }

        if (!hasCam) {
            Button({ reqCam.launch(Manifest.permission.CAMERA) }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Grant Camera Permission", "கேமரா அனுமதி வழங்கு"), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        } else {
            val ringActive = activeLens.isFront && torchOn
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(if (ringActive) 16.dp else 2.dp, if (ringActive) Color.White else MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            post { previewViewRef = this }
                        }
                    }
                )
                if (isPaused) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f))
                            .clickable { touchActivity(); isPaused = false; statusMsg = "Resumed (${activeLens.label})" },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Camera Paused (40°C Thermal Shield)", "கேமரா நிறுத்தப்பட்டது (40°C வெப்ப பாதுகாப்பு)"), color = Color.White, fontWeight = FontWeight.Bold)
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Tap anywhere here to Resume", "தொடர இங்கே எங்காவது தட்டவும்"), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                ) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(statusMsg, statusMsg), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton({ torchOn = !torchOn; touchActivity() }, Modifier.weight(1f)) {
                Text(if (activeLens.isFront) (if (torchOn) "💡 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Ring ON", "ரிங் ஆன்") else "💡 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Ring", "ரிங்")) else (if (torchOn) "🔦 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Torch ON", "டார்ச் ஆன்") else "🔦 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Torch", "டார்ச்")), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            OutlinedButton({ zoomVal = if (zoomVal < 1.7f) 2.0f else if (zoomVal < 2.4f) 2.5f else 1.0f; touchActivity() }, Modifier.weight(1f)) {
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Zoom", "ஜூம்") + " ${"%.1f".format(zoomVal)}×", fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            OutlinedButton({ showManual = !showManual; touchActivity() }, Modifier.weight(1f)) {
                Text(if (showManual) com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Hide", "மறை") else com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Paste", "ஒட்டு"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }

        if (showManual) {
            OutlinedTextField(manualText, { manualText = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("QR payload", "QR தரவு")) }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
            Button({ if (manualText.isNotBlank()) handleRaw(manualText.trim()) }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Verify & Process", "சரிபார்த்து செயலாக்கு")) }
        }
    }
}

private fun decodeYuvRoi(
    reader: MultiFormatReader,
    yuv: ByteArray,
    w: Int,
    h: Int,
    roi: RoiRect,
    reverseHorizontal: Boolean
): ZxingResult? = try {
    val src = PlanarYUVLuminanceSource(yuv, w, h, roi.left, roi.top, roi.width, roi.height, reverseHorizontal)
    reader.decodeWithState(BinaryBitmap(HybridBinarizer(src)))
} catch (_: Exception) {
    null
} finally {
    reader.reset()
}

private fun extractLuminanceInto(plane: ImageProxy.PlaneProxy, width: Int, height: Int, existing: ByteArray): ByteArray {
    val size = width * height
    val out = if (existing.size == size) existing else ByteArray(size)
    val buf = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    buf.rewind()
    val limit = buf.limit()
    if (pixelStride == 1 && rowStride == width && limit >= size) {
        buf.get(out, 0, size)
    } else if (pixelStride == 1) {
        for (y in 0 until height) {
            val rowStart = y * rowStride
            if (rowStart >= limit) break
            buf.position(rowStart)
            buf.get(out, y * width, minOf(width, limit - rowStart))
        }
    } else {
        for (y in 0 until height) {
            val rowStart = y * rowStride
            val outRow = y * width
            for (x in 0 until width) {
                val pos = rowStart + x * pixelStride
                if (pos >= limit) break
                out[outRow + x] = buf.get(pos)
            }
        }
    }
    return out
}


object SystemCameraQrMath {
    const val CACHE_FILE_NAME = "qr_sys_cam.jpg"
    const val MAX_DECODE_SIDE_PX = 1800

    fun computeSampleSize(srcW: Int, srcH: Int, maxSide: Int = MAX_DECODE_SIDE_PX): Int {
        if (srcW <= 0 || srcH <= 0 || maxSide <= 0) return 1
        var sample = 1
        val longest = maxOf(srcW, srcH)
        while ((longest / sample) > maxSide) {
            sample *= 2
        }
        return sample
    }
}

private fun decodeQrFromFileDownsampled(file: File): String? {
    var bmp: Bitmap? = null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = SystemCameraQrMath.computeSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decodedBmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        bmp = decodedBmp
        val w = decodedBmp.width
        val h = decodedBmp.height
        val pixels = IntArray(w * h)
        decodedBmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val src = RGBLuminanceSource(w, h, pixels)
        val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                    DecodeHintType.ALSO_INVERTED to true
                )
            )
        }
        try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))).text
        } catch (_: Exception) {
            reader.reset()
            try {
                reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(src))).text
            } catch (_: Exception) {
                null
            }
        } finally {
            reader.reset()
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { bmp?.recycle() }
        runCatching { if (file.exists()) file.delete() }
    }
}
