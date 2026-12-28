package com.mecheri636.offline.ui.screens

import android.view.WindowManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.ShopFloorPowerMath
import com.mecheri636.offline.qr.ScannerCameraHelper
import com.mecheri636.offline.ui.catalog.*

@Composable
fun ControlCenterOverlayDialog(
    role: UserRole,
    eveningModeOn: Boolean,
    adminLocked: Boolean,
    todayOrders: Int,
    todayNetPaise: Long,
    buyerCartCount: Int,
    buyerReceiptCount: Int,
    oledDarkOn: Boolean,
    flip180On: Boolean,
    rawSellerItems: List<CatalogDisplayItem>,
    sellerScores: Map<Int, Int>,
    onToggleEvening: () -> Unit,
    onOpenPosOrScanner: () -> Unit,
    onSwitchShopOrRole: () -> Unit,
    onToggleOled: () -> Unit,
    onToggleFlip180: () -> Unit,
    onLockNow: () -> Unit,
    onOpenSurvival: () -> Unit,
    onDismiss: () -> Unit,
    shopName: String = "636mecheri",
    textScalePct: Int = 100,
    onTextScaleChange: (Int) -> Unit = {},
    privacyVeilOn: Boolean = false,
    onTogglePrivacyVeil: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    uiMode: UiExperienceMode = UiExperienceMode.BASIC,
    onUiModeChange: (UiExperienceMode) -> Unit = {},
    indiaLangCode: String = "ta",
    bilingualEn: Boolean = true,
    onIndiaLangChange: (String) -> Unit = {},
    onToggleBilingualEn: () -> Unit = {},
    zReportBodyProvider: ((ExportPaperSize) -> String)? = null,
    zReportHtmlRows: List<Pair<String, String>> = emptyList()
) {
    val ctx = LocalContext.current
    var qrBrightPct by remember { mutableIntStateOf(80) }
    var soundOn by remember { mutableStateOf(PosSoundFeedback.soundEnabled) }
    var openSec by remember { mutableStateOf<String?>(null) }
    var activeTool by remember { mutableStateOf("") }
    var showScaleDlg by remember { mutableStateOf(false) }
    var showPanLang by remember { mutableStateOf(false) }
    var showSymbolGuide by remember { mutableStateOf(false) }
    var showPrintSmsHub by remember { mutableStateOf(false) }
    val langStore = remember { LangModeStore(ctx) }
    var langMode by remember { mutableStateOf(langStore.load()) }
    val activeLang = remember(indiaLangCode) { PanIndiaLanguageEngine.byCode(indiaLangCode) }
    val L = remember(indiaLangCode) { PanIndiaStrings.forCode(indiaLangCode) }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(18.dp), tonalElevation = 8.dp, modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 640.dp)) {
            Column(Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("🎛️ ${shopName.ifBlank { "636mecheri" }}", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                        val pulse = if (role == UserRole.SELLER) {
                            "🧾 $todayOrders • ${if (adminLocked || privacyVeilOn) "₹****" else CatalogFilterEngine.formatRs(todayNetPaise)}"
                        } else {
                            val loy = ShopFloorPowerMath.computeLoyaltyProgress(buyerReceiptCount)
                            "🛍️ $buyerCartCount • ★${loy.stampsInCycle}/10"
                        }
                        Text(pulse, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onDismiss, Modifier.size(32.dp)) { Text("✕", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                }

                // Icon-First 2x4 Grid (All sub-panels start collapsed)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CcTile(if (role == UserRole.SELLER) "⚡" else "📷", if (role == UserRole.SELLER) L.pos else L.scanShop, false, Modifier.weight(1f)) { onOpenPosOrScanner(); onDismiss() }
                    CcTile(uiMode.badge, uiMode.labelEn, openSec == "MODE", Modifier.weight(1f)) { openSec = if (openSec == "MODE") null else "MODE" }
                    CcTile("Aa", "$textScalePct%", false, Modifier.weight(1f)) { showScaleDlg = true }
                    CcTile("🌐", activeLang.nativeName.take(6), false, Modifier.weight(1f)) { showPanLang = true }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CcTile("☀️", L.display, openSec == "DISP", Modifier.weight(1f)) { openSec = if (openSec == "DISP") null else "DISP" }
                    CcTile("🧮", L.tools, openSec == "TOOLS", Modifier.weight(1f)) { openSec = if (openSec == "TOOLS") null else "TOOLS" }
                    CcTile(if (privacyVeilOn) "🔒" else "👁️", L.privacy, privacyVeilOn, Modifier.weight(1f)) { onTogglePrivacyVeil() }
                    CcTile(if (role == UserRole.SELLER) "⚙️" else "🏪", if (role == UserRole.SELLER) L.admin else L.shops, false, Modifier.weight(1f)) {
                        if (role == UserRole.SELLER) { onOpenAdmin(); onDismiss() } else { onSwitchShopOrRole(); onDismiss() }
                    }
                }
                val hasLocalCrash = remember(openSec) {
                    !com.mecheri636.offline.security.OfflineCrashGuard.readLastCrash(ctx).isNullOrBlank()
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip({ showSymbolGuide = true }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔊👁️ Guide", "🔊👁️ Guide"), fontSize = 11.sp, maxLines = 1) })
                    FilterChip(
                        selected = openSec == "CRASH" || hasLocalCrash,
                        onClick = { openSec = if (openSec == "CRASH") null else "CRASH" },
                        label = {
                            Text(
                                if (hasLocalCrash) "🩺 Crash (!)" else "🩺 Crash Log",
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    )
                    AssistChip({ onOpenSurvival(); onDismiss() }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🛠 Survival", "🛠 Survival"), fontSize = 11.sp, maxLines = 1) })
                    AssistChip({ ScannerCameraHelper.setWindowBrightness(ctx, WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE); onLockNow(); onDismiss() }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔒 Lock", "🔒 Lock"), fontSize = 11.sp, maxLines = 1) })
                }

                // Pop-on-Touch Active Section (only 1 expanded at a time)
                when (openSec) {
                    "CRASH" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        var crashText by remember { mutableStateOf(com.mecheri636.offline.security.OfflineCrashGuard.readLastCrash(ctx)) }
                        var crashStatus by remember { mutableStateOf<String?>(null) }
                        val copiedMsg = PanIndiaStrings.biText("Copied full crash log!", "முழு crash பதிவு நகலெடுக்கப்பட்டது!")
                        val emptyMsg = PanIndiaStrings.biText("No crash log recorded.", "crash பதிவு இல்லை.")
                        val clearedMsg = PanIndiaStrings.biText("Crash log cleared.", "crash பதிவு அழிக்கப்பட்டது.")
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                PanIndiaStrings.biText("Offline Crash Log (0% Internet)", "ஆஃப்லைன் Crash பதிவு (0% இணையம்)"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            if (crashText.isNullOrBlank()) {
                                Text(
                                    PanIndiaStrings.biText(
                                        "0 crashes recorded on this phone. If the app ever closes unexpectedly, the full error log appears here for 1-tap copy.",
                                        "இதுவரை எந்த crash பதிவும் இல்லை. செயலி எப்போதாவது மூடினால், முழுப் பிழைப் பதிவு இங்கே 1-தட்டில் நகலெடுக்கக் கிடைக்கும்."
                                    ),
                                    fontSize = 11.sp
                                )
                            } else {
                                val preview = remember(crashText) {
                                    crashText.orEmpty().lines().take(10).joinToString(separator = System.lineSeparator())
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = preview,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        maxLines = 10,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            val ok = com.mecheri636.offline.security.OfflineCrashGuard.copyLastCrashToClipboard(ctx)
                                            crashStatus = if (ok) copiedMsg else emptyMsg
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(PanIndiaStrings.biText("Copy Crash Log", "பதிவு நகலெடு"), fontSize = 11.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            com.mecheri636.offline.security.OfflineCrashGuard.clearLastCrash(ctx)
                                            crashText = null
                                            crashStatus = clearedMsg
                                        },
                                        modifier = Modifier.weight(0.55f)
                                    ) {
                                        Text(PanIndiaStrings.biText("Clear", "அழி"), fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                            crashStatus?.let {
                                Text(it, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    "MODE" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UiExperienceMode.values().forEach { m ->
                                FilterChip(uiMode == m, { onUiModeChange(m) }, { Text("${m.badge} ${m.labelEn}", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    "DISP" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("☀️ QR Lux", "☀️ QR Lux"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton({ qrBrightPct = (qrBrightPct - 15).coerceIn(20, 100); ScannerCameraHelper.setWindowBrightness(ctx, qrBrightPct / 100f) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("←") }
                                    Text("$qrBrightPct%", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    FilledTonalButton({ qrBrightPct = (qrBrightPct + 15).coerceIn(20, 100); ScannerCameraHelper.setWindowBrightness(ctx, qrBrightPct / 100f) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("→") }
                                }
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(oledDarkOn, onToggleOled, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("OLED Black", "OLED Black"), fontSize = 11.sp) })
                                FilterChip(soundOn, { soundOn = !soundOn; PosSoundFeedback.soundEnabled = soundOn }, { Text(if (soundOn) "🔊 On" else "🔇 Off", fontSize = 11.sp) })
                                FilterChip(flip180On, onToggleFlip180, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("180° Flip", "180° Flip"), fontSize = 11.sp) })
                                if (role == UserRole.SELLER) FilterChip(eveningModeOn, onToggleEvening, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🌙 Eve", "🌙 Eve"), fontSize = 11.sp) })
                            }
                        }
                    }
                    "TOOLS" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val toolList = listOf("CHANGE" to ("₹ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Change", "சில்லறை")), "DRAWER" to ("💵 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Tally", "கணக்கு")), "MANDI" to ("🚚 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Mandi", "மண்டி")), "LOYALTY" to ("★ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Stamps", "முத்திரை")), "FLIP" to ("💬 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Flip", "திருப்பு")), "PRINT" to ("🖨 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("SMS/PDF", "எஸ்எம்எஸ்/பிடிஎஃப்")))
                            toolList.chunked(3).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    row.forEach { (k, lbl) ->
                                        FilterChip(
                                            selected = activeTool == k,
                                            onClick = { if (k == "PRINT") showPrintSmsHub = true else activeTool = if (activeTool == k) "" else k },
                                            label = { Text(lbl, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 36.dp)
                                        )
                                    }
                                }
                            }
                            when (activeTool) {
                                "CHANGE" -> ChangeReturnToolCard()
                                "DRAWER" -> NoteDrawerCounterCard()
                                "MANDI" -> MandiReorderToolCard(rawSellerItems, sellerScores)
                                "LOYALTY" -> LoyaltyStampCard(buyerReceiptCount)
                                "FLIP" -> {
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LangMode.values().forEach { m -> FilterChip(langMode == m, { langMode = m; langStore.save(m) }, { Text(m.label, fontSize = 11.sp) }) }
                                    }
                                    val flipPreview = remember(langMode, todayOrders, todayNetPaise) { MultiLangEngine.formatCounterFlipSummary(shopName.ifBlank { "636mecheri" }, todayOrders, todayNetPaise, langMode) }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(flipPreview, fontSize = 11.sp, lineHeight = langMode.lineHeightSp.sp, modifier = Modifier.weight(1f))
                                        OutlinedButton({ OfflineSpeechEngine.speakOfflineOrChime(ctx, flipPreview, langMode.primaryLang) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("🔊", fontSize = 12.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScaleDlg) LagFreeTextScaleDialog(textScalePct, onTextScaleChange) { showScaleDlg = false }
    if (showPanLang) PanIndiaLanguagePickerDialog(indiaLangCode, bilingualEn, onIndiaLangChange, onToggleBilingualEn) { showPanLang = false }
    if (showSymbolGuide) TapToExplainDialog { showSymbolGuide = false }
    if (showPrintSmsHub) UnifiedPrintSmsHubDialog(shopName.ifBlank { "636mecheri" }, todayOrders, todayNetPaise, zReportBodyProvider = zReportBodyProvider, zReportHtmlRows = zReportHtmlRows) { showPrintSmsHub = false }
}

@Composable
private fun CcTile(icon: String, label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp),
        border = if (active) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(icon, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

@Composable internal fun ChangeReturnToolCard() {
    var bill by remember { mutableStateOf("") }; var recv by remember { mutableStateOf("") }
    val bP = com.mecheri636.offline.domain.AccountingMath.safeRsToPaise(com.mecheri636.offline.domain.AccountingMath.safeParseDecimal(bill) ?: 0.0)
    val rP = com.mecheri636.offline.domain.AccountingMath.safeRsToPaise(com.mecheri636.offline.domain.AccountingMath.safeParseDecimal(recv) ?: 0.0)
    val res = remember(bP, rP) { ShopFloorPowerMath.evaluateChange(bP, rP) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(bill, { bill = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Bill ₹", "Bill ₹")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(recv, { recv = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Given ₹", "Given ₹")) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            if (bP > 0L && rP > 0L) {
                when (res.state) {
                    com.mecheri636.offline.domain.ChangeCalcState.SHORTFALL -> {
                        Text(ShopFloorPowerMath.formatChangeResult(res), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Customer gave less than bill total.", "Customer gave less than bill total."), fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                    com.mecheri636.offline.domain.ChangeCalcState.EXACT -> {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Return: ₹0.00", "Return: ₹0.00"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(ShopFloorPowerMath.formatChangeResult(res), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    com.mecheri636.offline.domain.ChangeCalcState.CHANGE_DUE -> {
                        Text("Return: ${CatalogFilterEngine.formatRs(res.deltaPaise)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                        Text(ShopFloorPowerMath.formatChangeResult(res), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable private fun NoteDrawerCounterCard() {
    val denoms = listOf(500, 200, 100, 50, 20, 10)
    val counts = remember { mutableStateMapOf<Int, Int>() }
    val totalP = ShopFloorPowerMath.computeDrawerTotalPaise(counts)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Drawer: ${CatalogFilterEngine.formatRs(totalP)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            denoms.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { d ->
                        val c = counts[d] ?: 0
                        OutlinedButton({ counts[d] = c + 1 }, Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("₹$d ×$c", fontSize = 11.sp) }
                    }
                }
            }
            TextButton({ counts.clear() }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("↺ Reset", "↺ Reset"), fontSize = 11.sp) }
        }
    }
}

@Composable private fun MandiReorderToolCard(items: List<CatalogDisplayItem>, scores: Map<Int, Int>) {
    val list = remember(items, scores) { ShopFloorPowerMath.buildMandiReorderList(items, scores, 8) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("🚚 Mandi Reorder (${list.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            if (list.isEmpty()) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("All items stocked.", "All items stocked."), fontSize = 12.sp)
            list.forEach { r -> Text("• ${r.name}: ${"%.1f".format(r.suggestedBuyMilli / 1000.0)} ${r.unit}", fontSize = 12.sp) }
        }
    }
}

@Composable private fun LoyaltyStampCard(receiptCount: Int) {
    val loy = remember(receiptCount) { ShopFloorPowerMath.computeLoyaltyProgress(receiptCount) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("★ Loyalty (${loy.totalReceipts})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("${"★".repeat(loy.stampsInCycle)}${"☆".repeat(loy.stampsToNext)} (★${loy.rewardsEarned})", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
