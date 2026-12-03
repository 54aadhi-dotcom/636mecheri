package com.mecheri636.offline.ui.screens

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
    var gradeTick by remember { mutableIntStateOf(0) }
    val activeCart = remember(cartItems, heldCartIds) { cartItems.filter { it.productId !in heldCartIds } }
    val estTotal = remember(activeCart, catalogMap, gradeTick) {
        activeCart.sumOf { ci ->
            val p = catalogMap[ci.productId]; if (p != null && !p.isEnabledInShop) 0L else {
                val baseP = if (p != null && p.pricePaise > 0L) p.pricePaise else ci.snapshotPricePaise
                val pt = EmojiVisualCodec.decode(p?.varietyTag.orEmpty(), p?.stockQtyMilli ?: 0L)
                val gr = gPrefsB.getString("${ci.shopId}_${ci.productId}", null) ?: gPrefsB.getString("SHOP_${ci.productId}", null) ?: gPrefsB.getString("HOME_LIST_${ci.productId}", "A") ?: "A"
                val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(baseP, pt, gr, ci.qtyMilli, p?.bulkMinQtyMilli ?: 0L, p?.bulkPricePaise ?: 0L)
                com.mecheri636.offline.domain.SellerOperationsEngine.computeLinePaise(ci.qtyMilli, uP)
            }
        }
    }
    val mismatchItems = remember(activeCart, catalogMap, isHomeList, gradeTick) {
        if (isHomeList) emptyList() else activeCart.filter { ci ->
            val p = catalogMap[ci.productId]
            val pt = EmojiVisualCodec.decode(p?.varietyTag.orEmpty(), p?.stockQtyMilli ?: 0L)
            val gr = gPrefsB.getString("${ci.shopId}_${ci.productId}", null) ?: gPrefsB.getString("SHOP_${ci.productId}", null) ?: gPrefsB.getString("HOME_LIST_${ci.productId}", "A") ?: "A"
            val tStk = EmojiVisualCodec.tierStockMilli(pt, gr, p?.stockQtyMilli ?: 0L)
            val tracked = pt.hasTrackedTierStock || (p?.stockQtyMilli ?: 0L) > 0L
            p == null || !p.isEnabledInShop || p.stockStatus == 0 || !EmojiVisualCodec.isTierAvail(pt, gr) || (tracked && tStk > 0L && ci.qtyMilli > tStk)
        }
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
                            val p = catalogMap[ci.productId]
                            val pt = EmojiVisualCodec.decode(p?.varietyTag.orEmpty(), p?.stockQtyMilli ?: 0L)
                            val gr = gPrefsB.getString("${ci.shopId}_${ci.productId}", null) ?: gPrefsB.getString("SHOP_${ci.productId}", null) ?: gPrefsB.getString("HOME_LIST_${ci.productId}", "A") ?: "A"
                            val availGr = if (EmojiVisualCodec.isTierAvail(pt, gr)) gr else EmojiVisualCodec.firstAvailKey(pt)
                            val tStk = EmojiVisualCodec.tierStockMilli(pt, availGr, p?.stockQtyMilli ?: 0L)
                            if (p == null || !p.isEnabledInShop || p.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt)) {
                                onToggleHoldItem(ci.productId)
                            } else {
                                gPrefsB.edit().putString("${ci.shopId}_${ci.productId}", availGr).apply()
                                val capQ = if ((pt.hasTrackedTierStock || p.stockQtyMilli > 0L) && tStk > 0L) minOf(ci.qtyMilli, tStk) else ci.qtyMilli
                                val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(p.pricePaise, pt, availGr, capQ, p.bulkMinQtyMilli, p.bulkPricePaise)
                                onSetCartQty(ci.productId, capQ, uP)
                            }
                        }
                        gradeTick++
                    }, Modifier.fillMaxWidth()) { Text("✅ Auto-Fix & Unlock 📲 QR") }
                }
            }
        } else item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Show This QR to Seller / கடைக்காரரிடம் காட்டவும்", fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp))
                com.mecheri636.offline.qr.MultiFrameQrBox(qrFrames, "Buyer Cart QR", 210.dp, { p -> if (p.startsWith("B1:")) "Single-Scan B1 Binary (${p.length}B)" else "Legacy C2 QR (${p.length}B)" }, { c, t -> "Cart QR $c/$t" }, 512, 10.dp)
                Spacer(Modifier.height(6.dp)); Text("Bill: ${CatalogFilterEngine.formatRs(estTotal)} (${activeCart.size}/${cartItems.size} active • ${qrFrames.sumOf { it.length }}B)", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Include Name & Mobile in Cart QR", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)); Switch(checked = includeIdentityInQr, onCheckedChange = onToggleIncludeIdentity) }
                Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton({ useLegacyQr = !useLegacyQr }) { Text(if (useLegacyQr) "Use Fast B1 QR" else "Legacy C2 QR", fontSize = 11.sp) }; OutlinedButton(onClearCart) { Text("Clear Cart / அழி", fontSize = 11.sp) } }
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
    swapTarget?.let { old -> val gPrefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE); val swapList = if (isHomeList) allBuyerItems else allBuyerItems.filter { it.isEnabledInShop && it.stockStatus != 0 }; BuyerCartPickerDialog(if (isTamil) "🔍 மாற்று பொருள் தேர்வு" else "🔍 Swap Substitute", swapList, buyerScores, isTamil, { nxt -> val oldU = catalogMap[old.productId]?.unit ?: "kg"; val sameU = oldU == nxt.unit; val keepGr = if (sameU) (gPrefs.getString("${old.shopId}_${old.productId}", null) ?: gPrefs.getString("HOME_LIST_${old.productId}", "A") ?: "A") else "A"; val keepQ = if (sameU) old.qtyMilli else 1000L; gPrefs.edit().putString("${old.shopId}_${nxt.productId}", keepGr).putString("HOME_LIST_${nxt.productId}", keepGr).apply(); val ptN = EmojiVisualCodec.decode(nxt.varietyTag, nxt.stockQtyMilli); val finalGr = if (EmojiVisualCodec.isTierAvail(ptN, keepGr)) keepGr else EmojiVisualCodec.firstAvailKey(ptN); gPrefs.edit().putString("${old.shopId}_${nxt.productId}", finalGr).apply(); val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(nxt.pricePaise, ptN, finalGr, keepQ, nxt.bulkMinQtyMilli, nxt.bulkPricePaise); onSwapCartItem(old.productId, nxt.productId, keepQ, uP); gradeTick++ }, { swapTarget = null }) }
    editTarget?.let { ci -> BuyerCartEditDialog(ci, catalogMap[ci.productId], { m, uP -> onSetCartQty(ci.productId, m, uP); gradeTick++ }, { editTarget = null }) }
    renameTarget?.let { old -> TemplateRenameDialog(old, { nn -> onRenameTemplate(old, nn) }, { renameTarget = null }) }
    if (showProfileDlg) {
        var aStr by remember(buyerProfile) { mutableStateOf(buyerProfile?.buyerAlias ?: "B636") }
        var mStr by remember(buyerMobile) { mutableStateOf(buyerMobile) }
        var areaStr by remember(buyerArea) { mutableStateOf(buyerArea) }
        var bStr by remember(buyerProfile) { mutableStateOf(if ((buyerProfile?.monthlyBudgetPaise ?: 0L) > 0L) "${buyerProfile!!.monthlyBudgetPaise / 100.0}" else "0") }
        AlertDialog(onDismissRequest = { showProfileDlg = false }, title = { Text("Buyer Profile & Budget") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(aStr, { aStr = it }, label = { Text("Buyer Alias (max 12 chars)") }, singleLine = true); OutlinedTextField(mStr, { mStr = it }, label = { Text("Mobile (10-digit, Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true); SmartSuggestTextField(areaStr, { areaStr = it }, "Area / Landmark", suggestions = remember(areaStr) { AutoSuggestCatalog.buildRanked(SuggestField.BUYER_AREA, query = areaStr) }); SmartSuggestTextField(bStr, { bStr = it }, "Monthly Budget ₹ (Optional)", suggestions = listOf("2000", "5000", "10000").map { SuggestChip("₹$it", it) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), forceShowControls = true, sliderSlot = { TenStopCapsuleSlider("Budget", bStr.toDoubleOrNull() ?: 0.0, 0.0, 25000.0, 500.0, 0.0, "₹", onValueCommitted = { v -> bStr = PillSliderMath.formatCleanDecimal(v) }) }) } }, dismissButton = { TextButton({ showProfileDlg = false }) { Text("Cancel") } }, confirmButton = { Button({ onSaveBuyerProfile(aStr, bStr.toDoubleOrNull() ?: 0.0); onSaveBuyerContact(mStr, areaStr); showProfileDlg = false }) { Text("Save") } })
    }
}
