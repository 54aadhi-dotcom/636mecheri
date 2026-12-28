package com.mecheri636.offline.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.mecheri636.offline.data.db.MasterProductEntity
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.domain.BataConfig
import com.mecheri636.offline.security.AppLockManager
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.ui.catalog.ShopFeatureConfig
import com.mecheri636.offline.ui.catalog.ShopPreset

@Composable
fun AdminControlPanelScreen(
    config: ShopFeatureConfig,
    customItems: List<MasterProductEntity>,
    onApplyPreset: (ShopPreset) -> Unit,
    onUpdateConfig: ((ShopFeatureConfig) -> ShopFeatureConfig) -> Unit,
    onResetDefaults: () -> Unit,
    onUpsertCustomItem: (Int?, String, String, String, Double, Double) -> Unit,
    onArchiveCustomItem: (Int) -> Unit,
    buildDailyPdf: (ExportPaperSize) -> ByteArray,
    buildQrPosterPdf: (ExportPaperSize) -> ByteArray?,
    buildSalesCsv: () -> ByteArray,
    strictStockMode: Boolean = false,
    onToggleStrictStockMode: (Boolean) -> Unit = {},
    bataConfig: BataConfig = BataConfig(),
    onUpdateBataConfig: ((BataConfig) -> BataConfig) -> Unit = {}
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    var paper by remember { mutableStateOf(ExportPaperSize.A4) }
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    var openSec by remember { mutableStateOf<String?>(null) }
    var secOverride by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var settingSearch by remember { mutableStateOf("") }
    LaunchedEffect(settingSearch) { secOverride = emptyMap() }
    var customSearch by remember { mutableStateOf("") }
    var customLetter by remember { mutableStateOf<String?>(null) }
    var evePct by remember(config.eveningDiscountPercent) { mutableStateOf(if (config.eveningDiscountPercent > 0) config.eveningDiscountPercent.toString() else "") }
    var t1 by remember(config.tarePreset1Grams) { mutableStateOf(if (config.tarePreset1Grams > 0) config.tarePreset1Grams.toString() else "") }
    var t2 by remember(config.tarePreset2Grams) { mutableStateOf(if (config.tarePreset2Grams > 0) config.tarePreset2Grams.toString() else "") }
    var cNameEn by remember { mutableStateOf("") }; var cNameTa by remember { mutableStateOf("") }
    var cUnit by remember { mutableStateOf("pc") }; var cSell by remember { mutableStateOf("") }; var cCost by remember { mutableStateOf("") }
    var editCustomId by remember { mutableStateOf<Int?>(null) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Number)
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    val saveDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data; val bytes = pendingBytes
        if (res.resultCode == Activity.RESULT_OK && uri != null && bytes != null) {
            exportMsg = OfflineExportEngine.writeBytesToSafUri(ctx, uri, bytes)
                .fold({ "Saved locally ($it B)" }, { "Export failed: ${it.message}" })
        }
        pendingBytes = null
    }

    val q = settingSearch.trim().lowercase()
    fun matchSec(keywords: String): Boolean = q.isEmpty() || keywords.contains(q)
    val customLetters = remember(customItems) { AZIndexHelper.letterCounts(customItems, { it.nameEn }, { it.nameTa }) }
    val filteredCustom = remember(customItems, customLetter, customSearch) {
        AZIndexHelper.filterAndSortAZ(customItems, customLetter, customSearch, { it.nameEn }, { it.nameTa })
    }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("⚙️ ${L.admin} (A–Z)", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onResetDefaults, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(28.dp)) {
                            Text("↺ ${L.reset}", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ShopPreset.values().forEachIndexed { idx, p ->
                            FilterChip(config.preset == p, { onApplyPreset(p) }, { Text("${idx + 1}${p.labelEn}", fontSize = 10.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        }
                    }
                    OutlinedTextField(settingSearch, { settingSearch = it }, placeholder = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔍 Search Admin Settings...", "🔍 Search Admin Settings..."), fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Subfolder B: Billing, POS & Features (A-Z toggles)
        if (matchSec("billing pos features audio evening flip kooru morning sound strict stock tare udhaar")) item {
            val isOpen = secOverride["B"] ?: (q.isNotEmpty() || openSec == "B")
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("B • Billing, POS & Features", "B • Billing, POS & Features"), "9", config.preset.labelEn, isOpen, { if (q.isNotEmpty()) secOverride = secOverride + ("B" to !isOpen) else openSec = if (openSec == "B") null else "B" })
            if (isOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔊 Audio Beep / பீப் ஒலி", "🔊 Audio Beep / பீப் ஒலி"), config.soundFeedbackEnabled) { v -> onUpdateConfig { it.copy(soundFeedbackEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🌙 Evening % / மாலை தள்ளுபடி", "🌙 Evening % / மாலை தள்ளுபடி"), config.eveningModeEnabled) { v -> onUpdateConfig { it.copy(eveningModeEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🖥️ Giant Buyer Bill / பெரிய பில்", "🖥️ Giant Buyer Bill / பெரிய பில்"), config.buyerFlipViewEnabled) { v -> onUpdateConfig { it.copy(buyerFlipViewEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🧺 Kooru / கூறு (1-Tap ₹→g)", "🧺 Kooru / கூறு (1-Tap ₹→g)"), config.kooruButtonsEnabled) { v -> onUpdateConfig { it.copy(kooruButtonsEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("☀️ Morning Rate / காலை விலை", "☀️ Morning Rate / காலை விலை"), config.morningRateSweepEnabled) { v -> onUpdateConfig { it.copy(morningRateSweepEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✋ Strict Stock / இருப்பு எச்சரிக்கை", "✋ Strict Stock / இருப்பு எச்சரிக்கை"), strictStockMode, onToggleStrictStockMode)
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📒 Udhaar Ledger / கடன் கணக்கு", "📒 Udhaar Ledger / கடன் கணக்கு"), config.udhaarLedgerEnabled) { v -> onUpdateConfig { it.copy(udhaarLedgerEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🥣 Vessel Tare / பாத்திர எடை", "🥣 Vessel Tare / பாத்திர எடை"), config.tareWeightEnabled) { v -> onUpdateConfig { it.copy(tareWeightEnabled = v) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚡ Walk-In POS / நேரடி பில்", "⚡ Walk-In POS / நேரடி பில்"), config.walkInPosEnabled) { v -> onUpdateConfig { it.copy(walkInPosEnabled = v) } }
                }
            }
        }

        // Subfolder C: Collection Bata & Staff Plugins
        if (matchSec("collection bata staff commission gst udhaar pin plugin payroll")) item {
            val isOpen = secOverride["C"] ?: (q.isNotEmpty() || openSec == "C")
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("C • Collection Bata & Staff Plugin", "C • Collection Bata & Staff Plugin"), if (bataConfig.enabled) "ON" else "OFF", "${bataConfig.basePct}%", isOpen, { if (q.isNotEmpty()) secOverride = secOverride + ("C" to !isOpen) else openSec = if (openSec == "C") null else "C" })
            if (isOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🏆 Collection Bata Commission", "🏆 Collection Bata Commission"), bataConfig.enabled) { on -> onUpdateBataConfig { it.copy(enabled = on) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🛡️ Exclude Unpaid Udhaar from Bata", "🛡️ Exclude Unpaid Udhaar from Bata"), bataConfig.excludeUnpaidUdhaar) { on -> onUpdateBataConfig { it.copy(excludeUnpaidUdhaar = on) } }
                    FeatureToggleRow(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("👑 Exclude Owner from Bata Payroll", "👑 Exclude Owner from Bata Payroll"), bataConfig.excludeOwnerFromPayroll) { on -> onUpdateBataConfig { it.copy(excludeOwnerFromPayroll = on) } }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(0.0, 5.0, 12.0, 18.0).forEach { g ->
                            FilterChip(bataConfig.taxGstPct == g, { onUpdateBataConfig { it.copy(taxGstPct = g) } }, { Text("GST ${g.toInt()}%", fontSize = 10.sp) })
                        }
                    }
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Set Owner/Staff PINs, per-product Bata %, and view Leakage/Hourly Radar in Profit → 4 Reports → Staff.", "Set Owner/Staff PINs, per-product Bata %, and view Leakage/Hourly Radar in Profit → 4 Reports → Staff."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Subfolder I: Items (Custom #10001+ A-Z)
        if (matchSec("items custom product add edit archive")) item {
            val isOpen = secOverride["I"] ?: (q.isNotEmpty() || openSec == "I")
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("I • Items (Custom A–Z)", "I • Items (Custom A–Z)"), "${customItems.size}", "", isOpen, { if (q.isNotEmpty()) secOverride = secOverride + ("I" to !isOpen) else openSec = if (openSec == "I") null else "I" })
            if (isOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(cNameEn, { cNameEn = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Name (English)", "Name (English)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cNameTa, { cNameTa = it }, label = { Text("தமிழ் பெயர்") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("kg", "L", "pc", "bn").forEach { u -> FilterChip(cUnit == u, { cUnit = u }, { Text(u, fontSize = 11.sp) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(cSell, { cSell = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Sell ₹", "Sell ₹")) }, keyboardOptions = decKb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(cCost, { cCost = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cost ₹", "Cost ₹")) }, keyboardOptions = decKb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button({
                        if (cNameEn.isNotBlank()) {
                            onUpsertCustomItem(editCustomId, cNameEn, cNameTa, cUnit, cSell.toDoubleOrNull() ?: 0.0, cCost.toDoubleOrNull() ?: 0.0)
                            editCustomId = null; cNameEn = ""; cNameTa = ""; cSell = ""; cCost = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (editCustomId == null) "+ Add Item" else "Update #$editCustomId") }
                    if (customItems.size > 3) {
                        CompactSearchAndAZBar(customSearch, { customSearch = it }, customLetters, customLetter, { customLetter = it }, "🔍 Search Custom Items")
                    }
                    filteredCustom.forEach { ci ->
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("#${ci.productId} ${ci.nameTa.ifBlank { ci.nameEn }} (${ci.defaultUnit})", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton({ editCustomId = ci.productId; cNameEn = ci.nameEn; cNameTa = ci.nameTa; cUnit = ci.defaultUnit; cSell = ""; cCost = "" }) { Text("✎") }
                            TextButton({ onArchiveCustomItem(ci.productId) }) { Text("🗑️", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }

        // Subfolder P: Presets (Evening % & Tare g)
        if (matchSec("presets evening discount tare grams")) item {
            val isOpen = secOverride["P"] ?: (q.isNotEmpty() || openSec == "P")
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("P • Presets (Evening & Tare)", "P • Presets (Evening & Tare)"), "${config.eveningDiscountPercent}%", "${config.tarePreset1Grams}/${config.tarePreset2Grams}g", isOpen, { if (q.isNotEmpty()) secOverride = secOverride + ("P" to !isOpen) else openSec = if (openSec == "P") null else "P" })
            if (isOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(evePct, { evePct = it.filter(Char::isDigit).take(2) }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Eve %", "Eve %")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(t1, { t1 = it.filter(Char::isDigit).take(4) }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Tare1 g", "Tare1 g")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(t2, { t2 = it.filter(Char::isDigit).take(4) }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Tare2 g", "Tare2 g")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button({
                        onUpdateConfig {
                            it.copy(
                                eveningDiscountPercent = (evePct.toIntOrNull() ?: 0).coerceIn(0, 90),
                                tarePreset1Grams = (t1.toIntOrNull() ?: 0).coerceIn(0, 5000),
                                tarePreset2Grams = (t2.toIntOrNull() ?: 0).coerceIn(0, 5000)
                            )
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("✅ ${L.save}") }
                }
            }
        }

        // Subfolder R: Reports, Print & Export
        if (matchSec("reports print export pdf csv poster qr thermal a4")) item {
            val isOpen = secOverride["R"] ?: (q.isNotEmpty() || openSec == "R")
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("R • Reports, Print & Export", "R • Reports, Print & Export"), paper.name, "PDF/CSV", isOpen, { if (q.isNotEmpty()) secOverride = secOverride + ("R" to !isOpen) else openSec = if (openSec == "R") null else "R" })
            if (isOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExportPaperSize.values().forEach { ps -> FilterChip(paper == ps, { paper = ps }, { Text(ps.label, fontSize = 11.sp) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Button({
                            val bytes = buildDailyPdf(paper)
                            exportMsg = OfflineExportEngine.printPdfLocally(ctx, "636mecheri-report", bytes).fold({ "Print opened (${paper.label})" }, { "Error: ${it.message}" })
                        }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🖨️ Report", "🖨️ Report"), fontSize = 12.sp) }
                        OutlinedButton({
                            pendingBytes = buildDailyPdf(paper)
                            AppLockManager(ctx).markExternalAppSwitch()
                            saveDocLauncher.launch(OfflineExportEngine.createLocalOnlySaveIntent("application/pdf", "636mecheri-report-${paper.name}.pdf"))
                        }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📄 PDF", "📄 PDF"), fontSize = 12.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton({
                            val bytes = buildQrPosterPdf(paper)
                            exportMsg = if (bytes == null) "Add 1+ priced item first." else OfflineExportEngine.printPdfLocally(ctx, "636mecheri-qr-poster", bytes).fold({ "QR Poster opened" }, { "Error: ${it.message}" })
                        }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📲 Poster", "📲 Poster"), fontSize = 12.sp) }
                        OutlinedButton({
                            pendingBytes = buildSalesCsv()
                            AppLockManager(ctx).markExternalAppSwitch()
                            saveDocLauncher.launch(OfflineExportEngine.createLocalOnlySaveIntent("text/csv", "636mecheri-sales.csv"))
                        }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("📊 CSV", "📊 CSV"), fontSize = 12.sp) }
                    }
                    exportMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }

        // Subfolder D: Offline Crash Diagnostics (0% Network)
        if (matchSec("crash log debug error trace diagnostics copy")) item {
            val isOpen = secOverride["D"] ?: (q.isNotEmpty() || openSec == "D")
            var crashText by remember { mutableStateOf(com.mecheri636.offline.security.OfflineCrashGuard.readLastCrash(ctx)) }
            val hasCrash = !crashText.isNullOrBlank()
            CompactSubfolderHeader(
                "D • Crash Diagnostics (Offline)",
                if (hasCrash) "Log Ready" else "0 Crashes",
                "Local",
                isOpen,
                { if (q.isNotEmpty()) secOverride = secOverride + ("D" to !isOpen) else openSec = if (openSec == "D") null else "D" }
            )
            if (isOpen) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasCrash) {
                        Text(
                            PanIndiaStrings.biText(
                                "No crashes recorded on this device. If a crash ever occurs, its full stack trace is saved locally here (0% internet).",
                                "இதுவரை எந்த crash பதிவும் இல்லை. எப்போதாவது செயலி மூடினால் முழுப் பிழை விவரம் இங்கே ஆஃப்லைனில் சேமிக்கப்படும்."
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        val preview = remember(crashText) {
                            crashText.orEmpty().lines().take(12).joinToString(separator = System.lineSeparator())
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = preview,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                maxLines = 12,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        val copiedMsg = PanIndiaStrings.biText("Copied full crash log to clipboard!", "முழு crash பதிவு நகலெடுக்கப்பட்டது!")
                        val noLogMsg = PanIndiaStrings.biText("No crash log to copy.", "நகலெடுக்கப் பதிவு இல்லை.")
                        val clearedMsg = PanIndiaStrings.biText("Crash log cleared.", "பதிவு அழிக்கப்பட்டது.")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val copied = com.mecheri636.offline.security.OfflineCrashGuard.copyLastCrashToClipboard(ctx)
                                    exportMsg = if (copied) copiedMsg else noLogMsg
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(PanIndiaStrings.biText("Copy Crash Log", "பதிவு நகலெடு"), fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    com.mecheri636.offline.security.OfflineCrashGuard.clearLastCrash(ctx)
                                    crashText = null
                                    exportMsg = clearedMsg
                                },
                                modifier = Modifier.weight(0.6f)
                            ) {
                                Text(PanIndiaStrings.biText("Clear", "அழி"), fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                    exportMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    }
}

@Composable
private fun FeatureToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
