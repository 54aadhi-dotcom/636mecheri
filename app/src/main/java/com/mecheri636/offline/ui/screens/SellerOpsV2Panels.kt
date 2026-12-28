package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import java.text.SimpleDateFormat
import java.util.*
@Composable fun SellerOpsV2Container(recentOrders: List<SellerOrderEntity>, enabledItems: List<CatalogDisplayItem>, onVoidOrder: (Long) -> Unit, onUpdateMorningRate: (Int, Double, Double, Boolean) -> Unit, onEditOrderPayment: (Long, String, Double, Double, String, String) -> Unit = { _, _, _, _, _, _ -> }, customers: List<CustomerUdhaarEntity> = emptyList(), onCheckDayZReported: (Long, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) }, onAddUdhaarCustomer: (String, String, (Long) -> Unit) -> Unit = { _, _, _ -> }, onEditOrderPaymentFull: (Long, String, Double, Double, String, Long, String, String, String) -> Unit = { id, m, c, u, _, _, _, u4, n -> onEditOrderPayment(id, m, c, u, u4, n) }, morningRateSweepEnabled: Boolean = true, fourReportsContent: (@Composable () -> Unit)? = null, ownerPinRequired: Boolean = false, onVerifyOwnerPin: ((String, String) -> Pair<Boolean, String>)? = null, opsHubContent: @Composable () -> Unit) {
    var pane by remember { mutableStateOf(0) }
    LaunchedEffect(morningRateSweepEnabled) { if (!morningRateSweepEnabled && pane == 2) pane = 0 }
    Column(Modifier.fillMaxSize()) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(pane == 0, { pane = 0 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Ops Hub", "Ops Hub")) }); FilterChip(pane == 1, { pane = 1 }, { Text("Bills / Void (${recentOrders.size})") }); if (morningRateSweepEnabled) FilterChip(pane == 2, { pane = 2 }, { Text("Morning ₹ (${enabledItems.size})") }); if (fourReportsContent != null) FilterChip(pane == 3, { pane = 3 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("4 Reports", "4 Reports")) }) }; Box(Modifier.weight(1f).fillMaxWidth()) { when (pane) { 0 -> opsHubContent(); 1 -> SellerOrdersVoidPanel(recentOrders, customers, onVoidOrder, onCheckDayZReported, onAddUdhaarCustomer, onEditOrderPaymentFull, ownerPinRequired, onVerifyOwnerPin); 2 -> MorningRateSweepPanel(enabledItems, onUpdateMorningRate); else -> fourReportsContent?.invoke() ?: opsHubContent() } } }
}
@Composable private fun SellerOrdersVoidPanel(orders: List<SellerOrderEntity>, customers: List<CustomerUdhaarEntity>, onVoidOrder: (Long) -> Unit, onCheckDayZReported: (Long, (Boolean) -> Unit) -> Unit, onAddUdhaarCustomer: (String, String, (Long) -> Unit) -> Unit, onEditOrderPaymentFull: (Long, String, Double, Double, String, Long, String, String, String) -> Unit, ownerPinRequired: Boolean = false, onVerifyOwnerPin: ((String, String) -> Pair<Boolean, String>)? = null) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var confirmOrder by remember { mutableStateOf<SellerOrderEntity?>(null) }
    var editOrder by remember { mutableStateOf<SellerOrderEntity?>(null) }
    var pendingPinGate by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var openBucket by remember { mutableStateOf<String?>(null) }

    fun bucketOf(o: SellerOrderEntity): String = if (o.orderStatus == "VOIDED" || o.paymentStatus == "VOID") "VOIDED" else o.paymentMode.ifBlank { "CASH" }
    val letters = remember(orders) { AZIndexHelper.letterCounts(orders, { it.buyerAlias }, { bucketOf(it) }) }
    val filtered = remember(orders, search, selLetter) {
        AZIndexHelper.filterAndSortAZ(orders, selLetter, search, { it.buyerAlias }, { bucketOf(it) }, { "${it.receiptCode} ${it.utrNote}" })
            .sortedByDescending { it.createdAt }
    }
    val grouped = remember(filtered) { filtered.groupBy { bucketOf(it) }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    val forceOpen = search.isNotBlank() || selLetter != null
    var bucketOverride by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    LaunchedEffect(search, selLetter) { bucketOverride = emptyMap() }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Bill # / Buyer / Staff A–Z") }
        if (grouped.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No bills match.", "No bills match."), Modifier.padding(14.dp), fontSize = 12.sp) } }
        grouped.forEach { (bucket, list) ->
            val isOpen = bucketOverride[bucket] ?: (forceOpen || openBucket == bucket)
            val sumP = list.sumOf { it.totalPaise }
            item(key = "ob_$bucket") {
                CompactSubfolderHeader("🧾 $bucket", "${list.size}", CatalogFilterEngine.formatRs(sumP), isOpen, { if (forceOpen) bucketOverride = bucketOverride + (bucket to !isOpen) else openBucket = if (openBucket == bucket) null else bucket })
            }
            if (isOpen) items(list, key = { it.orderId }) { o ->
                val isVoid = o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${o.receiptCode} • ${o.paymentMode} (${o.buyerAlias})", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${fmt.format(Date(o.createdAt))} • ${CatalogFilterEngine.formatRs(o.totalPaise)} (${o.paymentStatus})", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                            if (isVoid) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("VOIDED", "ரத்து"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                        }
                        if (!isVoid) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton({ if (ownerPinRequired && onVerifyOwnerPin != null) pendingPinGate = "Edit Payment ${o.receiptCode}" to { editOrder = o } else editOrder = o }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✎ Pay", "✎ Pay"), fontSize = 10.sp) }
                            OutlinedButton({ if (ownerPinRequired && onVerifyOwnerPin != null) pendingPinGate = "Void Bill ${o.receiptCode}" to { confirmOrder = o } else confirmOrder = o }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Void", "Void"), fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
    }
    editOrder?.let { ord -> OrderPaymentReconcileDialog(ord, customers, onCheckDayZReported, onAddUdhaarCustomer, { m, c, u, vr, cid, cal, u4, n -> onEditOrderPaymentFull(ord.orderId, m, c, u, vr, cid, cal, u4, n) }) { editOrder = null } }
    confirmOrder?.let { ord -> AlertDialog({ confirmOrder = null }, title = { Text("Void ${ord.receiptCode}?") }, text = { Text("Marks bill VOIDED and reverses stock & Udhaar safely inside one transaction.\n\nஇந்த பில்லை ரத்து செய்து இருப்பு & கடன் கணக்கை மீட்டெடுக்கவா?") }, dismissButton = { TextButton({ confirmOrder = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } }, confirmButton = { Button({ onVoidOrder(ord.orderId); confirmOrder = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Void Bill", "Void Bill")) } }) }
    pendingPinGate?.let { (actTitle, actFn) -> if (onVerifyOwnerPin != null) OwnerPinOverrideDialog(actTitle, { p -> onVerifyOwnerPin(p, actTitle) }, { pendingPinGate = null; actFn() }, { pendingPinGate = null }) }
}
@Composable
private fun MorningRateSweepPanel(
    items: List<CatalogDisplayItem>,
    onUpdateMorningRate: (Int, Double, Double, Boolean) -> Unit
) {
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var openCat by remember { mutableStateOf<String?>(null) }
    val letters = remember(items) { AZIndexHelper.letterCounts(items, { it.nameEn }, { it.nameTa }) }
    val filtered = remember(items, search, selLetter) {
        AZIndexHelper.filterAndSortAZ(items, selLetter, search, { it.nameEn }, { it.nameTa }, { it.categoryEn })
    }
    val grouped = remember(filtered) { filtered.groupBy { it.categoryEn.ifBlank { it.categoryCode } }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    val forceOpen = search.isNotBlank() || selLetter != null
    var catOverride by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    LaunchedEffect(search, selLetter) { catOverride = emptyMap() }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Morning Rate A–Z (${items.size})") }
        if (items.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Enable items in Catalog ('+160') first.", "Enable items in Catalog ('+160') first."), Modifier.padding(14.dp)) } }
        grouped.forEach { (cat, list) ->
            val isOpen = catOverride[cat] ?: (forceOpen || openCat == cat)
            item(key = "mr_$cat") {
                CompactSubfolderHeader("☀️ $cat", "${list.size}", "", isOpen, { if (forceOpen) catOverride = catOverride + (cat to !isOpen) else openCat = if (openCat == cat) null else cat })
            }
            if (isOpen) items(list, key = { it.productId }) { item ->
                var sellStr by remember(item.productId, item.pricePaise) { mutableStateOf(if (item.pricePaise > 0L) "${item.pricePaise / 100.0}" else "") }
                var costStr by remember(item.productId, item.costPricePaise) { mutableStateOf(if (item.costPricePaise > 0L) "${item.costPricePaise / 100.0}" else "") }
                var outToday by remember(item.productId, item.stockStatus) { mutableStateOf(item.stockStatus == 0) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("${PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)} (/${item.unit})", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            FilterChip(outToday, { outToday = !outToday }, { Text(if (outToday) "Out" else "In", fontSize = 10.sp) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(sellStr, { sellStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Sell ₹", "Sell ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(costStr, { costStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cost ₹", "Cost ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                            Button({ onUpdateMorningRate(item.productId, sellStr.toDoubleOrNull() ?: 0.0, costStr.toDoubleOrNull() ?: 0.0, outToday) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save", "Save"), fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }
}
