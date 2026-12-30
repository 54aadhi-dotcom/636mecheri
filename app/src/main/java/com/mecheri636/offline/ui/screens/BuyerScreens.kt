package com.mecheri636.offline.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.ui.catalog.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BuyerSavedShopsScreen(
    shops: List<BuyerSavedShopEntity>, selectedShopId: String?, onSelectShop: (String) -> Unit,
    onOpenHomeList: () -> Unit, onScanNewShopQr: () -> Unit,
    onRenameShop: (String, String) -> Unit = { _, _ -> }, onDeleteShop: (String) -> Unit = {}
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val now = remember(shops) { System.currentTimeMillis() }
    var renameTarget by remember { mutableStateOf<BuyerSavedShopEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<BuyerSavedShopEntity?>(null) }
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var shopsOpen by remember { mutableStateOf(false) }

    val letters = remember(shops) { AZIndexHelper.letterCounts(shops, { it.shopName }) }
    val filteredShops = remember(shops, search, selLetter) {
        AZIndexHelper.filterAndSortAZ(shops, selLetter, search, { it.shopName }, { it.shopId })
    }
    val forceOpen = search.isNotBlank() || selLetter != null
    LaunchedEffect(search, selLetter) { if (forceOpen) shopsOpen = true }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onScanNewShopQr, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📷 Scan Shop QR", "📷 Scan Shop QR"), fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(onOpenHomeList, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🏠 Home List", "🏠 Home List"), fontSize = 12.sp, maxLines = 1) }
            }
        }
        if (shops.isNotEmpty()) {
            item { CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Search Shops A–Z") }
        }
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🏪 Saved Mecheri Shops (A–Z)", "🏪 Saved Mecheri Shops (A–Z)"), "${filteredShops.size}", if (selectedShopId != null) "Active" else "", shopsOpen, { shopsOpen = !shopsOpen })
        }
        if (shops.isEmpty()) {
            item { Card(Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Make your list in 'Home List', then scan any shop's QR at the entrance!", "Make your list in 'Home List', then scan any shop's QR at the entrance!"), Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall) } }
        } else if (shopsOpen) {
            items(filteredShops, key = { it.shopId }) { shop ->
                val isSel = shop.shopId == selectedShopId; val isFresh = (now - shop.lastSyncedAt) <= SAVINGS_FRESHNESS_MAX_MS
                ElevatedCard(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { deleteTarget = shop }).clickable { onSelectShop(shop.shopId) }, colors = CardDefaults.elevatedCardColors(containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(shop.shopName, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(if (isFresh) "Fresh <48h" else ">48h Old", style = MaterialTheme.typography.labelSmall, color = if (isFresh) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                        Text("ID: ${shop.shopId} • ${fmt.format(Date(shop.lastSyncedAt))}", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(if (isSel) "Active Shop (Tap Browse)" else "Tap to select", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton({ renameTarget = shop }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text("✎", fontSize = 11.sp) }
                                TextButton({ deleteTarget = shop }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text("✕", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }
    renameTarget?.let { sh -> var nm by remember(sh) { mutableStateOf(sh.shopName) }; AlertDialog({ renameTarget = null }, title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Rename Shop", "Rename Shop")) }, text = { OutlinedTextField(nm, { nm = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Shop Name", "Shop Name")) }, singleLine = true) }, dismissButton = { TextButton({ renameTarget = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } }, confirmButton = { Button({ if (nm.isNotBlank()) onRenameShop(sh.shopId, nm); renameTarget = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save", "Save")) } }) }
    deleteTarget?.let { sh -> AlertDialog({ deleteTarget = null }, title = { Text("Remove ${sh.shopName}?") }, text = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Removes saved shop price board & its cart items locally.", "Removes saved shop price board & its cart items locally.")) }, dismissButton = { TextButton({ deleteTarget = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } }, confirmButton = { Button({ onDeleteShop(sh.shopId); deleteTarget = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Delete", "Delete")) } }) }
}

@Composable
fun BuyerCartAndQrScreen(
    shopName: String, isHomeList: Boolean, cartItems: List<BuyerCartItemEntity>, catalogMap: Map<Int, CatalogDisplayItem>,
    cartQrPayload: String?, receipts: List<BuyerReceiptEntity>, buyerProfile: BuyerProfileEntity?,
    savedTemplates: List<SavedShoppingTemplate>, onClearCart: () -> Unit, onScanReceiptQr: () -> Unit,
    onScanShopQr: () -> Unit, onSaveTemplate: (String) -> Unit, onApplyTemplate: (SavedShoppingTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit, onSaveBuyerProfile: (String, Double) -> Unit,
    cartUndoLabel: String? = null, onUndoCart: () -> Unit = {}, allBuyerItems: List<CatalogDisplayItem> = emptyList(),
    buyerScores: Map<Int, Int> = emptyMap(), heldCartIds: Set<Int> = emptySet(), isTamil: Boolean = true,
    onSetCartQty: (Int, Long, Long) -> Unit = { _, _, _ -> }, onRemoveCartItem: (Int) -> Unit = {},
    onToggleHoldItem: (Int) -> Unit = {}, onSwapCartItem: (Int, Int, Long, Long) -> Unit = { _, _, _, _ -> },
    onRenameTemplate: (String, String) -> Unit = { _, _ -> },
    cartQrFrames: List<String> = emptyList(),
    buyerMobile: String = "",
    buyerArea: String = "Mecheri",
    includeIdentityInQr: Boolean = true,
    onToggleIncludeIdentity: (Boolean) -> Unit = {},
    onSaveBuyerContact: (String, String) -> Unit = { _, _ -> }
) {
    val buyerCartVoiceCtx = LocalContext.current
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(buyerCartVoiceCtx) }
    }
    val ctxB = androidx.compose.ui.platform.LocalContext.current
    var gradeTick by remember { mutableIntStateOf(0) }
    val storeVer by BuyerMultiTierCartStore.version.collectAsState()
    LaunchedEffect(storeVer) { if (storeVer > 0) gradeTick++ }
    val activeCart = remember(cartItems, heldCartIds) { cartItems.filter { it.productId !in heldCartIds } }
    val estTotal = remember(activeCart, catalogMap, gradeTick) {
        activeCart.sumOf { ci -> BuyerMultiTierCartStore.computeItemTotalPaise(ctxB, ci, catalogMap[ci.productId]) }
    }
    val activeTierLinesCount = remember(activeCart, gradeTick) {
        activeCart.sumOf { ci -> BuyerMultiTierCartStore.resolveLines(ctxB, ci).size }
    }
    val mismatchItems = remember(activeCart, catalogMap, isHomeList, gradeTick) {
        if (isHomeList) emptyList() else activeCart.filter { ci -> BuyerMultiTierCartStore.hasMismatch(ctxB, ci, catalogMap[ci.productId]) }
    }
    val monthExp = remember(receipts) { BuyerRecipeAndTemplates.computeCurrentMonthExpenses(receipts) }
    var useLegacyQr by remember { mutableStateOf(false) }
    val qrFrames = remember(cartQrFrames, cartQrPayload, useLegacyQr) { if (useLegacyQr && !cartQrPayload.isNullOrBlank()) listOf(cartQrPayload) else if (cartQrFrames.isNotEmpty()) cartQrFrames else listOfNotNull(cartQrPayload) }
    var tplName by remember { mutableStateOf("") }; var showProfileDlg by remember { mutableStateOf(false) }
    var showAddPicker by remember { mutableStateOf(false) }; var showBudgetSplit by remember { mutableStateOf(false) }; var swapTarget by remember { mutableStateOf<BuyerCartItemEntity?>(null) }
    var editTarget by remember { mutableStateOf<BuyerCartItemEntity?>(null) }; var renameTarget by remember { mutableStateOf<String?>(null) }

    // Collapsed-by-default A-Z subfolder toggles (fits 1 smartphone screen)
    var cartOpen by remember { mutableStateOf(false) }
    var cartSearch by remember { mutableStateOf("") }; var cartLetter by remember { mutableStateOf<String?>(null) }
    var tplOpen by remember { mutableStateOf(false) }
    var tplSearch by remember { mutableStateOf("") }; var tplLetter by remember { mutableStateOf<String?>(null) }
    var expOpen by remember { mutableStateOf(false) }
    var rctOpen by remember { mutableStateOf(false) }
    var rctSearch by remember { mutableStateOf("") }; var rctLetter by remember { mutableStateOf<String?>(null) }
    var openRctShop by remember { mutableStateOf<String?>(null) }
    var rctShopOverride by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    LaunchedEffect(rctSearch, rctLetter) { rctShopOverride = emptyMap() }

    val cartLetters = remember(cartItems, catalogMap) {
        AZIndexHelper.letterCounts(cartItems, { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }, { catalogMap[it.productId]?.nameTa ?: "" })
    }
    val sortedCart = remember(cartItems, catalogMap, cartSearch, cartLetter) {
        AZIndexHelper.filterAndSortAZ(cartItems, cartLetter, cartSearch, { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }, { catalogMap[it.productId]?.nameTa ?: "" })
    }
    val tplLetters = remember(savedTemplates) { AZIndexHelper.letterCounts(savedTemplates, { it.name }) }
    val sortedTemplates = remember(savedTemplates, tplSearch, tplLetter) {
        AZIndexHelper.filterAndSortAZ(savedTemplates, tplLetter, tplSearch, { it.name })
    }
    val rctLetters = remember(receipts) { AZIndexHelper.letterCounts(receipts, { it.shopName }) }
    val groupedReceipts = remember(receipts, rctSearch, rctLetter) {
        AZIndexHelper.filterAndSortAZ(receipts, rctLetter, rctSearch, { it.shopName }, { it.receiptCode }, { it.itemsSummary })
            .groupBy { it.shopName.ifBlank { "Shop" } }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(if (isHomeList) "Pre-Shop Home List" else "Cart: $shopName", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (activeCart.size >= 2) OutlinedButton({ showBudgetSplit = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("₹ Split", "₹ Split"), fontSize = 11.sp) }
                FilledTonalButton({ showAddPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+ Add", "+ Add"), fontSize = 11.sp) }
                TextButton({ showProfileDlg = true }) { Text(buyerProfile?.buyerAlias ?: "B636", fontSize = 11.sp) }
            }
        }
        if (cartUndoLabel != null) item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(cartUndoLabel, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onUndoCart) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Undo", "மீட்டெடு"), fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                }
            }
        }
        if (cartItems.isEmpty()) item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cart is empty. Tap '+ Add' or pick items in 'Browse'.", "Cart is empty. Tap '+ Add' or pick items in 'Browse'."), style = MaterialTheme.typography.bodySmall); Button({ showAddPicker = true }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+ Add Item / பொருள் சேர்", "+ Add Item / பொருள் சேர்")) } } }
        } else if (isHomeList) item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("Home List Ready (${activeCart.size}/${cartItems.size} active)", fontWeight = FontWeight.Bold, fontSize = 13.sp); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onScanShopQr, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Scan Shop QR", "Scan Shop QR")) }; OutlinedButton(onClearCart) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Clear", "Clear")) } } } }
        } else if (qrFrames.isEmpty()) item {
            Card(Modifier.fillMaxWidth()) { Text("No active items for Counter QR (${cartItems.size} held/unavailable).", Modifier.padding(12.dp), fontSize = 12.sp) }
        } else if (mismatchItems.isNotEmpty()) item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🔒 Fix ${mismatchItems.size} item(s) to unlock ✅📲 Cart QR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    Button({
                        mismatchItems.forEach { ci ->
                            val fixed = BuyerMultiTierCartStore.autoFixItem(ctxB, ci, catalogMap[ci.productId])
                            if (fixed == null) onToggleHoldItem(ci.productId)
                            else onSetCartQty(ci.productId, fixed.first, fixed.second)
                        }
                        gradeTick++
                    }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Auto-Fix & Unlock 📲 QR", "✅ Auto-Fix & Unlock 📲 QR")) }
                }
            }
        } else item {
            var showQrOpts by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                com.mecheri636.offline.qr.MultiFrameQrBox(qrFrames, "Cart QR", 200.dp, { "" }, { c, t -> "$c/$t" }, 512, 8.dp)
                val isBuyerCartSpeaking = OfflineVoiceHelper.isSpeakingNow()
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            CatalogFilterEngine.formatRs(estTotal),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (estTotal > 0L) {
                            IconButton(
                                onClick = {
                                    if (isBuyerCartSpeaking) {
                                        OfflineVoiceHelper.stop(buyerCartVoiceCtx)
                                    } else {
                                        val lbl = PanIndiaStrings.bi("Cart Total", "மொத்த தொகை", OfflineVoiceHelper.activeLangCode)
                                        OfflineVoiceHelper.speakAmount(buyerCartVoiceCtx, lbl, estTotal, forceSpeak = true)
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) { Text(if (isBuyerCartSpeaking) "⏹️" else "🔊", fontSize = 15.sp) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) { Text("🛍️ $activeTierLinesCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) }
                        FilledTonalButton({ showQrOpts = !showQrOpts }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(if (showQrOpts) "⚙️ ▴" else "⚙️ ▾", fontSize = 12.sp) }
                    }
                }
                if (showQrOpts) {
                    HorizontalDivider(thickness = 0.5.dp)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("👤 Mobile in QR", "👤 Mobile in QR"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)); Switch(checked = includeIdentityInQr, onCheckedChange = onToggleIncludeIdentity) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ useLegacyQr = !useLegacyQr }, Modifier.weight(1f)) { Text(if (useLegacyQr) "Fast QR" else "Old QR", fontSize = 11.sp) }
                        OutlinedButton({ BuyerMultiTierCartStore.clearShop(ctxB, activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID); onClearCart() }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🗑️ Clear", "🗑️ Clear"), fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                    }
                }
            } }
        }

        // C: Cart Items (A-Z collapsed subfolder)
        if (cartItems.isNotEmpty()) {
    val forceCart = cartSearch.isNotBlank() || cartLetter != null
            item {
                LaunchedEffect(forceCart) { if (forceCart) cartOpen = true }; CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("C • Cart Items (A–Z)", "C • Cart Items (A–Z)"), "${cartItems.size}", if (isHomeList) "${activeCart.size} active" else CatalogFilterEngine.formatRs(estTotal), cartOpen, { cartOpen = !cartOpen })
            }
            if (cartOpen) {
                if (cartItems.size > 3) item { CompactSearchAndAZBar(cartSearch, { cartSearch = it }, cartLetters, cartLetter, { cartLetter = it }, "🔍 Search Cart A–Z") }
                items(sortedCart.distinctBy { "${it.shopId}_${it.productId}" }, key = { "${it.shopId}_${it.productId}" }) { ci ->
                    val prod = catalogMap[ci.productId]
                    BuyerCartInteractiveRow(ci, prod, isHomeList, ci.productId in heldCartIds, onSetCartQty, onRemoveCartItem, onToggleHoldItem, { swapTarget = ci }, { editTarget = ci }, catalogMap.values.filter { alt -> alt.categoryCode == prod?.categoryCode && alt.productId != ci.productId && alt.isEnabledInShop && alt.stockQtyMilli > 0L }.take(3)) { gradeTick++ }
                }
            }
        }

        // M: Monthly Offline Expenses
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("M • Monthly Expenses (R2)", "M • Monthly Expenses (R2)"), "${monthExp.receiptCount}", CatalogFilterEngine.formatRs(monthExp.monthTotalPaise), expOpen, { expOpen = !expOpen })
            if (expOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("This Month: ${CatalogFilterEngine.formatRs(monthExp.monthTotalPaise)} (${monthExp.receiptCount} receipts)", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Top Shop: ${monthExp.topShopName} (${CatalogFilterEngine.formatRs(monthExp.topShopPaise)})", style = MaterialTheme.typography.bodySmall)
                    val bud = buyerProfile?.monthlyBudgetPaise ?: 0L; if (bud > 0L) Text("Monthly Budget: ${CatalogFilterEngine.formatRs(bud)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onScanReceiptQr, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📷 Scan Seller Receipt QR", "📷 Scan Seller Receipt QR")) }
                }
            }
        }

        // R: Receipts by Shop (A-Z)
        item {
            val forceRct = rctSearch.isNotBlank() || rctLetter != null
            LaunchedEffect(forceRct) { if (forceRct) rctOpen = true }; CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("R • Receipts by Shop (A–Z)", "R • Receipts by Shop (A–Z)"), "${receipts.size}", "", rctOpen, { rctOpen = !rctOpen })
        }
        if (rctOpen) {
            item { OutlinedButton(onScanReceiptQr, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📷 Scan Seller Receipt QR", "📷 விற்பனையாளர் ரசீது QR")) } }
            if (receipts.isNotEmpty()) item { CompactSearchAndAZBar(rctSearch, { rctSearch = it }, rctLetters, rctLetter, { rctLetter = it }, "🔍 Search Receipts A–Z") }
            groupedReceipts.forEach { (shNm, rList) ->
                val isShOpen = rctShopOverride[shNm] ?: (rctSearch.isNotBlank() || rctLetter != null || openRctShop == shNm)
                item(key = "rh_$shNm") {
                    CompactSubfolderHeader("🏪 $shNm", "${rList.size}", CatalogFilterEngine.formatRs(rList.sumOf { if (it.paidPaise > 0L) it.paidPaise else it.totalPaise }), isShOpen, { if (rctSearch.isNotBlank() || rctLetter != null) rctShopOverride = rctShopOverride + (shNm to !isShOpen) else openRctShop = if (openRctShop == shNm) null else shNm })
                }
                if (isShOpen) items(rList, key = { it.id }) { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${r.receiptCode} • ${r.paymentMode}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(com.mecheri636.offline.domain.SmartSuggestionEngine.cleanReceiptDisplaySummary(r.itemsSummary), style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                            }
                            Text(CatalogFilterEngine.formatRs(if (r.paidPaise > 0L) r.paidPaise else r.totalPaise), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // T: Saved Shopping Templates (A-Z)
        item {
            val forceTpl = tplSearch.isNotBlank() || tplLetter != null
            LaunchedEffect(forceTpl) { if (forceTpl) tplOpen = true }; CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("T • Saved Templates (A–Z)", "T • Saved Templates (A–Z)"), "${savedTemplates.size}", "", tplOpen, { tplOpen = !tplOpen })
            if (tplOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (cartItems.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmartSuggestTextField(tplName, { tplName = it }, "Template Name", modifier = Modifier.weight(1f), suggestions = remember(tplName) { AutoSuggestCatalog.buildRanked(SuggestField.TEMPLATE_NAME, query = tplName) }, showFocusJump = false)
                        Button({ if (tplName.isNotBlank()) { onSaveTemplate(tplName); tplName = "" } }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save", "Save")) }
                    }
                    if (savedTemplates.size > 3) CompactSearchAndAZBar(tplSearch, { tplSearch = it }, tplLetters, tplLetter, { tplLetter = it }, "🔍 Search Templates")
                    if (sortedTemplates.isEmpty()) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No saved templates yet.", "No saved templates yet."), style = MaterialTheme.typography.bodySmall)
                    else sortedTemplates.forEach { tpl ->
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("${tpl.name} (${tpl.items.size})", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                FilledTonalButton({ onApplyTemplate(tpl) }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Load", "Load"), fontSize = 10.sp) }
                                if (cartItems.isNotEmpty()) TextButton({ onSaveTemplate(tpl.name) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("↻") }
                                TextButton({ renameTarget = tpl.name }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("✎") }
                                TextButton({ onDeleteTemplate(tpl.name) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("✕") }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showBudgetSplit) BudgetSplitDialog(activeCart, catalogMap, { list -> list.forEach { (pid, qM, r) -> onSetCartQty(pid, qM, r) } }) { showBudgetSplit = false }
    if (showAddPicker) BuyerCartPickerDialog(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("Add Item to Cart", "பொருள் சேர்"), allBuyerItems, buyerScores, isTamil, { it -> val st = if (it.unit == "kg") 250L else 1000L; onSetCartQty(it.productId, it.buyerCartQtyMilli + st, it.pricePaise) }, { showAddPicker = false })
    swapTarget?.let { old ->
        val swapList = if (isHomeList) allBuyerItems else allBuyerItems.filter { it.isEnabledInShop && it.stockStatus != 0 }
        BuyerCartPickerDialog(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("🔍 Swap Substitute", "🔍 மாற்று பொருள் தேர்வு"), swapList, buyerScores, isTamil, { nxt ->
            val oldU = catalogMap[old.productId]?.unit ?: "kg"
            val sameU = oldU == nxt.unit
            val oldTier = BuyerMultiTierCartStore.resolveLines(ctxB, old).firstOrNull()?.tierKey ?: "A"
            val keepGr = if (sameU) oldTier else "A"
            val rawQ = if (sameU) old.qtyMilli else 1000L
            val ptN = EmojiVisualCodec.decode(nxt.varietyTag, nxt.stockQtyMilli)
            val finalGr = if (isHomeList || EmojiVisualCodec.isTierAvail(ptN, keepGr)) keepGr else EmojiVisualCodec.firstAvailKey(ptN)
            val finalQ = BuyerMultiTierCartStore.capTierQty(nxt, finalGr, rawQ, isHomeList)
            if (finalQ > 0L) {
                BuyerMultiTierCartStore.clearProduct(ctxB, old.shopId, old.productId)
                BuyerMultiTierCartStore.saveTierMap(ctxB, old.shopId, nxt.productId, mapOf(finalGr to finalQ))
                val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(nxt.pricePaise, ptN, finalGr, finalQ, nxt.bulkMinQtyMilli, nxt.bulkPricePaise)
                onSwapCartItem(old.productId, nxt.productId, finalQ, uP)
                gradeTick++
            }
        }, { swapTarget = null })
    }
    editTarget?.let { ci -> BuyerCartEditDialog(ci, catalogMap[ci.productId], { m, uP -> onSetCartQty(ci.productId, m, uP); gradeTick++ }, { editTarget = null }) }
    renameTarget?.let { old -> TemplateRenameDialog(old, { nn -> onRenameTemplate(old, nn) }, { renameTarget = null }) }
    if (showProfileDlg) {
        var aStr by remember(buyerProfile) { mutableStateOf(buyerProfile?.buyerAlias ?: "B636") }
        var mStr by remember(buyerMobile) { mutableStateOf(buyerMobile) }
        var areaStr by remember(buyerArea) { mutableStateOf(buyerArea) }
        var bStr by remember(buyerProfile) { mutableStateOf(if ((buyerProfile?.monthlyBudgetPaise ?: 0L) > 0L) "${buyerProfile!!.monthlyBudgetPaise / 100.0}" else "") }
        AlertDialog(onDismissRequest = { showProfileDlg = false }, title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Buyer Profile & Budget", "Buyer Profile & Budget")) }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(aStr, { aStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Buyer Alias (max 12 chars)", "Buyer Alias (max 12 chars)")) }, singleLine = true); OutlinedTextField(mStr, { mStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Mobile (10-digit, Optional)", "Mobile (10-digit, Optional)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true); SmartSuggestTextField(areaStr, { areaStr = it }, "Area / Landmark", suggestions = remember(areaStr) { AutoSuggestCatalog.buildRanked(SuggestField.BUYER_AREA, query = areaStr) }); SmartSuggestTextField(bStr, { bStr = it }, "Monthly Budget ₹ (Optional)", suggestions = listOf("2000", "5000", "10000").map { SuggestChip("₹$it", it) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), forceShowControls = true, sliderSlot = { TenStopCapsuleSlider("Budget", bStr.toDoubleOrNull() ?: 0.0, 0.0, 25000.0, 500.0, 0.0, "₹", onValueCommitted = { v -> bStr = PillSliderMath.formatCleanDecimal(v) }) }) } }, dismissButton = { TextButton({ showProfileDlg = false }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } }, confirmButton = { Button({ onSaveBuyerProfile(aStr, bStr.toDoubleOrNull() ?: 0.0); onSaveBuyerContact(mStr, areaStr); showProfileDlg = false }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save", "Save")) } })
    }
}
