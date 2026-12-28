package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.domain.BataConfig
import com.mecheri636.offline.domain.ProfitRange
import com.mecheri636.offline.domain.StaffBataAndRadarEngine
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
    selectedDayMs: Long? = null, onSelectDayMs: (Long?) -> Unit = {}, istDayTick: String = "",
    staffOrderLines: List<StaffOrderItemJoinedRow> = emptyList(),
    auditLogs: List<AuditLogEntity> = emptyList(),
    bataConfig: BataConfig = BataConfig(),
    onUpdateBataConfig: ((BataConfig) -> BataConfig) -> Unit = {},
    onSwitchCashierWithPin: (String, String) -> Pair<Boolean, String> = { n, _ -> onSwitchCashier(n); true to "OK" },
    onSetupOwner: (String, String, String) -> Pair<Boolean, String> = { _, _, _ -> false to "Not wired" },
    onAddStaffWithOwnerPin: (String, String, String) -> Pair<Boolean, String> = { _, n, p -> onAddCashier(n, p); true to "Added" },
    onEditStaffWithOwnerPin: (String, String, String, String) -> Pair<Boolean, String> = { _, _, _, _ -> false to "Not wired" },
    onRemoveStaffWithOwnerPin: (String, String) -> Pair<Boolean, String> = { _, n -> onRemoveCashier(n); true to "Removed" },
    onChangeOwnPin: (String, String, String) -> Pair<Boolean, String> = { _, _, _ -> false to "Not wired" },
    onBuildStaffBataCsv: (String?, String) -> ByteArray = { _, _ -> ByteArray(0) },
    onBuildStaffBataPdf: (String?, String) -> ByteArray = { _, _ -> ByteArray(0) },
    ownerPinRequired: Boolean = false,
    onVerifyOwnerPin: ((String, String) -> Pair<Boolean, String>)? = null,
    bi30dOrders: List<SellerOrderEntity> = emptyList(),
    bi30dLines: List<StaffOrderItemJoinedRow> = emptyList(),
    bi30dExpenses: List<SellerExpenseEntity> = emptyList(),
    bi30dWaste: List<SellerWasteEntity> = emptyList(),
    bi30dInwards: List<SellerStockLedgerEntity> = emptyList(),
    reportExpensesPaise: Long = 0L,
    reportWastePaise: Long = 0L,
    customers: List<CustomerUdhaarEntity> = emptyList(),
    onExportFilteredCsv: ((List<SellerOrderEntity>) -> ByteArray)? = null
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
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("📦 ${L.itemTab}", "🧾 ${L.billTab}", "📊 ${L.stockTab}", "👤 ${L.staffTab}", "📈 BI").forEachIndexed { idx, lbl ->
                FilterChip(subTab == idx, { subTab = idx }, { Text(lbl, fontSize = 11.sp, maxLines = 1, softWrap = false) }, modifier = Modifier.defaultMinSize(minHeight = 34.dp))
            }
        }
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
                1 -> BillwiseRegisterPane(dayOrders, onLoadOrderItems, onReturnSingleItem, fmtRs, cashierRoster.firstOrNull()?.first ?: "Owner", ownerPinRequired, onVerifyOwnerPin)
                2 -> DaywiseStockPane(enabledItems, dayLedger, fmtRs)
                3 -> StaffSecurityAndBataHubPane(
                    orders = dayOrders, staffOrderLines = staffOrderLines, auditLogs = auditLogs,
                    enabledItems = enabledItems, activeCashier = activeCashier, roster = cashierRoster,
                    bataConfig = bataConfig, dateRangeLabel = dateLabel,
                    onUpdateBataConfig = onUpdateBataConfig, onSwitchCashierWithPin = onSwitchCashierWithPin,
                    onSetupOwner = onSetupOwner, onAddStaffWithOwnerPin = onAddStaffWithOwnerPin,
                    onEditStaffWithOwnerPin = onEditStaffWithOwnerPin, onRemoveStaffWithOwnerPin = onRemoveStaffWithOwnerPin,
                    onChangeOwnPin = onChangeOwnPin, onBuildStaffBataCsv = onBuildStaffBataCsv,
                    onBuildStaffBataPdf = onBuildStaffBataPdf, fmtRs = fmtRs
                )
                else -> InsightsBiCanvasPane(
                    periodOrders = dayOrders,
                    periodLines = staffOrderLines,
                    periodAuditLogs = auditLogs,
                    periodExpensesPaise = reportExpensesPaise,
                    periodWastePaise = reportWastePaise,
                    orders30d = bi30dOrders.ifEmpty { dayOrders },
                    lines30d = bi30dLines.ifEmpty { staffOrderLines },
                    expenses30d = bi30dExpenses,
                    waste30d = bi30dWaste,
                    inwards30d = bi30dInwards,
                    enabledItems = enabledItems,
                    customers = customers,
                    roster = cashierRoster,
                    bataConfig = bataConfig,
                    onUpdateBataConfig = onUpdateBataConfig,
                    onExportFilteredCsv = onExportFilteredCsv,
                    fmtRs = fmtRs
                )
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
    var query by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var sortByProfit by remember { mutableStateOf(false) }
    var soldOpen by remember { mutableStateOf(false) }
    var deadOpen by remember { mutableStateOf(false) }

    val soldIds = remember(rows) { rows.map { it.productId }.toSet() }
    val deadStock = remember(enabledItems, soldIds) { enabledItems.filter { it.productId !in soldIds && it.stockQtyMilli > 0L } }
    val letters = remember(rows) { AZIndexHelper.letterCounts(rows, { it.itemName }, { it.nameEn }) }
    val filtered = remember(rows, query, selLetter, sortByProfit) {
        val base = AZIndexHelper.filterAndSortAZ(rows, selLetter, query, { it.itemName }, { it.nameEn })
        if (sortByProfit) base.sortedByDescending { it.netProfitPaise } else base
    }
    val filteredDead = remember(deadStock, query, selLetter) {
        AZIndexHelper.filterAndSortAZ(deadStock, selLetter, query, { it.nameEn }, { it.nameTa })
    }
    val totalGross = remember(rows) { rows.sumOf { it.grossSalesPaise } }
    val forceOpen = query.isNotBlank() || selLetter != null
    LaunchedEffect(query, selLetter) { if (forceOpen) { soldOpen = true; deadOpen = true } }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Sold: ${rows.size} • ${fmtRs(totalGross)}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                FilterChip(sortByProfit, { sortByProfit = !sortByProfit }, { val azRng = com.mecheri636.offline.ui.catalog.MozhiMuthalEngine.scriptRangeLabel(com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code); Text(if (sortByProfit) "📈 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Profit", "லாபம்") else azRng, fontSize = 10.sp) })
            }
        }
        item { CompactSearchAndAZBar(query, { query = it }, letters, selLetter, { selLetter = it }, "🔍 Search Item A-Z") }
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Sold Items (A-Z)", "Sold Items (A-Z)"), "${filtered.size}", fmtRs(filtered.sumOf { it.grossSalesPaise }), soldOpen, { soldOpen = !soldOpen })
        }
        if (soldOpen) {
            if (filtered.isEmpty()) item { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No sold items match.", "No sold items match."), fontSize = 12.sp, modifier = Modifier.padding(6.dp)) }
            items(filtered, key = { it.productId }) { r ->
                val qtyStr = if (r.unit == "kg") String.format(Locale.US, "%.2f kg", r.netQtyMilli / 1000.0) else "${r.netQtyMilli / 1000L} ${r.unit}"
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(PanIndiaProduceNames.displayName(r.productId, r.nameEn, r.itemName), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$qtyStr • ${r.billCount} bills", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(fmtRs(r.grossSalesPaise), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Profit: ${fmtRs(r.netProfitPaise)}", style = MaterialTheme.typography.labelSmall, color = if (r.netProfitPaise >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        if (deadStock.isNotEmpty()) {
            item {
                CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Zero-Sale Stock (A-Z)", "Zero-Sale Stock (A-Z)"), "${filteredDead.size}", "Idle", deadOpen, { deadOpen = !deadOpen })
            }
            if (deadOpen) {
                items(filteredDead, key = { "dead_${it.productId}" }) { d ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween) {
                            Text(PanIndiaProduceNames.displayName(d.productId, d.nameEn, d.nameTa), fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(CatalogFilterEngine.formatQty(d.stockQtyMilli, d.unit), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillwiseRegisterPane(
    orders: List<SellerOrderEntity>, onLoadOrderItems: suspend (Long) -> List<SellerOrderItemEntity>,
    onReturnSingleItem: (Long, Long, Int, Long, Long) -> Unit, fmtRs: (Long) -> String,
    ownerName: String,
    ownerPinRequired: Boolean = false,
    onVerifyOwnerPin: ((String, String) -> Pair<Boolean, String>)? = null
) {
    var modeFilter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var openStaffFolder by remember { mutableStateOf<String?>(null) }
    var inspectOrder by remember { mutableStateOf<SellerOrderEntity?>(null) }
    var pendingRetGate by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var inspectLines by remember { mutableStateOf<List<SellerOrderItemEntity>>(emptyList()) }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LaunchedEffect(inspectOrder) { inspectLines = inspectOrder?.let { onLoadOrderItems(it.orderId) } ?: emptyList() }

    val modeFiltered = remember(orders, modeFilter) {
        orders.filter { o ->
            when (modeFilter) {
                "ALL" -> true
                "VOIDED" -> o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"
                else -> o.paymentMode.equals(modeFilter, true) && o.orderStatus != "VOIDED"
            }
        }
    }
    val letters = remember(modeFiltered, ownerName) {
        AZIndexHelper.letterCounts(modeFiltered, { StaffBataAndRadarEngine.extractStaffName(it.utrNote, ownerName) }, { it.buyerAlias })
    }
    val filtered = remember(modeFiltered, selLetter, search, ownerName) {
        AZIndexHelper.filterAndSortAZ(
            modeFiltered, selLetter, search,
            { StaffBataAndRadarEngine.extractStaffName(it.utrNote, ownerName) },
            { it.buyerAlias },
            { "${it.receiptCode} ${it.utrNote} ${it.paymentMode}" }
        ).sortedByDescending { it.createdAt }
    }
    val groupedByStaff = remember(filtered, ownerName) {
        filtered.groupBy { StaffBataAndRadarEngine.extractStaffName(it.utrNote, ownerName) }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }
    val forceOpen = search.isNotBlank() || selLetter != null
    var staffFolderOverride by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    LaunchedEffect(search, selLetter) { staffFolderOverride = emptyMap() }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("ALL", "CASH", "UPI", "UDHAAR", "SPLIT", "VOIDED").forEach { m -> FilterChip(modeFilter == m, { modeFilter = m }, { Text(m, fontSize = 10.sp) }) }
            }
        }
        item { CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Bill # / Staff / Buyer") }
        if (groupedByStaff.isEmpty()) {
            item { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No bills match.", "No bills match."), fontSize = 12.sp, modifier = Modifier.padding(8.dp)) }
        }
        groupedByStaff.forEach { (staff, list) ->
            val isOpen = staffFolderOverride[staff] ?: (forceOpen || openStaffFolder == staff)
            val okTotal = list.filter { it.orderStatus != "VOIDED" && it.paymentStatus != "VOID" }.sumOf { it.totalPaise }
            item(key = "bh_$staff") {
                CompactSubfolderHeader("👤 $staff", "${list.size}", fmtRs(okTotal), isOpen, { if (forceOpen) staffFolderOverride = staffFolderOverride + (staff to !isOpen) else openStaffFolder = if (openStaffFolder == staff) null else staff })
            }
            if (isOpen) {
                items(list, key = { it.orderId }) { o ->
                    val isVoid = o.orderStatus == "VOIDED" || o.paymentStatus == "VOID"
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${o.receiptCode} • ${o.paymentMode} (${o.buyerAlias})", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${fmt.format(Date(o.createdAt))} • ${o.itemCount} items", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (isVoid) "VOID" else fmtRs(o.totalPaise), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isVoid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                                if (!isVoid) TextButton({ inspectOrder = o }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) { Text("↩", fontSize = 12.sp) }
                            }
                        }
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
                        if (remQty > 0L) OutlinedButton({ val doRet = { onReturnSingleItem(ord.orderId, line.id, line.productId, remQty, if (line.qtyMilli > 0L) (line.lineTotalPaise * remQty) / line.qtyMilli else line.lineTotalPaise); inspectOrder = null }; if (ownerPinRequired && onVerifyOwnerPin != null) pendingRetGate = "Return Item (${ord.receiptCode})" to doRet else doRet() }) { Text("↩") }
                    }
                }
            }
        }, confirmButton = { TextButton({ inspectOrder = null }) { Text("✕") } })
    }
    pendingRetGate?.let { (actTitle, actFn) -> if (onVerifyOwnerPin != null) OwnerPinOverrideDialog(actTitle, { p -> onVerifyOwnerPin(p, actTitle) }, { pendingRetGate = null; actFn() }, { pendingRetGate = null }) }
}

@Composable
private fun DaywiseStockPane(enabledItems: List<CatalogDisplayItem>, ledger: List<SellerStockLedgerEntity>, fmtRs: (Long) -> String) {
    val nameMap = remember(enabledItems) { enabledItems.associateBy { it.productId } }
    val totalVal = remember(enabledItems) { enabledItems.sumOf { (it.stockQtyMilli * it.costPricePaise) / 1000L } }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var liveOpen by remember { mutableStateOf(false) }
    var movesOpen by remember { mutableStateOf(false) }
    var openMovePid by remember { mutableStateOf<Int?>(null) }

    val activeStock = remember(enabledItems) { enabledItems.filter { it.stockQtyMilli > 0L || it.stockStatus == 0 } }
    val stockLetters = remember(activeStock) { AZIndexHelper.letterCounts(activeStock, { it.nameEn }, { it.nameTa }) }
    val filteredStock = remember(activeStock, selLetter, search) {
        AZIndexHelper.filterAndSortAZ(activeStock, selLetter, search, { it.nameEn }, { it.nameTa })
    }

    // Group repeated ledger lines by product A-Z (fixes long repeated [SALE] scroll)
    val groupedMoves = remember(ledger, nameMap, selLetter, search) {
        val byPid = ledger.groupBy { it.productId }.entries.map { (pid, list) ->
            val it = nameMap[pid]
            Triple(pid, it?.nameEn ?: "Item #$pid", list)
        }
        AZIndexHelper.filterAndSortAZ(
            byPid, selLetter, search,
            { it.second },
            { nameMap[it.first]?.nameTa ?: "" },
            { t -> t.third.joinToString(" ") { "${it.entryType} ${it.note}" } }
        )
    }
    val forceOpen = search.isNotBlank() || selLetter != null
    LaunchedEffect(search, selLetter) { if (forceOpen) { liveOpen = true; movesOpen = true } }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column {
                        Text("Stock Value: ${fmtRs(totalVal)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Moves: ${ledger.size} (In: ${ledger.count { it.entryType == "INWARD" }} • Waste: ${ledger.count { it.entryType == "WASTE" }})", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                    }
                    Text("${activeStock.size} items", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item { CompactSearchAndAZBar(search, { search = it }, stockLetters, selLetter, { selLetter = it }, "🔍 Search Stock A-Z") }

        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📦 Live Stock (A-Z)", "📦 Live Stock (A-Z)"), "${filteredStock.size}", fmtRs(totalVal), liveOpen, { liveOpen = !liveOpen })
        }
        if (liveOpen) {
            items(filteredStock, key = { "stk_${it.productId}" }) { item ->
                val pt = remember(item.varietyTag, item.stockQtyMilli) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(CatalogFilterEngine.formatQty(item.stockQtyMilli, item.unit), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                                val s = EmojiVisualCodec.tierStockMilli(pt, tu.key, item.stockQtyMilli)
                                if (s > 0L || (tu.key == "A" && !pt.hasTrackedTierStock)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        TierCanvasBadge(tu.key, sizeDp = 15.dp)
                                        Text(CatalogFilterEngine.formatQty(s, item.unit), fontSize = 10.sp)
                                    }
                                }
                            }
                            if (item.costPricePaise > 0L) Text("• 🚜${fmtRs(item.costPricePaise)}/${item.unit}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔄 Stock Moves by Product (A-Z)", "🔄 Stock Moves by Product (A-Z)"), "${groupedMoves.size} items", "${ledger.size} logs", movesOpen, { movesOpen = !movesOpen })
        }
        if (movesOpen) {
            items(groupedMoves, key = { "mv_${it.first}" }) { (pid, _, entries) ->
                val prod = nameMap[pid]
                val dispName = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "Item #$pid"
                val netDelta = entries.sumOf { it.deltaMilli }
                val unit = prod?.unit ?: "kg"
                val isExp = openMovePid == pid
                Card(Modifier.fillMaxWidth().clickable { openMovePid = if (isExp) null else pid }) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("${if (isExp) "▾" else "▸"} $dispName (${entries.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                "${if (netDelta >= 0) "+" else ""}${String.format(Locale.US, "%.2f", netDelta / 1000.0)} $unit",
                                fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                color = if (netDelta >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        if (isExp) {
                            HorizontalDivider(thickness = 0.5.dp)
                            entries.take(30).forEach { e ->
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text("[${e.entryType}] ${fmt.format(Date(e.createdAt))} ${e.note}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${if (e.deltaMilli >= 0) "+" else ""}${String.format(Locale.US, "%.2f", e.deltaMilli / 1000.0)}", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
