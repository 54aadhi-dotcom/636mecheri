package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.qr.*
import com.mecheri636.offline.ui.catalog.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
@Composable fun BuyerShopsHubScreen(
    shops: List<BuyerSavedShopEntity>, selectedShopId: String?, allProducts: List<CatalogDisplayItem>,
    buyerCart: List<BuyerCartItemEntity>, lastSos: QrCodec.SosRelayChunk?, onSelectShop: (String) -> Unit,
    onOpenHomeList: () -> Unit, onScanNewShopQr: () -> Unit, observeComparison: (Int) -> Flow<List<ShopPriceComparisonRow>>,
    computeQty: (Double, Long) -> Long, onAddFromCompare: (String, Int, Long, Long) -> Unit,
    buildSosFrames: (String) -> List<String>, onScanSosQr: () -> Unit, onClearSos: () -> Unit,
    onRenameShop: (String, String) -> Unit = { _, _ -> }, onDeleteShop: (String) -> Unit = {},
    buyerScores: Map<Int, Int> = emptyMap(), isTamil: Boolean = true
) {
    var sub by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0 to "Shops (${shops.size})", 1 to "Compare & ₹→Wt", 2 to "Battery-SOS").forEach { (i, l) -> FilterChip(sub == i, { sub = i }, { Text(l) }) } }
        when (sub) {
            0 -> BuyerSavedShopsScreen(shops, selectedShopId, onSelectShop, onOpenHomeList, onScanNewShopQr, onRenameShop, onDeleteShop)
            1 -> BuyerCompareAndCalcPanel(allProducts, buyerScores, isTamil, observeComparison, computeQty, onSelectShop, onAddFromCompare)
            else -> BatterySosRelayPanel(buyerCart, lastSos, buildSosFrames, onScanSosQr, onClearSos)
        }
    }
}
@Composable private fun BuyerCompareAndCalcPanel(allProducts: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, observeComparison: (Int) -> Flow<List<ShopPriceComparisonRow>>, computeQty: (Double, Long) -> Long, onSelectShop: (String) -> Unit, onAddFromCompare: (String, Int, Long, Long) -> Unit) {
    var selId by remember { mutableStateOf(1) }; var pickOpen by remember { mutableStateOf(false) }; var targetRsStr by remember { mutableStateOf("") }
    val prod = allProducts.firstOrNull { it.productId == selId } ?: allProducts.firstOrNull(); val unit = prod?.unit ?: "kg"
    val rows by remember(selId) { observeComparison(selId) }.collectAsState(initial = emptyList())
    val now = remember(rows) { System.currentTimeMillis() }; val freshRows = remember(rows, now) { rows.filter { it.pricePaise > 0L && (now - it.lastSyncedAt) <= SAVINGS_FRESHNESS_MAX_MS } }
    val cheapest = remember(freshRows, rows) { (freshRows.filter { it.stockStatus > 0 }.minByOrNull { it.pricePaise }) ?: rows.filter { it.pricePaise > 0L && it.stockStatus > 0 }.minByOrNull { it.pricePaise } }
    val savingsPaise = remember(freshRows) { if (freshRows.size >= 2) (freshRows.maxOf { it.pricePaise } - freshRows.minOf { it.pricePaise }).coerceAtLeast(0L) else 0L }
    val targetRs = targetRsStr.toDoubleOrNull() ?: 0.0; val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Multi-Shop Compare & ₹→Weight", "கடை விலை ஒப்பீடு & ₹→எடை"), fontWeight = FontWeight.Bold)
            Text("Item: ${prod?.nameTa ?: ""} • ${prod?.nameEn ?: "#$selId"}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            if (savingsPaise > 0L) Text("Fresh (<48h) Savings: Save up to ${CatalogFilterEngine.formatRs(savingsPaise)}/$unit", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button({ pickOpen = true }, Modifier.weight(1f)) { Text("🔍 Pick Item (${allProducts.size})", fontSize = 12.sp) }
                if (cheapest != null) { val cq = if (targetRs > 0.0) computeQty(targetRs, cheapest.pricePaise) else (if (unit == "kg") 500L else 1000L); FilledTonalButton({ if (cq > 0L) onAddFromCompare(cheapest.shopId, cheapest.productId, cq, cheapest.pricePaise) }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("★ Cheapest", "★ Cheapest"), fontSize = 12.sp) } }
            }
            OutlinedTextField(targetRsStr, { targetRsStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Budget ₹ for Weight Calc (e.g. ₹20)", "Budget ₹ for Weight Calc (e.g. ₹20)")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
        } } }
        if (rows.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("No synced shop sells this item yet. Scan Shop QR first.", "No synced shop sells this item yet. Scan Shop QR first."), Modifier.padding(14.dp)) } }
        else items(rows, key = { "${it.shopId}_${it.productId}" }) { r ->
            val isFresh = (now - r.lastSyncedAt) <= SAVINGS_FRESHNESS_MAX_MS; val isBest = cheapest?.shopId == r.shopId
            val qM = if (targetRs > 0.0 && r.pricePaise > 0L) computeQty(targetRs, r.pricePaise) else 0L
            val st = when (r.stockStatus) { 1 -> "In"; 2 -> "Low"; else -> "Out" }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isBest) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(if (isBest) "★ ${r.shopName}" else r.shopName, fontWeight = FontWeight.Bold); Text("${CatalogFilterEngine.formatRs(r.pricePaise)}/$unit", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                    Text("Grade ${r.qualityGrade} • $st • ${if (isFresh) "Fresh <48h" else ">48h Old"}", style = MaterialTheme.typography.bodySmall)
                    if (qM > 0L) Text("₹$targetRsStr → ${CatalogFilterEngine.formatQty(qM, unit)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { if (qM > 0L && r.stockStatus > 0) Button({ onAddFromCompare(r.shopId, r.productId, qM, r.pricePaise) }) { Text("+ Cart (${CatalogFilterEngine.formatQty(qM, unit)})") }; OutlinedButton({ onSelectShop(r.shopId) }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Open Shop", "Open Shop")) } }
                }
            }
        }
    }
    if (pickOpen) BuyerCartPickerDialog(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biAuto("Pick Product to Compare", "ஒப்பிட பொருள் தேர்வு"), allProducts, scores, isTamil, { it -> selId = it.productId }, { pickOpen = false })
}
@Composable
private fun BatterySosRelayPanel(
    buyerCart: List<BuyerCartItemEntity>,
    lastSos: QrCodec.SosRelayChunk?,
    buildSosFrames: (String) -> List<String>,
    onScanSosQr: () -> Unit, onClearSos: () -> Unit
) {
    var kind by remember { mutableStateOf("B1") }
    // Uses collected List<BuyerCartItemEntity> as remember key (never StateFlow).
    val frames = remember(kind, buyerCart) { buildSosFrames(kind) }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Battery-SOS Emergency QR Relay", "Battery-SOS Emergency QR Relay"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Phone low battery? Hand off Cart or Shop offline via QR.", "Phone low battery? Hand off Cart or Shop offline via QR."), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("B1" to "B1 Cart", "X1" to "X1 Fast-25", "X1_FULL" to "X1 Full Board", "X3" to "X3 Sync").forEach { (k, l) -> FilterChip(kind == k, { kind = k }, { Text(l) }) }
                }
            }
        }
        item {
            if (frames.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Text("No data ready for $kind SOS QR (add cart or shop items first).", Modifier.padding(14.dp)) }
            } else {
                com.mecheri636.offline.qr.MultiFrameQrBox(frames, "SOS QR", 230.dp, { p -> "SOS $kind (${p.length}B)" }, { c, t -> "SOS $kind $c/$t" }, 512, 10.dp)
            }
        }
        item { Button(onClick = onScanSosQr, modifier = Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Scan Incoming SOS QR (X1 / B1 / X3)", "Scan Incoming SOS QR (X1 / B1 / X3)")) } }
        lastSos?.let { s ->
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("Last SOS: ${s.kind} (${s.relaySessionId})", fontWeight = FontWeight.Bold)
                            TextButton(onClick = onClearSos) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Clear", "Clear")) }
                        }
                        Text("Shop: ${s.shopName} (${s.shopId})", style = MaterialTheme.typography.bodySmall)
                        Text(s.body.take(120), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
