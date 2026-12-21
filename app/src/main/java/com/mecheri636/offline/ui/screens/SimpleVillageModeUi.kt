package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }

    val letters = remember(cartItems, catalogMap) {
        AZIndexHelper.letterCounts(cartItems, { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }, { catalogMap[it.productId]?.nameTa ?: "" })
    }
    val sortedCart = remember(cartItems, catalogMap, search, selLetter) {
        AZIndexHelper.filterAndSortAZ(cartItems, selLetter, search, { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }, { catalogMap[it.productId]?.nameTa ?: "" })
    }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isHomeList) "🏠 ${S.home}" else "🏪 $shopName",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (isHomeList) "${activeCart.size}" else "${S.total}: ${CatalogFilterEngine.formatRs(estTotal)} (${activeCart.size})",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilledTonalButton({ showAddPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("+ ${S.add}", fontSize = 12.sp, maxLines = 1)
                            }
                            if (cartItems.isNotEmpty()) {
                                OutlinedButton({
                                    BuyerMultiTierCartStore.clearShop(ctx, activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID)
                                    onClearCart()
                                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text(S.clear, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (isHomeList && cartItems.isNotEmpty()) {
                        Button(onScanShopQr, Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp)) {
                            Text("📷 ${L.scanShop}", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                            else "Scan a shop's QR for live rates, pick your items and quantity, and show your Cart QR at the counter.",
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
    onDismiss: () -> Unit,
    onOpenAdvanced: (() -> Unit)? = null
) {
    val L = PanIndiaStrings.current()
    val C = com.mecheri636.offline.ui.catalog.ConverterStrings.current()
    val isFrac = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFractionalUnit(item.unit)
    val packBridge = remember(item.unit) { com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.packBridgeChoicesFor(item.unit) }
    var entryUnit by remember(item.productId) { mutableStateOf(item.unit) }
    var sellStr by remember(item.productId) {
        mutableStateOf(
            if (item.pricePaise > 0L) com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.formatPaiseCompact(item.pricePaise) else ""
        )
    }
    var outToday by remember(item.productId) { mutableStateOf(item.stockStatus == 0) }
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val curVal = AccountingMath.safeParseDecimal(sellStr) ?: 0.0
    val entryPaise = kotlin.math.round(curVal * 100.0).toLong().coerceAtLeast(0L)
    val baseRatePaise = if (isFrac && entryPaise > 0L) {
        com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.effectiveBaseRatePerKgOrL(entryPaise, entryUnit, item.unit)
    } else entryPaise

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)} (/${item.unit})",
                fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isFrac && packBridge.size > 1) {
                    Text(C.enterPackPrice, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        packBridge.forEach { u ->
                            FilterChip(
                                selected = entryUnit == u,
                                onClick = {
                                    if (baseRatePaise > 0L) {
                                        val uMilli = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(u)
                                        val convP = com.mecheri636.offline.domain.UniversalConverterEngine.baseRateToPackPricePaise(baseRatePaise, uMilli)
                                        sellStr = com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.formatPaiseCompact(convP)
                                    }
                                    entryUnit = u
                                },
                                label = { Text(u, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = sellStr,
                    onValueChange = { sellStr = it },
                    label = { Text("${C.sellingRs} / $entryUnit") },
                    keyboardOptions = decKb,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isFrac && entryUnit != item.unit && baseRatePaise > 0L) {
                    Text(
                        "= ₹${com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.formatPaiseCompact(baseRatePaise)} / ${item.unit}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-10, -5, 5, 10, 20).forEach { d ->
                        AssistChip({
                            val nxt = (curVal + d).coerceAtLeast(0.0)
                            sellStr = if (nxt % 1.0 == 0.0) "${nxt.toInt()}" else "%.2f".format(nxt)
                        }, { Text(if (d > 0) "+₹$d" else "-₹${-d}", fontSize = 11.sp) })
                    }
                }
                if (isFrac && baseRatePaise > 0L) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.coinPresetsFor(item.unit, item.categoryCode, item.unitStepMode).take(4).forEach { rs ->
                            val qM = com.mecheri636.offline.domain.UniversalConverterEngine.rupeesToQtyMilli(rs * 100L, baseRatePaise)
                            AssistChip(
                                onClick = {},
                                label = { Text("₹$rs→${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(qM, item.unit)}", fontSize = 10.sp) }
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(if (outToday) "⛔ ${C.outToday}" else "✅ ${C.inStock}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Switch(checked = !outToday, onCheckedChange = { inStk -> outToday = !inStk })
                }
                if (onOpenAdvanced != null) {
                    TextButton({ onDismiss(); onOpenAdvanced() }, Modifier.fillMaxWidth()) {
                        Text("⚙️ ${C.addOption} (1–10)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(L.cancel) } },
        confirmButton = {
            Button({
                onSave(baseRatePaise / 100.0, outToday)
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
    onOpenWalkInQuickBill: () -> Unit = {},
    onUpgradePro: () -> Unit = {}
) {
    val L = PanIndiaStrings.current()
    val S = PanIndiaStrings.simpleCurrent()
    LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("🛍️ $shopName — ${S.packAndPay}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "Scan the buyer's Cart QR to see every item, quality, and exact weight for fast packing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onScanBuyerCartQr, Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)) {
                        Text("📷 ${L.scanCart}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
        item {
            Text("💵 ₹ Change", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            ChangeReturnToolCard()
        }
    }
}

@Composable
fun SimpleTrustInfoDialog(
    report: OfflineAuditReport?,
    onReRun: () -> Unit,
    onUpgradePro: () -> Unit = {},
    onDismiss: () -> Unit
) {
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
        confirmButton = { Button(onDismiss) { Text("OK") } }
    )
}
