package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.security.OfflineAuditReport
import com.mecheri636.offline.ui.catalog.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SimpleBuyerCartScreen(
    shopName: String,
    isHomeList: Boolean,
    cartItems: List<BuyerCartItemEntity>,
    catalogMap: Map<Int, CatalogDisplayItem>,
    cartQrPayload: String?,
    cartQrFrames: List<String>,
    heldCartIds: Set<Int>,
    allBuyerItems: List<CatalogDisplayItem>,
    buyerScores: Map<Int, Int>,
    isTamil: Boolean,
    buyerReceipts: List<BuyerReceiptEntity> = emptyList(),
    onSetCartQty: (Int, Long, Long) -> Unit,
    onRemoveCartItem: (Int) -> Unit,
    onToggleHoldItem: (Int) -> Unit,
    onSwapCartItem: (Int, Int, Long, Long) -> Unit = { _, _, _, _ -> },
    onClearCart: () -> Unit,
    onScanShopQr: () -> Unit,
    onScanReceiptQr: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val S = PanIndiaStrings.simpleCurrent()
    var gradeTick by remember { mutableIntStateOf(0) }
    val storeVer by BuyerMultiTierCartStore.version.collectAsState()
    LaunchedEffect(storeVer) { if (storeVer > 0) gradeTick++ }

    val activeCart = remember(cartItems, heldCartIds) { cartItems.filter { it.productId !in heldCartIds } }
    val estTotal = remember(activeCart, catalogMap, gradeTick) {
        activeCart.sumOf { ci -> BuyerMultiTierCartStore.computeItemTotalPaise(ctx, ci, catalogMap[ci.productId]) }
    }
    val mismatchItems = remember(activeCart, catalogMap, isHomeList, gradeTick) {
        if (isHomeList) emptyList() else activeCart.filter { ci -> BuyerMultiTierCartStore.hasMismatch(ctx, ci, catalogMap[ci.productId]) }
    }
    val qrFrames = remember(cartQrFrames, cartQrPayload) { if (cartQrFrames.isNotEmpty()) cartQrFrames else listOfNotNull(cartQrPayload) }
    var showAddPicker by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<BuyerCartItemEntity?>(null) }
    var swapTarget by remember { mutableStateOf<BuyerCartItemEntity?>(null) }
    var showQrBox by remember { mutableStateOf(true) }
    var showReceiptsBox by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    val dtFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    val letters = remember(cartItems, catalogMap) {
        AZIndexHelper.letterCounts(cartItems, { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }, { catalogMap[it.productId]?.nameTa ?: "" })
    }
    val sortedCart = remember(cartItems, catalogMap, search, selLetter) {
        AZIndexHelper.filterAndSortAZ(cartItems, selLetter, search, { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }, { catalogMap[it.productId]?.nameTa ?: "" })
    }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isHomeList) "🏠 ${S.home}" else "🏪 $shopName", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (isHomeList) "${activeCart.size}" else "${S.total}: ${CatalogFilterEngine.formatRs(estTotal)} (${activeCart.size})",
                                fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilledTonalButton({ showAddPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text("+ ${S.add}", fontSize = 12.sp, maxLines = 1) }
                            if (cartItems.isNotEmpty()) OutlinedButton({
                                BuyerMultiTierCartStore.clearShop(ctx, activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID)
                                onClearCart()
                            }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text(S.clear, fontSize = 11.sp, maxLines = 1) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onScanReceiptQr, Modifier.weight(1f).defaultMinSize(minHeight = 36.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Text("📷 ${L.scanReceipt}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isHomeList) {
                            Button(onScanShopQr, Modifier.weight(1f).defaultMinSize(minHeight = 36.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Text("📷 ${L.scanShop}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        if (cartItems.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isTamil) "கடை QR ஸ்கேன் செய்து நேரடி விலையைப் பார்த்து, கூடை QR-ஐ விற்பனையாளரிடம் காட்டுங்கள்."
                            else "Scan a shop's QR for live rates, adjust items for your exact total ₹, and show your Cart QR at the counter.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onScanShopQr, Modifier.weight(1f)) { Text("📷 ${L.scanShop}", maxLines = 1) }
                            OutlinedButton({ showAddPicker = true }, Modifier.weight(1f)) { Text("+ ${S.add}", maxLines = 1) }
                        }
                    }
                }
            }
        } else {
            if (!isHomeList && mismatchItems.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("⚠ ${mismatchItems.size} item(s) out of stock or exceed shop limit.", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 12.sp)
                            Button({
                                mismatchItems.forEach { ci ->
                                    val fixed = BuyerMultiTierCartStore.autoFixItem(ctx, ci, catalogMap[ci.productId])
                                    if (fixed == null) onToggleHoldItem(ci.productId)
                                    else onSetCartQty(ci.productId, fixed.first, fixed.second)
                                }
                                gradeTick++
                            }, Modifier.fillMaxWidth()) { Text("✅ Auto-Fix & QR") }
                        }
                    }
                }
            } else if (!isHomeList && qrFrames.isNotEmpty()) {
                item {
                    CompactSubfolderHeader("📲 ${L.cart} QR", "${activeCart.size}", CatalogFilterEngine.formatRs(estTotal), showQrBox, { showQrBox = !showQrBox })
                    if (showQrBox) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            com.mecheri636.offline.qr.MultiFrameQrBox(qrFrames, "Cart QR", 210.dp, { "" }, { c, t -> "$c/$t" }, 512, 6.dp)
                        }
                    }
                }
            }

            if (cartItems.size > 4) {
                item { CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 A–Z") }
            }
            items(sortedCart, key = { "${it.shopId}_${it.productId}" }) { ci ->
                val prod = catalogMap[ci.productId]
                BuyerCartInteractiveRow(
                    ci, prod, isHomeList, ci.productId in heldCartIds,
                    onSetCartQty, onRemoveCartItem, onToggleHoldItem,
                    { swapTarget = ci }, { editTarget = ci }, emptyList()
                ) { gradeTick++ }
            }
        }

        // Option 2: Paperless Scanned Receipts Subfolder (Collapsed by default on 1 screen)
        item {
            val totRecP = remember(buyerReceipts) { buyerReceipts.sumOf { it.totalPaise } }
            CompactSubfolderHeader("🧾 ${S.receipts}", "${buyerReceipts.size}", if (totRecP > 0L) CatalogFilterEngine.formatRs(totRecP) else "", showReceiptsBox, { showReceiptsBox = !showReceiptsBox })
        }
        if (showReceiptsBox) {
            if (buyerReceipts.isEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(if (isTamil) "ரசீதுகள் இல்லை." else "No scanned receipts yet.", fontSize = 12.sp)
                            FilledTonalButton(onScanReceiptQr, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("📷 ${L.scanReceipt}", fontSize = 11.sp) }
                        }
                    }
                }
            } else {
                items(buyerReceipts.take(30), key = { "srec_${it.id}" }) { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("${r.shopName} • ${r.receiptCode}", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(CatalogFilterEngine.formatRs(r.totalPaise), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("${dtFmt.format(Date(r.createdAt))} • ${r.paymentMode}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (r.itemsSummary.isNotBlank()) Text(r.itemsSummary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (showAddPicker) {
        BuyerCartPickerDialog(
            "+ ${S.add}",
            allBuyerItems, buyerScores, isTamil,
            { it -> val st = if (it.unit == "kg") 250L else 1000L; onSetCartQty(it.productId, it.buyerCartQtyMilli + st, it.pricePaise) },
            { showAddPicker = false }
        )
    }
    swapTarget?.let { oldCi ->
        val oldNm = catalogMap[oldCi.productId]?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${oldCi.productId}"
        val candidates = remember(allBuyerItems, oldCi.productId, isHomeList) {
            allBuyerItems.filter { it.productId != oldCi.productId && (isHomeList || (it.isEnabledInShop && it.stockStatus > 0)) }
        }
        BuyerCartPickerDialog(
            "🔄 ${S.swap}: $oldNm",
            candidates, buyerScores, isTamil,
            { picked ->
                BuyerMultiTierCartStore.clearProduct(ctx, oldCi.shopId, oldCi.productId)
                onSwapCartItem(oldCi.productId, picked.productId, oldCi.qtyMilli.coerceAtLeast(if (picked.unit == "kg") 250L else 1000L), picked.pricePaise)
                gradeTick++
            },
            { swapTarget = null }
        )
    }
    editTarget?.let { ci ->
        BuyerCartEditDialog(ci, catalogMap[ci.productId], { m, uP -> onSetCartQty(ci.productId, m, uP); gradeTick++ }, { editTarget = null })
    }
}

@Composable
fun SimpleSellerRateDialog(
    item: CatalogDisplayItem,
    onSave: (sellRs: Double, outToday: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val L = PanIndiaStrings.current()
    var sellStr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0L) "${item.pricePaise / 100.0}" else "") }
    var outToday by remember(item.productId) { mutableStateOf(item.stockStatus == 0) }
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val curVal = AccountingMath.safeParseDecimal(sellStr) ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)} (/${item.unit})",
                fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sellStr,
                    onValueChange = { sellStr = it },
                    label = { Text("₹ / ${item.unit}") },
                    keyboardOptions = decKb,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-10, -5, 5, 10, 20).forEach { d ->
                        AssistChip({
                            val nxt = (curVal + d).coerceAtLeast(0.0)
                            sellStr = if (nxt % 1.0 == 0.0) "${nxt.toInt()}" else "%.2f".format(nxt)
                        }, { Text(if (d > 0) "+₹$d" else "-₹${-d}", fontSize = 11.sp) })
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(if (outToday) "⛔ 0" else "✅ In Stock", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Switch(checked = !outToday, onCheckedChange = { inStk -> outToday = !inStk })
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(L.cancel) } },
        confirmButton = {
            Button({
                onSave(AccountingMath.safeParseDecimal(sellStr) ?: 0.0, outToday)
                onDismiss()
            }) { Text("✅ ${L.save}") }
        }
    )
}

@Composable
fun SimpleSellerPackAndPayHome(
    shopName: String,
    activeDraftCount: Int,
    onScanBuyerCartQr: () -> Unit,
    onOpenWalkInQuickBill: () -> Unit,
    onUpgradePro: () -> Unit
) {
    val L = PanIndiaStrings.current()
    val S = PanIndiaStrings.simpleCurrent()
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🛍️ $shopName — ${S.packAndPay}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Button(onScanBuyerCartQr, Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)) {
                        Text("📷 ${L.scanCart}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    FilledTonalButton(onOpenWalkInQuickBill, Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp)) {
                        Text(
                            if (activeDraftCount > 0) "🧮 ${S.walkInBill} ($activeDraftCount)" else "🧮 ${S.walkInBill}",
                            fontWeight = FontWeight.Bold, fontSize = 13.sp
                        )
                    }
                }
            }
        }
        item {
            Text("💵 ₹ Change", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            ChangeReturnToolCard()
        }
        item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onUpgradePro)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${L.profit}, ${L.staffTab}, Z-Report & BI?", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("💼 ${L.login} ${S.pro} →", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun SimpleTrustInfoDialog(
    report: OfflineAuditReport?,
    onReRun: () -> Unit,
    onUpgradePro: () -> Unit,
    onDismiss: () -> Unit
) {
    val S = PanIndiaStrings.simpleCurrent()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🛡️ 100% Offline • 0% Net", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("636mecheri uses 0% Mobile Data, 0% Wi-Fi, and 0 cloud servers.", style = MaterialTheme.typography.bodySmall)
                if (report != null) {
                    Text(if (report.isManifestZeroNetwork) "PASS ✅ Zero Network Permissions" else "Check Manifest", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Text(report.kernelSocketProofMessage, fontSize = 11.sp)
                }
            }
        },
        dismissButton = { TextButton(onReRun) { Text("Re-Check") } },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton({ onDismiss(); onUpgradePro() }) { Text("💼 ${S.pro}") }
                Button(onDismiss) { Text("OK") }
            }
        }
    )
}
