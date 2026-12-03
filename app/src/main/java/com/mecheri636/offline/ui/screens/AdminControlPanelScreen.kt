package com.mecheri636.offline.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import com.mecheri636.offline.ui.catalog.ShopFeatureConfig
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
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
    onToggleStrictStockMode: (Boolean) -> Unit = {}
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    var paper by remember { mutableStateOf(ExportPaperSize.A4) }
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    var openSec by remember { mutableStateOf<String?>(null) }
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

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("⚙️ ${L.admin}", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onResetDefaults, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) {
                            Text("↺ ${L.reset}", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShopPreset.values().forEachIndexed { idx, p ->
                            FilterChip(config.preset == p, { onApplyPreset(p) }, { Text("${idx + 1}${p.labelEn}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            AdminCollapsibleCard("🎚️ Features", openSec == "FEAT", { openSec = if (openSec == "FEAT") null else "FEAT" }) {
                FeatureToggleRow("⚡ Walk-In POS / நேரடி பில்", config.walkInPosEnabled) { v -> onUpdateConfig { it.copy(walkInPosEnabled = v) } }
                FeatureToggleRow("☀️ Morning Rate / காலை விலை", config.morningRateSweepEnabled) { v -> onUpdateConfig { it.copy(morningRateSweepEnabled = v) } }
                FeatureToggleRow("🌙 Evening % / மாலை தள்ளுபடி", config.eveningModeEnabled) { v -> onUpdateConfig { it.copy(eveningModeEnabled = v) } }
                FeatureToggleRow("🥣 Vessel Tare / பாத்திர எடை", config.tareWeightEnabled) { v -> onUpdateConfig { it.copy(tareWeightEnabled = v) } }
                FeatureToggleRow("📒 Udhaar / கடன் கணக்கு", config.udhaarLedgerEnabled) { v -> onUpdateConfig { it.copy(udhaarLedgerEnabled = v) } }
                FeatureToggleRow("🔊 Audio / பீப் ஒலி", config.soundFeedbackEnabled) { v -> onUpdateConfig { it.copy(soundFeedbackEnabled = v) } }
                FeatureToggleRow("🖥️ Giant Bill / பெரிய பில்", config.buyerFlipViewEnabled) { v -> onUpdateConfig { it.copy(buyerFlipViewEnabled = v) } }
                FeatureToggleRow("🧺 Kooru / கூறு (1-Tap ₹→g)", config.kooruButtonsEnabled) { v -> onUpdateConfig { it.copy(kooruButtonsEnabled = v) } }
                FeatureToggleRow("✋ Strict Stock / இருப்பு எச்சரிக்கை", strictStockMode, onToggleStrictStockMode)
            }
        }
        item {
            AdminCollapsibleCard("🌙 / 🥣 Presets", openSec == "PRESET", { openSec = if (openSec == "PRESET") null else "PRESET" }) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(evePct, { evePct = it.filter(Char::isDigit).take(2) }, label = { Text("Eve %") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(t1, { t1 = it.filter(Char::isDigit).take(4) }, label = { Text("Tare1 g") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(t2, { t2 = it.filter(Char::isDigit).take(4) }, label = { Text("Tare2 g") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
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
        item {
            AdminCollapsibleCard("➕ Custom Items (${customItems.size})", openSec == "CUSTOM", { openSec = if (openSec == "CUSTOM") null else "CUSTOM" }) {
                OutlinedTextField(cNameEn, { cNameEn = it }, label = { Text("Name (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(cNameTa, { cNameTa = it }, label = { Text("தமிழ் பெயர்") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("kg", "pc", "bn", "pk").forEach { u -> FilterChip(cUnit == u, { cUnit = u }, { Text(u, fontSize = 11.sp) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(cSell, { cSell = it }, label = { Text("Sell ₹") }, keyboardOptions = decKb, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(cCost, { cCost = it }, label = { Text("Cost ₹") }, keyboardOptions = decKb, singleLine = true, modifier = Modifier.weight(1f))
                }
                Button({
                    if (cNameEn.isNotBlank()) {
                        onUpsertCustomItem(editCustomId, cNameEn, cNameTa, cUnit, cSell.toDoubleOrNull() ?: 0.0, cCost.toDoubleOrNull() ?: 0.0)
                        editCustomId = null; cNameEn = ""; cNameTa = ""; cSell = ""; cCost = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (editCustomId == null) "+ Add Item" else "Update #$editCustomId") }
                customItems.forEach { ci ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("#${ci.productId} ${ci.nameTa.ifBlank { ci.nameEn }} (${ci.defaultUnit})", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton({ editCustomId = ci.productId; cNameEn = ci.nameEn; cNameTa = ci.nameTa; cUnit = ci.defaultUnit; cSell = ""; cCost = "" }) { Text("✎") }
                        TextButton({ onArchiveCustomItem(ci.productId) }) { Text("🗑️", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        item {
            AdminCollapsibleCard("🖨️ Print & Export", openSec == "PRINT", { openSec = if (openSec == "PRINT") null else "PRINT" }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportPaperSize.values().forEach { ps -> FilterChip(paper == ps, { paper = ps }, { Text(ps.label, fontSize = 11.sp) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button({
                        val bytes = buildDailyPdf(paper)
                        exportMsg = OfflineExportEngine.printPdfLocally(ctx, "636mecheri-report", bytes).fold({ "Print opened (${paper.label})" }, { "Error: ${it.message}" })
                    }, Modifier.weight(1f)) { Text("🖨️ Report", fontSize = 12.sp) }
                    OutlinedButton({
                        pendingBytes = buildDailyPdf(paper)
                        saveDocLauncher.launch(OfflineExportEngine.createLocalOnlySaveIntent("application/pdf", "636mecheri-report-${paper.name}.pdf"))
                    }, Modifier.weight(1f)) { Text("📄 PDF", fontSize = 12.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton({
                        val bytes = buildQrPosterPdf(paper)
                        exportMsg = if (bytes == null) "Add 1+ priced item first." else OfflineExportEngine.printPdfLocally(ctx, "636mecheri-qr-poster", bytes).fold({ "QR Poster opened" }, { "Error: ${it.message}" })
                    }, Modifier.weight(1f)) { Text("📲 Poster", fontSize = 12.sp) }
                    OutlinedButton({
                        pendingBytes = buildSalesCsv()
                        saveDocLauncher.launch(OfflineExportEngine.createLocalOnlySaveIntent("text/csv", "636mecheri-sales.csv"))
                    }, Modifier.weight(1f)) { Text("📊 CSV", fontSize = 12.sp) }
                }
                exportMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

@Composable
private fun AdminCollapsibleCard(title: String, expanded: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (expanded) "▾" else "▸", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            if (expanded) content()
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
