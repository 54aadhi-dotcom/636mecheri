package com.mecheri636.offline

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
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
import com.mecheri636.offline.ui.MecheriViewModel
import com.mecheri636.offline.ui.catalog.*
import com.mecheri636.offline.legal.ConsentAuditStore
import com.mecheri636.offline.legal.ConsentGateMode
import com.mecheri636.offline.legal.RuralLegalAndPrivacyStatusSheet
import com.mecheri636.offline.ui.legal.RuralConsentGateScreen
import com.mecheri636.offline.ui.screens.*
import com.mecheri636.offline.voice.OfflineTtsManager

private enum class ActiveScanner { NONE, BUYER_SCAN_SHOP, SELLER_SCAN_CART }

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableStateOf(0)
    private val volumeKeyStepEnabled = mutableStateOf(false)
    private val volumeStepEvent = mutableStateOf(0 to 0)

    private fun applyKeepScreenOn(keep: Boolean) {
        if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun applyStatusBarAppearance(isLightBackground: Boolean) {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightBackground
        controller.isAppearanceLightNavigationBars = isLightBackground
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.mecheri636.offline.security.OfflineCrashGuard.install(applicationContext)
        setContent {
            MecheriRootApp(
                vm = viewModel(),
                volumeKeyStepEnabled = volumeKeyStepEnabled.value,
                onToggleVolumeKeyStep = { volumeKeyStepEnabled.value = it },
                volumeStepEvent = volumeStepEvent.value,
                onApplyKeepScreenOn = ::applyKeepScreenOn,
                onApplyStatusBarAppearance = ::applyStatusBarAppearance,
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

    override fun onResume() {
        super.onResume()
        resumeTick.value += 1
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MecheriRootApp(
    vm: MecheriViewModel,
    volumeKeyStepEnabled: Boolean,
    onToggleVolumeKeyStep: (Boolean) -> Unit,
    volumeStepEvent: Pair<Int, Int>,
    onApplyKeepScreenOn: (Boolean) -> Unit,
    onApplyStatusBarAppearance: (Boolean) -> Unit,
    resumeTick: Int = 0
) {
    val role by vm.role.collectAsStateWithLifecycle()
    val customization by vm.customization.collectAsStateWithLifecycle()
    val textScalePct by vm.textScalePct.collectAsStateWithLifecycle()
    val uiMode by vm.uiMode.collectAsStateWithLifecycle()
    val indiaLangCode by vm.indiaLangCode.collectAsStateWithLifecycle()
    val bilingualEn by vm.bilingualEn.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val sellerProfile by vm.sellerProfile.collectAsStateWithLifecycle()
    val buyerProfile by vm.buyerProfile.collectAsStateWithLifecycle()
    val rawSellerItems by vm.rawSellerCatalog.collectAsStateWithLifecycle()
    val savedShops by vm.savedShops.collectAsStateWithLifecycle()
    val selectedShopId by vm.selectedBuyerShopId.collectAsStateWithLifecycle()
    val rawBuyerItems by vm.rawBuyerCatalog.collectAsStateWithLifecycle()
    val buyerCart by vm.activeBuyerCart.collectAsStateWithLifecycle()
    val cartUndoLabel by vm.cartUndoLabel.collectAsStateWithLifecycle()
    val buyerReceipts by vm.buyerReceipts.collectAsStateWithLifecycle()
    val packingSummary by vm.packingSummary.collectAsStateWithLifecycle()
    val lastReceiptQr by vm.lastReceiptQr.collectAsStateWithLifecycle()
    val lastReceiptQrFrames by vm.lastReceiptQrFrames.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
    val sellerScores by vm.sellerSuggestionScores.collectAsStateWithLifecycle()
    val buyerScores by vm.buyerSuggestionScores.collectAsStateWithLifecycle()
    val heldCartIds by vm.heldCartIds.collectAsStateWithLifecycle()
    val buyerMobile by vm.buyerMobile.collectAsStateWithLifecycle()
    val buyerArea by vm.buyerArea.collectAsStateWithLifecycle()
    val includeIdentityInCartQr by vm.includeIdentityInCartQr.collectAsStateWithLifecycle()
    val sellerVariantsByProduct by vm.sellerVariantsByProduct.collectAsStateWithLifecycle()
    val buyerVariantsByProduct by vm.activeBuyerVariantsByProduct.collectAsStateWithLifecycle()
    val buyerCartVariantsByProduct by vm.activeBuyerCartVariantsByProduct.collectAsStateWithLifecycle()

    var roleChosen by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable(role) { mutableStateOf(0) }
    var activeScanner by rememberSaveable { mutableStateOf(ActiveScanner.NONE) }
    var showQuickLang by rememberSaveable { mutableStateOf(false) }
    var showBackupDialog by rememberSaveable { mutableStateOf(false) }
    var showCrashDialog by rememberSaveable { mutableStateOf(false) }
    var showSort by rememberSaveable { mutableStateOf(false) }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    val dualAxisCtx = androidx.compose.ui.platform.LocalContext.current
    val dualAxisPrefs = remember(dualAxisCtx) { dualAxisCtx.getSharedPreferences("mecheri_ui_prefs", android.content.Context.MODE_PRIVATE) }
    var sellerBrowseShopType by remember { mutableStateOf(com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE) }
    var sellerRailOpen by remember { mutableStateOf(dualAxisPrefs.getBoolean("seller_side_rail_open", false)) }
    var sellerSyncedSubCat by remember { mutableStateOf<String?>(null) }
    var buyerShopType by remember { mutableStateOf(com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE) }
    var buyerRailOpen by remember { mutableStateOf(dualAxisPrefs.getBoolean("buyer_side_rail_open", false)) }
    var buyerSyncedSubCat by remember { mutableStateOf<String?>(null) }
    var lastBuyerShopForDualAxis by remember { mutableStateOf<String?>(null) }
    var showCustom by rememberSaveable { mutableStateOf(false) }
    var simpleRateItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var variantMatrixItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var buyerVariantPickerItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var scrollToTopTick by remember { mutableStateOf(0) }
    val qrGate = remember { QrPreFilterGate() }

    LaunchedEffect(resumeTick) { if (resumeTick > 0) vm.refreshIstDayClock() }
    LaunchedEffect(activeScanner, role, selectedTab, buyerCart.size) {
        val keepOn = activeScanner != ActiveScanner.NONE ||
            (role == UserRole.SELLER && selectedTab == 1) ||
            (role == UserRole.BUYER && selectedTab == 1 && buyerCart.isNotEmpty())
        onApplyKeepScreenOn(keepOn)
    }
    LaunchedEffect(customization.themeMode) {
        onApplyStatusBarAppearance(customization.themeMode != AppThemeMode.OLED_DARK)
    }

    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val consentStore = remember(appCtx) {
        ConsentAuditStore(appCtx, ConsentGateMode.EVERY_LAUNCH_ALL_CHECKBOXES)
    }
    var consentVerified by remember { mutableStateOf(!consentStore.requiresFullCheckboxGate()) }
    var showLegalStatusSheet by rememberSaveable { mutableStateOf(false) }
    var consentReceipt by remember { mutableStateOf(consentStore.getLastReceipt()) }
    LaunchedEffect(Unit) {
        if (consentReceipt.acceptedEpochMs == 0L) {
            showQuickLang = true
        }
    }
    val colors = if (customization.themeMode == AppThemeMode.OLED_DARK) {
        darkColorScheme(primary = Color(0xFF81C784), background = Color.Black, surface = Color(0xFF121212))
    } else {
        lightColorScheme(
            primary = Color(0xFF1B5E20),
            secondaryContainer = Color(0xFFE8F5E9),
            background = Color(0xFFF5F5F5),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFFFFFFF),
            outline = Color(0xFFE0E0E0),
            outlineVariant = Color(0xFFE0E0E0)
        )
    }

    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scaledDensity = remember(baseDensity, textScalePct) {
        if (textScalePct == 100 && baseDensity.fontScale in 0.85f..2.0f) {
            baseDensity
        } else {
            androidx.compose.ui.unit.Density(
                baseDensity.density,
                (baseDensity.fontScale * (textScalePct / 100f)).coerceIn(0.85f, 2.0f)
            )
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            PanIndiaProduceNames.init(appCtx)
        }
    }
    val activeLangSpec = remember(indiaLangCode) { PanIndiaLanguageEngine.byCode(indiaLangCode) }
    val uiStr = remember(indiaLangCode) { PanIndiaStrings.forCode(indiaLangCode) }
    val simStr = remember(indiaLangCode) { PanIndiaStrings.simpleForCode(indiaLangCode) }
    LaunchedEffect(indiaLangCode) {
        OfflineVoiceHelper.activeLangCode = indiaLangCode
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            PanIndiaProduceNames.loadActiveMpakLanguage(appCtx, indiaLangCode)
        }
    }
    val appDir = if (activeLangSpec.isRtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
    val buyerCartBridge = remember(selectedShopId) {
        val isH = selectedShopId.isNullOrBlank() || selectedShopId == HOME_MARKET_SHOP_ID
        val sKey = if (isH) HOME_MARKET_SHOP_ID else selectedShopId!!
        BuyerCartBridge(sKey, isH) { pid, tMap, baseP -> vm.setBuyerCartMultiTier(pid, tMap, baseP) }
    }
    val catalogVariantMaps = remember(sellerVariantsByProduct, buyerVariantsByProduct, buyerCartVariantsByProduct, selectedShopId) {
        val isH = selectedShopId.isNullOrBlank() || selectedShopId == HOME_MARKET_SHOP_ID
        CatalogVariantDisplayMaps(
            sellerVariants = sellerVariantsByProduct,
            buyerShopVariants = if (isH) emptyMap() else buyerVariantsByProduct,
            buyerCartVariants = if (isH) emptyMap() else buyerCartVariantsByProduct
        )
    }

    fun selectRole(target: UserRole) {
        if (role != target) vm.toggleRole()
        selectedTab = 0
        roleChosen = true
    }

    CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides scaledDensity,
        androidx.compose.ui.platform.LocalLayoutDirection provides appDir,
        LocalUiExperienceMode provides uiMode,
        LocalIndiaLang provides activeLangSpec,
        LocalBuyerCartBridge provides buyerCartBridge,
        LocalCatalogVariantMaps provides catalogVariantMaps
    ) {
        MaterialTheme(colorScheme = colors) {
            Box(Modifier.fillMaxSize()) {
                if (!consentVerified) {
                    RuralConsentGateScreen(
                        langCode = indiaLangCode,
                        allowBackToLanguage = true,
                        onBackToLanguage = { showQuickLang = true },
                        onSpeak = { code, text ->
                            com.mecheri636.offline.ui.screens.OfflineSpeechEngine.speakOfflineOrChime(appCtx, text, code)
                        },
                        onAllCheckboxesVerified = { keys ->
                            consentReceipt = consentStore.recordVerifiedConsent(indiaLangCode, keys)
                            consentVerified = true
                        }
                    )
                } else if (activeScanner != ActiveScanner.NONE) {
                    BackHandler { activeScanner = ActiveScanner.NONE }
                    OfflineQrScannerScreen(
                        title = if (activeScanner == ActiveScanner.BUYER_SCAN_SHOP) uiStr.scanShop else uiStr.scanCart,
                        onQrComplete = { qr ->
                            val mode = activeScanner
                            activeScanner = ActiveScanner.NONE
                            if (mode == ActiveScanner.BUYER_SCAN_SHOP) {
                                vm.handleScannedShopBoardQr(qr)
                                selectedTab = 0
                            } else {
                                vm.handleScannedBuyerCartQr(qr)
                                selectedTab = 2
                            }
                        },
                        onCancel = { activeScanner = ActiveScanner.NONE },
                        preFilter = { qr ->
                            val sm = if (activeScanner == ActiveScanner.BUYER_SCAN_SHOP) QrScanMode.BUYER_SHOP_BOARD else QrScanMode.SELLER_CART
                            (qrGate.evaluate(sm, qr) as? QrGateResult.Reject)?.message
                        },
                        allowBarcodes = false
                    )
                } else if (!roleChosen) {
                    RoleChoiceStartScreen(
                        buyerLabel = uiStr.buyer,
                        sellerLabel = uiStr.seller,
                        isTamil = indiaLangCode == "ta",
                        onPickBuyer = { selectRole(UserRole.BUYER) },
                        onPickSeller = { selectRole(UserRole.SELLER) },
                        onOpenLang = { showQuickLang = true },
                        onOpenLegal = { showLegalStatusSheet = true }
                    )
                } else {
                    val snack = remember { SnackbarHostState() }
                    var priceUndoAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
                    LaunchedEffect(statusMsg) { statusMsg?.let { snack.showSnackbar(it); vm.clearStatusMessage() } }
                    LaunchedEffect(priceUndoAction) {
                        val act = priceUndoAction ?: return@LaunchedEffect
                        val res = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                            snack.showSnackbar(act.first, actionLabel = PanIndiaStrings.bi("Undo", "மீட்டெடு", indiaLangCode), duration = SnackbarDuration.Indefinite)
                        }
                        if (res == SnackbarResult.ActionPerformed) act.second()
                        else snack.currentSnackbarData?.dismiss()
                        priceUndoAction = null
                    }

                    Scaffold(
                        snackbarHost = { SnackbarHost(snack) },
                        topBar = {
                            val adaptiveTop = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout()
                            val topBarCtx = androidx.compose.ui.platform.LocalContext.current
                            val hasLocalCrash = remember(showCrashDialog) {
                                !com.mecheri636.offline.security.OfflineCrashGuard.readLastCrash(topBarCtx).isNullOrBlank()
                            }
                            val isVoiceOn = OfflineVoiceHelper.enabled
                            val toolItems = listOf(
                                com.mecheri636.offline.ui.screens.TopBarToolItem("🌐", "Language") { showQuickLang = true },
                                com.mecheri636.offline.ui.screens.TopBarToolItem(
                                    icon = if (isVoiceOn) "🔊" else "🔇",
                                    label = if (isVoiceOn) "Voice ON / Mute" else "Voice Muted"
                                ) { OfflineVoiceHelper.toggleEnabled(topBarCtx) },
                                com.mecheri636.offline.ui.screens.TopBarToolItem("🛡️", "Legal and DPDPA") { showLegalStatusSheet = true },
                                com.mecheri636.offline.ui.screens.TopBarToolItem("🔐", "Backup and Restore") { showBackupDialog = true },
                                com.mecheri636.offline.ui.screens.TopBarToolItem("🩺", "Offline Crash Log", showAlertDot = hasLocalCrash) { showCrashDialog = true }
                            )
                            val roleLabel = if (role == UserRole.SELLER) uiStr.seller else uiStr.buyer
                            val nextRoleLabel = if (role == UserRole.SELLER) uiStr.buyer else uiStr.seller
                            if (adaptiveTop.isCompactHeight) {
                                Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                                            .heightIn(min = 42.dp)
                                            .padding(horizontal = 10.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.brandText()} • $roleLabel",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        com.mecheri636.offline.ui.screens.TopBarUtilityStrip(items = toolItems)
                                        FilledTonalButton(
                                            onClick = { vm.toggleRole(); selectedTab = 0 },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.heightIn(min = 32.dp).widthIn(max = 148.dp)
                                        ) {
                                            Icon(Icons.Default.SwapHoriz, null, Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = nextRoleLabel,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text(com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.brandText(), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                roleLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    actions = {
                                        com.mecheri636.offline.ui.screens.TopBarUtilityStrip(items = toolItems)
                                        FilledTonalButton(
                                            onClick = { vm.toggleRole(); selectedTab = 0 },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 34.dp).widthIn(max = 148.dp).padding(end = 4.dp)
                                        ) {
                                            Icon(Icons.Default.SwapHoriz, null, Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = nextRoleLabel,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                )
                            }
                        },
                        bottomBar = {
                            val adaptiveNav = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout()
                            val isImeOpenNav = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
                            if (adaptiveNav.isCompactHeight) {
                                if (!isImeOpenNav) {
                                    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .windowInsetsPadding(
                                                    WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                                                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (role == UserRole.SELLER) {
                                                CompactLandscapeNavTab(selectedTab == 0, { selectedTab = 0 }, { Icon(Icons.Default.Storefront, null, Modifier.size(18.dp)) }, simStr.rates)
                                                CompactLandscapeNavTab(selectedTab == 1, { selectedTab = 1 }, { Icon(Icons.Default.QrCode, null, Modifier.size(18.dp)) }, uiStr.shopQr)
                                                CompactLandscapeNavTab(selectedTab == 2, { selectedTab = 2 }, { Icon(Icons.Default.ShoppingBag, null, Modifier.size(18.dp)) }, simStr.packAndPay)
                                            } else {
                                                CompactLandscapeNavTab(selectedTab == 0, { selectedTab = 0 }, { Icon(Icons.Default.Storefront, null, Modifier.size(18.dp)) }, simStr.rates)
                                                CompactLandscapeNavTab(false, { activeScanner = ActiveScanner.BUYER_SCAN_SHOP }, { Icon(Icons.Default.QrCodeScanner, null, Modifier.size(18.dp)) }, uiStr.scanShop)
                                                CompactLandscapeNavTab(selectedTab == 1, { selectedTab = 1 }, { MarketBagCanvasIcon(18.dp) }, "${uiStr.cart} (${buyerCart.size})")
                                            }
                                        }
                                    }
                                }
                            } else {
                                NavigationBar {
                                    if (role == UserRole.SELLER) {
                                        NavigationBarItem(selectedTab == 0, { selectedTab = 0 }, { Icon(Icons.Default.Storefront, null) }, label = { Text(simStr.rates, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                        NavigationBarItem(selectedTab == 1, { selectedTab = 1 }, { Icon(Icons.Default.QrCode, null) }, label = { Text(uiStr.shopQr, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                        NavigationBarItem(selectedTab == 2, { selectedTab = 2 }, { Icon(Icons.Default.ShoppingBag, null) }, label = { Text(simStr.packAndPay, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                    } else {
                                        NavigationBarItem(selectedTab == 0, { selectedTab = 0 }, { Icon(Icons.Default.Storefront, null) }, label = { Text(simStr.rates, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                        NavigationBarItem(false, { activeScanner = ActiveScanner.BUYER_SCAN_SHOP }, { Icon(Icons.Default.QrCodeScanner, null) }, label = { Text(uiStr.scanShop, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                                        NavigationBarItem(selectedTab == 1, { selectedTab = 1 }, { MarketBagCanvasIcon(22.dp) }, label = { Text("${uiStr.cart} (${buyerCart.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                    }
                                }
                            }
                        }
                    ) { pad ->
                        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
                            val isCompactLandRoot = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout().isCompactHeight
                            val isImeOpenRoot = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
                            var sellerSearchOpen by remember { mutableStateOf(false) }
                            var buyerSearchOpen by remember { mutableStateOf(false) }
                            LaunchedEffect(role, selectedTab) {
                                sellerSearchOpen = false
                                buyerSearchOpen = false
                            }
                            if (role == UserRole.SELLER) {
                                val sellerNavPrefs = dualAxisPrefs
                                val prof = sellerProfile
                                if (prof == null) {
                                    SellerShopSetupCard(null, { n, a, u, p -> vm.createOrUpdateShop(n, a, u, p) }, { n, a, u, p, st -> vm.createOrUpdateShop(n, a, u, p, st) })
                                } else if (packingSummary != null) {
                                    SellerCounterPackingScreen(
                                        packingSummary!!,
                                        lastReceiptQr,
                                        { amt, note -> vm.buildDynamicUpiQrForOrder(amt, note) },
                                        { col, mode, c, u, rsn, utr -> vm.confirmCounterOrderPacked(col, mode, c, u, rsn, utr) },
                                        { qrGate.clearRecent(); vm.clearPackingSession() },
                                        rawSellerItems,
                                        sellerScores,
                                        indiaLangCode == "ta",
                                        { it -> vm.addPackingLine(it) },
                                        vm::editPackingLine,
                                        vm::deletePackingLine,
                                        onParkOrder = { vm.parkPackingSessionToPos(); selectedTab = 0 },
                                        onEditPackingLineWithTier = { pid, tk, q, p -> vm.editPackingLine(pid, q, p, tk) },
                                        onDeletePackingLineWithTier = { pid, tk -> vm.deletePackingLine(pid, tk) },
                                        receiptQrFrames = lastReceiptQrFrames
                                    )
                                } else when (selectedTab) {
                                    0 -> Column(Modifier.fillMaxSize()) {
                                        var showAddCustom by rememberSaveable { mutableStateOf(false) }
                                        var sellerToolsOpen by remember { mutableStateOf(false) }
                                        val allPosDrafts by vm.allPosDrafts.collectAsStateWithLifecycle()
                                        val parkedBySlot = remember(allPosDrafts) {
                                            allPosDrafts.filter { it.productId > 0 && it.qtyMilli > 0L }.groupBy { it.slotId }.toSortedMap()
                                        }
                                        if (parkedBySlot.isNotEmpty() && !(isCompactLandRoot && (sellerSearchOpen || isImeOpenRoot))) {
                                            val orgStr = com.mecheri636.offline.ui.catalog.PanIndiaStrings.orgCurrent()
                                            Row(
                                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("⏸ ${orgStr.parked}:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                                                parkedBySlot.forEach { (sid, rows) ->
                                                    val totP = rows.sumOf { it.overrideLineTotalPaise ?: com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(it.qtyMilli, it.unitPricePaise) }
                                                    val alias = vm.parkedSlotAlias(sid).ifBlank { "${orgStr.slot} $sid" }
                                                    FilterChip(
                                                        selected = true,
                                                        onClick = { vm.resumeParkedSlotToPacking(sid) },
                                                        label = { Text("$alias (${rows.size}) • ${com.mecheri636.offline.ui.catalog.CatalogFilterEngine.formatRs(totP)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                                        trailingIcon = {
                                                            IconButton(onClick = { vm.discardParkedSlot(sid) }, modifier = Modifier.size(22.dp)) {
                                                                Text("✕", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        val sellerShopOpts = remember { com.mecheri636.offline.ui.catalog.ShopTypeOption.values().toList() }
                                        val shopFilteredSeller = remember(rawSellerItems, sellerBrowseShopType) {
                                            if (sellerBrowseShopType == com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE) rawSellerItems
                                            else rawSellerItems.filter { com.mecheri636.offline.ui.catalog.ShopTypeRegistry.matchesProduct(sellerBrowseShopType, it.categoryCode, it.productId) }
                                        }
                                        var sellerHeaderCollapsed by remember { mutableStateOf(false) }
                                        val sellerStripState = androidx.compose.foundation.lazy.rememberLazyListState()
                                        val sellerSyncedParent = remember(sellerBrowseShopType, sellerSyncedSubCat) {
                                            com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.resolveHorizontalHighlight(sellerBrowseShopType, sellerSyncedSubCat)
                                        }
                                        LaunchedEffect(sellerSyncedParent) {
                                            val idx = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.horizontalStripIndex(sellerSyncedParent, sellerShopOpts)
                                            sellerStripState.animateScrollToItem((idx - 1).coerceAtLeast(0))
                                        }
                                        val sellerRailAllowed = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.shouldAllowSideRail(filter.viewMode)
                                        androidx.compose.animation.AnimatedVisibility(visible = !sellerHeaderCollapsed && !(isCompactLandRoot && (sellerSearchOpen || isImeOpenRoot))) {
                                            androidx.compose.foundation.lazy.LazyRow(
                                                state = sellerStripState,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                item(key = "SH_ALL") {
                                                    val allLocked = sellerBrowseShopType == com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                    FilterChip(
                                                        selected = allLocked,
                                                        onClick = {
                                                            val nextSt = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                            sellerBrowseShopType = nextSt
                                                            sellerSyncedSubCat = null
                                                            if (filter.selectedCategories.isNotEmpty()) {
                                                                vm.updateFilter { it.copy(selectedCategories = emptySet()) }
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 32.dp),
                                                        border = FilterChipDefaults.filterChipBorder(
                                                            enabled = true,
                                                            selected = allLocked,
                                                            borderColor = MaterialTheme.colorScheme.outline,
                                                            selectedBorderColor = MaterialTheme.colorScheme.onSurface,
                                                            borderWidth = 1.dp,
                                                            selectedBorderWidth = 2.dp
                                                        ),
                                                        label = {
                                                            Text(
                                                                "${if (allLocked) "✓ " else ""}🏪 ${com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("All", "அனைத்து")}",
                                                                fontSize = 10.sp,
                                                                fontWeight = if (allLocked) FontWeight.Bold else FontWeight.Normal,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    )
                                                }
                                                items(count = sellerShopOpts.size, key = { idx -> "SH_${sellerShopOpts[idx].code}" }) { idx ->
                                                    val opt = sellerShopOpts[idx]
                                                    val isLocked = sellerBrowseShopType == opt.code
                                                    val isSynced = !isLocked && sellerSyncedParent == opt.code
                                                    val chipActive = isLocked || isSynced
                                                    FilterChip(
                                                        selected = chipActive,
                                                        onClick = {
                                                            val nextSt = if (isLocked) com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE else opt.code
                                                            sellerBrowseShopType = nextSt
                                                            sellerSyncedSubCat = null
                                                            if (filter.selectedCategories.isNotEmpty()) {
                                                                vm.updateFilter { cur ->
                                                                    cur.copy(
                                                                        selectedCategories = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.reconcileSelectedSubCategories(
                                                                            cur.selectedCategories,
                                                                            nextSt
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 32.dp),
                                                        border = FilterChipDefaults.filterChipBorder(
                                                            enabled = true,
                                                            selected = chipActive,
                                                            borderColor = MaterialTheme.colorScheme.outline,
                                                            selectedBorderColor = MaterialTheme.colorScheme.onSurface,
                                                            borderWidth = 1.dp,
                                                            selectedBorderWidth = if (isLocked) 2.dp else 1.5.dp
                                                        ),
                                                        label = {
                                                            val prefix = if (isLocked) "✓ " else if (isSynced) "▸ " else ""
                                                            Text(
                                                                "$prefix${opt.icon} ${com.mecheri636.offline.ui.catalog.PanIndiaStrings.shopTypeText(opt.code)}",
                                                                fontSize = 10.sp,
                                                                fontWeight = if (isLocked || isSynced) FontWeight.Bold else FontWeight.Normal,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    )
                                                }
                                                item(key = "SH_ADD_ITEM") {
                                                    FilterChip(
                                                        selected = false,
                                                        onClick = { showAddCustom = true },
                                                        modifier = Modifier.heightIn(min = 32.dp),
                                                        label = {
                                                            Text(
                                                                "➕ " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Add Item", "புதிய பொருள்"),
                                                                fontSize = 10.sp,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        if (showAddCustom) QuickCustomItemDialog(onSave = { en, ta, u, p -> vm.upsertCustomPosItem(null, en, ta, u, p, 0.0); showAddCustom = false }, onDismiss = { showAddCustom = false })
                                        CatalogToolbar(UserRole.SELLER, filter, vm::updateFilter, { showSort = true }, { showFilter = true }, { showCustom = true }, shopFilteredSeller, sellerScores, indiaLangCode == "ta", toolsOpen = sellerToolsOpen, onToggleTools = { sellerToolsOpen = !sellerToolsOpen }, compactCollapsed = sellerHeaderCollapsed, showSideRailToggle = sellerRailAllowed, sideRailOpen = sellerRailOpen, onToggleSideRail = { val next = !sellerRailOpen; sellerRailOpen = next; sellerNavPrefs.edit().putBoolean("seller_side_rail_open", next).apply() }, onSearchOpenChange = { sellerSearchOpen = it }) { it -> simpleRateItem = it }
                                        val vis = remember(shopFilteredSeller, filter) { CatalogFilterEngine.apply(shopFilteredSeller, UserRole.SELLER, filter) }
                                        MultiViewCatalogBrowser(
                                            vis, UserRole.SELLER, filter, customization,
                                            vm::setSellerItemEnabled, vm::setCategoryEnabledForSeller,
                                            { item -> simpleRateItem = item },
                                            { _, _, _ -> }, {},
                                            volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent,
                                            { it, d ->
                                                val prev = it.pricePaise / 100.0
                                                val next = (it.pricePaise + d).coerceAtLeast(0L) / 100.0
                                                val cost = it.costPricePaise / 100.0
                                                val oos = it.stockStatus == 0
                                                vm.updateMorningRate(it.productId, next, cost, oos)
                                                priceUndoAction = "${PanIndiaProduceNames.nameForCode(indiaLangCode, it.productId, it.nameEn, it.nameTa)}: ₹${next.toInt()}" to { vm.updateMorningRate(it.productId, prev, cost, oos) }
                                            },
                                            { m -> vm.updateFilter { it.copy(viewMode = m) } },
                                            vm::showStatus, scrollToTopTick,
                                            showAdvancedControls = sellerToolsOpen,
                                            onHeaderCollapseChange = { collapsed ->
                                                sellerHeaderCollapsed = collapsed
                                                if (collapsed) sellerToolsOpen = false
                                            },
                                            sideRailOpen = sellerRailOpen,
                                            activeHorizontalShopType = sellerBrowseShopType,
                                            onActiveSubCategorySync = { subCat -> sellerSyncedSubCat = subCat },
                                            onResetAllFilters = {
                                                sellerBrowseShopType = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                sellerSyncedSubCat = null
                                                vm.updateFilter { it.resetFacets().copy(searchQuery = "", sellerShowAddedOnly = false) }
                                            }
                                        )
                                    }
                                    1 -> {
                                        val posterCtx = androidx.compose.ui.platform.LocalContext.current
                                        SellerLiveBoardQrScreen(
                                            prof,
                                            vm.sellerShopBoardQrFrames.collectAsStateWithLifecycle().value,
                                            vm::updateShopUpi,
                                            { activeScanner = ActiveScanner.SELLER_SCAN_CART },
                                            false,
                                            {},
                                            onExportWallPosterPdf = {
                                                val pdfBytes = vm.buildShopQrPosterPdfBytes(ExportPaperSize.A4)
                                                if (pdfBytes != null) {
                                                    OfflineExportEngine.printPdfLocally(posterCtx, "636mecheri_Wall_Poster", pdfBytes)
                                                        .onFailure { err -> vm.showStatus("Poster PDF failed: ${err.message}") }
                                                } else {
                                                    vm.showStatus(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("Add 1+ priced item in Rates to create Wall Poster PDF.", "Add 1+ priced item in Rates to create Wall Poster PDF."))
                                                }
                                            }
                                        )
                                    }
                                    else -> SimpleSellerPackAndPayHome(prof.shopName, 0, { activeScanner = ActiveScanner.SELLER_SCAN_CART })
                                }
                            } else {
                                val buyerCatMap = remember(rawBuyerItems) { rawBuyerItems.associateBy { it.productId } }
                                val activeShop = savedShops.firstOrNull { it.shopId == selectedShopId }
                                val isHomeList = selectedShopId.isNullOrBlank() || selectedShopId == HOME_MARKET_SHOP_ID
                                val buyerNavPrefs = dualAxisPrefs
                                LaunchedEffect(selectedShopId) {
                                    if (lastBuyerShopForDualAxis != null && lastBuyerShopForDualAxis != selectedShopId) {
                                        buyerShopType = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                        buyerSyncedSubCat = null
                                    }
                                    lastBuyerShopForDualAxis = selectedShopId
                                }
                                when (selectedTab) {
                                    0 -> Column(Modifier.fillMaxSize()) {
                                        val mtVer by BuyerMultiTierCartStore.version.collectAsState()
                                        val bTot = remember(buyerCart, buyerCatMap, buyerVariantsByProduct, buyerCartVariantsByProduct, isHomeList, mtVer) {
                                            buyerCart.sumOf { ci ->
                                                val vLines = if (isHomeList) emptyList() else buyerCartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
                                                val shopVars = buyerVariantsByProduct[ci.productId].orEmpty()
                                                if (vLines.isNotEmpty() && shopVars.isNotEmpty()) {
                                                    vLines.sumOf { vl ->
                                                        val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                                                        if (sv == null || !sv.isAvailable) 0L
                                                        else if (vl.billingLockMode == com.mecheri636.offline.domain.VariantBillingLock.LOCK_RUPEE.name && vl.targetRupeesPaise > 0L) vl.targetRupeesPaise
                                                        else com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(vl.qtyMilli, sv.sellingPricePaise.takeIf { it > 0L } ?: vl.snapshotPricePaise)
                                                    }
                                                } else {
                                                    BuyerMultiTierCartStore.computeItemTotalPaise(appCtx, ci, buyerCatMap[ci.productId])
                                                }
                                            }
                                        }
                                        LaunchedEffect(bTot) { com.mecheri636.offline.ui.catalog.BuyerCashBudgetStore.updateCartTotalPaise(bTot) }
                                        val bCnt = remember(buyerCart, buyerCartVariantsByProduct, isHomeList) {
                                            buyerCart.sumOf { ci ->
                                                val vc = if (isHomeList) 0 else buyerCartVariantsByProduct[ci.productId].orEmpty().count { it.qtyMilli > 0L }
                                                if (vc > 0) vc else 1
                                            }
                                        }
                                        val bLbl = if (buyerCart.isNotEmpty()) "${uiStr.cart} ${CatalogFilterEngine.formatRs(bTot)} ($bCnt)" else null
                                        val buyerShopOpts = remember { com.mecheri636.offline.ui.catalog.ShopTypeOption.values().toList() }
                                        var buyerToolsOpen by remember { mutableStateOf(false) }
                                        var showHiddenDialog by rememberSaveable { mutableStateOf(false) }
                                        val buyerHiddenIds by vm.buyerHiddenIds.collectAsStateWithLifecycle()
                                        val shopFilteredBuyer = remember(rawBuyerItems, buyerShopType) {
                                            if (buyerShopType == com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE) rawBuyerItems
                                            else rawBuyerItems.filter { com.mecheri636.offline.ui.catalog.ShopTypeRegistry.matchesProduct(buyerShopType, it.categoryCode, it.productId) }
                                        }
                                        var buyerHeaderCollapsed by remember(selectedShopId) { mutableStateOf(false) }
                                        val buyerStripState = androidx.compose.foundation.lazy.rememberLazyListState()
                                        val buyerSyncedParent = remember(buyerShopType, buyerSyncedSubCat) {
                                            com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.resolveHorizontalHighlight(buyerShopType, buyerSyncedSubCat)
                                        }
                                        LaunchedEffect(buyerSyncedParent) {
                                            val idx = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.horizontalStripIndex(buyerSyncedParent, buyerShopOpts)
                                            buyerStripState.animateScrollToItem((idx - 1).coerceAtLeast(0))
                                        }
                                        val buyerRailAllowed = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.shouldAllowSideRail(filter.viewMode)
                                        androidx.compose.animation.AnimatedVisibility(visible = !buyerHeaderCollapsed && !(isCompactLandRoot && (buyerSearchOpen || isImeOpenRoot))) {
                                            androidx.compose.foundation.lazy.LazyRow(
                                                state = buyerStripState,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                item(key = "BH_ALL") {
                                                    val allLocked = buyerShopType == com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                    FilterChip(
                                                        selected = allLocked,
                                                        onClick = {
                                                            val nextSt = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                            buyerShopType = nextSt
                                                            buyerSyncedSubCat = null
                                                            if (filter.selectedCategories.isNotEmpty()) {
                                                                vm.updateFilter { it.copy(selectedCategories = emptySet()) }
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 32.dp),
                                                        border = FilterChipDefaults.filterChipBorder(
                                                            enabled = true,
                                                            selected = allLocked,
                                                            borderColor = MaterialTheme.colorScheme.outline,
                                                            selectedBorderColor = MaterialTheme.colorScheme.onSurface,
                                                            borderWidth = 1.dp,
                                                            selectedBorderWidth = 2.dp
                                                        ),
                                                        label = {
                                                            Text(
                                                                "${if (allLocked) "✓ " else ""}🏪 ${com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("All", "அனைத்து")}",
                                                                fontSize = 10.sp,
                                                                fontWeight = if (allLocked) FontWeight.Bold else FontWeight.Normal,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    )
                                                }
                                                items(count = buyerShopOpts.size, key = { idx -> "BH_${buyerShopOpts[idx].code}" }) { idx ->
                                                    val opt = buyerShopOpts[idx]
                                                    val isLocked = buyerShopType == opt.code
                                                    val isSynced = !isLocked && buyerSyncedParent == opt.code
                                                    val chipActive = isLocked || isSynced
                                                    FilterChip(
                                                        selected = chipActive,
                                                        onClick = {
                                                            val nextSt = if (isLocked) com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE else opt.code
                                                            buyerShopType = nextSt
                                                            buyerSyncedSubCat = null
                                                            if (filter.selectedCategories.isNotEmpty()) {
                                                                vm.updateFilter { cur ->
                                                                    cur.copy(
                                                                        selectedCategories = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.reconcileSelectedSubCategories(
                                                                            cur.selectedCategories,
                                                                            nextSt
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 32.dp),
                                                        border = FilterChipDefaults.filterChipBorder(
                                                            enabled = true,
                                                            selected = chipActive,
                                                            borderColor = MaterialTheme.colorScheme.outline,
                                                            selectedBorderColor = MaterialTheme.colorScheme.onSurface,
                                                            borderWidth = 1.dp,
                                                            selectedBorderWidth = if (isLocked) 2.dp else 1.5.dp
                                                        ),
                                                        label = {
                                                            val prefix = if (isLocked) "✓ " else if (isSynced) "▸ " else ""
                                                            Text(
                                                                "$prefix${opt.icon} ${com.mecheri636.offline.ui.catalog.PanIndiaStrings.shopTypeText(opt.code)}",
                                                                fontSize = 10.sp,
                                                                fontWeight = if (isLocked || isSynced) FontWeight.Bold else FontWeight.Normal,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        CatalogToolbar(
                                            UserRole.BUYER, filter, vm::updateFilter, { showSort = true }, { showFilter = true }, { showCustom = true },
                                            shopFilteredBuyer, buyerScores, indiaLangCode == "ta",
                                            toolsOpen = buyerToolsOpen, onToggleTools = { buyerToolsOpen = !buyerToolsOpen },
                                            compactCollapsed = buyerHeaderCollapsed,
                                            showSideRailToggle = buyerRailAllowed,
                                            sideRailOpen = buyerRailOpen,
                                            onToggleSideRail = { val next = !buyerRailOpen; buyerRailOpen = next; buyerNavPrefs.edit().putBoolean("buyer_side_rail_open", next).apply() },
                                            onSearchOpenChange = { buyerSearchOpen = it },
                                            buyerMiddleSlot = {
                                                FilterChip(
                                                    selected = isHomeList,
                                                    onClick = { vm.selectBuyerShop(HOME_MARKET_SHOP_ID) },
                                                    label = { Text("🏠 ${simStr.home}", fontSize = 11.sp, maxLines = 1) }
                                                )
                                                if (buyerHiddenIds.isNotEmpty()) {
                                                    AssistChip(
                                                        onClick = { showHiddenDialog = true },
                                                        label = { Text("👁️ ${PanIndiaStrings.biText("Hidden", "மறைத்தவை")} (${buyerHiddenIds.size})", fontSize = 11.sp, maxLines = 1) }
                                                    )
                                                }
                                                savedShops.forEach { sh ->
                                                    FilterChip(
                                                        selected = sh.shopId == selectedShopId,
                                                        onClick = { vm.selectBuyerShop(sh.shopId) },
                                                        label = { Text(sh.shopName, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp)) }
                                                    )
                                                }
                                            }
                                        ) { it -> if (buyerVariantsByProduct[it.productId].orEmpty().isNotEmpty()) { buyerVariantPickerItem = it } else if (it.isEnabledInShop) { vm.setBuyerCartQuantity(it.productId, it.buyerCartQtyMilli + if (it.unit == "kg") 250L else 1000L, it.pricePaise) } }
                                        if (showHiddenDialog) {
                                            val allSellerById = remember(rawSellerItems) { rawSellerItems.associateBy { it.productId } }
                                            AlertDialog(
                                                onDismissRequest = { showHiddenDialog = false },
                                                title = { Text("👁️ ${PanIndiaStrings.biText("Hidden Items", "மறைத்த பொருட்கள்")} (${buyerHiddenIds.size})", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
                                                text = {
                                                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        if (buyerHiddenIds.isEmpty()) {
                                                            Text(PanIndiaStrings.biText("No hidden items.", "மறைத்த பொருட்கள் இல்லை."), fontSize = 12.sp)
                                                        } else {
                                                            buyerHiddenIds.sorted().forEach { hid ->
                                                                val p = allSellerById[hid]
                                                                val nm = p?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#$hid"
                                                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                                    Text(nm, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                                    TextButton({ vm.toggleBuyerHiddenProduct(hid, false) }) {
                                                                        Text(PanIndiaStrings.biText("Restore", "காட்டு"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                dismissButton = {
                                                    if (buyerHiddenIds.isNotEmpty()) {
                                                        TextButton({ buyerHiddenIds.forEach { vm.toggleBuyerHiddenProduct(it, false) }; showHiddenDialog = false }) {
                                                            Text(PanIndiaStrings.biText("Restore All", "அனைத்தும் காட்டு"))
                                                        }
                                                    }
                                                },
                                                confirmButton = { TextButton({ showHiddenDialog = false }) { Text(uiStr.done) } }
                                            )
                                        }
                                        val vis = remember(shopFilteredBuyer, filter) { CatalogFilterEngine.apply(shopFilteredBuyer, UserRole.BUYER, filter) }
                                        MultiViewCatalogBrowser(
                                            vis, UserRole.BUYER, filter, customization,
                                            { _, _ -> }, { _, _ -> }, {},
                                            { id, m, p -> vm.setBuyerCartQuantity(id, m, p) },
                                            { id -> vm.toggleBuyerHiddenProduct(id, true) },
                                            volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent,
                                            { _, _ -> }, { m -> vm.updateFilter { it.copy(viewMode = m) } },
                                            vm::showStatus, scrollToTopTick, bLbl, false, { selectedTab = 1 },
                                            cartUndoLabel, if (cartUndoLabel != null) ({ vm.undoLastCartAction() }) else null,
                                            showAdvancedControls = buyerToolsOpen,
                                            onBuyerOpenVariants = { item ->
                                                if (buyerVariantsByProduct[item.productId].orEmpty().isNotEmpty()) {
                                                    buyerVariantPickerItem = item
                                                    true
                                                } else {
                                                    false
                                                }
                                            },
                                            onHeaderCollapseChange = { collapsed ->
                                                buyerHeaderCollapsed = collapsed
                                                if (collapsed) buyerToolsOpen = false
                                            },
                                            sideRailOpen = buyerRailOpen,
                                            activeHorizontalShopType = buyerShopType,
                                            onActiveSubCategorySync = { subCat -> buyerSyncedSubCat = subCat },
                                            onResetAllFilters = {
                                                buyerShopType = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE
                                                buyerSyncedSubCat = null
                                                vm.updateFilter { it.resetFacets().copy(searchQuery = "") }
                                            }
                                        )
                                    }
                                    else -> SimpleBuyerCartScreen(
                                        shopName = activeShop?.shopName ?: simStr.home,
                                        isHomeList = isHomeList,
                                        cartItems = buyerCart,
                                        catalogMap = buyerCatMap,
                                        cartQrPayload = remember(buyerCart, selectedShopId, rawBuyerItems, buyerProfile, heldCartIds) { vm.buildBuyerCartQr() },
                                        cartQrFrames = remember(buyerCart, buyerCartVariantsByProduct, buyerVariantsByProduct, selectedShopId, rawBuyerItems, buyerProfile, heldCartIds, buyerMobile, buyerArea, includeIdentityInCartQr, indiaLangCode) { vm.buildBuyerCartQrFrames() },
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
                                        shopVariantsByProduct = buyerVariantsByProduct,
                                        cartVariantsByProduct = buyerCartVariantsByProduct,
                                        lastSyncedAtMs = activeShop?.lastSyncedAt ?: 0L,
                                        onSetVariantCartQty = { pid, vCode, q, priceP, packMode, lock, targetRs ->
                                            vm.setBuyerVariantCartQty(pid, vCode, q, priceP, packMode, lock, targetRs)
                                        },
                                        onOpenVariantPicker = { prod -> buyerVariantPickerItem = prod }
                                    )
                                }
                            }
                        }
                    }

                    BackHandler(enabled = showQuickLang || showBackupDialog || showCrashDialog || packingSummary != null) {
                        when {
                            showCrashDialog -> showCrashDialog = false
                            showBackupDialog -> showBackupDialog = false
                            showQuickLang -> showQuickLang = false
                            packingSummary != null -> { qrGate.clearRecent(); vm.clearPackingSession() }
                        }
                    }
                    if (showBackupDialog) {
                        SimpleBackupVaultDialog(
                            onDismiss = { showBackupDialog = false },
                            onStatus = vm::showStatus
                        )
                    }
                    if (showCrashDialog) {
                        val crashCtx = androidx.compose.ui.platform.LocalContext.current
                        var crashText by remember {
                            mutableStateOf(com.mecheri636.offline.security.OfflineCrashGuard.readLastCrash(crashCtx))
                        }
                        val copiedMsg = PanIndiaStrings.biText("Copied full crash log!", "முழு crash பதிவு நகலெடுக்கப்பட்டது!")
                        val emptyMsg = PanIndiaStrings.biText("No crash log recorded.", "crash பதிவு இல்லை.")
                        val clearedMsg = PanIndiaStrings.biText("Crash log cleared.", "crash பதிவு அழிக்கப்பட்டது.")
                        AlertDialog(
                            onDismissRequest = { showCrashDialog = false },
                            title = {
                                Text(
                                    text = "🩺 " + PanIndiaStrings.biText("Offline Crash Log", "ஆஃப்லைன் Crash பதிவு"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (crashText.isNullOrBlank()) {
                                        Text(
                                            text = PanIndiaStrings.biText(
                                                "0 crashes recorded on this phone (0% Internet). If the app ever closes unexpectedly, the full error log appears here for 1-tap copy.",
                                                "இதுவரை எந்த crash பதிவும் இல்லை (0% இணையம்). செயலி எப்போதாவது மூடினால், முழுப் பிழைப் பதிவு இங்கே 1-தட்டில் நகலெடுக்கக் கிடைக்கும்."
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            lineHeight = 18.sp
                                        )
                                    } else {
                                        val preview = remember(crashText) {
                                            crashText.orEmpty().lines().take(18).joinToString(separator = System.lineSeparator())
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = preview,
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                maxLines = 18,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                val ok = com.mecheri636.offline.security.OfflineCrashGuard.copyLastCrashToClipboard(crashCtx)
                                                vm.showStatus(if (ok) copiedMsg else emptyMsg)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 42.dp)
                                        ) {
                                            Text(
                                                text = PanIndiaStrings.biText("Copy Crash Log", "பதிவு நகலெடு"),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                com.mecheri636.offline.security.OfflineCrashGuard.clearLastCrash(crashCtx)
                                                crashText = null
                                                vm.showStatus(clearedMsg)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 40.dp)
                                        ) {
                                            Text(
                                                text = PanIndiaStrings.biText("Clear Log", "பதிவு அழி"),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showCrashDialog = false }) {
                                    Text(
                                        text = PanIndiaStrings.biText("Close", "மூடு"),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        )
                    }
                    simpleRateItem?.let { it ->
                        SellerEditItemDialog(
                            item = it,
                            onSave = { pr, co, gr, st, qty, bMin, bPr, vTag -> vm.updateSellerItemFull(it.productId, pr, co, gr, st, qty, bMin, bPr, vTag); simpleRateItem = null },
                            onDismiss = { simpleRateItem = null },
                            onSaveWithWaste = { pr, co, gr, st, qty, bMin, bPr, vTag, wMoves -> vm.updateSellerItemFull(it.productId, pr, co, gr, st, qty, bMin, bPr, vTag, wMoves); simpleRateItem = null },
                            variantCount = sellerVariantsByProduct[it.productId]?.size ?: 0,
                            onOpenVariantMatrix = { variantMatrixItem = it; simpleRateItem = null }
                        )
                    }
                    variantMatrixItem?.let { matItem ->
                        SellerVariantMatrixDialog(
                            item = matItem,
                            variants = sellerVariantsByProduct[matItem.productId].orEmpty(),
                            onSaveVariant = { vCode, subCode, brand, style, modeCode, mCode, netM, pCnt, sellP, tracked, sQty, avail ->
                                vm.saveSellerVariant(
                                    productId = matItem.productId,
                                    variantCode = vCode,
                                    subTypeCode = subCode,
                                    brandName = brand,
                                    variantStyle = style,
                                    packModeCode = modeCode,
                                    measureCode = mCode,
                                    unitNetMilli = netM,
                                    packCount = pCnt,
                                    sellingPricePaise = sellP,
                                    stockTracked = tracked,
                                    stockQtyMilli = sQty,
                                    isAvailable = avail
                                )
                            },
                            onReplaceVariants = { updatedList ->
                                vm.replaceSellerVariantsForProduct(matItem.productId, updatedList)
                            },
                            onDeleteVariant = { vCode ->
                                vm.deleteSellerVariant(matItem.productId, vCode)
                            },
                            onBreakBale = { baleCode, singleCode, bales ->
                                vm.breakSellerBaleToPacks(matItem.productId, baleCode, singleCode, bales)
                            },
                            onDismiss = { variantMatrixItem = null }
                        )
                    }
                    buyerVariantPickerItem?.let { bItem ->
                        BuyerVariantPickerDialog(
                            item = bItem,
                            variants = buyerVariantsByProduct[bItem.productId].orEmpty(),
                            cartLines = buyerCartVariantsByProduct[bItem.productId].orEmpty(),
                            onSetVariantQty = { vCode, rawQty, sellP, modeCode, lockMode, targetRs ->
                                vm.setBuyerVariantCartQty(
                                    productId = bItem.productId,
                                    variantCode = vCode,
                                    rawQtyMilli = rawQty,
                                    sellingPricePaise = sellP,
                                    packModeCode = modeCode,
                                    lockMode = lockMode,
                                    targetRupeesPaise = targetRs
                                )
                            },
                            onDismiss = { buyerVariantPickerItem = null }
                        )
                    }
                    if (showSort) SortDialog(filter.sortOption, { o -> vm.updateFilter { it.copy(sortOption = o) } }, { showSort = false }, role = role)
                    if (showFilter) FilterDialog(
                        filter = filter,
                        onApply = { u -> vm.updateFilter { u } },
                        onDismiss = { showFilter = false },
                        role = role,
                        allItems = if (role == com.mecheri636.offline.ui.catalog.UserRole.SELLER) rawSellerItems else rawBuyerItems,
                        activeShopType = if (role == com.mecheri636.offline.ui.catalog.UserRole.SELLER) sellerBrowseShopType else buyerShopType,
                        onActiveShopTypeChange = { nextSt ->
                            if (role == com.mecheri636.offline.ui.catalog.UserRole.SELLER) {
                                sellerBrowseShopType = nextSt
                                sellerSyncedSubCat = null
                            } else {
                                buyerShopType = nextSt
                                buyerSyncedSubCat = null
                            }
                        }
                    )
                    if (showCustom) VisualCustomizationDialog(customization, vm::updateCustomization, { showCustom = false })
                }

                if (showLegalStatusSheet) {
                    RuralLegalAndPrivacyStatusSheet(
                        isTamil = indiaLangCode == "ta",
                        receipt = consentReceipt,
                        gateMode = consentStore.gateMode,
                        onReverifyConsentNow = {
                            consentStore.requireReverificationNow()
                            consentVerified = false
                        },
                        onEraseAllLocalAppData = {
                            consentStore.eraseAllLocalConsentRecords()
                            appCtx.cacheDir.deleteRecursively()
                            val am = appCtx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                            val wiped = runCatching { am?.clearApplicationUserData() == true }.getOrDefault(false)
                            if (!wiped) {
                                consentReceipt = consentStore.getLastReceipt()
                                vm.clearActiveBuyerCart()
                                consentVerified = false
                                roleChosen = false
                                vm.showStatus(
                                    PanIndiaStrings.bi(
                                        "Local consent & cart cleared.",
                                        "உள்ளூர் உறுதிமொழி & கூடை அழிக்கப்பட்டது.",
                                        indiaLangCode
                                    )
                                )
                            }
                        },
                        onDismiss = { showLegalStatusSheet = false }
                    )
                }

                if (showQuickLang) PanIndiaLanguagePickerDialog(
                    indiaLangCode,
                    bilingualEn,
                    { newCode ->
                        if (newCode != indiaLangCode) {
                            vm.updateIndiaLang(newCode)
                            consentStore.requireReverificationNow()
                            consentVerified = false
                        }
                    },
                    vm::toggleBilingualEn
                ) { showQuickLang = false }
            }
        }
    }
}

@Composable
private fun RowScope.CompactLandscapeNavTab(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        color = bg,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.weight(1f).heightIn(min = 40.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides fg) {
                icon()
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RoleChoiceStartScreen(
    buyerLabel: String,
    sellerLabel: String,
    isTamil: Boolean,
    onPickBuyer: () -> Unit,
    onPickSeller: () -> Unit,
    onOpenLang: () -> Unit,
    onOpenLegal: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.brandText(), fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                actions = {
                    IconButton(onClick = onOpenLegal) {
                        Text("🛡️", fontSize = 16.sp)
                    }
                    OutlinedButton(onClick = onOpenLang, modifier = Modifier.padding(end = 8.dp).heightIn(min = 34.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("🌐 ${PanIndiaStrings.biText("Language", "மொழி")}", fontSize = 12.sp)
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .consumeWindowInsets(pad)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                PanIndiaStrings.biText("Name • Price • Quality • Quantity", "பெயர் • விலை • தரம் • அளவு"),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Card(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        PanIndiaStrings.biText("Scan Shop QR → Live Rates → Show Cart QR", "கடை QR ஸ்கேன் → நேரடி விலை → கூடை QR"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onPickBuyer, Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)) {
                        Text("🛒  $buyerLabel", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Card(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        PanIndiaStrings.biText("Set Today's Rates → Shop QR → Scan & Pack", "இன்றைய விலை → கடை QR → கூடை ஸ்கேன் & பேக்கிங்"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onPickSeller, Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)) {
                        Text("🏪  $sellerLabel", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
