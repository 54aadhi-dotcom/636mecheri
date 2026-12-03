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
    uiMode: com.mecheri636.offline.ui.catalog.UiExperienceMode = com.mecheri636.offline.ui.catalog.UiExperienceMode.BASIC,
    onUiModeChange: (com.mecheri636.offline.ui.catalog.UiExperienceMode) -> Unit = {},
    indiaLangCode: String = "ta",
    bilingualEn: Boolean = true,
    onIndiaLangChange: (String) -> Unit = {},
    onToggleBilingualEn: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var qrBrightPct by remember { mutableIntStateOf(80) }
    var soundOn by remember { mutableStateOf(PosSoundFeedback.soundEnabled) }
    var activeTool by remember { mutableStateOf("") }
    var showPrintSmsHub by remember { mutableStateOf(false) }
    val langStore = remember { LangModeStore(ctx) }
    var langMode by remember { mutableStateOf(langStore.load()) }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 8.dp, modifier = Modifier.fillMaxWidth(0.95f).heightIn(max = 650.dp)) {
            Column(Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("636mecheri Control Center", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onDismiss) { Text("Close") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ if (role == UserRole.SELLER) onToggleEvening() else onSwitchShopOrRole(); onDismiss() }, Modifier.weight(1f)) {
                        Text(if (role == UserRole.SELLER) (if (eveningModeOn) "Evening ON" else "Shop Open") else "Switch Shop", fontSize = 12.sp)
                    }
                    FilledTonalButton({ onOpenPosOrScanner(); onDismiss() }, Modifier.weight(1f)) {
                        Text(if (role == UserRole.SELLER) "⚡ Speed POS" else "📷 Scan QR", fontSize = 12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Card(Modifier.weight(1f)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (role == UserRole.SELLER) "Live Pulse" else "Buyer Pulse", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            if (role == UserRole.SELLER) {
                                Text("Orders: $todayOrders", fontSize = 12.sp)
                                Text(if (adminLocked || privacyVeilOn) "Net: ₹****" else "Net: ${CatalogFilterEngine.formatRs(todayNetPaise)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                            } else {
                                val loy = ShopFloorPowerMath.computeLoyaltyProgress(buyerReceiptCount)
                                Text("Cart Items: $buyerCartCount", fontSize = 12.sp)
                                Text("Stamps: ${loy.stampsInCycle}/10 (★${loy.rewardsEarned})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                    VerticalPillSlider("QR Lux", qrBrightPct, { p -> qrBrightPct = p; ScannerCameraHelper.setWindowBrightness(ctx, p / 100f) })
                    var showScaleDlg by remember { mutableStateOf(false) }; Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { FilledTonalButton({ showScaleDlg = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) { Text("Aa $textScalePct%", fontWeight = FontWeight.Bold, fontSize = 12.sp) }; Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { OutlinedButton({ onTextScaleChange(ShopFloorPowerMath.clampTextScalePct(textScalePct - 10)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("←", fontSize = 12.sp) }; OutlinedButton({ onTextScaleChange(ShopFloorPowerMath.clampTextScalePct(textScalePct + 10)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("→", fontSize = 12.sp) } }; Text("Scale", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp) }; if (showScaleDlg) com.mecheri636.offline.ui.catalog.LagFreeTextScaleDialog(textScalePct, onTextScaleChange) { showScaleDlg = false }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(oledDarkOn, onToggleOled, { Text("OLED Black", fontSize = 11.sp) })
                    FilterChip(soundOn, { soundOn = !soundOn; PosSoundFeedback.soundEnabled = soundOn }, { Text(if (soundOn) "🔊 Sound" else "🔇 Mute", fontSize = 11.sp) })
                    FilterChip(flip180On, onToggleFlip180, { Text("180° Flip", fontSize = 11.sp) })
                    AssistChip({ ScannerCameraHelper.setWindowBrightness(ctx, WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE); onLockNow(); onDismiss() }, { Text("🔒 Lock", fontSize = 11.sp) })
                    AssistChip({ showPrintSmsHub = true }, { Text("🖨 Print/SMS", fontSize = 11.sp) })
                    var showSymbolGuide by remember { mutableStateOf(false) }
                    com.mecheri636.offline.ui.catalog.UiExperienceMode.values().forEach { m ->
                        FilterChip(uiMode == m, { onUiModeChange(m) }, { Text("${m.badge} ${m.labelEn}", fontSize = 11.sp) })
                    }
                    var showPanLang by remember { mutableStateOf(false) }; AssistChip({ showPanLang = true }, { Text("🌐 ${com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.byCode(indiaLangCode).nativeName}", fontSize = 11.sp) }); if (showPanLang) com.mecheri636.offline.ui.catalog.PanIndiaLanguagePickerDialog(indiaLangCode, bilingualEn, onIndiaLangChange, onToggleBilingualEn) { showPanLang = false }; AssistChip({ showSymbolGuide = true }, { Text("🔊👁️ Guide", fontSize = 11.sp) })
                    if (showSymbolGuide) com.mecheri636.offline.ui.catalog.TapToExplainDialog { showSymbolGuide = false }
                    FilterChip(privacyVeilOn, onTogglePrivacyVeil, { Text(if (privacyVeilOn) "👁️‍🗨️ Masked" else "👁️ Privacy", fontSize = 11.sp) })
                    if (role == UserRole.SELLER) AssistChip({ onOpenAdmin(); onDismiss() }, { Text("⚙️ Admin", fontSize = 11.sp) })
                    AssistChip({ onOpenSurvival(); onDismiss() }, { Text("🛠 Survival", fontSize = 11.sp) })
                }
                Text("15-Mode Language & Counter Flip / மொழி", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LangMode.values().forEach { m -> FilterChip(langMode == m, { langMode = m; langStore.save(m) }, { Text(m.label, fontSize = 11.sp) }) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val flipPreview = remember(langMode, todayOrders, todayNetPaise) { MultiLangEngine.formatCounterFlipSummary(shopName.ifBlank { "636mecheri" }, todayOrders, todayNetPaise, langMode) }
                    Text(flipPreview, fontSize = 11.sp, lineHeight = langMode.lineHeightSp.sp, modifier = Modifier.weight(1f))
                    OutlinedButton({ OfflineSpeechEngine.speakOfflineOrChime(ctx, flipPreview, langMode.primaryLang) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("🔊 Read", fontSize = 11.sp) }
                }
                Text("Shop-Floor Power Tools (100% Offline)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CHANGE" to "₹ Change", "DRAWER" to "Note Tally", "MANDI" to "Mandi Buy", "LOYALTY" to "★ Stamps").forEach { (k, lbl) ->
                        FilterChip(activeTool == k, { activeTool = if (activeTool == k) "" else k }, { Text(lbl, fontSize = 11.sp) })
                    }
                }
                if (showPrintSmsHub) UnifiedPrintSmsHubDialog(shopName.ifBlank { "636mecheri" }, todayOrders, todayNetPaise) { showPrintSmsHub = false }
                when (activeTool) {
                    "CHANGE" -> ChangeReturnToolCard()
                    "DRAWER" -> NoteDrawerCounterCard()
                    "MANDI" -> MandiReorderToolCard(rawSellerItems, sellerScores)
                    "LOYALTY" -> LoyaltyStampCard(buyerReceiptCount)
                }
            }
        }
    }
}

@Composable private fun ChangeReturnToolCard() {
    var bill by remember { mutableStateOf("") }; var recv by remember { mutableStateOf("") }
    val bP = ((bill.toDoubleOrNull() ?: 0.0) * 100.0).toLong(); val rP = ((recv.toDoubleOrNull() ?: 0.0) * 100.0).toLong()
    val notes = remember(bP, rP) { ShopFloorPowerMath.computeChangeBreakdown(bP, rP) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(bill, { bill = it }, label = { Text("Bill ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(recv, { recv = it }, label = { Text("Given ₹") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Text("Return: ${CatalogFilterEngine.formatRs((rP - bP).coerceAtLeast(0L))}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(ShopFloorPowerMath.formatChangeBreakdown(notes), fontSize = 12.sp)
        }
    }
}

@Composable private fun NoteDrawerCounterCard() {
    val denoms = listOf(500, 200, 100, 50, 20, 10)
    val counts = remember { mutableStateMapOf<Int, Int>() }
    val totalP = ShopFloorPowerMath.computeDrawerTotalPaise(counts)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Drawer Total: ${CatalogFilterEngine.formatRs(totalP)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            denoms.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { d ->
                        val c = counts[d] ?: 0
                        OutlinedButton({ counts[d] = c + 1 }, Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("₹$d ×$c", fontSize = 11.sp) }
                    }
                }
            }
            TextButton({ counts.clear() }) { Text("Reset Drawer", fontSize = 11.sp) }
        }
    }
}

@Composable private fun MandiReorderToolCard(items: List<CatalogDisplayItem>, scores: Map<Int, Int>) {
    val list = remember(items, scores) { ShopFloorPowerMath.buildMandiReorderList(items, scores, 8) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Morning Mandi Reorder (${list.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            if (list.isEmpty()) Text("All enabled items well stocked.", fontSize = 12.sp)
            list.forEach { r -> Text("• ${r.name}: Buy ${"%.1f".format(r.suggestedBuyMilli / 1000.0)} ${r.unit}", fontSize = 12.sp) }
        }
    }
}

@Composable private fun LoyaltyStampCard(receiptCount: Int) {
    val loy = remember(receiptCount) { ShopFloorPowerMath.computeLoyaltyProgress(receiptCount) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Offline Loyalty Card (Signed Receipts)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Verified Receipts: ${loy.totalReceipts} • Rewards: ★${loy.rewardsEarned}", fontSize = 12.sp)
            Text("${"★".repeat(loy.stampsInCycle)}${"☆".repeat(loy.stampsToNext)} (${loy.stampsToNext} to next reward)", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
