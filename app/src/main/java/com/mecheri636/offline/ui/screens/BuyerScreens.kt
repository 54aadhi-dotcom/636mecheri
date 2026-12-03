package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.catalog.*
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.qr.QrBitmapGenerator
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BuyerSavedShopsScreen(
    shops: List<BuyerSavedShopEntity>, selectedShopId: String?, onSelectShop: (String) -> Unit,
    onOpenHomeList: () -> Unit, onScanNewShopQr: () -> Unit,
    onRenameShop: (String, String) -> Unit = { _, _ -> }, onDeleteShop: (String) -> Unit = {}
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }; val now = remember(shops) { System.currentTimeMillis() }
    var renameTarget by remember { mutableStateOf<BuyerSavedShopEntity?>(null) }; var deleteTarget by remember { mutableStateOf<BuyerSavedShopEntity?>(null) }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onScanNewShopQr, Modifier.fillMaxWidth()) { Text("Scan Shop Live Price QR / கடை விலை QR ஸ்கேன்") }
        OutlinedButton(onOpenHomeList, Modifier.fillMaxWidth()) { Text("Pre-Shop Home Market List (All 160) / வீட்டுப் பட்டியல்") }
        Text("My Saved Mecheri Shops / என் சேமித்த கடைகள் (${shops.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (shops.isEmpty()) Card(Modifier.fillMaxWidth()) { Text("Make your shopping list at home first using 'Home Market List (All 160)', then scan any shop's QR at the entrance!", Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shops, key = { it.shopId }) { shop ->
                val isSel = shop.shopId == selectedShopId; val isFresh = (now - shop.lastSyncedAt) <= SAVINGS_FRESHNESS_MAX_MS
                ElevatedCard(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { deleteTarget = shop }).clickable { onSelectShop(shop.shopId) }, colors = CardDefaults.elevatedCardColors(containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(shop.shopName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text(if (isFresh) "Fresh <48h" else ">48h Old", style = MaterialTheme.typography.labelSmall, color = if (isFresh) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
                        Text("ID: ${shop.shopId} • Synced: ${fmt.format(Date(shop.lastSyncedAt))}", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(if (isSel) "Active Shop (Tap Browse)" else "Tap to select", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { OutlinedButton({ renameTarget = shop }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text("✎ Rename", fontSize = 11.sp) }; TextButton({ deleteTarget = shop }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text("✕", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } }
                        }
                    }
                }
            }
        }
    }
    renameTarget?.let { sh -> var nm by remember(sh) { mutableStateOf(sh.shopName) }; AlertDialog({ renameTarget = null }, title = { Text("Rename Shop") }, text = { OutlinedTextField(nm, { nm = it }, label = { Text("Shop Name") }, singleLine = true) }, dismissButton = { TextButton({ renameTarget = null }) { Text("Cancel") } }, confirmButton = { Button({ if (nm.isNotBlank()) onRenameShop(sh.shopId, nm); renameTarget = null }) { Text("Save") } }) }
    deleteTarget?.let { sh -> AlertDialog({ deleteTarget = null }, title = { Text("Remove ${sh.shopName}?") }, text = { Text("Removes saved shop price board & its cart items locally.") }, dismissButton = { TextButton({ deleteTarget = null }) { Text("Cancel") } }, confirmButton = { Button({ onDeleteShop(sh.shopId); deleteTarget = null }) { Text("Delete") } }) }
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
    val ctxB = androidx.compose.ui.platform.LocalContext.current
    val gPrefsB = remember(ctxB) { ctxB.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE) }
    var gradeTick by remember { mutableIntStateOf(0) }; val storeVer by BuyerMultiTierCartStore.version.collectAsState(); LaunchedEffect(storeVer) { if (storeVer > 0) gradeTick++ }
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
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(if (isHomeList) "Pre-Shop Home List" else "Cart: $shopName", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (activeCart.size >= 2) OutlinedButton({ showBudgetSplit = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("₹ Split") }; FilledTonalButton({ showAddPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("+ Add") }
                TextButton({ showProfileDlg = true }) { Text(buyerProfile?.buyerAlias ?: "B636") }
            }
        }
        if (cartUndoLabel != null) item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(cartUndoLabel, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onUndoCart) { Text("Undo / மீட்டெடு", fontWeight = FontWeight.Bold) }
                }
            }
        }
        if (cartItems.isEmpty()) item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Cart is empty. Tap '+ Add' above or pick items in 'Browse'.", style = MaterialTheme.typography.bodySmall); Button({ showAddPicker = true }) { Text("+ Add Item / பொருள் சேர்") } } }
        } else if (isHomeList) item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Home List Ready (${activeCart.size}/${cartItems.size} active)", fontWeight = FontWeight.Bold); Text("Scan any shop's S2 QR at the entrance to bind live prices and generate Counter Cart QR.", style = MaterialTheme.typography.bodySmall); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onScanShopQr, Modifier.weight(1f)) { Text("Scan Shop QR") }; OutlinedButton(onClearCart) { Text("Clear") } } } }
        } else if (qrFrames.isEmpty()) item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("No active items for Counter QR (${cartItems.size} held/unavailable).", fontWeight = FontWeight.Bold); Text("Tap '▶ Restore' on a held item or '+ Add' above.", style = MaterialTheme.typography.bodySmall) } }
        } else if (mismatchItems.isNotEmpty()) item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🔒 Fix ${mismatchItems.size} item(s) to unlock ✅📲 Cart QR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text("Stock or tier changed at this shop. Tap below to auto-cap & hold unavailable items.", style = MaterialTheme.typography.bodySmall)
                    Button({
                        mismatchItems.forEach { ci ->
                            val fixed = BuyerMultiTierCartStore.autoFixItem(ctxB, ci, catalogMap[ci.productId])
                            if (fixed == null) onToggleHoldItem(ci.productId)
                            else onSetCartQty(ci.productId, fixed.first, fixed.second)
                        }
                        gradeTick++
                    }, Modifier.fillMaxWidth()) { Text("✅ Auto-Fix & Unlock 📲 QR") }
                }
            }
        } else item {
            var showQrOpts by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                com.mecheri636.offline.qr.MultiFrameQrBox(qrFrames, "Cart QR", 210.dp, { "" }, { c, t -> "$c/$t" }, 512, 10.dp)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(CatalogFilterEngine.formatRs(estTotal), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) { Text("🛍️ $activeTierLinesCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) }
                        FilledTonalButton({ showQrOpts = !showQrOpts }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text(if (showQrOpts) "⚙️ ▴" else "⚙️ ▾", fontSize = 12.sp) }
                    }
                }
                if (showQrOpts) {
                    HorizontalDivider(thickness = 0.5.dp)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("👤 Mobile in QR", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)); Switch(checked = includeIdentityInQr, onCheckedChange = onToggleIncludeIdentity) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ useLegacyQr = !useLegacyQr }, Modifier.weight(1f)) { Text(if (useLegacyQr) "Fast QR" else "Old QR", fontSize = 11.sp) }
                        OutlinedButton({ BuyerMultiTierCartStore.clearShop(ctxB, activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID); onClearCart() }, Modifier.weight(1f)) { Text("🗑️ Clear", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                    }
                }
            } }
        }
        if (cartItems.isNotEmpty()) items(cartItems, key = { "${it.shopId}_${it.productId}" }) { ci ->
            val prod = catalogMap[ci.productId]
            BuyerCartInteractiveRow(ci, prod, isHomeList, ci.productId in heldCartIds, onSetCartQty, onRemoveCartItem, onToggleHoldItem, { swapTarget = ci }, { editTarget = ci }, catalogMap.values.filter { alt -> alt.categoryCode == prod?.categoryCode && alt.productId != ci.productId && alt.isEnabledInShop && alt.stockQtyMilli > 0L }.take(3)) { gradeTick++ }
        }
        item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saved Shopping Templates / சேமித்த பட்டியல்கள்", fontWeight = FontWeight.Bold)
                if (cartItems.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmartSuggestTextField(tplName, { tplName = it }, "Template Name", modifier = Modifier.weight(1f), suggestions = remember(tplName) { AutoSuggestCatalog.buildRanked(SuggestField.TEMPLATE_NAME, query = tplName) }, showFocusJump = false)
                    Button({ if (tplName.isNotBlank()) { onSaveTemplate(tplName); tplName = "" } }) { Text("Save") }
                }
                if (savedTemplates.isEmpty()) Text("No saved templates yet.", style = MaterialTheme.typography.bodySmall)
                else savedTemplates.forEach { tpl ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("${tpl.name} (${tpl.items.size})", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            FilledTonalButton({ onApplyTemplate(tpl) }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp)) { Text("Load") }
                            if (cartItems.isNotEmpty()) TextButton({ onSaveTemplate(tpl.name) }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("↻") }
                            TextButton({ renameTarget = tpl.name }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("✎") }
                            TextButton({ onDeleteTemplate(tpl.name) }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("✕") }
                        }
                    }
                }
            } }
        }
        item { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Monthly Offline Expenses (R2 Receipts)", fontWeight = FontWeight.Bold)
            Text("This Month: ${CatalogFilterEngine.formatRs(monthExp.monthTotalPaise)} (${monthExp.receiptCount} receipts)", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Top Shop: ${monthExp.topShopName} (${CatalogFilterEngine.formatRs(monthExp.topShopPaise)})", style = MaterialTheme.typography.bodySmall)
            val bud = buyerProfile?.monthlyBudgetPaise ?: 0L; if (bud > 0L) Text("Monthly Budget: ${CatalogFilterEngine.formatRs(bud)}", style = MaterialTheme.typography.bodySmall)
        } } }
        item { OutlinedButton(onScanReceiptQr, Modifier.fillMaxWidth()) { Text("Scan Seller Receipt QR / ரசீது QR ஸ்கேன்") } }
        if (receipts.isNotEmpty()) {
            item { Text("Offline Purchase Receipts (${receipts.size})", fontWeight = FontWeight.Bold) }
            items(receipts, key = { it.id }) { r -> Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween) { Column { Text("${r.shopName} (${r.receiptCode})", fontWeight = FontWeight.Bold); Text("${com.mecheri636.offline.domain.SmartSuggestionEngine.cleanReceiptDisplaySummary(r.itemsSummary)} • ${r.paymentMode}", style = MaterialTheme.typography.bodySmall) }; Text(CatalogFilterEngine.formatRs(if (r.paidPaise > 0L) r.paidPaise else r.totalPaise), fontWeight = FontWeight.Bold) } } }
        }
    }
    if (showBudgetSplit) BudgetSplitDialog(activeCart, catalogMap, { list -> list.forEach { (pid, qM, r) -> onSetCartQty(pid, qM, r) } }) { showBudgetSplit = false }
    if (showAddPicker) BuyerCartPickerDialog(if (isTamil) "பொருள் சேர்" else "Add Item to Cart", allBuyerItems, buyerScores, isTamil, { it -> val st = if (it.unit == "kg") 250L else 1000L; onSetCartQty(it.productId, it.buyerCartQtyMilli + st, it.pricePaise) }, { showAddPicker = false })
    swapTarget?.let { old ->
        val swapList = if (isHomeList) allBuyerItems else allBuyerItems.filter { it.isEnabledInShop && it.stockStatus != 0 }
        BuyerCartPickerDialog(if (isTamil) "🔍 மாற்று பொருள் தேர்வு" else "🔍 Swap Substitute", swapList, buyerScores, isTamil, { nxt ->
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
        AlertDialog(onDismissRequest = { showProfileDlg = false }, title = { Text("Buyer Profile & Budget") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(aStr, { aStr = it }, label = { Text("Buyer Alias (max 12 chars)") }, singleLine = true); OutlinedTextField(mStr, { mStr = it }, label = { Text("Mobile (10-digit, Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true); SmartSuggestTextField(areaStr, { areaStr = it }, "Area / Landmark", suggestions = remember(areaStr) { AutoSuggestCatalog.buildRanked(SuggestField.BUYER_AREA, query = areaStr) }); SmartSuggestTextField(bStr, { bStr = it }, "Monthly Budget ₹ (Optional)", suggestions = listOf("2000", "5000", "10000").map { SuggestChip("₹$it", it) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), forceShowControls = true, sliderSlot = { TenStopCapsuleSlider("Budget", bStr.toDoubleOrNull() ?: 0.0, 0.0, 25000.0, 500.0, 0.0, "₹", onValueCommitted = { v -> bStr = PillSliderMath.formatCleanDecimal(v) }) }) } }, dismissButton = { TextButton({ showProfileDlg = false }) { Text("Cancel") } }, confirmButton = { Button({ onSaveBuyerProfile(aStr, bStr.toDoubleOrNull() ?: 0.0); onSaveBuyerContact(mStr, areaStr); showProfileDlg = false }) { Text("Save") } })
    }
}
