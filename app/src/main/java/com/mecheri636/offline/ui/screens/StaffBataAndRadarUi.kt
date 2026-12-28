package com.mecheri636.offline.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.security.AppLockManager
import com.mecheri636.offline.ui.catalog.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PosShiftSwitcherDialog(
    activeCashier: String,
    roster: List<Pair<String, String>>,
    onSwitchWithPin: (String, String) -> Pair<Boolean, String>,
    onDismiss: () -> Unit
) {
    var picked by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("👤 Switch Shift", "👤 ஷிப்ட் மாற்றம்"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Active: $activeCashier", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    roster.forEachIndexed { idx, entry ->
                        val (nm, storedPin) = entry
                        val isCur = activeCashier.equals(nm, true)
                        val isSel = picked?.first.equals(nm, true)
                        Surface(
                            color = when {
                                isSel -> MaterialTheme.colorScheme.primaryContainer
                                isCur -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                err = null
                                if (isCur) { onDismiss(); return@clickable }
                                if (storedPin.isBlank()) {
                                    val (ok, msg) = onSwitchWithPin(nm, "")
                                    if (ok) onDismiss() else err = msg
                                } else {
                                    picked = entry; pin = ""
                                }
                            }
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text(if (idx == 0) "👑 $nm" else "👤 $nm", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(if (isCur) "Active" else if (storedPin.isNotBlank()) "🔒 PIN" else "Tap", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                picked?.let { (nm, _) ->
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6); err = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text("Enter PIN for $nm") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("✕") } },
        confirmButton = {
            if (picked != null) {
                Button({
                    val (ok, msg) = onSwitchWithPin(picked!!.first, pin)
                    if (ok) onDismiss() else err = msg
                }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Switch", "✅ Switch")) }
            }
        }
    )
}

@Composable
fun StaffSecurityAndBataHubPane(
    orders: List<SellerOrderEntity>,
    staffOrderLines: List<StaffOrderItemJoinedRow>,
    auditLogs: List<AuditLogEntity>,
    enabledItems: List<CatalogDisplayItem>,
    activeCashier: String,
    roster: List<Pair<String, String>>,
    bataConfig: BataConfig,
    dateRangeLabel: String,
    onUpdateBataConfig: ((BataConfig) -> BataConfig) -> Unit,
    onSwitchCashierWithPin: (String, String) -> Pair<Boolean, String>,
    onSetupOwner: (String, String, String) -> Pair<Boolean, String>,
    onAddStaffWithOwnerPin: (String, String, String) -> Pair<Boolean, String>,
    onEditStaffWithOwnerPin: (String, String, String, String) -> Pair<Boolean, String>,
    onRemoveStaffWithOwnerPin: (String, String) -> Pair<Boolean, String>,
    onChangeOwnPin: (String, String, String) -> Pair<Boolean, String>,
    onBuildStaffBataCsv: (String?, String) -> ByteArray,
    onBuildStaffBataPdf: (String?, String) -> ByteArray,
    fmtRs: (Long) -> String
) {
    val ctx = LocalContext.current
    val ownerName = roster.firstOrNull()?.first ?: "Owner"
    val ownerHasPin = StaffBataAndRadarEngine.isOwnerPinConfigured(roster)
    var subMode by remember { mutableIntStateOf(0) } // 0=Payout, 1=StaffxItem, 2=Leakage, 3=Hourly
    var showManageDlg by remember { mutableStateOf(false) }
    var showSelfPinDlg by remember { mutableStateOf(false) }
    var switchTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var enteredPin by remember { mutableStateOf("") }
    var pinErr by remember { mutableStateOf<String?>(null) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf<Pair<String, () -> ByteArray>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        val job = pendingExport
        pendingExport = null
        if (res.resultCode == Activity.RESULT_OK && uri != null && job != null) {
            runCatching {
                val bytes = job.second()
                ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                bytes.size
            }.onSuccess { sz -> exportMsg = "Saved ${job.first} ($sz B)" }
                .onFailure { exportMsg = "Export failed: ${it.message}" }
        }
    }

    fun launchExport(mime: String, fileName: String, builder: () -> ByteArray) {
        pendingExport = fileName to builder
        AppLockManager(ctx).markExternalAppSwitch()
        exportLauncher.launch(OfflineExportEngine.createLocalOnlySaveIntent(mime, fileName))
    }

    val itemBataRows = remember(staffOrderLines, bataConfig, ownerName) {
        StaffBataAndRadarEngine.computeStaffItemBataRows(staffOrderLines, bataConfig, ownerName)
    }
    val staffSummaries = remember(orders, itemBataRows, roster, bataConfig) {
        StaffBataAndRadarEngine.computeStaffSummaries(orders, itemBataRows, roster, bataConfig)
    }
    val catalogPriceMap = remember(enabledItems) { enabledItems.associate { it.productId to it.pricePaise } }
    val leakageReport = remember(orders, staffOrderLines, auditLogs, catalogPriceMap, ownerName) {
        StaffBataAndRadarEngine.computeLeakageRadar(orders, staffOrderLines, auditLogs, catalogPriceMap, ownerName)
    }

    Column(Modifier.fillMaxSize()) {
        // Compact 4-pill switcher (fits 1 screen width cleanly)
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("👤 Payout", "📦 S×Item", "🛡️ Leak", "⏱️ Hour").forEachIndexed { idx, lbl ->
                FilterChip(
                    selected = subMode == idx,
                    onClick = { subMode = idx },
                    label = { Text(lbl, fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        exportMsg?.let { msg ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(msg, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton({ exportMsg = null }, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(24.dp)) { Text("✕", fontSize = 11.sp) }
                }
            }
        }

        when (subMode) {
            0 -> StaffPayoutPane(
                activeCashier, ownerName, ownerHasPin, roster, staffSummaries, bataConfig, dateRangeLabel,
                onTapCashier = { entry ->
                    val (nm, pinHash) = entry
                    if (activeCashier.equals(nm, true)) return@StaffPayoutPane
                    if (pinHash.isBlank()) onSwitchCashierWithPin(nm, "")
                    else { switchTarget = entry; enteredPin = ""; pinErr = null }
                },
                onOpenSelfPin = { showSelfPinDlg = true },
                onOpenManage = { showManageDlg = true },
                onExportCsv = { launchExport("text/csv", "staff_bata_${dateRangeLabel.replace(" ", "_")}.csv") { onBuildStaffBataCsv("ALL", dateRangeLabel) } },
                onExportPdf = { launchExport("application/pdf", "staff_bata_${dateRangeLabel.replace(" ", "_")}.pdf") { onBuildStaffBataPdf("ALL", dateRangeLabel) } },
                fmtRs = fmtRs
            )
            1 -> StaffItemBataPane(
                rows = itemBataRows,
                roster = roster,
                bataConfig = bataConfig,
                onExportCsv = { st -> launchExport("text/csv", "staff_item_${(st ?: "ALL")}_${dateRangeLabel.replace(" ", "_")}.csv") { onBuildStaffBataCsv(st, dateRangeLabel) } },
                onExportPdf = { st -> launchExport("application/pdf", "staff_item_${(st ?: "ALL")}_${dateRangeLabel.replace(" ", "_")}.pdf") { onBuildStaffBataPdf(st, dateRangeLabel) } },
                fmtRs = fmtRs
            )
            2 -> LeakageRadarPane(leakageReport, fmtRs)
            else -> HourlyHeatmapPane(orders, roster, ownerName, fmtRs)
        }
    }

    // PIN prompt for switching shift
    switchTarget?.let { (nm, _) ->
        AlertDialog(
            onDismissRequest = { switchTarget = null },
            title = { Text("🔒 PIN: $nm", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { enteredPin = it.filter { c -> c.isDigit() }.take(6); pinErr = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("4-6 Digit PIN", "4-6 Digit PIN")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    pinErr?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            dismissButton = { TextButton({ switchTarget = null }) { Text("✕") } },
            confirmButton = {
                Button({
                    val (ok, msg) = onSwitchCashierWithPin(nm, enteredPin)
                    if (ok) switchTarget = null else pinErr = msg
                }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Unlock", "✅ Unlock")) }
            }
        )
    }

    // Staff / Owner Self-PIN Change
    if (showSelfPinDlg) {
        var oldP by remember { mutableStateOf("") }
        var newP by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf<String?>(null) }
        val activeEntry = roster.firstOrNull { it.first.equals(activeCashier, true) }
        val needsOld = activeEntry?.second?.isNotBlank() == true
        AlertDialog(
            onDismissRequest = { showSelfPinDlg = false },
            title = { Text("🔑 Change My PIN ($activeCashier)", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (needsOld) {
                        OutlinedTextField(oldP, { oldP = it.filter { c -> c.isDigit() }.take(6); msg = null }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Current PIN", "Current PIN")) })
                    }
                    OutlinedTextField(newP, { newP = it.filter { c -> c.isDigit() }.take(6); msg = null }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("New 4-6 Digit PIN", "New 4-6 Digit PIN")) })
                    msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            dismissButton = { TextButton({ showSelfPinDlg = false }) { Text("✕") } },
            confirmButton = {
                Button({
                    val (ok, res) = onChangeOwnPin(activeCashier, oldP, newP)
                    if (ok) showSelfPinDlg = false else msg = res
                }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Save", "✅ Save")) }
            }
        )
    }

    // Owner-Only Roster & Collection Bata Manager
    if (showManageDlg) {
        OwnerRosterAndBataDialog(
            roster = roster,
            bataConfig = bataConfig,
            enabledItems = enabledItems,
            onSetupOwner = onSetupOwner,
            onAddStaff = onAddStaffWithOwnerPin,
            onEditStaff = onEditStaffWithOwnerPin,
            onRemoveStaff = onRemoveStaffWithOwnerPin,
            onUpdateBataConfig = onUpdateBataConfig,
            onDismiss = { showManageDlg = false }
        )
    }
}

@Composable
private fun StaffPayoutPane(
    activeCashier: String,
    ownerName: String,
    ownerHasPin: Boolean,
    roster: List<Pair<String, String>>,
    summaries: List<StaffBataSummary>,
    bataConfig: BataConfig,
    dateRangeLabel: String,
    onTapCashier: (Pair<String, String>) -> Unit,
    onOpenSelfPin: () -> Unit,
    onOpenManage: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    fmtRs: (Long) -> String
) {
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var payoutOpen by remember { mutableStateOf(false) }
    var expandedName by remember { mutableStateOf<String?>(null) }
    val letters = remember(summaries) { AZIndexHelper.letterCounts(summaries, { it.staffName }) }
    val filtered = remember(summaries, selLetter, search) {
        AZIndexHelper.filterAndSortAZ(summaries, selLetter, search, { it.staffName })
    }
    val totalPayableBata = remember(summaries) { summaries.sumOf { it.bataPayablePaise } }
    val totalNetSales = remember(summaries) { summaries.sumOf { it.netExclTaxPaise } }
    val forceOpen = search.isNotBlank() || selLetter != null
    LaunchedEffect(search, selLetter) { if (forceOpen) payoutOpen = true }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Active cashier + Owner-locked roster/bata bar
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(if (activeCashier.equals(ownerName, true)) "👑 $activeCashier" else "👤 $activeCashier", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onOpenSelfPin, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔑 PIN", "🔑 PIN"), fontSize = 10.sp) }
                            FilledTonalButton(onOpenManage, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚙️ Owner / Bata", "⚙️ Owner / Bata"), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    if (!ownerHasPin) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚠ Set Owner PIN in '⚙️ Owner / Bata' to lock staff roster against tampering.", "⚠ Set Owner PIN in '⚙️ Owner / Bata' to lock staff roster against tampering."), fontSize = 10.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        roster.forEachIndexed { idx, entry ->
                            val (nm, pinHash) = entry
                            val lbl = "${if (idx == 0) "👑 " else ""}$nm${if (pinHash.isNotBlank()) " 🔒" else ""}"
                            FilterChip(activeCashier.equals(nm, true), { onTapCashier(entry) }, { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                }
            }
        }

        // Bata summary strip + 1-tap CSV/PDF export
        item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (bataConfig.enabled) "🏆 Bata Payable ($dateRangeLabel): ${fmtRs(totalPayableBata)}"
                            else "Collection Bata OFF • Net: ${fmtRs(totalNetSales)}",
                            fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            "Base ${bataConfig.basePct}% • GST ${bataConfig.taxGstPct}% • ${if (bataConfig.excludeUnpaidUdhaar) "Excl. Udhaar" else "Incl. Udhaar"}",
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onExportCsv, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("CSV", "CSV"), fontSize = 10.sp) }
                        OutlinedButton(onExportPdf, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("PDF", "PDF"), fontSize = 10.sp) }
                    }
                }
            }
        }

        // Collapsed-by-default Staff Payout A-Z Subfolder
        item {
            CompactSubfolderHeader(
                title = "Staff Performance & Bata (A-Z)",
                countBadge = "${summaries.size}",
                trailingText = if (bataConfig.enabled) fmtRs(totalPayableBata) else fmtRs(totalNetSales),
                expanded = payoutOpen,
                onToggle = { payoutOpen = !payoutOpen }
            )
        }
        if (payoutOpen) {
            item {
                CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Search Staff A-Z")
            }
            items(filtered, key = { "st_${it.staffName}" }) { s ->
                val isExp = expandedName == s.staffName
                Card(Modifier.fillMaxWidth().clickable { expandedName = if (isExp) null else s.staffName }) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("${if (s.isOwner) "👑 " else "👤 "}${s.staffName} (${s.completedBills})", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(
                                if (s.payableInPayroll) "Bata ${fmtRs(s.bataPayablePaise)}" else fmtRs(s.netExclTaxPaise),
                                fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (isExp) {
                            Text("Cash: ${fmtRs(s.cashPaise)} • UPI: ${fmtRs(s.upiPaise)} • Udhaar: ${fmtRs(s.unpaidUdhaarPaise)}", fontSize = 11.sp)
                            Text("Net (Excl Tax): ${fmtRs(s.netExclTaxPaise)} • Rate: ${"%.2f".format(Locale.US, s.effectiveBataPct)}% • Voids: ${s.voidCount}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffItemBataPane(
    rows: List<StaffItemBataRow>,
    roster: List<Pair<String, String>>,
    bataConfig: BataConfig,
    onExportCsv: (String?) -> Unit,
    onExportPdf: (String?) -> Unit,
    fmtRs: (Long) -> String
) {
    var staffFilter by remember { mutableStateOf("ALL") }
    var catFilter by remember { mutableStateOf("ALL") }
    var sortMode by remember { mutableIntStateOf(0) } // 0=Net, 1=Bata, 2=Qty
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var listOpen by remember { mutableStateOf(false) }
    var expandedKey by remember { mutableStateOf<String?>(null) }

    val staffNames = remember(roster, rows) { (listOf("ALL") + roster.map { it.first } + rows.map { it.staffName }).distinct() }
    val cats = remember(rows) { (listOf("ALL") + rows.map { it.categoryCode }).distinct().sorted() }

    val preFiltered = remember(rows, staffFilter, catFilter) {
        rows.filter { r ->
            (staffFilter == "ALL" || r.staffName.equals(staffFilter, true)) &&
                (catFilter == "ALL" || r.categoryCode.equals(catFilter, true))
        }
    }
    val letters = remember(preFiltered) { AZIndexHelper.letterCounts(preFiltered, { it.itemName }, { it.nameEn }) }
    val displayRows = remember(preFiltered, selLetter, search, sortMode) {
        val base = AZIndexHelper.filterAndSortAZ(preFiltered, selLetter, search, { it.itemName }, { it.nameEn }, { "${it.staffName} ${it.categoryCode}" })
        when (sortMode) {
            1 -> base.sortedByDescending { it.bataPayablePaise }
            2 -> base.sortedByDescending { it.netQtyMilli }
            else -> base
        }
    }
    val sumNet = remember(displayRows) { displayRows.sumOf { it.netExclTaxPaise } }
    val sumBata = remember(displayRows) { displayRows.sumOf { it.bataPayablePaise } }
    val forceOpen = search.isNotBlank() || selLetter != null
    LaunchedEffect(search, selLetter) { if (forceOpen) listOpen = true }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                staffNames.forEach { st -> FilterChip(staffFilter == st, { staffFilter = st }, { Text(st, fontSize = 10.sp) }) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                cats.forEach { c -> FilterChip(catFilter == c, { catFilter = c }, { Text(c, fontSize = 10.sp) }) }
                OutlinedButton({ sortMode = (sortMode + 1) % 3 }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) {
                    Text(when (sortMode) { 1 -> "Sort: Bata"; 2 -> "Sort: Qty"; else -> "Sort: A-Z" }, fontSize = 10.sp)
                }
                OutlinedButton({ onExportCsv(if (staffFilter == "ALL") null else staffFilter) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("CSV", "CSV"), fontSize = 10.sp) }
                OutlinedButton({ onExportPdf(if (staffFilter == "ALL") null else staffFilter) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("PDF", "PDF"), fontSize = 10.sp) }
            }
        }
        item {
            CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Search Staff×Item A-Z")
        }
        item {
            CompactSubfolderHeader(
                title = "Staff × Item Sales (${if (staffFilter == "ALL") "All" else staffFilter})",
                countBadge = "${displayRows.size}",
                trailingText = if (bataConfig.enabled) "Bata ${fmtRs(sumBata)}" else fmtRs(sumNet),
                expanded = listOpen,
                onToggle = { listOpen = !listOpen }
            )
        }
        if (listOpen) {
            if (displayRows.isEmpty()) {
                item { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No item sales for this filter.", "No item sales for this filter."), fontSize = 12.sp, modifier = Modifier.padding(8.dp)) }
            }
            items(displayRows, key = { "${it.staffName}_${it.productId}" }) { r ->
                val rk = "${r.staffName}_${r.productId}"
                val isExp = expandedKey == rk
                val dispName = PanIndiaProduceNames.displayName(r.productId, r.nameEn, r.itemName)
                Card(Modifier.fillMaxWidth().clickable { expandedKey = if (isExp) null else rk }) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("$dispName • ${CatalogFilterEngine.formatQty(r.netQtyMilli, r.unit)}", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                if (bataConfig.enabled) "${fmtRs(r.netExclTaxPaise)} | +${fmtRs(r.bataPayablePaise)}" else fmtRs(r.netExclTaxPaise),
                                fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (isExp) {
                            Text("👤 ${r.staffName} • ${r.categoryCode} • ${r.billCount} bills • Gross ${fmtRs(r.grossSalesPaise)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (bataConfig.enabled) Text("Bata ${"%.2f".format(Locale.US, r.appliedBataPct)}% (${r.rateSource}) on Net Excl. Tax ${fmtRs(r.netExclTaxPaise)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeakageRadarPane(report: LeakageRadarReport, fmtRs: (Long) -> String) {
    var riskOpen by remember { mutableStateOf(false) }
    var eventsOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.US) }
    val letters = remember(report.staffRows) { AZIndexHelper.letterCounts(report.staffRows, { it.staffName }) }
    val filteredStaff = remember(report.staffRows, selLetter, search) {
        AZIndexHelper.filterAndSortAZ(report.staffRows, selLetter, search, { it.staffName })
    }
    val forceOpen = search.isNotBlank() || selLetter != null
    LaunchedEffect(search, selLetter) { if (forceOpen) riskOpen = true }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🛡️ Leakage & Discount Radar", "🛡️ Leakage & Discount Radar"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Voids: ${fmtRs(report.totalVoidPaise)} • Returns: ${fmtRs(report.totalReturnPaise)}", fontSize = 11.sp)
                    Text("Short-Pay: ${fmtRs(report.totalShortPayPaise)} • Discount Erosion: ${fmtRs(report.totalDiscountErosionPaise)}", fontSize = 11.sp, color = if (report.totalShortPayPaise > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            CompactSubfolderHeader(
                title = "Staff Risk Watch (A-Z)",
                countBadge = "${report.staffRows.size}",
                trailingText = "${report.staffRows.count { it.risk == LeakageRiskLevel.HIGH }} High",
                expanded = riskOpen,
                onToggle = { riskOpen = !riskOpen }
            )
        }
        if (riskOpen) {
            item { CompactSearchAndAZBar(search, { search = it }, letters, selLetter, { selLetter = it }, "🔍 Search Staff Risk") }
            items(filteredStaff, key = { "lk_${it.staffName}" }) { r ->
                val badgeColor = when (r.risk) {
                    LeakageRiskLevel.HIGH -> MaterialTheme.colorScheme.error
                    LeakageRiskLevel.MEDIUM -> Color(0xFFE65100)
                    LeakageRiskLevel.LOW -> MaterialTheme.colorScheme.primary
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("👤 ${r.staffName} (${r.completedBills} ok)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(r.risk.name, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = badgeColor)
                        }
                        Text("Void: ${r.voidCount} (${"%.1f".format(Locale.US, r.voidRatePct)}%, ${fmtRs(r.voidPaise)}) • Ret: ${r.returnCount} (${fmtRs(r.returnPaise)})", fontSize = 10.sp)
                        Text("Short: ${r.shortPayCount} (${fmtRs(r.shortPayPaise)}) • Disc: ${fmtRs(r.discountErosionPaise)} • PIN Fails: ${r.pinFailCount}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            CompactSubfolderHeader(
                title = "Flagged Bills & Security Audit",
                countBadge = "${report.flaggedEvents.size}",
                trailingText = if (report.flaggedEvents.isEmpty()) "Clean" else "Inspect",
                expanded = eventsOpen,
                onToggle = { eventsOpen = !eventsOpen }
            )
        }
        if (eventsOpen) {
            items(report.flaggedEvents.take(60)) { ev ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("[${ev.type}] ${ev.staffName} • ${ev.refId}", fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            Text("${fmt.format(Date(ev.createdAt))} • ${ev.summary}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (ev.impactPaise != 0L) Text(fmtRs(ev.impactPaise), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyHeatmapPane(
    orders: List<SellerOrderEntity>,
    roster: List<Pair<String, String>>,
    ownerName: String,
    fmtRs: (Long) -> String
) {
    var staffFilter by remember { mutableStateOf("ALL") }
    val staffNames = remember(roster) { (listOf("ALL") + roster.map { it.first }).distinct() }
    val buckets = remember(orders, staffFilter, ownerName) {
        StaffBataAndRadarEngine.computeHourlyHeatmap(orders, staffFilter, ownerName)
    }
    val maxRev = remember(buckets) { buckets.maxOfOrNull { it.revenuePaise }?.coerceAtLeast(1L) ?: 1L }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                staffNames.forEach { st -> FilterChip(staffFilter == st, { staffFilter = st }, { Text(st, fontSize = 10.sp) }) }
            }
        }
        if (buckets.isEmpty()) {
            item { Card(Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No completed bills in this IST range.", "No completed bills in this IST range."), Modifier.padding(12.dp), fontSize = 12.sp) } }
        }
        items(buckets, key = { it.hour24 }) { b ->
            val frac = (b.revenuePaise.toFloat() / maxRev.toFloat()).coerceIn(0.06f, 1f)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("${b.label}${if (b.isPeak) " 🔥 Peak" else ""}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (b.isPeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text("${b.orderCount} bills • ${fmtRs(b.revenuePaise)} (Avg ${fmtRs(b.avgBillPaise)})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(Modifier.fillMaxWidth().height(7.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(if (b.isPeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary, RoundedCornerShape(4.dp)))
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerRosterAndBataDialog(
    roster: List<Pair<String, String>>,
    bataConfig: BataConfig,
    enabledItems: List<CatalogDisplayItem>,
    onSetupOwner: (String, String, String) -> Pair<Boolean, String>,
    onAddStaff: (String, String, String) -> Pair<Boolean, String>,
    onEditStaff: (String, String, String, String) -> Pair<Boolean, String>,
    onRemoveStaff: (String, String) -> Pair<Boolean, String>,
    onUpdateBataConfig: ((BataConfig) -> BataConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val ownerEntry = roster.firstOrNull() ?: ("Owner" to "")
    val ownerHasPin = ownerEntry.second.isNotBlank()
    var tab by remember { mutableIntStateOf(0) } // 0=Roster Security, 1=Collection Bata
    var ownerPin by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    // Owner edit state
    var ownName by remember(ownerEntry.first) { mutableStateOf(ownerEntry.first) }
    var newOwnPin by remember { mutableStateOf("") }

    // Add staff state
    var staffName by remember { mutableStateOf("") }
    var staffPin by remember { mutableStateOf("") }

    // Reset/Edit staff state
    var editTarget by remember { mutableStateOf<String?>(null) }
    var editNewName by remember { mutableStateOf("") }
    var editNewPin by remember { mutableStateOf("") }

    // Bata editor state
    var basePctStr by remember(bataConfig.basePct) { mutableStateOf("${bataConfig.basePct}") }
    var gstPctStr by remember(bataConfig.taxGstPct) { mutableStateOf("${bataConfig.taxGstPct}") }
    var s1RsStr by remember(bataConfig.slab1ThresholdRs) { mutableStateOf("${bataConfig.slab1ThresholdRs}") }
    var s1PctStr by remember(bataConfig.slab1BonusPct) { mutableStateOf("${bataConfig.slab1BonusPct}") }
    var s2RsStr by remember(bataConfig.slab2ThresholdRs) { mutableStateOf("${bataConfig.slab2ThresholdRs}") }
    var s2PctStr by remember(bataConfig.slab2BonusPct) { mutableStateOf("${bataConfig.slab2BonusPct}") }
    var prodSearch by remember { mutableStateOf("") }
    var prodLetter by remember { mutableStateOf<String?>(null) }
    var prodPctStr by remember { mutableStateOf("3.0") }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.95f).imePadding().heightIn(max = 640.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚙️ Owner Security & Bata", "⚙️ Owner Security & Bata"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onDismiss) { Text("✕") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(tab == 0, { tab = 0 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔒 Staff Roster", "🔒 Staff Roster"), fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                    FilterChip(tab == 1, { tab = 1 }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🏆 Collection Bata", "🏆 Collection Bata"), fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                }
                if (ownerHasPin) {
                    OutlinedTextField(
                        value = ownerPin,
                        onValueChange = { ownerPin = it.filter { c -> c.isDigit() }.take(6); statusMsg = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Owner PIN (Required for Changes)", "Owner PIN (Required for Changes)")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                statusMsg?.let { Text(it, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }

                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tab == 0) {
                        // Owner Setup / Update
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (ownerHasPin) "👑 Update Owner Name / PIN" else "👑 Step 1: Set Mandatory Owner PIN", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                OutlinedTextField(ownName, { ownName = it }, singleLine = true, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Owner Name", "Owner Name")) }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(newOwnPin, { newOwnPin = it.filter { c -> c.isDigit() }.take(6) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text(if (ownerHasPin) "New Owner PIN (Blank = Keep)" else "New 4-6 Digit Owner PIN") }, modifier = Modifier.fillMaxWidth())
                                Button({
                                    val (ok, msg) = onSetupOwner(ownerPin, ownName, newOwnPin)
                                    statusMsg = msg
                                    if (ok) { if (newOwnPin.isNotBlank()) ownerPin = newOwnPin; newOwnPin = "" }
                                }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Save Owner", "✅ Save Owner")) }
                            }
                        }

                        // Add Staff (Owner PIN required)
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+ Add Staff (Mandatory PIN, No Duplicates)", "+ Add Staff (Mandatory PIN, No Duplicates)"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                OutlinedTextField(staffName, { staffName = it }, singleLine = true, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Staff Name", "Staff Name")) }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(staffPin, { staffPin = it.filter { c -> c.isDigit() }.take(6) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Staff 4-6 Digit PIN", "Staff 4-6 Digit PIN")) }, modifier = Modifier.fillMaxWidth())
                                Button({
                                    val (ok, msg) = onAddStaff(ownerPin, staffName, staffPin)
                                    statusMsg = msg
                                    if (ok) { staffName = ""; staffPin = "" }
                                }, enabled = ownerHasPin, modifier = Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Add Staff", "✅ Add Staff")) }
                            }
                        }

                        // Existing Staff Roster (Edit/Reset PIN or Remove)
                        if (roster.size > 1) {
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Manage Staff (${roster.size - 1})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    roster.drop(1).forEach { (nm, _) ->
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Text("👤 $nm 🔒", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                OutlinedButton({ editTarget = nm; editNewName = nm; editNewPin = "" }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✎ Reset", "✎ Reset"), fontSize = 10.sp) }
                                                TextButton({
                                                    val (_, msg) = onRemoveStaff(ownerPin, nm)
                                                    statusMsg = msg
                                                }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("✕", color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                                            }
                                        }
                                    }
                                    editTarget?.let { oldNm ->
                                        HorizontalDivider()
                                        Text("Edit / Reset PIN: $oldNm", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        OutlinedTextField(editNewName, { editNewName = it }, singleLine = true, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("New Name", "New Name")) }, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(editNewPin, { editNewPin = it.filter { c -> c.isDigit() }.take(6) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("New PIN (Blank = Keep)", "New PIN (Blank = Keep)")) }, modifier = Modifier.fillMaxWidth())
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button({
                                                val (ok, msg) = onEditStaff(ownerPin, oldNm, editNewName, editNewPin)
                                                statusMsg = msg
                                                if (ok) editTarget = null
                                            }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Update", "✅ Update")) }
                                            TextButton({ editTarget = null }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Collection Bata Config
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Enable Collection Bata", "Enable Collection Bata"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Switch(bataConfig.enabled, { on -> onUpdateBataConfig { it.copy(enabled = on) } })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(basePctStr, { basePctStr = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Base Bata %", "Base Bata %")) }, modifier = Modifier.weight(1f))
                            OutlinedTextField(gstPctStr, { gstPctStr = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Excl. GST %", "Excl. GST %")) }, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("0", "5", "12", "18").forEach { g ->
                                AssistChip({ gstPctStr = g }, { Text("GST $g%", fontSize = 10.sp) })
                            }
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Exclude Unpaid Udhaar (Anti-Cheat)", "Exclude Unpaid Udhaar (Anti-Cheat)"), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(bataConfig.excludeUnpaidUdhaar, { on -> onUpdateBataConfig { it.copy(excludeUnpaidUdhaar = on) } })
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Exclude Short-Paid / Disputed Bills", "Exclude Short-Paid / Disputed Bills"), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(bataConfig.excludeShortPaid, { on -> onUpdateBataConfig { it.copy(excludeShortPaid = on) } })
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Exclude Owner From Bata Payroll", "Exclude Owner From Bata Payroll"), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(bataConfig.excludeOwnerFromPayroll, { on -> onUpdateBataConfig { it.copy(excludeOwnerFromPayroll = on) } })
                        }
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Daily Target Slabs (Optional Bonus %)", "Daily Target Slabs (Optional Bonus %)"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(s1RsStr, { s1RsStr = it.filter { c -> c.isDigit() } }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Slab1 ₹", "Slab1 ₹")) }, modifier = Modifier.weight(1f))
                            OutlinedTextField(s1PctStr, { s1PctStr = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+Bonus %", "+Bonus %")) }, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(s2RsStr, { s2RsStr = it.filter { c -> c.isDigit() } }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Slab2 ₹", "Slab2 ₹")) }, modifier = Modifier.weight(1f))
                            OutlinedTextField(s2PctStr, { s2PctStr = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+Bonus %", "+Bonus %")) }, modifier = Modifier.weight(1f))
                        }
                        Button({
                            onUpdateBataConfig {
                                it.copy(
                                    basePct = (AccountingMath.safeParseDecimal(basePctStr) ?: it.basePct).coerceIn(0.0, 50.0),
                                    taxGstPct = (AccountingMath.safeParseDecimal(gstPctStr) ?: it.taxGstPct).coerceIn(0.0, 50.0),
                                    slab1ThresholdRs = s1RsStr.toLongOrNull() ?: it.slab1ThresholdRs,
                                    slab1BonusPct = (AccountingMath.safeParseDecimal(s1PctStr) ?: it.slab1BonusPct).coerceIn(0.0, 25.0),
                                    slab2ThresholdRs = s2RsStr.toLongOrNull() ?: it.slab2ThresholdRs,
                                    slab2BonusPct = (AccountingMath.safeParseDecimal(s2PctStr) ?: it.slab2BonusPct).coerceIn(0.0, 25.0)
                                )
                            }
                            statusMsg = "Bata rules saved"
                        }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Save Bata Rules", "✅ Save Bata Rules")) }

                        // Category Bata Overrides
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Category Bata Overrides", "Category Bata Overrides"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("VEG", "FRUIT", "GREEN", "BEAN", "TUBER").forEach { cat ->
                                val cur = bataConfig.categoryPctMap[cat]
                                FilterChip(cur != null, {
                                    val pVal = (AccountingMath.safeParseDecimal(prodPctStr) ?: 3.0).coerceIn(0.0, 50.0)
                                    onUpdateBataConfig { cfg ->
                                        val m = cfg.categoryPctMap.toMutableMap()
                                        if (cur != null) m.remove(cat) else m[cat] = pVal
                                        cfg.copy(categoryPctMap = m)
                                    }
                                }, { Text(if (cur != null) "$cat ${cur}% ✕" else "+ $cat", fontSize = 10.sp) })
                            }
                        }

                        // Per-Product Bata Override (A-Z searchable)
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Per-Product Bata % (A-Z Pick)", "Per-Product Bata % (A-Z Pick)"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        OutlinedTextField(prodPctStr, { prodPctStr = it }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Override % to apply on tap", "Override % to apply on tap")) }, modifier = Modifier.fillMaxWidth())
                        val pLetters = remember(enabledItems) { AZIndexHelper.letterCounts(enabledItems, { it.nameEn }, { it.nameTa }) }
                        CompactSearchAndAZBar(prodSearch, { prodSearch = it }, pLetters, prodLetter, { prodLetter = it }, "🔍 Pick Product A-Z")
                        if (prodSearch.isNotBlank() || prodLetter != null || bataConfig.productPctMap.isNotEmpty()) {
                            val picks = remember(enabledItems, prodSearch, prodLetter, bataConfig.productPctMap) {
                                if (prodSearch.isBlank() && prodLetter == null) enabledItems.filter { it.productId in bataConfig.productPctMap.keys }
                                else AZIndexHelper.filterAndSortAZ(enabledItems, prodLetter, prodSearch, { it.nameEn }, { it.nameTa }).take(12)
                            }
                            picks.forEach { it ->
                                val curP = bataConfig.productPctMap[it.productId]
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    OutlinedButton({
                                        val v = (AccountingMath.safeParseDecimal(prodPctStr) ?: 3.0).coerceIn(0.0, 50.0)
                                        onUpdateBataConfig { cfg ->
                                            val m = cfg.productPctMap.toMutableMap()
                                            if (curP != null) m.remove(it.productId) else m[it.productId] = v
                                            cfg.copy(productPctMap = m)
                                        }
                                    }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) {
                                        Text(if (curP != null) "${curP}% ✕" else "+ Set %", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerPinOverrideDialog(
    actionTitle: String,
    onVerify: (String) -> Pair<Boolean, String>,
    onApproved: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔒 Owner PIN Required", "🔒 Owner PIN Required"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(actionTitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6); err = null },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Enter Owner 4-6 Digit PIN", "Enter Owner 4-6 Digit PIN")) },
                    modifier = Modifier.fillMaxWidth()
                )
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } },
        confirmButton = {
            Button({
                val (ok, msg) = onVerify(pin)
                if (ok) { onDismiss(); onApproved() } else err = msg
            }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Authorize", "✅ Authorize")) }
        }
    )
}
