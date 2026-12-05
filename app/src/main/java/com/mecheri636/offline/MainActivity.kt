package com.mecheri636.offline

import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.qr.*
import com.mecheri636.offline.security.*
import com.mecheri636.offline.ui.MecheriViewModel
import com.mecheri636.offline.ui.catalog.*
import com.mecheri636.offline.ui.screens.*

private enum class ActiveScanner { NONE, BUYER_SCAN_SHOP, BUYER_SCAN_RECEIPT, SELLER_SCAN_CART, SCAN_SOS, POS_SCAN_BARCODE }

class MainActivity : ComponentActivity() {
    private var lastBgMs = 0L
    private val bgTick = mutableStateOf(0)
    private val resumeTick = mutableStateOf(0)
    private val volumeKeyStepEnabled = mutableStateOf(false)
    private val volumeStepEvent = mutableStateOf(0 to 0)
    private var lockMgr: AppLockManager? = null

    private fun applyFlagSecure(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun applyKeepScreenOn(keep: Boolean) {
        if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun applyScreenFlip(flip180: Boolean) {
        requestedOrientation = if (flip180) ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun applyStatusBarAppearance(isLightBackground: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = isLightBackground
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val m = AppLockManager(this).also { lockMgr = it }
        applyFlagSecure(m.isLockEnabled() && m.getConfig().flagSecureEnabled)
        setContent {
            MecheriRootApp(
                vm = viewModel(), bgTick = bgTick.value,
                volumeKeyStepEnabled = volumeKeyStepEnabled.value,
                onToggleVolumeKeyStep = { volumeKeyStepEnabled.value = it },
                volumeStepEvent = volumeStepEvent.value,
                onApplyFlagSecure = ::applyFlagSecure,
                onApplyKeepScreenOn = ::applyKeepScreenOn,
                onApplyStatusBarAppearance = ::applyStatusBarAppearance,
                onApplyScreenFlip = ::applyScreenFlip,
                resumeTick = resumeTick.value
            )
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (volumeKeyStepEnabled.value) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> { volumeStepEvent.value = (volumeStepEvent.value.first + 1) to -1; return true }
                KeyEvent.KEYCODE_VOLUME_DOWN -> { volumeStepEvent.value = (volumeStepEvent.value.first + 1) to 1; return true }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (volumeKeyStepEnabled.value && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onResume() { super.onResume(); resumeTick.value += 1 }
    override fun onStop() { super.onStop(); lastBgMs = SystemClock.elapsedRealtime() }

    override fun onStart() {
        super.onStart()
        val m = lockMgr ?: return
        applyFlagSecure(m.isLockEnabled() && m.getConfig().flagSecureEnabled)
        if (lastBgMs > 0L && m.shouldLockAfterBackground(lastBgMs)) bgTick.value += 1
        lastBgMs = 0L
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MecheriRootApp(
    vm: MecheriViewModel, bgTick: Int, volumeKeyStepEnabled: Boolean,
    onToggleVolumeKeyStep: (Boolean) -> Unit, volumeStepEvent: Pair<Int, Int>,
    onApplyFlagSecure: (Boolean) -> Unit, onApplyKeepScreenOn: (Boolean) -> Unit,
    onApplyStatusBarAppearance: (Boolean) -> Unit,
    onApplyScreenFlip: (Boolean) -> Unit = {},
    resumeTick: Int = 0
) {
    val role by vm.role.collectAsStateWithLifecycle()
    val customization by vm.customization.collectAsStateWithLifecycle()
    val textScalePct by vm.textScalePct.collectAsStateWithLifecycle()
    val uiMode by vm.uiMode.collectAsStateWithLifecycle()
    val indiaLangCode by vm.indiaLangCode.collectAsStateWithLifecycle()
    val bilingualEn by vm.bilingualEn.collectAsStateWithLifecycle()
    var showQuickLang by remember { mutableStateOf(false) }
    val orbPosDrafts by vm.allPosDrafts.collectAsStateWithLifecycle()
    val featureConfig by vm.featureConfig.collectAsStateWithLifecycle()
    val customProducts by vm.customProducts.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val sellerProfile by vm.sellerProfile.collectAsStateWithLifecycle()
    val buyerProfile by vm.buyerProfile.collectAsStateWithLifecycle()
    val rawSellerItems by vm.rawSellerCatalog.collectAsStateWithLifecycle()
    val activePosSlot by vm.activePosSlot.collectAsStateWithLifecycle()
    val allPosDrafts by vm.allPosDrafts.collectAsStateWithLifecycle()
    val posReserved by vm.posReservedStockByProduct.collectAsStateWithLifecycle()
    val posReservedByTier by vm.posReservedByProductTier.collectAsStateWithLifecycle()
    val activePosDrafts by vm.activePosDrafts.collectAsStateWithLifecycle()
    val eveningModeOn by vm.eveningModeOn.collectAsStateWithLifecycle()
    val clockDriftDetected by vm.clockDriftDetected.collectAsStateWithLifecycle()
    val savedShops by vm.savedShops.collectAsStateWithLifecycle()
    val selectedShopId by vm.selectedBuyerShopId.collectAsStateWithLifecycle()
    val rawBuyerItems by vm.rawBuyerCatalog.collectAsStateWithLifecycle()
    val buyerCart by vm.activeBuyerCart.collectAsStateWithLifecycle()
    val bundleUndoLabel by vm.bundleUndoLabel.collectAsStateWithLifecycle()
    val cartUndoLabel by vm.cartUndoLabel.collectAsStateWithLifecycle()
    val savedTemplates by vm.savedTemplates.collectAsStateWithLifecycle()
    val buyerReceipts by vm.buyerReceipts.collectAsStateWithLifecycle()
    val profitReport by vm.profitReport.collectAsStateWithLifecycle()
    val profitRange by vm.profitRange.collectAsStateWithLifecycle()
    val xReport by vm.xReport.collectAsStateWithLifecycle()
    val udhaarList by vm.customerUdhaar.collectAsStateWithLifecycle()
    val zReports by vm.cashZReports.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val recentOrders by vm.recentOrders.collectAsStateWithLifecycle()
    val lastSos by vm.lastSosChunk.collectAsStateWithLifecycle()
    val packingSummary by vm.packingSummary.collectAsStateWithLifecycle()
    val lastReceiptQr by vm.lastReceiptQr.collectAsStateWithLifecycle()
    val lastReceiptQrFrames by vm.lastReceiptQrFrames.collectAsStateWithLifecycle()
    val reportOrders by vm.reportOrders.collectAsStateWithLifecycle()
    val reportStaffLines by vm.reportStaffLines.collectAsStateWithLifecycle()
    val reportAuditLogs by vm.reportAuditLogs.collectAsStateWithLifecycle()
    val reportExpenses by vm.reportExpenses.collectAsStateWithLifecycle()
    val reportWaste by vm.reportWaste.collectAsStateWithLifecycle()
    val bi30dOrders by vm.bi30dOrders.collectAsStateWithLifecycle()
    val bi30dLines by vm.bi30dLines.collectAsStateWithLifecycle()
    val bi30dExpenses by vm.bi30dExpenses.collectAsStateWithLifecycle()
    val bi30dWaste by vm.bi30dWaste.collectAsStateWithLifecycle()
    val bi30dInwards by vm.bi30dInwards.collectAsStateWithLifecycle()
    val coOccurrenceSnap by vm.coOccurrenceSnapshot.collectAsStateWithLifecycle()
    val bataConfig by vm.bataConfig.collectAsStateWithLifecycle()
    val selectedReportDayMs by vm.selectedReportDayMs.collectAsStateWithLifecycle()
    val istDayTick by vm.istDayTick.collectAsStateWithLifecycle()
    val auditReport by vm.auditReport.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
    val isLocked by vm.isLocked.collectAsStateWithLifecycle()
    val sellerScores by vm.sellerSuggestionScores.collectAsStateWithLifecycle()
    val buyerScores by vm.buyerSuggestionScores.collectAsStateWithLifecycle()
    val heldCartIds by vm.heldCartIds.collectAsStateWithLifecycle()
    val buyerMobile by vm.buyerMobile.collectAsStateWithLifecycle()
    val buyerArea by vm.buyerArea.collectAsStateWithLifecycle()
    val includeIdentityInCartQr by vm.includeIdentityInCartQr.collectAsStateWithLifecycle()
    val recentExpenses by vm.recentExpenses.collectAsStateWithLifecycle()
    val recentWaste by vm.recentWaste.collectAsStateWithLifecycle()
    val itemwiseReport by vm.itemwiseSalesReport.collectAsStateWithLifecycle()
    val daywiseLedger by vm.daywiseStockLedger.collectAsStateWithLifecycle()
    val activeCashier by vm.activeCashier.collectAsStateWithLifecycle()
    val cashierRoster by vm.cashierRoster.collectAsStateWithLifecycle()
    var privacyVeilOn by rememberSaveable { mutableStateOf(false) }
    val recentStockLedger by vm.recentStockLedger.collectAsStateWithLifecycle()
    var scrollToTopTick by remember { mutableStateOf(0) }
    var vaultUnlocked by remember { mutableStateOf(false) }
    var lockRefresh by remember { mutableStateOf(0) }
    var posOpen by rememberSaveable { mutableStateOf(false) }
    var adminOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.checkAppLock() }
    LaunchedEffect(bgTick) { if (bgTick > 0) { vaultUnlocked = false; vm.checkAppLock() } }
    LaunchedEffect(resumeTick) { if (resumeTick > 0) vm.refreshIstDayClock() }

    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val modePrefs = remember { appCtx.getSharedPreferences("mecheri636_prefs", Context.MODE_PRIVATE) }
    val accountStore = remember { OfflineAccountStore(appCtx) }
    val survivalStore = remember { HardwareSurvivalStore(appCtx) }
    var accountTick by remember { mutableIntStateOf(0) }

    // Fresh install defaults to Simple Mode (no login required). Pro Mode requires offline login.
    val hasAnyActiveLogin = remember(accountTick, role) {
        accountStore.activeId("SELLER").isNotBlank() || accountStore.activeId("BUYER").isNotBlank()
    }
    var proModeActive by remember {
        mutableStateOf(
            if (modePrefs.contains("pro_mode_active")) modePrefs.getBoolean("pro_mode_active", false) && hasAnyActiveLogin
            else false
        )
    }
    fun setProMode(on: Boolean) {
        proModeActive = on
        modePrefs.edit().putBoolean("pro_mode_active", on).apply()
        if (!on) { posOpen = false; adminOpen = false }
    }
    var pendingProUpgrade by remember { mutableStateOf(false) }
    var showExitProPinGate by remember { mutableStateOf(false) }
    var simpleRateItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var showSimpleTrustDlg by remember { mutableStateOf(false) }

    var selectedTab by rememberSaveable(role, proModeActive) { mutableStateOf(0) }
    var activeScanner by rememberSaveable { mutableStateOf(ActiveScanner.NONE) }
    LaunchedEffect(activeScanner, posOpen, role, selectedTab, buyerCart.size, proModeActive) {
        val keepOn = activeScanner != ActiveScanner.NONE ||
            (role == UserRole.SELLER && (posOpen || selectedTab == 1)) ||
            (role == UserRole.BUYER && ((proModeActive && selectedTab == 2) || (!proModeActive && selectedTab == 1)) && buyerCart.isNotEmpty())
        onApplyKeepScreenOn(keepOn)
    }
    LaunchedEffect(customization.themeMode) {
        onApplyStatusBarAppearance(customization.themeMode != AppThemeMode.OLED_DARK)
    }
    var showSort by remember { mutableStateOf(false) }; var showFilter by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }; var editItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var liveEditDraft by remember { mutableStateOf<Pair<Int, String>?>(null) }; var loadedEditDraft by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val qrGate = remember { QrPreFilterGate() }
    var showAccountDlg by remember { mutableStateOf(false) }
    var survivalCfg by remember { mutableStateOf(survivalStore.load()) }
    var showSurvival by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var oledCurtainOn by remember { mutableStateOf(false) }
    val batStatus = remember(resumeTick, showSurvival) { readBatteryStatus(appCtx) }
    LaunchedEffect(survivalCfg.flip180) { onApplyScreenFlip(survivalCfg.flip180) }
    LaunchedEffect(editItem?.productId) { val id = editItem?.productId ?: return@LaunchedEffect; if (loadedEditDraft?.first != id) vm.loadDraft("edit_item_$id") { raw -> if (!raw.isNullOrBlank()) loadedEditDraft = id to raw } }
    val lockCfg = remember(isLocked, lockRefresh, vaultUnlocked, selectedTab, adminOpen) { vm.appLockManager.getConfig() }
    val lockEnabled = remember(isLocked, lockRefresh, vaultUnlocked, selectedTab, adminOpen) { vm.appLockManager.isLockEnabled() }
    val adminLocked = proModeActive && lockEnabled && (lockCfg.scope == LockScope.PROFIT_AND_VAULT_ONLY || lockCfg.staffModeEnabled) && !vaultUnlocked
    val ownerPinConfigured = remember(cashierRoster) { vm.isOwnerPinConfigured() }
    LaunchedEffect(isLocked, adminLocked) { if (isLocked || adminLocked) { editItem?.let { it -> liveEditDraft?.takeIf { d -> d.first == it.productId }?.let { d -> loadedEditDraft = d; vm.saveDraft("edit_item_${it.productId}", d.second) } }; editItem = null; showSort = false; showFilter = false; showCustom = false; if (isLocked) activeScanner = ActiveScanner.NONE } }

    fun requestOpenPro() {
        val roleKey = if (role == UserRole.SELLER) "SELLER" else "BUYER"
        if (accountStore.activeId(roleKey).isNotBlank()) {
            setProMode(true)
            vm.showStatus("💼 Pro Mode ON")
        } else {
            pendingProUpgrade = true
            showAccountDlg = true
        }
    }

    fun requestExitProToSimple() {
        if (role == UserRole.SELLER && ownerPinConfigured) {
            showExitProPinGate = true
        } else {
            setProMode(false)
            vm.showStatus("🌿 Simple Mode ON")
        }
    }

    val colors = if (customization.themeMode == AppThemeMode.OLED_DARK) {
        darkColorScheme(primary = Color(0xFF81C784), background = Color.Black, surface = Color(0xFF121212))
    } else {
        lightColorScheme(primary = Color(0xFF1B5E20), secondaryContainer = Color(0xFFE8F5E9), background = Color(0xFFF5F5F5), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFFFFFFF), outline = Color(0xFFE0E0E0), outlineVariant = Color(0xFFE0E0E0))
    }
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scaledDensity = remember(baseDensity, textScalePct) { androidx.compose.ui.unit.Density(baseDensity.density, baseDensity.fontScale * (textScalePct / 100f)) }
    LaunchedEffect(Unit) { com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.init(appCtx) }
    val activeLangSpec = remember(indiaLangCode) { com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.byCode(indiaLangCode) }
    val uiStr = remember(indiaLangCode) { com.mecheri636.offline.ui.catalog.PanIndiaStrings.forCode(indiaLangCode) }
    val simStr = remember(indiaLangCode) { com.mecheri636.offline.ui.catalog.PanIndiaStrings.simpleForCode(indiaLangCode) }
    LaunchedEffect(indiaLangCode) { com.mecheri636.offline.ui.catalog.OfflineVoiceHelper.activeLangCode = indiaLangCode }
    val appDir = if (activeLangSpec.isRtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
    val buyerCartBridge = remember(selectedShopId) {
        val isH = selectedShopId.isNullOrBlank() || selectedShopId == HOME_MARKET_SHOP_ID
        val sKey = if (isH) HOME_MARKET_SHOP_ID else selectedShopId!!
        BuyerCartBridge(sKey, isH) { pid, tMap, baseP -> vm.setBuyerCartMultiTier(pid, tMap, baseP) }
    }
    CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides scaledDensity, androidx.compose.ui.platform.LocalLayoutDirection provides appDir, com.mecheri636.offline.ui.catalog.LocalUiExperienceMode provides uiMode, com.mecheri636.offline.ui.catalog.LocalIndiaLang provides activeLangSpec, LocalBuyerCartBridge provides buyerCartBridge) {
    MaterialTheme(colorScheme = colors) {
    Box(Modifier.fillMaxSize()) {
        if (isLocked && lockCfg.scope == LockScope.FULL_APP && !lockCfg.staffModeEnabled) { AppLockGateScreen(vm.appLockManager) { vm.unlockApp(); vaultUnlocked = true }; return@MaterialTheme }
        if (activeScanner != ActiveScanner.NONE) {
            BackHandler { activeScanner = ActiveScanner.NONE }
            OfflineQrScannerScreen(
                title = when (activeScanner) { ActiveScanner.BUYER_SCAN_SHOP -> uiStr.scanShop; ActiveScanner.BUYER_SCAN_RECEIPT -> uiStr.scanReceipt; ActiveScanner.SCAN_SOS -> "SOS QR"; ActiveScanner.POS_SCAN_BARCODE -> "Scale / SKU Barcode"; else -> uiStr.scanCart },
                onQrComplete = { qr ->
                    val m = activeScanner; activeScanner = ActiveScanner.NONE
                    when (m) {
                        ActiveScanner.BUYER_SCAN_SHOP -> { vm.handleScannedShopBoardQr(qr); selectedTab = if (proModeActive) 1 else 0 }
                        ActiveScanner.BUYER_SCAN_RECEIPT -> vm.handleScannedReceiptQr(qr)
                        ActiveScanner.SELLER_SCAN_CART -> { vm.handleScannedBuyerCartQr(qr); selectedTab = if (proModeActive) 1 else 2 }
                        ActiveScanner.SCAN_SOS -> vm.handleScannedSosQr(qr)
                        ActiveScanner.POS_SCAN_BARCODE -> vm.handleScannedPosBarcode(qr, activePosSlot)
                        else -> Unit
                    }
                },
                onCancel = { activeScanner = ActiveScanner.NONE },
                preFilter = { qr -> val sm = when (activeScanner) { ActiveScanner.BUYER_SCAN_SHOP -> QrScanMode.BUYER_SHOP_BOARD; ActiveScanner.BUYER_SCAN_RECEIPT -> QrScanMode.BUYER_RECEIPT; ActiveScanner.SCAN_SOS -> QrScanMode.SOS_RELAY; else -> QrScanMode.SELLER_CART }; (qrGate.evaluate(sm, qr) as? QrGateResult.Reject)?.message },
                allowBarcodes = activeScanner == ActiveScanner.POS_SCAN_BARCODE
            )
            return@MaterialTheme
        }
        val snack = remember { SnackbarHostState() }
        var priceUndoAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
        LaunchedEffect(statusMsg) { statusMsg?.let { snack.showSnackbar(it); vm.clearStatusMessage() } }
        LaunchedEffect(priceUndoAction) {
            val act = priceUndoAction ?: return@LaunchedEffect
            val res = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                snack.showSnackbar(act.first, actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
            }
            if (res == SnackbarResult.ActionPerformed) act.second()
            else snack.currentSnackbarData?.dismiss()
            priceUndoAction = null
        }
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.padding(survivalCfg.safeInsetDp.dp),
            snackbarHost = { SnackbarHost(snack) },
            topBar = {
                TopAppBar(
                    title = {
                        Column(Modifier.headerMultiTap({ scrollToTopTick += 1 }, { if (lockEnabled && proModeActive) { vaultUnlocked = false; vm.checkAppLock(); vm.showStatus("Panic Lock ON") } else { posOpen = false; adminOpen = false; vm.toggleRole() } })) {
                            Text("636mecheri", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, softWrap = false)
                            val roleLbl = if (role == UserRole.SELLER) uiStr.seller else uiStr.buyer
                            val modeTag = if (proModeActive) "💼 ${simStr.pro}" else "🌿 ${simStr.simple}"
                            Text("$roleLbl • $modeTag", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    actions = {
                        if (!proModeActive) {
                            IconButton({ showSimpleTrustDlg = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.VerifiedUser, "0% Net", Modifier.size(18.dp)) }
                            IconButton({ showQuickLang = true }, modifier = Modifier.size(32.dp)) { Text("🌐", fontSize = 14.sp) }
                            OutlinedButton(::requestOpenPro, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(32.dp)) {
                                Text("💼 ${simStr.pro}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Spacer(Modifier.width(4.dp))
                            FilledTonalButton(onClick = { posOpen = false; adminOpen = false; vm.toggleRole() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(32.dp)) {
                                Icon(Icons.Default.SwapHoriz, null, Modifier.size(15.dp)); Spacer(Modifier.width(2.dp))
                                Text(if (role == UserRole.SELLER) uiStr.buyer else uiStr.seller, fontSize = 11.sp, maxLines = 1)
                            }
                        } else {
                            val curLogin = remember(accountTick, role) { accountStore.activeId(if (role == UserRole.SELLER) "SELLER" else "BUYER").ifBlank { uiStr.login } }
                            TextButton({ pendingProUpgrade = false; showAccountDlg = true }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                                Text("👤 ${curLogin.take(8)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            if (role == UserRole.SELLER && sellerProfile != null && featureConfig.walkInPosEnabled) {
                                FilledTonalButton({ adminOpen = false; posOpen = !posOpen }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp), modifier = Modifier.height(32.dp)) {
                                    Text(if (posOpen) uiStr.catalog else "⚡ ${uiStr.pos}", fontSize = 11.sp, maxLines = 1)
                                }
                                Spacer(Modifier.width(3.dp))
                            }
                            IconButton(::requestExitProToSimple, modifier = Modifier.size(32.dp)) { Text("🌿", fontSize = 15.sp) }
                            IconButton({ showControlCenter = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Tune, "Control Center", Modifier.size(18.dp)) }
                            FilledTonalButton(onClick = { posOpen = false; adminOpen = false; vm.toggleRole() }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp), modifier = Modifier.height(32.dp)) {
                                Icon(Icons.Default.SwapHoriz, null, Modifier.size(15.dp)); Spacer(Modifier.width(2.dp))
                                Text(if (role == UserRole.SELLER) uiStr.buyer else uiStr.seller, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    if (!proModeActive) {
                        if (role == UserRole.SELLER) {
                            NavigationBarItem(selectedTab == 0 && !posOpen, { posOpen = false; selectedTab = 0 }, { Icon(Icons.Default.Storefront, null) }, label = { Text(simStr.rates, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 1 && !posOpen, { posOpen = false; selectedTab = 1 }, { Icon(Icons.Default.QrCode, null) }, label = { Text(uiStr.shopQr, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 2 || posOpen, { selectedTab = 2 }, { Icon(Icons.Default.ShoppingBag, null) }, label = { Text(simStr.packAndPay, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                        } else {
                            NavigationBarItem(selectedTab == 0, { selectedTab = 0 }, { Icon(Icons.Default.Storefront, null) }, label = { Text(simStr.rates, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 1, { selectedTab = 1 }, { MarketBagCanvasIcon(22.dp) }, label = { Text("${uiStr.cart} (${buyerCart.size})", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                        }
                    } else {
                        if (role == UserRole.SELLER) {
                            NavigationBarItem(selectedTab == 0 && !posOpen && !adminOpen, { posOpen = false; adminOpen = false; selectedTab = 0 }, { Icon(Icons.Default.Storefront, null) }, label = { Text(uiStr.catalog, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 1 && !posOpen && !adminOpen, { posOpen = false; adminOpen = false; selectedTab = 1 }, { Icon(Icons.Default.QrCode, null) }, label = { Text(uiStr.shopQr, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 2 && !posOpen && !adminOpen, { posOpen = false; adminOpen = false; selectedTab = 2 }, { Icon(Icons.Default.Assessment, null) }, label = { Text(uiStr.profit, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 3 && !posOpen && !adminOpen, { posOpen = false; adminOpen = false; selectedTab = 3 }, { Icon(Icons.Default.VerifiedUser, null) }, label = { Text(uiStr.netZero, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                        } else {
                            NavigationBarItem(selectedTab == 0, { selectedTab = 0 }, { Icon(Icons.Default.Store, null) }, label = { Text(uiStr.shops, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 1, { selectedTab = 1 }, { Icon(Icons.AutoMirrored.Filled.ViewList, null) }, label = { Text(uiStr.browse, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 2, { selectedTab = 2 }, { MarketBagCanvasIcon(22.dp) }, label = { Text("${uiStr.cart} (${buyerCart.size})", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                            NavigationBarItem(selectedTab == 3, { selectedTab = 3 }, { Icon(Icons.Default.VerifiedUser, null) }, label = { Text(uiStr.netZero, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                        }
                    }
                }
            }
        ) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                if (proModeActive && HardwareSurvivalMath.isCriticalBattery(batStatus.first, batStatus.second)) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("⚠ Low Battery ${batStatus.first}%!", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer, maxLines = 1, modifier = Modifier.weight(1f))
                            Button({ showSurvival = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text("SOS", fontSize = 11.sp) }
                        }
                    }
                }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val slotCounts = remember(allPosDrafts) { allPosDrafts.groupingBy { it.slotId }.eachCount() }
                if (!proModeActive) {
                    // ==================== SIMPLE VILLAGE MODE (Zero Login Needed) ====================
                    if (role == UserRole.SELLER) {
                        val prof = sellerProfile
                        if (prof == null) SellerShopSetupCard(null) { n, a, u, p -> vm.createOrUpdateShop(n, a, u, p) }
                        else if (packingSummary != null) SellerCounterPackingScreen(packingSummary!!, lastReceiptQr, { amt, note -> vm.buildDynamicUpiQrForOrder(amt, note) }, { col, mode, c, u, rsn, utr -> vm.confirmCounterOrderPacked(col, mode, c, u, rsn, utr) }, { qrGate.clearRecent(); vm.clearPackingSession() }, rawSellerItems, sellerScores, indiaLangCode == "ta", { it -> vm.addPackingLine(it) }, vm::editPackingLine, vm::deletePackingLine, onParkOrder = { vm.parkPackingSessionToPos(); posOpen = true }, onEditPackingLineWithTier = { pid, tk, q, p -> vm.editPackingLine(pid, q, p, tk) }, onDeletePackingLineWithTier = { pid, tk -> vm.deletePackingLine(pid, tk) }, receiptQrFrames = lastReceiptQrFrames)
                        else if (posOpen) SellerSpeedPosScreen(prof.shopName, activePosSlot, slotCounts, activePosDrafts, rawSellerItems, udhaarList, false, false, vm::selectPosSlot, {}, { pId, qM, ovP -> vm.addOrUpdatePosItem(activePosSlot, pId, qM, ovP) }, { lbl, amtP -> vm.addPosMiscItem(activePosSlot, lbl, amtP) }, vm::removePosDraftRow, vm::clearPosDraftSlot, { al, ar, cb -> vm.addUdhaarCustomerImmediate(al, ar, cb) }, { amt, note -> vm.buildDynamicUpiQrForOrder(amt, note) }, vm::completePosCheckout, { posOpen = false }, sellerScores, indiaLangCode == "ta", false, posReserved, 0, false, true, true, listOf(150, 200), false, listOf(10, 20, 50), onAddOrUpdateItemWithTier = { pId, qM, ovP, tK -> vm.addOrUpdatePosItem(activePosSlot, pId, qM, ovP, tK, false) }, reservedByProductTier = posReservedByTier, onAddOrUpdateItemMerged = { pId, qM, ovP, tK, merge -> vm.addOrUpdatePosItem(activePosSlot, pId, qM, ovP, tK, merge) }, onSetItemAllTiers = { pId, batch -> vm.setPosItemAllTiers(activePosSlot, pId, batch) })
                        else when (selectedTab) {
                            0 -> Column(Modifier.fillMaxSize()) {
                                CatalogToolbar(UserRole.SELLER, filter, vm::updateFilter, { showSort = true }, { showFilter = true }, { showCustom = true }, rawSellerItems, sellerScores, indiaLangCode == "ta") { it -> simpleRateItem = it }
                                val vis = remember(rawSellerItems, filter) { CatalogFilterEngine.apply(rawSellerItems, UserRole.SELLER, filter) }
                                MultiViewCatalogBrowser(vis, UserRole.SELLER, filter, customization, vm::setSellerItemEnabled, vm::setCategoryEnabledForSeller, { item -> simpleRateItem = item }, { _, _, _ -> }, {}, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { it, d -> val prev = it.pricePaise / 100.0; val next = (it.pricePaise + d).coerceAtLeast(0L) / 100.0; val cost = it.costPricePaise / 100.0; val oos = it.stockStatus == 0; vm.updateMorningRate(it.productId, next, cost, oos); priceUndoAction = "${PanIndiaProduceNames.nameForCode(indiaLangCode, it.productId, it.nameEn, it.nameTa)}: ₹${next.toInt()}" to { vm.updateMorningRate(it.productId, prev, cost, oos) } }, { m -> vm.updateFilter { it.copy(viewMode = m) } }, vm::showStatus, scrollToTopTick)
                            }
                            1 -> SellerLiveBoardQrScreen(prof, vm.sellerShopBoardQrFrames.collectAsStateWithLifecycle().value, vm::updateShopUpi, { activeScanner = ActiveScanner.SELLER_SCAN_CART }, false, ::requestOpenPro)
                            else -> SimpleSellerPackAndPayHome(prof.shopName, activePosDrafts.size, { activeScanner = ActiveScanner.SELLER_SCAN_CART }, { posOpen = true }, ::requestOpenPro)
                        }
                    } else {
                        val buyerCatMap = remember(rawBuyerItems) { rawBuyerItems.associateBy { it.productId } }
                        val activeShop = savedShops.firstOrNull { it.shopId == selectedShopId }
                        val isHomeList = selectedShopId.isNullOrBlank() || selectedShopId == HOME_MARKET_SHOP_ID
                        when (selectedTab) {
                            0 -> Column(Modifier.fillMaxSize()) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button({ activeScanner = ActiveScanner.BUYER_SCAN_SHOP }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(34.dp)) {
                                        Text("📷 ${uiStr.scanShop}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        FilterChip(isHomeList, { vm.selectBuyerShop(HOME_MARKET_SHOP_ID) }, { Text("🏠 ${simStr.home}", fontSize = 10.sp) })
                                        savedShops.forEach { sh ->
                                            FilterChip(sh.shopId == selectedShopId, { vm.selectBuyerShop(sh.shopId) }, { Text(sh.shopName.take(12), fontSize = 10.sp, maxLines = 1) })
                                        }
                                    }
                                }
                                val mtVer by BuyerMultiTierCartStore.version.collectAsState()
                                val bTot = remember(buyerCart, buyerCatMap, mtVer) { buyerCart.sumOf { ci -> BuyerMultiTierCartStore.computeItemTotalPaise(appCtx, ci, buyerCatMap[ci.productId]) } }
                                val bLbl = if (buyerCart.isNotEmpty()) "Cart ${CatalogFilterEngine.formatRs(bTot)} (${buyerCart.size})" else null
                                CatalogToolbar(UserRole.BUYER, filter, vm::updateFilter, { showSort = true }, { showFilter = true }, { showCustom = true }, rawBuyerItems, buyerScores, indiaLangCode == "ta") { it -> if (it.isEnabledInShop) vm.setBuyerCartQuantity(it.productId, it.buyerCartQtyMilli + if (it.unit == "kg") 250L else 1000L, it.pricePaise) }
                                val vis = remember(rawBuyerItems, filter) { CatalogFilterEngine.apply(rawBuyerItems, UserRole.BUYER, filter) }
                                MultiViewCatalogBrowser(vis, UserRole.BUYER, filter, customization, { _, _ -> }, { _, _ -> }, {}, { id, m, p -> vm.setBuyerCartQuantity(id, m, p) }, { id -> vm.toggleBuyerHiddenProduct(id, true) }, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { _, _ -> }, { m -> vm.updateFilter { it.copy(viewMode = m) } }, vm::showStatus, scrollToTopTick, bLbl, false, { selectedTab = 1 }, cartUndoLabel, if (cartUndoLabel != null) ({ vm.undoLastCartAction() }) else null)
                            }
                            else -> SimpleBuyerCartScreen(
                                shopName = activeShop?.shopName ?: "Home List",
                                isHomeList = isHomeList,
                                cartItems = buyerCart,
                                catalogMap = buyerCatMap,
                                cartQrPayload = remember(buyerCart, selectedShopId, rawBuyerItems, buyerProfile, heldCartIds) { vm.buildBuyerCartQr() },
                                cartQrFrames = remember(buyerCart, selectedShopId, rawBuyerItems, buyerProfile, heldCartIds, buyerMobile, buyerArea, includeIdentityInCartQr, indiaLangCode) { vm.buildBuyerCartQrFrames() },
                                heldCartIds = heldCartIds,
                                allBuyerItems = rawBuyerItems,
                                buyerScores = buyerScores,
                                isTamil = indiaLangCode == "ta",
                                buyerReceipts = buyerReceipts,
                                onSetCartQty = { id, m, p -> vm.setBuyerCartQuantity(id, m, p) },
                                onRemoveCartItem = vm::removeBuyerCartItemWithUndo,
                                onToggleHoldItem = vm::toggleHoldCartItem,
                                onSwapCartItem = { o, n, q, p -> vm.swapBuyerCartItem(o, n, q, p) },
                                onClearCart = { vm.clearActiveBuyerCart() },
                                onScanShopQr = { activeScanner = ActiveScanner.BUYER_SCAN_SHOP },
                                onScanReceiptQr = { activeScanner = ActiveScanner.BUYER_SCAN_RECEIPT }
                            )
                        }
                    }
                } else {
                    // ==================== PRO MODE (Logged-In Full Business Suite) ====================
                    if (selectedTab == 3 && !adminOpen && !posOpen) {
                        if (adminLocked) AppLockGateScreen(vm.appLockManager, "Owner Unlock / உரிமையாளர் பூட்டு") { vm.unlockApp(); vaultUnlocked = true }
                        else TrustVerifierScreen(auditReport, { vm.refreshOfflineAudit() }, vm.appLockManager, { vaultUnlocked = false; lockRefresh += 1; vm.checkAppLock() }, { on -> lockRefresh += 1; onApplyFlagSecure(vm.appLockManager.isLockEnabled() && on) }, sellerProfile?.lastBackupEpochMs ?: 0L, vm::markBackupExportedNow)
                    } else if (role == UserRole.SELLER) {
                        val prof = sellerProfile
                        if (prof == null) SellerShopSetupCard(null) { n, a, u, p -> vm.createOrUpdateShop(n, a, u, p) }
                        else if (adminOpen) {
                            if (adminLocked) AppLockGateScreen(vm.appLockManager, "Admin Unlock / நிர்வாக பூட்டு") { vm.unlockApp(); vaultUnlocked = true }
                            else AdminControlPanelScreen(featureConfig, customProducts, vm::applyShopPreset, vm::updateFeatureConfig, vm::resetFeatureDefaults, vm::upsertCustomPosItem, vm::archiveCustomPosItem, vm::buildDailySummaryPdfBytes, vm::buildShopQrPosterPdfBytes, vm::buildSalesCsvBytes, prof.strictStockMode, vm::updateStrictStockMode, bataConfig, vm::updateBataConfig)
                        }
                        else if (packingSummary != null) SellerCounterPackingScreen(packingSummary!!, lastReceiptQr, { amt, note -> vm.buildDynamicUpiQrForOrder(amt, note) }, { col, mode, c, u, rsn, utr -> vm.confirmCounterOrderPacked(col, mode, c, u, rsn, utr) }, { qrGate.clearRecent(); vm.clearPackingSession() }, rawSellerItems, sellerScores, indiaLangCode == "ta", { it -> vm.addPackingLine(it) }, vm::editPackingLine, vm::deletePackingLine, onParkOrder = { vm.parkPackingSessionToPos() }, onEditPackingLineWithTier = { pid, tk, q, p -> vm.editPackingLine(pid, q, p, tk) }, onDeletePackingLineWithTier = { pid, tk -> vm.deletePackingLine(pid, tk) }, receiptQrFrames = lastReceiptQrFrames)
                        else if (posOpen) SellerSpeedPosScreen(prof.shopName, activePosSlot, slotCounts, activePosDrafts, rawSellerItems, udhaarList, eveningModeOn, clockDriftDetected, vm::selectPosSlot, vm::toggleEveningMode, { pId, qM, ovP -> vm.addOrUpdatePosItem(activePosSlot, pId, qM, ovP) }, { lbl, amtP -> vm.addPosMiscItem(activePosSlot, lbl, amtP) }, vm::removePosDraftRow, vm::clearPosDraftSlot, { al, ar, cb -> vm.addUdhaarCustomerImmediate(al, ar, cb) }, { amt, note -> vm.buildDynamicUpiQrForOrder(amt, note) }, vm::completePosCheckout, { posOpen = false }, sellerScores, indiaLangCode == "ta", prof.strictStockMode, posReserved, featureConfig.eveningDiscountPercent, featureConfig.eveningModeEnabled, featureConfig.buyerFlipViewEnabled, featureConfig.tareWeightEnabled, listOf(featureConfig.tarePreset1Grams, featureConfig.tarePreset2Grams), featureConfig.kooruButtonsEnabled, listOf(featureConfig.kooruPreset1Rs, featureConfig.kooruPreset2Rs, featureConfig.kooruPreset3Rs), onAddOrUpdateItemWithTier = { pId, qM, ovP, tK -> vm.addOrUpdatePosItem(activePosSlot, pId, qM, ovP, tK, false) }, reservedByProductTier = posReservedByTier, onAddOrUpdateItemMerged = { pId, qM, ovP, tK, merge -> vm.addOrUpdatePosItem(activePosSlot, pId, qM, ovP, tK, merge) }, onSetItemAllTiers = { pId, batch -> vm.setPosItemAllTiers(activePosSlot, pId, batch) }, activeCashier = activeCashier, cashierRoster = cashierRoster, onSwitchCashierWithPin = vm::switchCashierWithPin,
                            onOpenBarcodeScanner = { activeScanner = ActiveScanner.POS_SCAN_BARCODE },
                            upsellSuggestions = remember(activePosDrafts, coOccurrenceSnap, rawSellerItems) {
                                com.mecheri636.offline.domain.OfflineBiInsightsEngine.computeUpsellSuggestions(
                                    cartProductIds = activePosDrafts.map { it.productId }.filter { it > 0 }.toSet(),
                                    pairs = coOccurrenceSnap.first,
                                    productOrderCounts = coOccurrenceSnap.second,
                                    totalSampledOrders = coOccurrenceSnap.third,
                                    catalog = rawSellerItems,
                                    minPairCount = 2,
                                    minConfidence = 0.30,
                                    minLift = 1.05
                                )
                            },
                            onRepeatLastBill = { cid, al -> vm.repeatLastBillForCustomer(activePosSlot, cid, al) })
                        else when (selectedTab) {
                            0 -> Column(Modifier.fillMaxSize()) {
                                CatalogToolbar(UserRole.SELLER, filter, vm::updateFilter, { showSort = true }, { showFilter = true }, { showCustom = true }, rawSellerItems, sellerScores, indiaLangCode == "ta") { it -> if (adminLocked) adminOpen = true else editItem = it }
                                val vis = remember(rawSellerItems, filter) { CatalogFilterEngine.apply(rawSellerItems, UserRole.SELLER, filter) }
                                MultiViewCatalogBrowser(vis, UserRole.SELLER, filter, customization, { id, en -> if (adminLocked) adminOpen = true else vm.setSellerItemEnabled(id, en) }, { c, en -> if (adminLocked) adminOpen = true else vm.setCategoryEnabledForSeller(c, en) }, { item -> if (adminLocked) adminOpen = true else editItem = item }, { _, _, _ -> }, {}, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { it, d -> if (adminLocked) adminOpen = true else { val prev = it.pricePaise / 100.0; val next = (it.pricePaise + d).coerceAtLeast(0L) / 100.0; val cost = it.costPricePaise / 100.0; val oos = it.stockStatus == 0; vm.updateMorningRate(it.productId, next, cost, oos); priceUndoAction = "${PanIndiaProduceNames.nameForCode(indiaLangCode, it.productId, it.nameEn, it.nameTa)}: ₹${next.toInt()}" to { vm.updateMorningRate(it.productId, prev, cost, oos) } } }, { m -> vm.updateFilter { it.copy(viewMode = m) } }, vm::showStatus, scrollToTopTick)
                            }
                            1 -> SellerLiveBoardQrScreen(prof, vm.sellerShopBoardQrFrames.collectAsStateWithLifecycle().value, { v, p -> if (adminLocked) adminOpen = true else vm.updateShopUpi(v, p) }, { activeScanner = ActiveScanner.SELLER_SCAN_CART }, adminLocked, { adminOpen = true })
                            2 -> if (adminLocked) AppLockGateScreen(vm.appLockManager, "Owner Unlock / உரிமையாளர் பூட்டு") { vm.unlockApp(); vaultUnlocked = true } else SellerOpsV2Container(
                                recentOrders, remember(rawSellerItems) { rawSellerItems.filter { it.isEnabledInShop } },
                                vm::voidSellerOrder, vm::updateMorningRate, vm::editOrderPaymentAndNote,
                                udhaarList, vm::checkOrderDayZReported, vm::addUdhaarCustomerImmediate, vm::editOrderPaymentFull,
                                featureConfig.morningRateSweepEnabled,
                                fourReportsContent = {
                                    FourMasterReportsContainer(
                                        profitRange = profitRange, onSelectProfitRange = vm::selectProfitRange,
                                        itemwiseRows = itemwiseReport, enabledItems = remember(rawSellerItems) { rawSellerItems.filter { it.isEnabledInShop } },
                                        recentOrders = reportOrders, stockLedger = daywiseLedger,
                                        activeCashier = activeCashier, cashierRoster = cashierRoster,
                                        onSwitchCashier = vm::switchCashier, onAddCashier = vm::addOrUpdateCashier, onRemoveCashier = vm::removeCashier,
                                        onLoadOrderItems = vm::getOrderItemsOnce, onReturnSingleItem = vm::returnSingleOrderItem,
                                        privacyVeilOn = privacyVeilOn,
                                        selectedDayMs = selectedReportDayMs, onSelectDayMs = vm::selectReportDayMs, istDayTick = istDayTick,
                                        staffOrderLines = reportStaffLines, auditLogs = reportAuditLogs,
                                        bataConfig = bataConfig, onUpdateBataConfig = vm::updateBataConfig,
                                        onSwitchCashierWithPin = vm::switchCashierWithPin,
                                        onSetupOwner = vm::setupOrUpdateOwnerAccount,
                                        onAddStaffWithOwnerPin = vm::addStaffWithOwnerPin,
                                        onEditStaffWithOwnerPin = vm::editStaffWithOwnerPin,
                                        onRemoveStaffWithOwnerPin = vm::removeStaffWithOwnerPin,
                                        onChangeOwnPin = vm::changeOwnStaffPin,
                                        onBuildStaffBataCsv = vm::buildStaffBataCsvBytes,
                                        onBuildStaffBataPdf = vm::buildStaffBataPdfBytes,
                                        ownerPinRequired = ownerPinConfigured,
                                        onVerifyOwnerPin = vm::verifyOwnerPinForOverride,
                                        bi30dOrders = bi30dOrders,
                                        bi30dLines = bi30dLines,
                                        bi30dExpenses = bi30dExpenses,
                                        bi30dWaste = bi30dWaste,
                                        bi30dInwards = bi30dInwards,
                                        reportExpensesPaise = reportExpenses.sumOf { it.amountPaise },
                                        reportWastePaise = reportWaste.sumOf { it.lossPaise },
                                        customers = udhaarList,
                                        onExportFilteredCsv = { list -> vm.buildFilteredExplorerCsvBytes(list) }
                                    )
                                },
                                ownerPinRequired = ownerPinConfigured,
                                onVerifyOwnerPin = vm::verifyOwnerPinForOverride
                            ) {
                                SellerOpsHubScreen(profitReport, remember(rawSellerItems) { rawSellerItems.filter { it.isEnabledInShop } }, udhaarList, zReports, auditLogs, { t, a, n, c -> vm.recordExpense(t, a, n, c) }, { id, q, l, r -> vm.recordWaste(id, q, l, r) }, { id, q, c, n -> vm.recordStockInward(id, q, c, n) }, { al, ar, d, r, ex -> vm.upsertUdhaarCustomer(al, ar, d, r, ex) }, { o, c, n -> vm.recordCashZReportIst(o, c, n) }, { k, j -> vm.saveDraft(k, j) }, { k, cb -> vm.loadDraft(k, cb) }, { k -> vm.clearDraft(k) }, indiaLangCode == "ta", volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, recentExpenses, recentWaste, recentStockLedger, sellerScores, vm::editExpenseEntry, vm::deleteExpenseEntry, vm::editWasteEntry, vm::deleteWasteEntry, vm::editStockInwardEntry, vm::deleteStockInwardEntry, vm::editUdhaarCustomer, vm::deleteUdhaarCustomer, vm::editCashZReport, vm::deleteCashZReport, featureConfig.udhaarLedgerEnabled, profitRange, vm::selectProfitRange, xReport)
                            }
                        }
                    } else {
                        val buyerCatMap = remember(rawBuyerItems) { rawBuyerItems.associateBy { it.productId } }
                        val activeShop = savedShops.firstOrNull { it.shopId == selectedShopId }
                        val isHomeList = selectedShopId.isNullOrBlank() || selectedShopId == HOME_MARKET_SHOP_ID
                        when (selectedTab) {
                            0 -> BuyerShopsHubScreen(savedShops, selectedShopId, remember(rawSellerItems) { rawSellerItems.filter { it.productId < 10001 } }, buyerCart, lastSos, { id -> vm.selectBuyerShop(id); selectedTab = 1 }, { vm.selectBuyerShop(HOME_MARKET_SHOP_ID); selectedTab = 1 }, { activeScanner = ActiveScanner.BUYER_SCAN_SHOP }, { id -> vm.observeProductComparison(id) }, { rs, pr -> vm.computeQtyForRupees(rs, pr) }, { sid, id, q, p -> vm.selectBuyerShop(sid); vm.setBuyerCartQuantity(id, q, p); selectedTab = 2 }, { k -> vm.buildSosQrFrames(k) }, { activeScanner = ActiveScanner.SCAN_SOS }, { vm.clearLastSos() }, vm::renameSavedShop, vm::deleteSavedShop, buyerScores, indiaLangCode == "ta")
                            1 -> BuyerBrowseHeaderAndOverlays(activeShop, buyerCart, buyerCatMap, buyerProfile, bundleUndoLabel, vm::applyRecipeBundle, vm::undoLastRecipeBundle, { selectedTab = 2 }, { activeScanner = ActiveScanner.BUYER_SCAN_SHOP }) {
                                Column(Modifier.fillMaxSize()) {
                                    val mtVer by BuyerMultiTierCartStore.version.collectAsState()
                                    val bTot = remember(buyerCart, buyerCatMap, mtVer) { buyerCart.sumOf { ci -> BuyerMultiTierCartStore.computeItemTotalPaise(appCtx, ci, buyerCatMap[ci.productId]) } }
                                    val bBud = buyerProfile?.monthlyBudgetPaise ?: 0L; val bOver = bBud > 0L && bTot > bBud
                                    val bLbl = if (buyerCart.isNotEmpty()) "Cart ${CatalogFilterEngine.formatRs(bTot)}${if (bBud > 0L) "/${CatalogFilterEngine.formatRs(bBud)}" else ""} (${buyerCart.size})" else null
                                    val bUndoLbl = bundleUndoLabel ?: cartUndoLabel; val bUndoFn: (() -> Unit)? = when { bundleUndoLabel != null -> vm::undoLastRecipeBundle; cartUndoLabel != null -> vm::undoLastCartAction; else -> null }
                                    CatalogToolbar(UserRole.BUYER, filter, vm::updateFilter, { showSort = true }, { showFilter = true }, { showCustom = true }, rawBuyerItems, buyerScores, indiaLangCode == "ta") { it -> if (it.isEnabledInShop) vm.setBuyerCartQuantity(it.productId, it.buyerCartQtyMilli + if (it.unit == "kg") 250L else 1000L, it.pricePaise) }
                                    val vis = remember(rawBuyerItems, filter) { CatalogFilterEngine.apply(rawBuyerItems, UserRole.BUYER, filter) }
                                    MultiViewCatalogBrowser(vis, UserRole.BUYER, filter, customization, { _, _ -> }, { _, _ -> }, {}, { id, m, p -> vm.setBuyerCartQuantity(id, m, p) }, { id -> vm.toggleBuyerHiddenProduct(id, true) }, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { _, _ -> }, { m -> vm.updateFilter { it.copy(viewMode = m) } }, vm::showStatus, scrollToTopTick, bLbl, bOver, { selectedTab = 2 }, bUndoLbl, bUndoFn)
                                }
                            }
                            2 -> BuyerCartAndQrScreen(activeShop?.shopName ?: "Home List", isHomeList, buyerCart, buyerCatMap, remember(buyerCart, selectedShopId, rawBuyerItems, buyerProfile, heldCartIds) { vm.buildBuyerCartQr() }, buyerReceipts, buyerProfile, savedTemplates, { vm.clearActiveBuyerCart() }, { activeScanner = ActiveScanner.BUYER_SCAN_RECEIPT }, { activeScanner = ActiveScanner.BUYER_SCAN_SHOP }, vm::saveCurrentCartAsTemplate, vm::applySavedTemplate, vm::deleteSavedTemplate, vm::updateBuyerProfile, cartUndoLabel, { vm.undoLastCartAction() }, rawBuyerItems, buyerScores, heldCartIds, indiaLangCode == "ta", { id, m, p -> vm.setBuyerCartQuantity(id, m, p) }, vm::removeBuyerCartItemWithUndo, vm::toggleHoldCartItem, { o, n, q, p -> vm.swapBuyerCartItem(o, n, q, p) }, vm::renameSavedTemplate, cartQrFrames = remember(buyerCart, selectedShopId, rawBuyerItems, buyerProfile, heldCartIds, buyerMobile, buyerArea, includeIdentityInCartQr, indiaLangCode) { vm.buildBuyerCartQrFrames() }, buyerMobile = buyerMobile, buyerArea = buyerArea, includeIdentityInQr = includeIdentityInCartQr, onToggleIncludeIdentity = vm::setIncludeIdentityInCartQr, onSaveBuyerContact = vm::updateBuyerContact)
                        }
                    }
                }
            }
            }
        }
        EdgeFlashOverlay(survivalCfg.edgeFlashEnabled)
        }
        BackHandler(enabled = oledCurtainOn || showQuickLang || showControlCenter || showSurvival || packingSummary != null || posOpen || adminOpen) {
            when { oledCurtainOn -> oledCurtainOn = false; showQuickLang -> showQuickLang = false; showControlCenter -> showControlCenter = false; showSurvival -> showSurvival = false; packingSummary != null -> { qrGate.clearRecent(); vm.clearPackingSession() }; posOpen -> posOpen = false; adminOpen -> adminOpen = false }
        }
        if (proModeActive && showControlCenter) ControlCenterOverlayDialog(
            role = role, eveningModeOn = eveningModeOn, adminLocked = adminLocked,
            todayOrders = profitReport.completedOrders, todayNetPaise = profitReport.trueNetProfitPaise,
            buyerCartCount = buyerCart.size, buyerReceiptCount = buyerReceipts.size,
            oledDarkOn = customization.themeMode == AppThemeMode.OLED_DARK, flip180On = survivalCfg.flip180,
            rawSellerItems = rawSellerItems, sellerScores = sellerScores,
            onToggleEvening = { vm.toggleEveningMode() },
            onOpenPosOrScanner = { if (role == UserRole.SELLER) { adminOpen = false; posOpen = true } else activeScanner = ActiveScanner.BUYER_SCAN_SHOP },
            onSwitchShopOrRole = { selectedTab = 0 },
            onToggleOled = { vm.updateCustomization { c -> c.copy(themeMode = if (c.themeMode == AppThemeMode.OLED_DARK) AppThemeMode.values().first { it != AppThemeMode.OLED_DARK } else AppThemeMode.OLED_DARK) } },
            onToggleFlip180 = { val n = survivalCfg.copy(flip180 = !survivalCfg.flip180); survivalCfg = n; survivalStore.save(n) },
            onLockNow = { if (lockEnabled) { vaultUnlocked = false; vm.checkAppLock() } },
            onOpenSurvival = { showSurvival = true },
            onDismiss = { showControlCenter = false },
            shopName = sellerProfile?.shopName ?: "636mecheri",
            textScalePct = textScalePct,
            onTextScaleChange = vm::updateTextScalePct,
            privacyVeilOn = privacyVeilOn,
            onTogglePrivacyVeil = { privacyVeilOn = !privacyVeilOn },
            onOpenAdmin = { posOpen = false; adminOpen = true },
            uiMode = uiMode,
            onUiModeChange = vm::updateUiMode,
            indiaLangCode = indiaLangCode,
            bilingualEn = bilingualEn,
            onIndiaLangChange = vm::updateIndiaLang,
            onToggleBilingualEn = vm::toggleBilingualEn,
            zReportBodyProvider = vm::buildFull9BlockZReportText,
            zReportHtmlRows = vm.buildFull9BlockZReportHtmlRows()
        )
        if (showAccountDlg) OfflineAccountManagerDialog(
            store = accountStore,
            role = if (role == UserRole.SELLER) "SELLER" else "BUYER",
            onApplyBuyer = { nm, mb, ar, bud -> vm.updateBuyerProfile(nm, bud); vm.updateBuyerContact(mb, ar); vm.setIncludeIdentityInCartQr(true); vm.showStatus("Logged in: $nm") },
            onApplySeller = { nm, ar, upi -> vm.createOrUpdateShop(nm, ar, upi, sellerProfile?.upiPayeeName ?: ""); vm.showStatus("Shop account: $nm") },
            onApplySellerMobile = vm::updateSellerMobile,
            titleOverride = if (pendingProUpgrade) "Login to Unlock 💼 Pro Mode" else null,
            requireOwnerPinOnLogout = proModeActive && role == UserRole.SELLER && ownerPinConfigured,
            onVerifyOwnerPin = vm::verifyOwnerPinForOverride,
            onAuthSuccess = {
                accountTick++
                if (pendingProUpgrade) { setProMode(true); pendingProUpgrade = false }
            },
            onLoggedOut = {
                accountTick++
                setProMode(false)
            },
            onDismiss = { pendingProUpgrade = false; showAccountDlg = false }
        )
        if (showExitProPinGate) OwnerPinOverrideDialog(
            actionTitle = "Owner PIN required to exit Pro Mode into Simple Mode.",
            onVerify = { pin -> vm.verifyOwnerPinForOverride(pin, "EXIT_PRO_TO_SIMPLE") },
            onApproved = { showExitProPinGate = false; setProMode(false); vm.showStatus("🌿 Simple Mode ON") },
            onDismiss = { showExitProPinGate = false }
        )
        if (showSimpleTrustDlg) SimpleTrustInfoDialog(auditReport, { vm.refreshOfflineAudit() }, ::requestOpenPro) { showSimpleTrustDlg = false }
        simpleRateItem?.let { it ->
            SimpleSellerRateDialog(it, { sellRs, outToday -> vm.updateMorningRate(it.productId, sellRs, it.costPricePaise / 100.0, outToday) }) { simpleRateItem = null }
        }
        if (showSurvival) HardwareSurvivalDialog(
            config = survivalCfg,
            batteryPct = batStatus.first,
            sosFrames = vm.buildSosQrFrames("X1"),
            smsSummary = HardwareSurvivalMath.buildEmergencySmsSummary(sellerProfile?.shopName ?: "636mecheri", profitReport.completedOrders, profitReport.cashPaise, profitReport.upiPaise, profitReport.trueNetProfitPaise, batStatus.first),
            onUpdateConfig = { next -> survivalCfg = next; survivalStore.save(next) },
            onEnableOledCurtain = { oledCurtainOn = true },
            onOpenVaultBackup = { posOpen = false; adminOpen = false; selectedTab = 3 },
            onDismiss = { showSurvival = false }
        )
        if (showSort) SortDialog(filter.sortOption, { o -> vm.updateFilter { it.copy(sortOption = o) } }, { showSort = false })
        if (showFilter) FilterDialog(filter, { u -> vm.updateFilter { u } }, { showFilter = false })
        if (showCustom) VisualCustomizationDialog(customization, vm::updateCustomization, { showCustom = false })
        editItem?.let { it -> SellerEditItemDialog(it, { pr, co, gr, st, qty, bMin, bPr, vTag -> vm.updateSellerItemFull(it.productId, pr, co, gr, st, qty, bMin, bPr, vTag); liveEditDraft = null; loadedEditDraft = null; vm.clearDraft("edit_item_${it.productId}") }, { editItem = null }, loadedEditDraft?.takeIf { d -> d.first == it.productId }?.second, { d -> liveEditDraft = it.productId to d }, { pr, co, gr, st, qty, bMin, bPr, vTag, wMoves -> vm.updateSellerItemFull(it.productId, pr, co, gr, st, qty, bMin, bPr, vTag, wMoves); liveEditDraft = null; loadedEditDraft = null; vm.clearDraft("edit_item_${it.productId}") }) }
        val orbBillP = remember(orbPosDrafts, activePosSlot) { orbPosDrafts.filter { it.slotId == activePosSlot }.sumOf { r -> r.overrideLineTotalPaise ?: com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(r.qtyMilli, r.unitPricePaise) } }
        if (proModeActive) SmartFloatingOverlay(uiMode = uiMode, visible = !isLocked && !oledCurtainOn && !showControlCenter && !showSurvival && !adminOpen && !showQuickLang && !showAccountDlg, liveBillPaise = orbBillP, privacyVeilOn = privacyVeilOn, onTogglePos = { posOpen = !posOpen; adminOpen = false }, onOpenControlCenter = { showControlCenter = true }, onOpenAdmin = { posOpen = false; adminOpen = true }, onOpenSurvival = { showSurvival = true }, onTogglePrivacyVeil = { privacyVeilOn = !privacyVeilOn }, isPosOpen = posOpen, isSeller = (role == UserRole.SELLER), onOpenLang = { showQuickLang = true })
        if (showQuickLang) PanIndiaLanguagePickerDialog(indiaLangCode, bilingualEn, vm::updateIndiaLang, vm::toggleBilingualEn) { showQuickLang = false }
        OledDimCurtainOverlay(oledCurtainOn) { oledCurtainOn = false }
    }
    }
    }
}
