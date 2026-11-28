package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong
private val DAY_1_STAPLE_IDS = listOf(1, 3, 4, 5, 7, 11, 14, 28, 35, 61, 66, 77)
@Composable fun SellerSpeedPosScreen(
    shopName: String, activeSlot: String, slotCounts: Map<String, Int>, draftRows: List<PosDraftEntity>,
    allCatalog: List<CatalogDisplayItem>, customers: List<CustomerUdhaarEntity>, eveningModeOn: Boolean,
    clockDriftDetected: Boolean, onSelectSlot: (String) -> Unit, onToggleEveningMode: () -> Unit,
    onAddOrUpdateItem: (Int, Long, Long?) -> Unit, onAddMiscItem: (String, Long) -> Unit,
    onRemoveDraftRow: (Long) -> Unit, onClearSlot: (String) -> Unit, onAddUdhaarCustomer: (String, String, (Long) -> Unit) -> Unit,
    buildUpiQr: (Long, String) -> String?, onCheckout: (String, String, Long, Long, Long, String, Boolean) -> Unit,
    onExitPos: () -> Unit, sellerScores: Map<Int, Int> = emptyMap(), isTamil: Boolean = true
) {
    val catalogMap = remember(allCatalog) { allCatalog.associateBy { it.productId } }
    val enabledList = remember(allCatalog) { allCatalog.filter { it.isEnabledInShop }.ifEmpty { allCatalog } }
    val top12 = remember(enabledList, allCatalog) { val hs = enabledList.any { it.orderCount > 0 }; if (hs) enabledList.sortedByDescending { it.orderCount }.take(12) else DAY_1_STAPLE_IDS.mapNotNull { id -> allCatalog.firstOrNull { it.productId == id } }.ifEmpty { enabledList.take(12) } }
    var keypadItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }; var showPicker by remember { mutableStateOf(false) }
    var showMisc by remember { mutableStateOf(false) }; var showCheckout by remember { mutableStateOf(false) }; var showFlipView by remember { mutableStateOf(false) }
    fun effectiveRowPaise(row: PosDraftEntity): Long { row.overrideLineTotalPaise?.let { return it }; val p = catalogMap[row.productId]; val b = SellerOperationsEngine.computeLinePaise(row.qtyMilli, row.unitPricePaise); return if (eveningModeOn && p?.isPerishable == true) ((b * 80L) + 50L) / 100L else b }
    val billPaise = remember(draftRows, eveningModeOn, catalogMap) { draftRows.sumOf(::effectiveRowPaise) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Walk-In POS", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { FilledTonalButton({ showPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text("🔍 Pick All", fontSize = 11.sp) }; TextButton(onExitPos) { Text("← Catalog") } }
        }
        PosSlotBar(activeSlot, slotCounts, eveningModeOn, clockDriftDetected, onSelectSlot, onToggleEveningMode, { showMisc = true }, { showFlipView = true }, draftRows.isNotEmpty())
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { top12.forEach { it -> AssistChip({ keypadItem = it }, leadingIcon = { ProductVectorIcon(it.productId, it.nameEn, 18) }, label = { Text(it.nameTa.ifBlank { it.nameEn }, fontSize = 11.sp, maxLines = 1) }) } }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (draftRows.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text("Tap '🔍 Pick All', a staple chip above, or '+ இதர ₹' to start billing.", Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall) } }
            items(draftRows, key = { it.id }) { row ->
                val prod = catalogMap[row.productId]; val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
                val isMisc = row.customLabel.isNotBlank() || prod == null; val lbl = if (row.customLabel.isNotBlank()) row.customLabel else (prod?.nameTa ?: "#${row.productId}")
                val pTag = if (row.overrideLineTotalPaise != null) " • Kooru" else if (eveningModeOn && prod?.isPerishable == true) " • -20%" else ""
                var prev by remember { mutableStateOf<String?>(null) }; val presets = remember(unit) { if (unit == "kg") TouchPresets.WEIGHT_KG else TouchPresets.QTY_UNIT }
                val ci = presets.indexOfFirst { it.second >= row.qtyMilli }.let { if (it < 0) presets.lastIndex else it }
                Card(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { onRemoveDraftRow(row.id) }).clickable(enabled = !isMisc) { keypadItem = prod }) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(lbl, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text("${CatalogFilterEngine.formatRs(row.unitPricePaise)}/$unit$pTag", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (!isMisc) Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(26.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.fillMaxHeight().width(24.dp).instantTapOrHoldRepeat { val nq = row.qtyMilli - step; if (nq <= 0L) onRemoveDraftRow(row.id) else onAddOrUpdateItem(row.productId, nq, null) }, contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold) }; Box(Modifier.fillMaxHeight().touchHoldSlideScrub(presets, ci, { keypadItem = prod }, { prev = it }, { v -> onAddOrUpdateItem(row.productId, v, null) }).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) { Text(prev ?: CatalogFilterEngine.formatQty(row.qtyMilli, unit), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp) }; Box(Modifier.fillMaxHeight().width(24.dp).instantTapOrHoldRepeat { onAddOrUpdateItem(row.productId, row.qtyMilli + step, null) }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold) } } }
                        Spacer(Modifier.width(6.dp)); Text(CatalogFilterEngine.formatRs(effectiveRowPaise(row)), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                        TextButton({ onRemoveDraftRow(row.id) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(28.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Column { Text("Total (${draftRows.size} items)", style = MaterialTheme.typography.labelSmall); Text(CatalogFilterEngine.formatRs(billPaise), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton({ onClearSlot(activeSlot) }, enabled = draftRows.isNotEmpty()) { Text("Clear") }; Button({ showCheckout = true }, enabled = draftRows.isNotEmpty() && billPaise > 0L) { Text("Pay / பில்", fontWeight = FontWeight.Bold) } } } }
    }
    if (showPicker) Dialog({ showPicker = false }) { Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(if (isTamil) "பொருள் தேர்வு" else "Pick POS Item", fontWeight = FontWeight.Bold); TextButton({ showPicker = false }) { Text("✕") } }; UnifiedWheelSearchPicker(enabledList, sellerScores, isTamil, { it -> keypadItem = it; showPicker = false }) } } }
    keypadItem?.let { item -> val stepMode = item.unitStepMode.ifBlank { CatalogMetadataV3.resolveStepMode(item.productId, item.unit) }; PosWeightKeypadDialog(item.nameTa.ifBlank { item.nameEn }, item.unit, stepMode, item.pricePaise, item.defBundleMilli, { qM, ovP -> onAddOrUpdateItem(item.productId, qM, ovP); PosSoundFeedback.beepAdd(); keypadItem = null }, { keypadItem = null }) }
    if (showMisc) {
        var mLabel by remember { mutableStateOf("") }; var mRs by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMisc = false },
            title = { Text("➕ இதர (Misc ₹)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(mLabel, { mLabel = it }, label = { Text("Label (e.g. Bag / Carry)") }, singleLine = true)
                    OutlinedTextField(mRs, { mRs = it }, label = { Text("Amount ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            dismissButton = { TextButton({ showMisc = false }) { Text("Cancel") } },
            confirmButton = {
                Button({ val p = ((mRs.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong(); if (p > 0L) { onAddMiscItem(mLabel.trim().ifBlank { "இதர" }, p); PosSoundFeedback.beepAdd(); showMisc = false } }) { Text("Add") }
            }
        )
    }
    if (showCheckout) {
        PosCheckoutDialog(billPaise, customers, buildUpiQr, onAddUdhaarCustomer, { mode, cashP, upiP, custId, utr -> onCheckout(activeSlot, mode, cashP, upiP, custId, utr, eveningModeOn); showCheckout = false }, { showCheckout = false })
    }
    if (showFlipView) {
        GiantBuyerBillFlipDialog(shopName, draftRows, { r -> if (r.customLabel.isNotBlank()) r.customLabel else (catalogMap[r.productId]?.nameTa ?: "#${r.productId}") }, billPaise, buildUpiQr(billPaise, shopName), { showFlipView = false })
    }
}
