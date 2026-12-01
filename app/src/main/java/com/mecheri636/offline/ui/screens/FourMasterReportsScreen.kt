package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.ProfitRange
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FourMasterReportsContainer(
    profitRange: ProfitRange, onSelectProfitRange: (ProfitRange) -> Unit,
    itemwiseRows: List<ItemwiseSalesRow>, enabledItems: List<CatalogDisplayItem>,
    recentOrders: List<SellerOrderEntity>, stockLedger: List<SellerStockLedgerEntity>,
    activeCashier: String, cashierRoster: List<Pair<String, String>>,
    onSwitchCashier: (String) -> Unit, onAddCashier: (String, String) -> Unit, onRemoveCashier: (String) -> Unit,
    onLoadOrderItems: suspend (Long) -> List<SellerOrderItemEntity>,
    onReturnSingleItem: (Long, Long, Int, Long, Long) -> Unit, privacyVeilOn: Boolean = false
) {
    var subTab by remember { mutableStateOf(0) }
    var selDay by remember { mutableStateOf("ALL") }
    val dayFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    var showCal by remember { mutableStateOf(false) }; val todayStr = remember { dayFmt.format(Date()) }; val yestStr = remember { dayFmt.format(Date(System.currentTimeMillis() - 86400000L)) }; val allDays = remember(recentOrders, stockLedger, selDay) { (listOf(todayStr, yestStr) + recentOrders.map { dayFmt.format(Date(it.createdAt)) } + stockLedger.map { dayFmt.format(Date(it.createdAt)) } + (if (selDay != "ALL") listOf(selDay) else emptyList())).distinct().take(15) }
    val dayOrders = remember(recentOrders, selDay) { if (selDay == "ALL") recentOrders else recentOrders.filter { dayFmt.format(Date(it.createdAt)) == selDay } }
    val dayLedger = remember(stockLedger, selDay) { if (selDay == "ALL") stockLedger else stockLedger.filter { dayFmt.format(Date(it.createdAt)) == selDay } }
    val fmtRs: (Long) -> String = { p -> if (privacyVeilOn) "₹****" else CatalogFilterEngine.formatRs(p) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ProfitRange.values().forEach { r -> FilterChip(profitRange == r, { onSelectProfitRange(r) }, { Text(r.name.replace("_", " ")) }) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(subTab == 0, { subTab = 0 }, { Text("1. Itemwise (${itemwiseRows.size})") })
            FilterChip(subTab == 1, { subTab = 1 }, { Text("2. Billwise (${recentOrders.size})") })
            FilterChip(subTab == 2, { subTab = 2 }, { Text("3. Daywise Stock") })
            FilterChip(subTab == 3, { subTab = 3 }, { Text("4. Userwise ($activeCashier)") })
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { AssistChip({ showCal = true }, label = { Text("📆 Calendar (D/M/Y)") }); FilterChip(selDay == "ALL", { selDay = "ALL" }, { Text("All Dates") }); allDays.forEach { d -> FilterChip(selDay == d, { selDay = d }, { Text(if (d == todayStr) "Today ($d)" else if (d == yestStr) "Yesterday" else d) }) } }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (subTab) {
                0 -> ItemwiseReportPane(itemwiseRows, enabledItems, fmtRs)
                1 -> BillwiseRegisterPane(dayOrders, onLoadOrderItems, onReturnSingleItem, fmtRs)
                2 -> DaywiseStockPane(enabledItems, dayLedger, fmtRs)
                else -> UserwiseCashierPane(dayOrders, activeCashier, cashierRoster, onSwitchCashier, onAddCashier, onRemoveCashier, fmtRs)
            }
        }
    }
    if (showCal) { val dp = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis()); DatePickerDialog(onDismissRequest = { showCal = false }, confirmButton = { TextButton({ dp.selectedDateMillis?.let { selDay = dayFmt.format(Date(it)) }; showCal = false }) { Text("Select Date") } }, dismissButton = { TextButton({ showCal = false }) { Text("Cancel") } }) { DatePicker(state = dp) } }
}

@Composable
private fun ItemwiseReportPane(rows: List<ItemwiseSalesRow>, enabledItems: List<CatalogDisplayItem>, fmtRs: (Long) -> String) {
    var query by remember { mutableStateOf("") }; var sortByProfit by remember { mutableStateOf(false) }
    val soldIds = remember(rows) { rows.map { it.productId }.toSet() }
    val deadStock = remember(enabledItems, soldIds) { enabledItems.filter { it.productId !in soldIds && it.stockQtyMilli > 0L } }
    val filtered = remember(rows, query, sortByProfit) {
        val base = if (query.isBlank()) rows else rows.filter { it.itemName.contains(query, true) || it.nameEn.contains(query, true) }
        if (sortByProfit) base.sortedByDescending { it.netProfitPaise } else base
    }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, label = { Text("Search item / பொருள்") })
                FilterChip(sortByProfit, { sortByProfit = !sortByProfit }, { Text(if (sortByProfit) "By Profit" else "By Sales") })
            }
        }
        if (filtered.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text("No item sales in this range.", Modifier.padding(14.dp)) } }
        items(filtered, key = { it.productId }) { r ->
            val qtyStr = if (r.unit == "kg") String.format(Locale.US, "%.2f kg", r.netQtyMilli / 1000.0) else "${r.netQtyMilli / 1000L} ${r.unit}"
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(r.itemName, fontWeight = FontWeight.Bold); Text("Sold: $qtyStr • ${r.billCount} bills", style = MaterialTheme.typography.bodySmall) }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(fmtRs(r.grossSalesPaise), fontWeight = FontWeight.Bold)
                        Text("Profit: ${fmtRs(r.netProfitPaise)}", style = MaterialTheme.typography.labelSmall, color = if (r.netProfitPaise >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (deadStock.isNotEmpty()) {
            item { Text("Zero-Sale / Slow Stock (${deadStock.size} items)", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
            items(deadStock.take(25), key = { "dead_${it.productId}" }) { d ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween) { Text(d.nameTa.ifBlank { d.nameEn }); Text("Stock: ${String.format(Locale.US, "%.2f", d.stockQtyMilli / 1000.0)} ${d.unit}", style = MaterialTheme.typography.bodySmall) } }
            }
        }
    }
}

@Composable
private fun BillwiseRegisterPane(
    orders: List<SellerOrderEntity>, onLoadOrderItems: suspend (Long) -> List<SellerOrderItemEntity>,
    onReturnSingleItem: (Long, Long, Int, Long, Long) -> Unit, fmtRs: (Long) -> String
) {
    var modeFilter by remember { mutableStateOf("ALL") }; var search by remember { mutableStateOf("") }
    var inspectOrder by remember { mutableStateOf<SellerOrderEntity?>(null) }
    var inspectLines by remember { mutableStateOf<List<SellerOrderItemEntity>>(emptyList()) }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LaunchedEffect(inspectOrder) { inspectLines = inspectOrder?.let { onLoadOrderItems(it.orderId) } ?: emptyList() }
    val filtered = remember(orders, modeFilter, search) {
        orders.filter { o ->
            val modeOk = when (modeFilter) { "ALL" -> true; "VOIDED" -> o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"; else -> o.paymentMode.equals(modeFilter, true) && o.orderStatus != "VOIDED" }
            val searchOk = search.isBlank() || o.receiptCode.contains(search, true) || o.buyerAlias.contains(search, true) || o.utrNote.contains(search, true)
            modeOk && searchOk
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search Bill # / Customer / Staff / UTR") }) }
        item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("ALL", "CASH", "UPI", "UDHAAR", "SPLIT", "VOIDED").forEach { m -> FilterChip(modeFilter == m, { modeFilter = m }, { Text(m) }) } } }
        items(filtered, key = { it.orderId }) { o ->
            val isVoid = o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${o.receiptCode} • ${o.paymentMode} (${o.buyerAlias})", fontWeight = FontWeight.Bold)
                        Text("${fmt.format(Date(o.createdAt))} • ${o.itemCount} items", style = MaterialTheme.typography.bodySmall)
                        if (o.utrNote.isNotBlank()) Text(o.utrNote, style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (isVoid) "VOIDED" else fmtRs(o.totalPaise), fontWeight = FontWeight.Bold, color = if (isVoid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        if (!isVoid) TextButton({ inspectOrder = o }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) { Text("Items / Return") }
                    }
                }
            }
        }
    }
    inspectOrder?.let { ord ->
        AlertDialog({ inspectOrder = null }, title = { Text("${ord.receiptCode} • Line Items") }, text = {
            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(inspectLines, key = { it.id }) { line ->
                    val remQty = (line.qtyMilli - line.returnedQtyMilli).coerceAtLeast(0L)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(line.productNameSnapshot.ifBlank { "Item #${line.productId}" }, fontWeight = FontWeight.SemiBold); Text("Qty: ${remQty / 1000.0} • ${fmtRs(line.lineTotalPaise)}", style = MaterialTheme.typography.bodySmall) }
                        if (remQty > 0L) OutlinedButton({ onReturnSingleItem(ord.orderId, line.id, line.productId, remQty, if (line.qtyMilli > 0L) (line.lineTotalPaise * remQty) / line.qtyMilli else line.lineTotalPaise); inspectOrder = null }) { Text("Return") }
                    }
                }
            }
        }, confirmButton = { TextButton({ inspectOrder = null }) { Text("Close") } })
    }
}

@Composable
private fun DaywiseStockPane(enabledItems: List<CatalogDisplayItem>, ledger: List<SellerStockLedgerEntity>, fmtRs: (Long) -> String) {
    val nameMap = remember(enabledItems) { enabledItems.associateBy { it.productId } }
    val totalVal = remember(enabledItems) { enabledItems.sumOf { (it.stockQtyMilli * it.costPricePaise) / 1000L } }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("Closing Stock Valuation: ${fmtRs(totalVal)}", fontWeight = FontWeight.Bold); Text("Movements: ${ledger.size} (Inward: ${ledger.count { it.entryType == "INWARD" }} • Waste: ${ledger.count { it.entryType == "WASTE" }})", style = MaterialTheme.typography.bodySmall) } } }
        items(enabledItems.filter { it.stockQtyMilli > 0L || it.stockStatus == 0 }, key = { "stk_${it.productId}" }) { item ->
            Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(item.nameTa.ifBlank { item.nameEn }, fontWeight = FontWeight.SemiBold); Text("Grade ${item.qualityGrade} • Cost ${fmtRs(item.costPricePaise)}/${item.unit}", style = MaterialTheme.typography.bodySmall) }; Text("${String.format(Locale.US, "%.2f", item.stockQtyMilli / 1000.0)} ${item.unit}", fontWeight = FontWeight.Bold) } }
        }
        items(ledger.take(60), key = { "ldg_${it.id}" }) { e ->
            val nm = nameMap[e.productId]?.let { it.nameTa.ifBlank { it.nameEn } } ?: "Item #${e.productId}"
            Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text("$nm [${e.entryType}]", fontWeight = FontWeight.SemiBold); Text("${fmt.format(Date(e.createdAt))} ${e.note}", style = MaterialTheme.typography.bodySmall) }; Text("${if (e.deltaMilli >= 0) "+" else ""}${String.format(Locale.US, "%.2f", e.deltaMilli / 1000.0)}", fontWeight = FontWeight.Bold) } }
        }
    }
}

@Composable
private fun UserwiseCashierPane(
    orders: List<SellerOrderEntity>, activeCashier: String, roster: List<Pair<String, String>>,
    onSwitchCashier: (String) -> Unit, onAddCashier: (String, String) -> Unit, onRemoveCashier: (String) -> Unit, fmtRs: (Long) -> String
) {
    var showAdd by remember { mutableStateOf(false) }; var newName by remember { mutableStateOf("") }; var newPin by remember { mutableStateOf("") }
    var pinFor by remember { mutableStateOf<Pair<String, String>?>(null) }; var enteredPin by remember { mutableStateOf("") }
    val stats = remember(orders, roster) {
        val rx = Regex("\\[Staff:\\s*([^\\]]+)\\]")
        val grp = orders.groupBy { rx.find(it.utrNote)?.groupValues?.getOrNull(1)?.trim()?.ifBlank { "Owner" } ?: "Owner" }
        (roster.map { it.first } + grp.keys).distinct().map { nm ->
            val l = grp[nm].orEmpty(); val ok = l.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }
            QuadStats(nm, ok.size, ok.sumOf { it.totalPaise }, ok.sumOf { it.cashPaise }, ok.sumOf { it.upiPaise }, l.size - ok.size)
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Active Cashier: $activeCashier", fontWeight = FontWeight.Bold)
                        OutlinedButton({ newName = ""; newPin = ""; showAdd = true }) { Text("+ Add Staff") }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        roster.forEach { (nm, pin) ->
                            FilterChip(activeCashier.equals(nm, true), {
                                if (pin.isBlank() || activeCashier.equals(nm, true)) onSwitchCashier(nm) else { enteredPin = ""; pinFor = nm to pin }
                            }, { Text(if (pin.isNotBlank()) "$nm 🔒" else nm) })
                        }
                    }
                }
            }
        }
        items(stats, key = { it.name }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text("${s.name} (${s.billCount} bills)", fontWeight = FontWeight.Bold); Text(fmtRs(s.totalPaise), fontWeight = FontWeight.Bold) }
                    Text("Cash: ${fmtRs(s.cashPaise)} • UPI: ${fmtRs(s.upiPaise)} • Voids: ${s.voidCount}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (showAdd) AlertDialog({ showAdd = false }, title = { Text("Add Cashier / Staff") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newName, { newName = it }, singleLine = true, label = { Text("Staff Name") })
            OutlinedTextField(newPin, { newPin = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text("Optional 4-Digit PIN") })
        }
    }, confirmButton = { Button({ if (newName.isNotBlank()) { onAddCashier(newName, newPin); onSwitchCashier(newName) }; showAdd = false }) { Text("Save") } }, dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } })
    pinFor?.let { (nm, exp) -> AlertDialog({ pinFor = null }, title = { Text("Enter PIN for $nm") }, text = {
        OutlinedTextField(enteredPin, { enteredPin = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text("4-Digit PIN") })
    }, confirmButton = { Button({ if (enteredPin == exp) { onSwitchCashier(nm); pinFor = null } }) { Text("Switch") } }, dismissButton = { TextButton({ pinFor = null }) { Text("Cancel") } }) }
}

private data class QuadStats(val name: String, val billCount: Int, val totalPaise: Long, val cashPaise: Long, val upiPaise: Long, val voidCount: Int)
