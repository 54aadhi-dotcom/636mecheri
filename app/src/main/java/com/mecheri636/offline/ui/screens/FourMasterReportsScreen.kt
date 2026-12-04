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
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.ProfitRange
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.ui.catalog.TierCanvasBadge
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
    onReturnSingleItem: (Long, Long, Int, Long, Long) -> Unit, privacyVeilOn: Boolean = false,
    selectedDayMs: Long? = null, onSelectDayMs: (Long?) -> Unit = {}, istDayTick: String = ""
) {
    val L = PanIndiaStrings.current()
    var subTab by remember { mutableIntStateOf(0) }
    var selDay by remember { mutableStateOf("ALL") }
    var showDateDrawer by remember { mutableStateOf(false) }
    var showCal by remember { mutableStateOf(false) }
    val dayFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") } }
    val todayStr = remember(istDayTick) { dayFmt.format(Date()) }
    val yestStr = remember(istDayTick) { dayFmt.format(Date(System.currentTimeMillis() - 86_400_000L)) }
    LaunchedEffect(selectedDayMs) { selDay = selectedDayMs?.let { dayFmt.format(Date(it)) } ?: "ALL" }
    fun applyDayChoice(d: String) {
        selDay = d
        if (d == "ALL") onSelectDayMs(null)
        else runCatching { dayFmt.parse(d)?.time }.getOrNull()?.let { onSelectDayMs(it) }
    }
    val dayChoices = remember(recentOrders, stockLedger, selDay, todayStr, yestStr) {
        (listOf("ALL", todayStr, yestStr) + recentOrders.map { dayFmt.format(Date(it.createdAt)) } + stockLedger.map { dayFmt.format(Date(it.createdAt)) } + listOf(selDay)).distinct().take(16)
    }
    val dayOrders = remember(recentOrders, selDay, selectedDayMs) { if (selDay == "ALL" || selectedDayMs != null) recentOrders else recentOrders.filter { dayFmt.format(Date(it.createdAt)) == selDay } }
    val dayLedger = remember(stockLedger, selDay, selectedDayMs) { if (selDay == "ALL" || selectedDayMs != null) stockLedger else stockLedger.filter { dayFmt.format(Date(it.createdAt)) == selDay } }
    val fmtRs: (Long) -> String = { p -> if (privacyVeilOn) "₹****" else CatalogFilterEngine.formatRs(p) }
    val dateLabel = when (selDay) { "ALL" -> profitRange.name.replace("_", " "); todayStr -> "Today"; yestStr -> "Yesterday"; else -> selDay }

    Column(Modifier.fillMaxSize()) {
        // Row 1: 4 evenly fitted icon tabs (zero edge clipping)
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("📦 ${L.itemTab}", "🧾 ${L.billTab}", "📊 ${L.stockTab}", "👤 ${L.staffTab}").forEachIndexed { idx, lbl ->
                FilterChip(subTab == idx, { subTab = idx }, { Text(lbl, fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
            }
        }
        // Row 2: 1 unified ← 📆 → Date bar (no duplicate date rows)
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            FilledTonalButton({
                val i = dayChoices.indexOf(selDay).coerceAtLeast(0)
                applyDayChoice(dayChoices[(i + 1) % dayChoices.size])
            }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(32.dp)) { Text("←", fontWeight = FontWeight.Bold) }
            AssistChip({ showDateDrawer = !showDateDrawer }, label = { Text("📆 $dateLabel ${if (showDateDrawer) "▴" else "▾"}", fontSize = 11.sp) })
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalButton({ showCal = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("📅", fontSize = 12.sp) }
                FilledTonalButton({
                    val i = dayChoices.indexOf(selDay).coerceAtLeast(0)
                    applyDayChoice(dayChoices[(i - 1 + dayChoices.size) % dayChoices.size])
                }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(32.dp)) { Text("→", fontWeight = FontWeight.Bold) }
            }
        }
        if (showDateDrawer) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProfitRange.values().forEach { r ->
                    FilterChip(selDay == "ALL" && profitRange == r, { selDay = "ALL"; onSelectDayMs(null); onSelectProfitRange(r); showDateDrawer = false }, { Text(r.name.replace("_", " "), fontSize = 11.sp) })
                }
                dayChoices.filter { it != "ALL" }.take(6).forEach { d ->
                    FilterChip(selDay == d, { applyDayChoice(d); showDateDrawer = false }, { Text(if (d == todayStr) "Today" else if (d == yestStr) "Yest" else d, fontSize = 11.sp) })
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (subTab) {
                0 -> ItemwiseReportPane(itemwiseRows, enabledItems, fmtRs)
                1 -> BillwiseRegisterPane(dayOrders, onLoadOrderItems, onReturnSingleItem, fmtRs)
                2 -> DaywiseStockPane(enabledItems, dayLedger, fmtRs)
                else -> UserwiseCashierPane(dayOrders, activeCashier, cashierRoster, onSwitchCashier, onAddCashier, onRemoveCashier, fmtRs)
            }
        }
    }
    if (showCal) {
        val dp = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(onDismissRequest = { showCal = false }, confirmButton = { TextButton({ dp.selectedDateMillis?.let { ms -> selDay = dayFmt.format(Date(ms)); onSelectDayMs(ms) }; showCal = false }) { Text("✅") } }, dismissButton = { TextButton({ showCal = false }) { Text("✕") } }) { DatePicker(state = dp) }
    }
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
                OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, label = { Text("Search / பொருள்") })
                FilterChip(sortByProfit, { sortByProfit = !sortByProfit }, { Text(if (sortByProfit) "📈 Profit" else "💰 Sales", fontSize = 11.sp) })
            }
        }
        if (filtered.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text("No item sales in this range.", Modifier.padding(14.dp)) } }
        items(filtered, key = { it.productId }) { r ->
            val qtyStr = if (r.unit == "kg") String.format(Locale.US, "%.2f kg", r.netQtyMilli / 1000.0) else "${r.netQtyMilli / 1000L} ${r.unit}"
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(PanIndiaProduceNames.displayName(r.productId, r.nameEn, r.itemName), fontWeight = FontWeight.Bold); Text("$qtyStr • ${r.billCount} bills", style = MaterialTheme.typography.bodySmall) }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(fmtRs(r.grossSalesPaise), fontWeight = FontWeight.Bold)
                        Text("Profit: ${fmtRs(r.netProfitPaise)}", style = MaterialTheme.typography.labelSmall, color = if (r.netProfitPaise >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (deadStock.isNotEmpty()) {
            item { Text("Zero-Sale Stock (${deadStock.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
            items(deadStock.take(25), key = { "dead_${it.productId}" }) { d ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween) { Text(PanIndiaProduceNames.displayName(d.productId, d.nameEn, d.nameTa)); Text(CatalogFilterEngine.formatQty(d.stockQtyMilli, d.unit), style = MaterialTheme.typography.bodySmall) } }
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
        item { OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Bill # / Customer / Staff") }) }
        item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("ALL", "CASH", "UPI", "UDHAAR", "SPLIT", "VOIDED").forEach { m -> FilterChip(modeFilter == m, { modeFilter = m }, { Text(m, fontSize = 11.sp) }) } } }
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
                        Text(if (isVoid) "VOID" else fmtRs(o.totalPaise), fontWeight = FontWeight.Bold, color = if (isVoid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        if (!isVoid) TextButton({ inspectOrder = o }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) { Text("↩ Return", fontSize = 11.sp) }
                    }
                }
            }
        }
    }
    inspectOrder?.let { ord ->
        AlertDialog({ inspectOrder = null }, title = { Text("${ord.receiptCode} • Items") }, text = {
            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(inspectLines, key = { it.id }) { line ->
                    val remQty = (line.qtyMilli - line.returnedQtyMilli).coerceAtLeast(0L)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(line.productNameSnapshot.ifBlank { "Item #${line.productId}" }, fontWeight = FontWeight.SemiBold); Text("${remQty / 1000.0} • ${fmtRs(line.lineTotalPaise)}", style = MaterialTheme.typography.bodySmall) }
                        if (remQty > 0L) OutlinedButton({ onReturnSingleItem(ord.orderId, line.id, line.productId, remQty, if (line.qtyMilli > 0L) (line.lineTotalPaise * remQty) / line.qtyMilli else line.lineTotalPaise); inspectOrder = null }) { Text("↩") }
                    }
                }
            }
        }, confirmButton = { TextButton({ inspectOrder = null }) { Text("✕") } })
    }
}

@Composable
private fun DaywiseStockPane(enabledItems: List<CatalogDisplayItem>, ledger: List<SellerStockLedgerEntity>, fmtRs: (Long) -> String) {
    val nameMap = remember(enabledItems) { enabledItems.associateBy { it.productId } }
    val totalVal = remember(enabledItems) { enabledItems.sumOf { (it.stockQtyMilli * it.costPricePaise) / 1000L } }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("Stock Value: ${fmtRs(totalVal)}", fontWeight = FontWeight.Bold); Text("Moves: ${ledger.size} (In: ${ledger.count { it.entryType == "INWARD" }} • Waste: ${ledger.count { it.entryType == "WASTE" }})", style = MaterialTheme.typography.bodySmall) } } }
        items(enabledItems.filter { it.stockQtyMilli > 0L || it.stockStatus == 0 }, key = { "stk_${it.productId}" }) { item ->
            val pt = remember(item.varietyTag, item.stockQtyMilli) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(CatalogFilterEngine.formatQty(item.stockQtyMilli, item.unit), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                            val s = EmojiVisualCodec.tierStockMilli(pt, tu.key, item.stockQtyMilli)
                            if (s > 0L || (tu.key == "A" && !pt.hasTrackedTierStock)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    TierCanvasBadge(tu.key, sizeDp = 16.dp)
                                    Text(CatalogFilterEngine.formatQty(s, item.unit), fontSize = 11.sp)
                                }
                            }
                        }
                        if (item.costPricePaise > 0L) Text("• 🚜${fmtRs(item.costPricePaise)}/${item.unit}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        items(ledger.take(60), key = { "ldg_${it.id}" }) { e ->
            val nm = nameMap[e.productId]?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "Item #${e.productId}"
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
                        Text("👤 $activeCashier", fontWeight = FontWeight.Bold)
                        OutlinedButton({ newName = ""; newPin = ""; showAdd = true }) { Text("+ Staff", fontSize = 11.sp) }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        roster.forEach { (nm, pin) ->
                            FilterChip(activeCashier.equals(nm, true), {
                                if (pin.isBlank() || activeCashier.equals(nm, true)) onSwitchCashier(nm) else { enteredPin = ""; pinFor = nm to pin }
                            }, { Text(if (pin.isNotBlank()) "$nm 🔒" else nm, fontSize = 11.sp) })
                            if (!nm.equals("Owner", true) && !activeCashier.equals(nm, true)) {
                                IconButton({ onRemoveCashier(nm) }, Modifier.size(28.dp)) { Text("✕", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
        items(stats, key = { it.name }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text("${s.name} (${s.billCount})", fontWeight = FontWeight.Bold); Text(fmtRs(s.totalPaise), fontWeight = FontWeight.Bold) }
                    Text("Cash: ${fmtRs(s.cashPaise)} • UPI: ${fmtRs(s.upiPaise)} • Void: ${s.voidCount}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (showAdd) AlertDialog({ showAdd = false }, title = { Text("+ Staff") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newName, { newName = it }, singleLine = true, label = { Text("Staff Name") })
            OutlinedTextField(newPin, { newPin = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text("4-Digit PIN (Optional)") })
        }
    }, confirmButton = { Button({ if (newName.isNotBlank()) { onAddCashier(newName, newPin); onSwitchCashier(newName) }; showAdd = false }) { Text("✅") } }, dismissButton = { TextButton({ showAdd = false }) { Text("✕") } })
    pinFor?.let { (nm, exp) -> AlertDialog({ pinFor = null }, title = { Text("PIN: $nm") }, text = {
        OutlinedTextField(enteredPin, { enteredPin = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text("4-Digit PIN") })
    }, confirmButton = { Button({ if (enteredPin == exp) { onSwitchCashier(nm); pinFor = null } }) { Text("✅") } }, dismissButton = { TextButton({ pinFor = null }) { Text("✕") } }) }
}

private data class QuadStats(val name: String, val billCount: Int, val totalPaise: Long, val cashPaise: Long, val upiPaise: Long, val voidCount: Int)
