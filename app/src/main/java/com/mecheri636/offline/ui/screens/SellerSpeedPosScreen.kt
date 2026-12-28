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
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.StockWarningLevel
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
    onExitPos: () -> Unit, sellerScores: Map<Int, Int> = emptyMap(), isTamil: Boolean = true,
    strictStockMode: Boolean = false, reservedByProduct: Map<Int, Long> = emptyMap(),
    eveningDiscountPercent: Int = 20, eveningModeEnabled: Boolean = true, buyerFlipViewEnabled: Boolean = true,
    tareWeightEnabled: Boolean = true, tarePresetsGrams: List<Int> = listOf(150, 200),
    kooruButtonsEnabled: Boolean = false, kooruPresetsRs: List<Int> = listOf(10, 20, 50),
    onAddOrUpdateItemWithTier: ((Int, Long, Long?, String) -> Unit)? = null,
    reservedByProductTier: Map<Pair<Int, String>, Long> = emptyMap(),
    onAddOrUpdateItemMerged: ((Int, Long, Long?, String, Boolean) -> Unit)? = null,
    onSetItemAllTiers: ((Int, List<PosTierBatchLine>) -> Unit)? = null,
    activeCashier: String = "Owner",
    cashierRoster: List<Pair<String, String>> = listOf("Owner" to ""),
    onSwitchCashierWithPin: ((String, String) -> Pair<Boolean, String>)? = null,
    onOpenBarcodeScanner: (() -> Unit)? = null,
    upsellSuggestions: List<com.mecheri636.offline.domain.UpsellSuggestion> = emptyList(),
    onRepeatLastBill: ((Long, String) -> Unit)? = null
) {
    val catalogMap = remember(allCatalog) { allCatalog.associateBy { it.productId } }
    val enabledList = remember(allCatalog) { allCatalog.filter { it.isEnabledInShop }.ifEmpty { allCatalog } }
    val top12 = remember(enabledList, allCatalog) { val hs = enabledList.any { it.orderCount > 0 }; if (hs) enabledList.sortedByDescending { it.orderCount }.take(12) else DAY_1_STAPLE_IDS.mapNotNull { id -> allCatalog.firstOrNull { it.productId == id } }.ifEmpty { enabledList.take(12) } }
    var keypadItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }; var keypadTier by remember { mutableStateOf<String?>(null) }; var keypadIsEdit by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var showMisc by remember { mutableStateOf(false) }; var showCheckout by remember { mutableStateOf(false) }; var showFlipView by remember { mutableStateOf(false) }
    var showForceSellDialog by remember { mutableStateOf(false) }
    var showShiftDlg by remember { mutableStateOf(false) }
    val posCtx = androidx.compose.ui.platform.LocalContext.current
    val sttCorpus = remember(posCtx) { com.mecheri636.offline.domain.TamilTanglishCorpusLoader.loadFromAssets(posCtx) }
    var aliasVer by remember { mutableIntStateOf(0) }
    val personalAliases = remember(posCtx, aliasVer) { com.mecheri636.offline.domain.LocalVoiceAliasStore.getAll(posCtx) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var voicePluText by remember { mutableStateOf("") }
    var showRepeatDlg by remember { mutableStateOf(false) }
    val parsedVoice = remember(voicePluText, allCatalog, sttCorpus, personalAliases) {
        if (voicePluText.isBlank()) null else com.mecheri636.offline.domain.OfflineVoicePosParser.parse(voicePluText, allCatalog, sttCorpus, personalAliases)
    }
    fun rowTierOf(r: PosDraftEntity): String = if (r.productId > 0 && r.customLabel.startsWith("@T:")) r.customLabel.removePrefix("@T:").take(1) else "A"
    fun checkItemTierStock(pr: CatalogDisplayItem, tKey: String, reqMilli: Long): com.mecheri636.offline.domain.StockCheckResult {
        val pt = EmojiVisualCodec.decode(pr.varietyTag, pr.stockQtyMilli)
        val tracked = pt.hasTrackedTierStock || pr.stockQtyMilli > 0L || pr.stockStatus == 0
        val stk = if (pr.stockStatus == 0 || !EmojiVisualCodec.isTierAvail(pt, tKey)) 0L else EmojiVisualCodec.tierStockMilli(pt, tKey, pr.stockQtyMilli)
        return AccountingMath.evaluateTierStock(stk, tracked, 2000L, reqMilli)
    }
    val slotExceeds = remember(draftRows, catalogMap, reservedByProductTier) {
        draftRows.filter { it.productId > 0 }.map { it.productId to rowTierOf(it) }.distinct().mapNotNull { (pid, tk) ->
            val pr = catalogMap[pid] ?: return@mapNotNull null
            val req = reservedByProductTier[pid to tk] ?: draftRows.filter { it.productId == pid && rowTierOf(it) == tk }.sumOf { it.qtyMilli }
            val chk = checkItemTierStock(pr, tk, req)
            if (chk.level == StockWarningLevel.EXCEEDS_STOCK) pr to chk else null
        }
    }
    fun effectiveRowPaise(row: PosDraftEntity): Long {
        val p = catalogMap[row.productId]
        val base = row.overrideLineTotalPaise ?: SellerOperationsEngine.computeLinePaise(row.qtyMilli, row.unitPricePaise)
        return if (row.productId > 0 && eveningModeEnabled && eveningModeOn && eveningDiscountPercent > 0 && p?.isPerishable == true) AccountingMath.applyEveningDiscountPaise(base, eveningDiscountPercent) else base
    }
    val billPaise = remember(draftRows, eveningModeOn, catalogMap) { draftRows.sumOf(::effectiveRowPaise) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("POS", "POS"), fontWeight = FontWeight.Bold, fontSize = 15.sp); if (onSwitchCashierWithPin != null) OutlinedButton({ showShiftDlg = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("👤 $activeCashier", fontSize = 11.sp, maxLines = 1) } }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { FilledTonalButton({ showPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🔍 Pick All", "🔍 Pick All"), fontSize = 11.sp) }; TextButton(onExitPos) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("← Catalog", "← Catalog")) } }
        }
        PosSlotBar(activeSlot, slotCounts, eveningModeEnabled && eveningModeOn, clockDriftDetected, onSelectSlot, { if (eveningModeEnabled) onToggleEveningMode() }, { showMisc = true }, { if (buyerFlipViewEnabled) showFlipView = true }, draftRows.isNotEmpty() && buyerFlipViewEnabled, eveningModeEnabled, eveningDiscountPercent)
        if (onOpenBarcodeScanner != null || onRepeatLastBill != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { showVoiceSheet = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("🎤", fontSize = 15.sp)
                }
                OutlinedTextField(
                    value = voicePluText,
                    onValueChange = { voicePluText = it },
                    placeholder = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🎙️ Voice / PLU (1*500, 2kg tomato)", "🎙️ Voice / PLU (1*500, 2kg தக்காளி)"), fontSize = 11.sp, maxLines = 1) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (onOpenBarcodeScanner != null) {
                    FilledTonalButton(onOpenBarcodeScanner, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(44.dp)) {
                        Text("📊", fontSize = 14.sp)
                    }
                }
                if (onRepeatLastBill != null && customers.isNotEmpty()) {
                    OutlinedButton({ showRepeatDlg = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(44.dp)) {
                        Text("↻", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (showVoiceSheet) {
                VoiceDisambiguationSheet(
                    initialQuery = voicePluText,
                    catalog = allCatalog,
                    corpusEntries = sttCorpus,
                    onConfirmLines = { confirmed ->
                        confirmed.forEach { ln ->
                            if (onAddOrUpdateItemWithTier != null) onAddOrUpdateItemWithTier(ln.productId, ln.qtyMilli, ln.overridePaise, ln.tierKey)
                            else onAddOrUpdateItem(ln.productId, ln.qtyMilli, ln.overridePaise)
                        }
                        voicePluText = ""
                    },
                    onAliasLearned = { aliasVer++ },
                    onDismiss = { showVoiceSheet = false }
                )
            }
            parsedVoice?.let { pv ->
                if (pv.lines.isNotEmpty() || pv.unmatchedTokens.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (pv.lines.isNotEmpty()) {
                            Button({
                                pv.lines.forEach { ln ->
                                    if (onAddOrUpdateItemMerged != null) onAddOrUpdateItemMerged(ln.productId, ln.qtyMilli, ln.overridePaise, ln.tierKey, ln.overridePaise == null)
                                    else onAddOrUpdateItem(ln.productId, ln.qtyMilli, ln.overridePaise)
                                }
                                PosSoundFeedback.beepAdd()
                                voicePluText = ""
                            }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) {
                                Text("✅ Add (${pv.lines.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        pv.lines.forEach { ln ->
                            AssistChip({}, { Text("${ln.displayName} ${CatalogFilterEngine.formatQty(ln.qtyMilli, ln.unit)} ${CatalogFilterEngine.formatRs(ln.estimatedPaise)}", fontSize = 10.sp) })
                        }
                        if (pv.unmatchedTokens.isNotEmpty()) {
                            Text("? ${pv.unmatchedTokens.joinToString(" ")}", fontSize = 10.sp, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { top12.forEach { it -> val st = AccountingMath.evaluateSlotStock(it.stockQtyMilli, 2000L, reservedByProduct[it.productId] ?: 0L, false).level; val dot = when (st) { StockWarningLevel.EXCEEDS_STOCK -> " 🔴"; StockWarningLevel.LOW_STOCK -> " 🟠"; else -> "" }; AssistChip({ keypadItem = it; keypadTier = null; keypadIsEdit = false }, leadingIcon = { ProductVectorIcon(it.productId, it.nameEn, 18) }, label = { Text("${PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa)}$dot", fontSize = 11.sp, maxLines = 1) }) } }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (draftRows.isEmpty()) item { Card(Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Tap '🔍 Pick All', a staple chip above, or '+ Misc ₹' to start billing.", "'🔍 Pick All', விரைவு பொருள் அல்லது '+ இதர ₹' தட்டி பில் தொடங்கவும்."), Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall) } }
            items(draftRows, key = { it.id }) { row ->
                val prod = catalogMap[row.productId]; val unit = prod?.unit ?: "kg"; val step = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.stepMilliFor(unit, prod?.categoryCode.orEmpty(), prod?.unitStepMode.orEmpty())
                val isMisc = row.productId <= 0 || prod == null; val rowTier = if (row.customLabel.startsWith("@T:")) row.customLabel.removePrefix("@T:").take(1) else "A"; val lbl = if (isMisc) row.customLabel.ifBlank { "இதர" } else (prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${row.productId}")
                val effRowUnitP = if (!isMisc && prod != null) { val ptR = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli); EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, ptR, rowTier, row.qtyMilli, prod.bulkMinQtyMilli, prod.bulkPricePaise).first } else row.unitPricePaise
                    val pTag = if (rowTier != "A") " • ${EmojiVisualCodec.uiFor(rowTier).icon}" else if (eveningModeEnabled && eveningModeOn && eveningDiscountPercent > 0 && prod?.isPerishable == true) " • Evening -${eveningDiscountPercent.coerceIn(0, 90)}%" else if (row.overrideLineTotalPaise != null) " • Exact ₹" else ""
                var prev by remember { mutableStateOf<String?>(null) }; val presets = remember(unit, prod?.categoryCode, prod?.unitStepMode) { com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.presetsFor(unit, prod?.categoryCode.orEmpty(), prod?.unitStepMode.orEmpty()) }
                val ci = presets.indexOfFirst { it.second >= row.qtyMilli }.let { if (it < 0) presets.lastIndex else it }
                Card(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { onRemoveDraftRow(row.id) }).clickable(enabled = !isMisc) { keypadItem = prod; keypadTier = rowTier; keypadIsEdit = true }) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        val rowChk = if (!isMisc && prod != null) checkItemTierStock(prod, rowTier, reservedByProductTier[row.productId to rowTier] ?: row.qtyMilli) else null; Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { if (!isMisc) TierCanvasBadge(rowTier, sizeDp = 18.dp); Text(lbl, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1) }; Text("${CatalogFilterEngine.formatRs(effRowUnitP)}/$unit$pTag", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); if (rowChk?.level == StockWarningLevel.EXCEEDS_STOCK) Text("⚠ Short ${CatalogFilterEngine.formatQty(rowChk.shortfallMilli, unit)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) else if (rowChk?.level == StockWarningLevel.LOW_STOCK) Text("Low: ${CatalogFilterEngine.formatQty(rowChk.remainingAfterMilli, unit)} left", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE65100)) }
                        if (!isMisc) Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(26.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.fillMaxHeight().width(24.dp).instantTapOrHoldRepeat { val nq = row.qtyMilli - step; if (nq <= 0L) onRemoveDraftRow(row.id) else if (onAddOrUpdateItemWithTier != null) onAddOrUpdateItemWithTier(row.productId, nq, null, rowTier) else onAddOrUpdateItem(row.productId, nq, null) }, contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold) }; Box(Modifier.fillMaxHeight().touchHoldSlideScrub(presets, ci, { keypadItem = prod; keypadTier = rowTier; keypadIsEdit = true }, { prev = it }, { v -> if (onAddOrUpdateItemWithTier != null) onAddOrUpdateItemWithTier(row.productId, v, null, rowTier) else onAddOrUpdateItem(row.productId, v, null) }).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) { Text(prev ?: CatalogFilterEngine.formatQty(row.qtyMilli, unit), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp) }; Box(Modifier.fillMaxHeight().width(24.dp).instantTapOrHoldRepeat { if (onAddOrUpdateItemWithTier != null) onAddOrUpdateItemWithTier(row.productId, row.qtyMilli + step, null, rowTier) else onAddOrUpdateItem(row.productId, row.qtyMilli + step, null) }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold) } } }
                        Spacer(Modifier.width(6.dp)); Text(CatalogFilterEngine.formatRs(effectiveRowPaise(row)), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                        TextButton({ onRemoveDraftRow(row.id) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.height(28.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        if (upsellSuggestions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("💡", fontSize = 12.sp)
                upsellSuggestions.forEach { u ->
                    AssistChip({
                        val q = catalogMap[u.productId]?.defBundleMilli?.takeIf { it > 0L } ?: if (u.unit == "kg") 250L else 1000L
                        if (onAddOrUpdateItemMerged != null) onAddOrUpdateItemMerged(u.productId, q, null, "A", true)
                        else onAddOrUpdateItem(u.productId, q, null)
                        PosSoundFeedback.beepAdd()
                    }, { Text("+ ${u.name} (${u.confidencePct}%)", fontSize = 10.sp) })
                }
            }
        }
        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Column { Text("Total (${draftRows.size} items)", style = MaterialTheme.typography.labelSmall); Text(CatalogFilterEngine.formatRs(billPaise), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton({ onClearSlot(activeSlot) }, enabled = draftRows.isNotEmpty()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Clear", "Clear")) }; Button({ if (slotExceeds.isNotEmpty()) showForceSellDialog = true else showCheckout = true }, enabled = draftRows.isNotEmpty() && billPaise > 0L) { Text(if (slotExceeds.isNotEmpty()) "⛔ Stock" else com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Pay", "பில்"), fontWeight = FontWeight.Bold) } } } }
    }
    if (showPicker) {
        var useAz by remember { mutableStateOf(!isTamil) }
        var pQuery by remember { mutableStateOf("") }
        var pLetter by remember { mutableStateOf<String?>(null) }
        val pLetters = remember(enabledList) { com.mecheri636.offline.domain.AZIndexHelper.letterCounts(enabledList, { it.nameEn }, { it.nameTa }) }
        val pFiltered = remember(enabledList, pQuery, pLetter) { com.mecheri636.offline.domain.AZIndexHelper.filterAndSortAZ(enabledList, pLetter, pQuery, { it.nameEn }, { it.nameTa }) }
        Dialog({ showPicker = false }) {
            Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Pick POS Item", "பொருள் தேர்வு"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(useAz, { useAz = !useAz }, { Text(if (useAz) "A-Z" else "அ-ன", fontSize = 10.sp) })
                            TextButton({ showPicker = false }, contentPadding = PaddingValues(0.dp)) { Text("✕") }
                        }
                    }
                    if (!useAz) {
                        UnifiedWheelSearchPicker(enabledList, sellerScores, isTamil, { it -> keypadItem = it; keypadTier = null; keypadIsEdit = false; showPicker = false })
                    } else {
                        CompactSearchAndAZBar(pQuery, { pQuery = it }, pLetters, pLetter, { pLetter = it }, "🔍 Search POS Item A-Z")
                        LazyColumn(Modifier.weight(1f, false).heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(pFiltered, key = { it.productId }) { it ->
                                Card(Modifier.fillMaxWidth().clickable { keypadItem = it; keypadTier = null; keypadIsEdit = false; showPicker = false }) {
                                    Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text(PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text("${CatalogFilterEngine.formatRs(it.pricePaise)}/${it.unit}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showShiftDlg && onSwitchCashierWithPin != null) PosShiftSwitcherDialog(activeCashier, cashierRoster, onSwitchCashierWithPin) { showShiftDlg = false }
    keypadItem?.let { item ->
        val stepMode = item.unitStepMode.ifBlank { CatalogMetadataV3.resolveStepMode(item.productId, item.unit) }
        val slotTierQtys = draftRows.filter { it.productId == item.productId }
            .groupBy { rowTierOf(it) }
            .mapValues { (_, rows) -> rows.sumOf { it.qtyMilli } }
        val curQ = slotTierQtys[keypadTier ?: "A"] ?: 0L
        val resMap = listOf("A", "B", "C", "D").associateWith { tk ->
            val allRes = reservedByProductTier[item.productId to tk] ?: 0L
            val thisSlotQ = slotTierQtys[tk] ?: 0L
            (allRes - thisSlotQ).coerceAtLeast(0L)
        }
        PosWeightKeypadDialog(
            PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa),
            item.unit, stepMode, item.pricePaise, curQ,
            { qM, ovP -> if (onAddOrUpdateItemMerged != null) onAddOrUpdateItemMerged(item.productId, qM, ovP, "A", !keypadIsEdit) else onAddOrUpdateItem(item.productId, qM, ovP); PosSoundFeedback.beepAdd(); keypadItem = null },
            { keypadItem = null },
            tareWeightEnabled, tarePresetsGrams, kooruButtonsEnabled, kooruPresetsRs,
            item.varietyTag, item.stockQtyMilli, item.bulkMinQtyMilli, item.bulkPricePaise,
            initialTierKey = keypadTier, reservedByTier = resMap, stockStatus = item.stockStatus,
            initialTierQtys = slotTierQtys,
            onConfirmAllTiers = if (onSetItemAllTiers != null) { batch ->
                onSetItemAllTiers(item.productId, batch)
                PosSoundFeedback.beepAdd()
                keypadItem = null
            } else null
        ) { qM, ovP, tK ->
            if (onAddOrUpdateItemMerged != null) onAddOrUpdateItemMerged(item.productId, qM, ovP, tK, !keypadIsEdit)
            else if (onAddOrUpdateItemWithTier != null) onAddOrUpdateItemWithTier(item.productId, qM, ovP, tK)
            else onAddOrUpdateItem(item.productId, qM, ovP)
            PosSoundFeedback.beepAdd(); keypadItem = null
        }
    }
    if (showMisc) {
        var mLabel by remember { mutableStateOf("") }; var mRs by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMisc = false },
            title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("➕ Misc ₹", "➕ இதர ₹")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(mLabel, { mLabel = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Label (e.g. Bag / Carry)", "Label (e.g. Bag / Carry)")) }, singleLine = true)
                    OutlinedTextField(mRs, { mRs = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Amount ₹", "Amount ₹")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            dismissButton = { TextButton({ showMisc = false }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } },
            confirmButton = {
                Button({ val p = AccountingMath.safeRsToPaise(AccountingMath.safeParseDecimal(mRs) ?: 0.0); if (p > 0L) { onAddMiscItem(mLabel.trim().ifBlank { "இதர" }, p); PosSoundFeedback.beepAdd(); showMisc = false } }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Add", "Add")) }
            }
        )
    }
    if (showForceSellDialog) AlertDialog({ showForceSellDialog = false }, title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚠ Stock Shortfall", "⚠ இருப்பு குறைவு")) }, text = { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Open POS slots exceed logged stock:", "Open POS slots exceed logged stock:"), style = MaterialTheme.typography.bodySmall); slotExceeds.forEach { (pr, chk) -> Text("• ${PanIndiaProduceNames.displayName(pr.productId, pr.nameEn, pr.nameTa)}: Short ${CatalogFilterEngine.formatQty(chk.shortfallMilli, pr.unit)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error) }; Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Reduce quantity or restock before billing.", "Reduce quantity or restock before billing."), style = MaterialTheme.typography.labelSmall) } }, confirmButton = { Button({ showForceSellDialog = false }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("OK", "OK")) } })
    if (showCheckout) {
        PosCheckoutDialog(billPaise, customers, buildUpiQr, onAddUdhaarCustomer, { mode, cashP, upiP, custId, utr -> onCheckout(activeSlot, mode, cashP, upiP, custId, utr, eveningModeOn); showCheckout = false }, { showCheckout = false })
    }
    if (showRepeatDlg && onRepeatLastBill != null) {
        AlertDialog(
            onDismissRequest = { showRepeatDlg = false },
            title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("↻ Repeat Customer's Last Bill", "↻ Repeat Customer's Last Bill"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(customers, key = { it.customerId }) { c ->
                        Card(Modifier.fillMaxWidth().clickable { onRepeatLastBill(c.customerId, c.alias); showRepeatDlg = false }) {
                            Row(Modifier.fillMaxWidth().padding(9.dp), Arrangement.SpaceBetween) {
                                Text(c.alias, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(c.areaNote.ifBlank { "Tap to load" }, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ showRepeatDlg = false }) { Text("Close") } }
        )
    }
    if (showFlipView) {
        com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code.let { lc -> GiantBuyerBillFlipDialog(shopName, draftRows, { r -> if (r.productId <= 0) r.customLabel.ifBlank { "Misc" } else (catalogMap[r.productId]?.let { PanIndiaProduceNames.nameForCode(lc, it.productId, it.nameEn, it.nameTa) } ?: "#${r.productId}") }, billPaise, buildUpiQr(billPaise, shopName), { showFlipView = false }) }
    }
}
