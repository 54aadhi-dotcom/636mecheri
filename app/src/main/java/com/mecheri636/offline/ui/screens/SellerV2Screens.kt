package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.ui.catalog.*
import java.text.SimpleDateFormat
import java.util.*
@Composable fun SellerOpsHubScreen(
    profit: DailyProfitReport, enabledItems: List<CatalogDisplayItem>, udhaarList: List<CustomerUdhaarEntity>,
    zReports: List<CashZReportEntity>, auditLogs: List<AuditLogEntity>, onAddExpense: (String, Double, String, Boolean) -> Unit,
    onAddWaste: (Int, Double, Double, String) -> Unit, onAddStockInward: (Int, Double, Double, String) -> Unit,
    onUpsertUdhaar: (String, String, Double, String, CustomerUdhaarEntity?) -> Unit, onAddZReport: (Double, Double, String) -> Unit,
    onSaveDraft: (String, String) -> Unit, onLoadDraft: (String, (String?) -> Unit) -> Unit, onClearDraft: (String) -> Unit,
    isTamilMode: Boolean = true, volumeKeyStepEnabled: Boolean = false, onToggleVolumeKeyStep: ((Boolean) -> Unit)? = null,
    volumeStepEvent: Pair<Int, Int> = 0 to 0, recentExpenses: List<SellerExpenseEntity> = emptyList(),
    recentWaste: List<SellerWasteEntity> = emptyList(), recentStockLedger: List<SellerStockLedgerEntity> = emptyList(),
    sellerScores: Map<Int, Int> = emptyMap(), onEditExpense: (Long, String, Double, String) -> Unit = { _, _, _, _ -> },
    onDeleteExpense: (Long) -> Unit = {}, onEditWaste: (Long, Double, Double, String) -> Unit = { _, _, _, _ -> },
    onDeleteWaste: (Long) -> Unit = {}, onEditStockInward: (Long, Double, Double, String) -> Unit = { _, _, _, _ -> },
    onDeleteStockInward: (Long) -> Unit = {}, onEditUdhaar: (Long, String, String, Double, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteUdhaar: (Long) -> Unit = {}, onEditZReport: (Long, Double, String) -> Unit = { _, _, _ -> }, onDeleteZReport: (Long) -> Unit = {}, udhaarLedgerEnabled: Boolean = true,
    profitRange: ProfitRange = ProfitRange.TODAY, onSelectProfitRange: (ProfitRange) -> Unit = {}, xReport: MidShiftXReport = MidShiftXReport()
) {
    var sub by remember { mutableStateOf(0) }
    val hasUnpaidUdhaar = remember(udhaarList) { udhaarList.any { it.balancePaise > 0L } }
    val showUdhaarTab = udhaarLedgerEnabled || hasUnpaidUdhaar
    val udhaarRepayOnly = !udhaarLedgerEnabled && hasUnpaidUdhaar
    LaunchedEffect(showUdhaarTab) { if (!showUdhaarTab && sub == 1) sub = 0 }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(sub == 0, { sub = 0 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Profit", "Profit")) })
            if (showUdhaarTab) FilterChip(sub == 1, { sub = 1 }, { Text(if (udhaarRepayOnly) "Udhaar Repay" else "Udhaar (${udhaarList.size})") })
            FilterChip(sub == 2, { sub = 2 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Z-Report", "Z-Report")) })
            FilterChip(sub == 3, { sub = 3 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Audit", "Audit")) })
        }
        when (sub) {
            0 -> Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProfitRange.values().forEach { r -> FilterChip(profitRange == r, { onSelectProfitRange(r) }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(r.labelEn, r.labelTa), fontSize = 11.sp) }) }
                }
                MidShiftXReportCard(xReport)
                Box(Modifier.weight(1f)) { SellerBusinessOpsScreen(profit, enabledItems, onAddExpense, onAddWaste, onAddStockInward, recentExpenses, recentWaste, recentStockLedger, sellerScores, isTamilMode, onEditExpense, onDeleteExpense, onEditWaste, onDeleteWaste, onEditStockInward, onDeleteStockInward) }
            }
            1 -> SellerUdhaarPanel(udhaarList, onUpsertUdhaar, onEditUdhaar, onDeleteUdhaar, onSaveDraft, onLoadDraft, onClearDraft, isTamilMode, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, udhaarRepayOnly)
            2 -> SellerCashZReportPanel(zReports, onAddZReport, onEditZReport, onDeleteZReport, onSaveDraft, onLoadDraft, onClearDraft, xReport)
            else -> SellerAuditLogPanel(auditLogs)
        }
    }
}
@Composable private fun SellerUdhaarPanel(list: List<CustomerUdhaarEntity>, onUpsert: (String, String, Double, String, CustomerUdhaarEntity?) -> Unit, onEdit: (Long, String, String, Double, String) -> Unit, onDelete: (Long) -> Unit, onSaveDraft: (String, String) -> Unit, onLoadDraft: (String, (String?) -> Unit) -> Unit, onClearDraft: (String) -> Unit, isTamilMode: Boolean, volumeKeyStepEnabled: Boolean, onToggleVolumeKeyStep: ((Boolean) -> Unit)?, volumeStepEvent: Pair<Int, Int>, repaymentOnly: Boolean = false) {
    var alias by remember { mutableStateOf("") }; var area by remember { mutableStateOf("") }; var amt by remember { mutableStateOf("") }; var risk by remember { mutableStateOf("NORMAL") }
    var sel by remember { mutableStateOf<CustomerUdhaarEntity?>(null) }; var editCust by remember { mutableStateOf<CustomerUdhaarEntity?>(null) }
    var formOpen by remember { mutableStateOf(false) }; var listOpen by remember { mutableStateOf(false) }
    var useWheel by remember { mutableStateOf(false) }; var uSearch by remember { mutableStateOf("") }; var uLetter by remember { mutableStateOf<String?>(null) }
    var wheelFiltered by remember { mutableStateOf<List<CustomerUdhaarEntity>?>(null) }
    val letters = remember(list) { AZIndexHelper.letterCounts(list, { it.alias }) }
    val visibleList = remember(list, useWheel, wheelFiltered, uSearch, uLetter) {
        if (list.isEmpty()) emptyList()
        else if (useWheel) (wheelFiltered ?: list)
        else AZIndexHelper.filterAndSortAZ(list, uLetter, uSearch, { it.alias }, { it.areaNote }, { it.riskTag })
    }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal); val totalDue = list.sumOf { it.balancePaise }; val sep = "\u007C"
    val forceListOpen = uSearch.isNotBlank() || uLetter != null
    LaunchedEffect(uSearch, uLetter) { if (forceListOpen) listOpen = true }
    LaunchedEffect(Unit) { onLoadDraft("draft_udhaar") { raw -> val p = raw?.split(sep, limit = 4); if (p != null && p.size == 4) { alias = p[0]; area = p[1]; amt = p[2]; risk = p[3].ifBlank { "NORMAL" } } } }
    LaunchedEffect(alias, area, amt, risk) { if (alias.isNotBlank() || amt.isNotBlank()) onSaveDraft("draft_udhaar", listOf(alias.replace(sep, " "), area.replace(sep, " "), amt, risk).joinToString(sep)) }
    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("📒 Udhaar (${list.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Total Due: ${CatalogFilterEngine.formatRs(totalDue)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("A • Add / Repay Udhaar", "A • Add / Repay Udhaar"), if (sel != null) sel!!.alias else "Form", "", formOpen, { formOpen = !formOpen })
            if (formOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (repaymentOnly) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Udhaar OFF — Repayment-Only Mode (unpaid balances exist)", "Udhaar OFF — Repayment-Only Mode (unpaid balances exist)"), fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    if (sel != null) Text("Selected: ${sel!!.alias} (Bal ${CatalogFilterEngine.formatRs(sel!!.balancePaise)})", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(alias, { alias = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Customer Name", "வாடிக்கையாளர் பெயர்")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(area, { area = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Street / Area Note", "Street / Area Note")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(amt, { amt = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Amount ₹", "Amount ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("NORMAL", "WATCH", "HIGH_RISK").forEach { r -> FilterChip(risk == r, { risk = r }, { Text(r, fontSize = 11.sp) }) } }
                    val go: (Double) -> Unit = { m -> if (alias.isNotBlank()) { onUpsert(alias, area, (amt.toDoubleOrNull() ?: 0.0) * m, risk, sel); amt = ""; sel = null; onClearDraft("draft_udhaar") } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!repaymentOnly) Button({ go(1.0) }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+ Due", "+ Due")) }
                        OutlinedButton({ go(-1.0) }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("− Repay", "− Repay")) }
                        TextButton({ alias = ""; area = ""; amt = ""; risk = "NORMAL"; sel = null; onClearDraft("draft_udhaar") }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Clear", "Clear")) }
                    }
                }
            }
        }
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("C • Customers (A–Z)", "C • Customers (A–Z)"), "${visibleList.size}", CatalogFilterEngine.formatRs(totalDue), listOpen, { listOpen = !listOpen })
        }
        if (listOpen) {
            if (list.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.End) {
                        FilterChip(useWheel, { useWheel = !useWheel }, { val azRng = com.mecheri636.offline.ui.catalog.MozhiMuthalEngine.scriptRangeLabel(com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code); Text(if (useWheel) com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Wheel", "சக்கரம்") else azRng, fontSize = 10.sp) })
                    }
                    if (useWheel) {
                        MozhiMuthalWheelPanel(items = list, isTamilMode = isTamilMode, showShapeToggle = false, volumeKeyStepEnabled = volumeKeyStepEnabled, onToggleVolumeKeyStep = onToggleVolumeKeyStep, volumeStepEvent = volumeStepEvent, tamilLabel = { it.alias }, englishLabel = { it.alias }, categoryCode = { it.riskTag }, onFilteredChange = { wheelFiltered = it })
                    } else {
                        CompactSearchAndAZBar(uSearch, { uSearch = it }, letters, uLetter, { uLetter = it }, "🔍 Search Customer A–Z")
                    }
                }
            }
            items(visibleList, key = { it.customerId }) { c ->
                Card(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { editCust = c }).clickable { sel = c; alias = c.alias; area = c.areaNote; risk = c.riskTag; formOpen = true }) {
                    Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${c.alias} [${c.riskTag}]", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (c.areaNote.isNotBlank()) Text(c.areaNote, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                        }
                        Text(CatalogFilterEngine.formatRs(c.balancePaise), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (c.balancePaise > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        TextButton({ editCust = c }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("✎") }
                        TextButton({ onDelete(c.customerId) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    editCust?.let { c -> EditUdhaarDialog(c, { al, ar, b, rk -> onEdit(c.customerId, al, ar, b, rk) }, { onDelete(c.customerId) }) { editCust = null } }
}
@Composable private fun SellerCashZReportPanel(reports: List<CashZReportEntity>, onSave: (Double, Double, String) -> Unit, onEdit: (Long, Double, String) -> Unit, onDelete: (Long) -> Unit, onSaveDraft: (String, String) -> Unit, onLoadDraft: (String, (String?) -> Unit) -> Unit, onClearDraft: (String) -> Unit, xReport: MidShiftXReport = MidShiftXReport()) {
    var openS by remember { mutableStateOf("") }; var cntS by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }; var editZ by remember { mutableStateOf<CashZReportEntity?>(null) }
    var newOpen by remember { mutableStateOf(false) }; var histOpen by remember { mutableStateOf(false) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal); val sep = "\u007C"
    LaunchedEffect(Unit) { onLoadDraft("draft_z") { r -> val p = r?.split(sep, limit = 3); if (p != null && p.size == 3) { openS = p[0]; cntS = p[1]; note = p[2] } } }
    LaunchedEffect(openS, cntS, note) { if (openS.isNotBlank() || cntS.isNotBlank()) onSaveDraft("draft_z", listOf(openS, cntS, note.replace(sep, " ")).joinToString(sep)) }
    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item { MidShiftXReportCard(xReport) }
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("N • New Cash Z-Report", "N • New Cash Z-Report"), "Entry", "", newOpen, { newOpen = !newOpen })
            if (newOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(openS, { openS = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Opening Float ₹", "Opening Float ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cntS, { cntS = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Counted Cash ₹", "Counted Cash ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(note, { note = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Note", "குறிப்பு")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button({ onSave(openS.toDoubleOrNull() ?: 0.0, cntS.toDoubleOrNull() ?: 0.0, note); cntS = ""; note = ""; onClearDraft("draft_z"); newOpen = false }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save Cash Z-Report", "பண Z-அறிக்கை சேமி")) }
                }
            }
        }
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Z • Saved Z-Reports", "Z • Saved Z-Reports"), "${reports.size}", "", histOpen, { histOpen = !histOpen })
        }
        if (histOpen) items(reports, key = { it.id }) { z ->
            val f = CatalogFilterEngine::formatRs; val col = if (z.variancePaise < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Card(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { editZ = z })) {
                Column(Modifier.padding(9.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("${z.dayKey} • Diff ${f(z.variancePaise)}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = col, modifier = Modifier.weight(1f))
                        TextButton({ editZ = z }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("✎") }
                        TextButton({ onDelete(z.id) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(26.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) }
                    }
                    Text("O:${f(z.openingFloatPaise)} E:${f(z.expectedCashPaise)} C:${f(z.countedCashPaise)}", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                    if (z.note.isNotBlank()) Text(z.note, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                }
            }
        }
    }
    editZ?.let { z -> EditZReportDialog(z, { c, n -> onEdit(z.id, c, n) }, { onDelete(z.id) }) { editZ = null } }
}
@Composable
private fun SellerAuditLogPanel(logs: List<AuditLogEntity>) {
    var q by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var openType by remember { mutableStateOf<String?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
    val letters = remember(logs) { AZIndexHelper.letterCounts(logs, { it.actionType }) }
    val vis = remember(logs, q, selLetter) {
        AZIndexHelper.filterAndSortAZ(logs, selLetter, q, { it.actionType }, { it.refId }, { it.summary })
            .sortedByDescending { it.createdAt }
    }
    val grouped = remember(vis) { vis.groupBy { it.actionType }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    val forceOpen = q.isNotBlank() || selLetter != null
    var auditOverride by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    LaunchedEffect(q, selLetter) { auditOverride = emptyMap() }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { CompactSearchAndAZBar(q, { q = it }, letters, selLetter, { selLetter = it }, "🔍 Search Audit A–Z (${vis.size})") }
        if (grouped.isEmpty()) item { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No audit entries match.", "No audit entries match."), fontSize = 12.sp, modifier = Modifier.padding(8.dp)) }
        grouped.forEach { (actionType, list) ->
            val isOpen = auditOverride[actionType] ?: (forceOpen || openType == actionType)
            item(key = "ah_$actionType") {
                CompactSubfolderHeader(actionType, "${list.size}", "", isOpen, { if (forceOpen) auditOverride = auditOverride + (actionType to !isOpen) else openType = if (openType == actionType) null else actionType })
            }
            if (isOpen) items(list, key = { it.id }) { a ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(9.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("${a.actionType} • ${a.refId}", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fmt.format(Date(a.createdAt)), style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${a.summary}${if (a.deltaPaise != 0L) " (${CatalogFilterEngine.formatRs(a.deltaPaise)})" else ""}", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable private fun MidShiftXReportCard(x: MidShiftXReport) {
    val f = CatalogFilterEngine::formatRs
    Card(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("Mid-Shift X-Report (${x.istDayKey.ifBlank { "IST" }})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Bills: ${x.activeOrderCount} (Void ${x.voidedOrderCount})", fontSize = 11.sp)
            }
            Text("Drawer Expected: ${f(x.expectedDrawerCashPaise)} • Cash ${f(x.cashSalesPaise)} • UPI ${f(x.upiSalesPaise)}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Open Float: ${f(x.openingFloatPaise)} • Cash Exp: ${f(x.cashExpensesPaise)}", fontSize = 10.sp)
        }
    }
}
