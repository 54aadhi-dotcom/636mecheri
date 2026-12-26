package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.catalog.*
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.qr.QrBitmapGenerator
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun SellerShopSetupCard(existing: SellerProfileEntity?, onSave: (String, String, String, String) -> Unit, onSaveWithType: ((String, String, String, String, String) -> Unit)? = null) {
    var selectedTypes by remember(existing) { mutableStateOf(com.mecheri636.offline.ui.catalog.ShopTypeRegistry.parseCodes(existing?.shopType)) }
    var name by remember(existing) { mutableStateOf(existing?.shopName ?: "") }
    var area by remember(existing) { mutableStateOf(existing?.shopArea ?: "") }
    var upi by remember(existing) { mutableStateOf(existing?.upiVpa ?: "") }
    var payee by remember(existing) { mutableStateOf(existing?.upiPayeeName ?: "") }
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Create Your Offline Shop", "உங்கள் ஆஃப்லைன் கடை"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Pick your shop type(s). Items start hidden until you tap + Add.", "உங்கள் கடை வகையைத் தேர்ந்தெடுக்கவும். தேவைப்படும் பொருட்களை + Add செய்து கொள்ளலாம்."), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.mecheri636.offline.ui.catalog.ShopTypeOption.values().forEach { opt ->
                    val picked = opt.code in selectedTypes
                    FilterChip(
                        selected = picked,
                        onClick = { selectedTypes = if (picked && selectedTypes.size > 1) selectedTypes - opt.code else selectedTypes + opt.code },
                        label = { Text("${opt.icon} ${com.mecheri636.offline.ui.catalog.PanIndiaStrings.shopTypeText(opt.code)}", fontSize = 11.sp) }
                    )
                }
            }
            OutlinedTextField(name, { name = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Shop Name", "கடை பெயர்")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            SmartSuggestTextField(area, { area = it }, com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Area", "பகுதி"), suggestions = remember(area) { AutoSuggestCatalog.buildRanked(SuggestField.SHOP_AREA, query = area) })
            SmartSuggestTextField(upi, { upi = it }, "Shop UPI ID (Optional, e.g. shop@okaxis)", suggestions = remember { AutoSuggestCatalog.buildRanked(SuggestField.UPI_HANDLE) }, onPickSuggestion = { c -> upi = AutoSuggestCatalog.applyUpiHandle(upi, c.value) })
            OutlinedTextField(payee, { payee = it }, label = { Text("UPI Payee Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { val st = com.mecheri636.offline.ui.catalog.ShopTypeRegistry.encodeCodes(selectedTypes); if (onSaveWithType != null) onSaveWithType(name, area, upi, payee, st) else onSave(name, area, upi, payee) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save Shop (100% Offline)", "கடையைச் சேமி (100% Offline)"))
            }
        }
    }
}

@Composable
fun SellerLiveBoardQrScreen(profile: SellerProfileEntity, frames: List<String>, onSaveUpi: (String, String) -> Unit, onOpenCartScanner: () -> Unit, isAdminLocked: Boolean = false, onRequestUnlock: () -> Unit = {}, onExportWallPosterPdf: (() -> Unit)? = null) {
    val L = PanIndiaStrings.current()
    var editUpi by remember { mutableStateOf(false) }
    LaunchedEffect(isAdminLocked) { if (isAdminLocked) editUpi = false }
    var vpa by remember(profile.upiVpa) { mutableStateOf(profile.upiVpa) }
    var payee by remember(profile.upiPayeeName) { mutableStateOf(profile.upiPayeeName.ifBlank { profile.shopName }) }
    LazyColumn(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${profile.shopName} (${profile.shopId})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("🏪 ${L.shopQr}")
            }
        }
        item {
            if (frames.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Text("Add 1+ item with ₹ price > 0 in Catalog to build QR.", Modifier.padding(16.dp)) }
            } else {
                com.mecheri636.offline.qr.MultiFrameQrBox(frames, "Shop QR", 270.dp, { p -> if (p.startsWith("S1:")) "🏪 Shop QR" else "🏪 Shop QR" }, { c, t -> "Frame $c/$t" }, 512, 12.dp, 4.dp)
            }
        }
        item { Button(onClick = onOpenCartScanner, modifier = Modifier.fillMaxWidth()) { Text("📷 ${L.scanCart}") } }
        if (onExportWallPosterPdf != null && frames.isNotEmpty()) {
            item {
                OutlinedButton(onClick = onExportWallPosterPdf, modifier = Modifier.fillMaxWidth()) {
                    Text("📲 " + com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Wall Poster PDF (A4)", "சுவர் போஸ்டர் PDF (A4)"))
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Shop UPI ID", "கடை UPI"), fontWeight = FontWeight.Bold); Text(profile.upiVpa.ifBlank { "Not set (Cash only)" }, style = MaterialTheme.typography.bodySmall) }
                        TextButton({ if (isAdminLocked) onRequestUnlock() else editUpi = !editUpi }) { Text(if (isAdminLocked) "🔒 Edit" else if (editUpi) "Close" else "Edit") }
                    }
                    if (editUpi && !isAdminLocked) {
                        SmartSuggestTextField(vpa, { vpa = it }, "UPI ID (shop@bank)", suggestions = remember { AutoSuggestCatalog.buildRanked(SuggestField.UPI_HANDLE) }, onPickSuggestion = { c -> vpa = AutoSuggestCatalog.applyUpiHandle(vpa, c.value) })
                        OutlinedTextField(payee, { payee = it }, label = { Text("Payee Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button({ onSaveUpi(vpa, payee); editUpi = false }, modifier = Modifier.fillMaxWidth()) { Text("Save Shop UPI") }
                    }
                }
            }
        }
    }
}

@Composable
fun SellerCounterPackingScreen(
    summary: CounterPackingSummary, receiptQr: String?, buildDynamicUpiQr: (Long, String) -> String?,
    onConfirmPacked: (Double?, String, Double?, Double?, String, String) -> Unit, onDone: () -> Unit,
    allSellerItems: List<CatalogDisplayItem> = emptyList(), sellerScores: Map<Int, Int> = emptyMap(),
    isTamil: Boolean = true, onAddPackingLine: (CatalogDisplayItem) -> Unit = {},
    onEditPackingLine: (Int, Long, Long) -> Unit = { _, _, _ -> }, onDeletePackingLine: (Int) -> Unit = {},
    onParkOrder: (() -> Unit)? = null,
    onEditPackingLineWithTier: ((Int, String, Long, Long) -> Unit)? = null,
    onDeletePackingLineWithTier: ((Int, String) -> Unit)? = null,
    receiptQrFrames: List<String> = emptyList()
) {
    val L = PanIndiaStrings.current()
    val defRs = remember(summary.activeBillPaise) { String.format(Locale.US, "%.2f", summary.activeBillPaise / 100.0) }
    var payMode by remember(summary.buyerAlias, summary.isWrongShop) { mutableStateOf("CASH") }
    var collStr by remember(summary.buyerAlias, summary.isWrongShop) { mutableStateOf("") }
    var cashStr by remember(summary.buyerAlias, summary.isWrongShop) { mutableStateOf("") }
    var upiStr by remember(summary.buyerAlias, summary.isWrongShop) { mutableStateOf("") }
    var varReason by remember(summary.buyerAlias, summary.isWrongShop) { mutableStateOf("ROUND_OFF") }
    var utrNote by remember(summary.buyerAlias, summary.isWrongShop) { mutableStateOf("") }
    var splitPct by remember(summary.activeBillPaise) { mutableIntStateOf(50) }; var splitLocked by remember { mutableStateOf(true) }
    var showAddDlg by remember { mutableStateOf(false) }; var editLine by remember { mutableStateOf<CounterPackingLine?>(null) }
    var packedKeys by remember(summary.sessionId) { mutableStateOf(setOf<String>()) }; var tap1Key by remember { mutableStateOf<String?>(null) }; var tap1All by remember { mutableStateOf(false) }
    LaunchedEffect(summary.activeBillPaise) { collStr = "" }
    val hazardLines = remember(summary.lines) {
        summary.lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && (it.nameEn.contains("⚠") || it.nameTa.contains("⚠")) }
    }
    LaunchedEffect(summary.sessionId, hazardLines.size, receiptQr) {
        if (hazardLines.isNotEmpty() && receiptQr == null) {
            com.mecheri636.offline.voice.OfflineTtsManager.playHazardDoubleBeep()
        }
    }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    if (summary.isWrongShop) { Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) { Text("WARNING: Cart QR belongs to a DIFFERENT shop!\nஎச்சரிக்கை: இது வேறொரு கடைக்கான QR!", Modifier.padding(16.dp), fontWeight = FontWeight.Bold) }; Button(onDone) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Back", "திரும்பு")) } }; return }
    val O = PanIndiaStrings.orgCurrent()
    val langCode = LocalIndiaLang.current.code
    val itemMetaMap = remember(allSellerItems) { allSellerItems.associateBy { it.productId } }
    var search by remember(summary.sessionId) { mutableStateOf("") }
    var selBucket by remember(summary.sessionId) { mutableStateOf<String?>(null) }
    var packFilter by remember(summary.sessionId) { mutableStateOf(SellerPackFilter.REMAINING) }
    var sortMode by remember(summary.sessionId) { mutableStateOf(OrderSortMode.CATEGORY) }
    var groupByCategory by remember(summary.sessionId) { mutableStateOf(true) }
    var showWheel by remember(summary.sessionId) { mutableStateOf(false) }
    var compactMode by remember(summary.sessionId) { mutableStateOf(false) }
    var wheelLineKeys by remember(summary.sessionId) { mutableStateOf<Set<String>?>(null) }
    var collapsedCats by remember(summary.sessionId) { mutableStateOf(emptySet<String>()) }
    var expandedCompactKeys by remember(summary.sessionId) { mutableStateOf(emptySet<String>()) }

    fun lineKey(ln: CounterPackingLine): String = "${ln.productId}_${ln.tierKey}"
    fun lineLocalizedName(ln: CounterPackingLine): String =
        PanIndiaProduceNames.nameForCode(langCode, ln.productId, ln.nameEn.substringBefore(" • "), ln.nameTa.substringBefore(" • "))
    fun lineCategoryLabel(ln: CounterPackingLine): String {
        val m = itemMetaMap[ln.productId]
        return if (m != null) PanIndiaStrings.categoryLabel(m.categoryCode, m.categoryEn, m.categoryTa, langCode)
        else PanIndiaStrings.categoryLabel("CUSTOM", "Other", "பிற", langCode)
    }

    val remCount = remember(summary.lines, packedKeys) {
        summary.lines.count { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && lineKey(it) !in packedKeys }
    }
    val packedCount = remember(summary.lines, packedKeys) {
        summary.lines.count { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && lineKey(it) in packedKeys }
    }
    val issueCount = remember(summary.lines) {
        summary.lines.count { it.status != LineStatus.OK }
    }
    val organizerActive = summary.lines.size >= 2 && receiptQr == null

    val statusFilteredLines = remember(summary.lines, packFilter, packedKeys, organizerActive) {
        if (!organizerActive) summary.lines
        else when (packFilter) {
            SellerPackFilter.REMAINING -> summary.lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && lineKey(it) !in packedKeys }
            SellerPackFilter.PACKED -> summary.lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && lineKey(it) in packedKeys }
            SellerPackFilter.ISSUES -> summary.lines.filter { it.status != LineStatus.OK }
            SellerPackFilter.ALL -> summary.lines
        }
    }

    val wheelFilteredLines = remember(statusFilteredLines, showWheel, wheelLineKeys, organizerActive) {
        if (organizerActive && showWheel && wheelLineKeys != null) {
            statusFilteredLines.filter { lineKey(it) in wheelLineKeys!! }
        } else statusFilteredLines
    }

    val scriptBuckets = remember(wheelFilteredLines, langCode) {
        OrderListOrganizer.scriptBuckets(
            items = wheelFilteredLines,
            langCode = langCode,
            localizedNameOf = { lineLocalizedName(it) },
            fallbackEnOf = { it.nameEn.substringBefore(" • ") }
        )
    }
    LaunchedEffect(scriptBuckets, langCode) {
        if (selBucket != null && !scriptBuckets.containsKey(selBucket)) selBucket = null
    }

    val sortedLines = remember(wheelFilteredLines, search, selBucket, sortMode, langCode, itemMetaMap, organizerActive, showWheel) {
        if (!organizerActive) wheelFilteredLines
        else OrderListOrganizer.filterAndSort(
            items = wheelFilteredLines,
            langCode = langCode,
            query = search,
            selectedBucket = if (showWheel) null else selBucket,
            selectedCategoryCode = null,
            sortMode = sortMode,
            localizedNameOf = { lineLocalizedName(it) },
            nameEnOf = { it.nameEn },
            nameTaOf = { it.nameTa },
            categoryCodeOf = { itemMetaMap[it.productId]?.categoryCode ?: "CUSTOM" },
            categoryLabelOf = { lineCategoryLabel(it) },
            lineTotalPaiseOf = { it.lineTotalPaise },
            qtyMilliOf = { it.qtyMilli },
            keywordsOf = { itemMetaMap[it.productId]?.searchKeywords.orEmpty() }
        )
    }

    val groupedLines = remember(sortedLines, langCode, itemMetaMap, packedKeys, organizerActive) {
        if (!organizerActive) emptyList()
        else OrderListOrganizer.groupByCategory(
            items = sortedLines,
            langCode = langCode,
            categoryCodeOf = { itemMetaMap[it.productId]?.categoryCode ?: "CUSTOM" },
            categoryLabelOf = { lineCategoryLabel(it) },
            lineTotalPaiseOf = { it.lineTotalPaise },
            secondaryCountPredicate = { lineKey(it) in packedKeys }
        )
    }
    val allCatsCollapsed = groupedLines.isNotEmpty() && groupedLines.all { it.categoryCode in collapsedCats }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), contentPadding = PaddingValues(bottom = 80.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            val remKeys = summary.lines.filter { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && "${it.productId}_${it.tierKey}" !in packedKeys }.map { "${it.productId}_${it.tierKey}" }
            val okTotal = summary.lines.count { it.status != LineStatus.SOLD_OUT_OR_HIDDEN }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${L.packing} (${packedKeys.size}/$okTotal)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(CatalogFilterEngine.formatRs(summary.activeBillPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                }
                if (receiptQr == null) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (remKeys.isNotEmpty()) {
                            OutlinedButton({ if (tap1All) { packedKeys = packedKeys + remKeys; tap1All = false } else { tap1All = true } }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 36.dp)) {
                                Text(if (tap1All) "${O.tapAgain} (${remKeys.size})" else "${O.packAll} (${remKeys.size})", fontSize = 11.sp, maxLines = 1, softWrap = false)
                            }
                        }
                        FilledTonalButton({ showAddDlg = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 36.dp)) {
                            Text("+ ${PanIndiaStrings.simpleCurrent().add}", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton({ onParkOrder?.invoke() ?: onDone() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 36.dp)) {
                            Text("⏸ ${O.park}", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        if (summary.buyerMobile.isNotBlank() || summary.matchedCustomerId > 0L || summary.buyerArea.isNotBlank()) item {
            Card(colors = CardDefaults.cardColors(containerColor = if (summary.matchedUdhaarPaise > 0L) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Buyer: ${summary.buyerAlias.ifBlank { "Walk-in" }}${if (summary.buyerMobile.isNotBlank()) " • ${summary.buyerMobile}" else ""}${if (summary.buyerArea.isNotBlank()) " • ${summary.buyerArea}" else ""}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    if (summary.matchedCustomerId > 0L) Text("Udhaar Auto-Match: ${summary.matchedCustomerAlias} • Pending Due: ${CatalogFilterEngine.formatRs(summary.matchedUdhaarPaise)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (hazardLines.isNotEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth()) {
                Text(
                    com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(
                        "⚠ NON-EDIBLE / POOJA SAFETY (${hazardLines.size}) — Pack in a SEPARATE bag!",
                        "⚠ பூஜை / உண்ணக் கூடாத பொருள் (${hazardLines.size}) — தனிப் பையில் பேக் செய்க!"
                    ),
                    Modifier.padding(10.dp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (summary.unavailableCount > 0 || summary.clampedCount > 0) item { Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) { Text("Stock Guard: ${summary.clampedCount} clamped, ${summary.unavailableCount} sold out/hidden.", Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall) } }
        if (organizerActive) {
            item(key = "seller_pack_org_bar") {
                val statusOpts = buildList {
                    add(OrganizerStatusOption(SellerPackFilter.REMAINING.name, O.remaining, remCount))
                    add(OrganizerStatusOption(SellerPackFilter.PACKED.name, O.packed, packedCount))
                    if (issueCount > 0) {
                        add(OrganizerStatusOption(SellerPackFilter.ISSUES.name, O.issues, issueCount, isAlert = true))
                    }
                    add(OrganizerStatusOption(SellerPackFilter.ALL.name, O.all, summary.lines.size))
                }
                OrderOrganizerControlsBar(
                    statusOptions = statusOpts,
                    selectedStatusKey = packFilter.name,
                    onSelectStatus = { k -> packFilter = SellerPackFilter.valueOf(k) },
                    searchQuery = search,
                    onSearchQueryChange = { search = it },
                    showWheel = showWheel,
                    onToggleWheel = {
                        showWheel = !showWheel
                        if (!showWheel) wheelLineKeys = null
                    },
                    groupByCategory = groupByCategory,
                    onToggleGroupByCategory = { groupByCategory = !groupByCategory },
                    allCategoriesCollapsed = allCatsCollapsed,
                    onToggleExpandCollapseAll = {
                        collapsedCats = if (allCatsCollapsed) emptySet() else groupedLines.map { it.categoryCode }.toSet()
                    },
                    sortMode = sortMode,
                    onCycleSort = { sortMode = nextOrderSortMode(sortMode, includeQty = true) },
                    compactMode = compactMode,
                    onToggleCompactMode = {
                        compactMode = !compactMode
                        if (!compactMode) expandedCompactKeys = emptySet()
                    },
                    scriptBuckets = scriptBuckets,
                    selectedBucket = selBucket,
                    onSelectBucket = { selBucket = it },
                    totalItemCount = wheelFilteredLines.size
                )
            }
            if (showWheel) {
                item(key = "seller_pack_wheel_panel") {
                    MozhiMuthalWheelPanel(
                        items = statusFilteredLines,
                        isTamilMode = langCode.equals("ta", ignoreCase = true),
                        showShapeToggle = false,
                        tamilLabel = { it.nameTa.substringBefore(" • ") },
                        englishLabel = { it.nameEn.substringBefore(" • ") },
                        categoryCode = { itemMetaMap[it.productId]?.categoryCode ?: "CUSTOM" },
                        shapeCode = { itemMetaMap[it.productId]?.shapeCode ?: "ROUND" },
                        onFilteredChange = { list -> wheelLineKeys = list.map { lineKey(it) }.toSet() },
                        defaultExpanded = true
                    )
                }
            }
            if (packFilter == SellerPackFilter.REMAINING && remCount == 0 && packedCount > 0) {
                item(key = "seller_pack_all_done") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            Arrangement.SpaceBetween,
                            Alignment.CenterVertically
                        ) {
                            Text(
                                "✔ ${O.packed} ($packedCount/${summary.lines.count { it.status != LineStatus.SOLD_OUT_OR_HIDDEN }})",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { packFilter = SellerPackFilter.ALL },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 34.dp)
                            ) {
                                Text(O.all, fontSize = 11.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        val renderPackingLine: @Composable (CounterPackingLine) -> Unit = { line ->
            val ok = line.status != LineStatus.SOLD_OUT_OR_HIDDEN
            val lk = lineKey(line)
            val isPacked = lk in packedKeys
            val isTap1 = tap1Key == lk
            val baseName = PanIndiaProduceNames.displayName(
                line.productId,
                line.nameEn.substringBefore(" • "),
                line.nameTa.substringBefore(" • ")
            )
            val detailText = if (isTamil) line.nameTa.substringAfter(" • ", "") else line.nameEn.substringAfter(" • ", "")
            val isHazardLine = line.nameEn.contains("⚠") || line.nameTa.contains("⚠")
            val onTogglePack = {
                if (isPacked) { packedKeys = packedKeys - lk; tap1Key = null }
                else if (isTap1) { packedKeys = packedKeys + lk; tap1Key = null }
                else { tap1Key = lk; tap1All = false }
            }
            if (organizerActive && compactMode && lk !in expandedCompactKeys) {
                CompactSellerPackRow(
                    displayName = baseName,
                    qtyText = if (ok) CatalogFilterEngine.formatQty(line.qtyMilli, line.unit) else "0",
                    totalPaise = if (ok) line.lineTotalPaise else 0L,
                    isSoldOut = !ok,
                    isClamped = line.status == LineStatus.PARTIAL_CLAMPED,
                    isHazard = isHazardLine,
                    isPacked = isPacked,
                    isTap1 = isTap1,
                    showPackAction = receiptQr == null,
                    onTapPack = onTogglePack,
                    onExpand = { expandedCompactKeys = expandedCompactKeys + lk }
                )
            } else {
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                com.mecheri636.offline.ui.catalog.TierCanvasBadge(line.tierKey, sizeDp = 18.dp)
                                Text(baseName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            if (detailText.isNotBlank()) {
                                Text(
                                    detailText,
                                    color = if (isHazardLine) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (line.status == LineStatus.PARTIAL_CLAMPED) Text("CLAMPED: ${CatalogFilterEngine.formatQty(line.requestedQtyMilli, line.unit)} → ${CatalogFilterEngine.formatQty(line.qtyMilli, line.unit)}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            if (line.bulkApplied) Text("BULK RATE / மொத்த விலை", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(if (ok) "${CatalogFilterEngine.formatQty(line.qtyMilli, line.unit)} × ${CatalogFilterEngine.formatRs(line.liveUnitPricePaise)}" else "SOLD OUT / 0g", color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(if (ok) CatalogFilterEngine.formatRs(line.lineTotalPaise) else "₹0.00", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    if (receiptQr == null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { if (ok) Button(onTogglePack, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp), colors = ButtonDefaults.buttonColors(containerColor = if (isPacked) MaterialTheme.colorScheme.primary else if (isTap1) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary)) { Text(if (isPacked) "✔ ${O.packed}" else if (isTap1) "${O.tapAgain} ✔" else O.packTap, fontSize = 11.sp, maxLines = 1, softWrap = false) }; OutlinedButton({ editLine = line }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✎", fontSize = 12.sp) } }
                    HorizontalDivider(thickness = 0.5.dp)
                }
            }
        }

        if (organizerActive && groupByCategory && groupedLines.size > 1) {
            groupedLines.forEach { grp ->
                val isOpen = grp.categoryCode !in collapsedCats
                item(key = "seller_pack_cat_${grp.categoryCode}") {
                    CollapsibleCategoryHeader(
                        categoryLabel = grp.categoryLabel,
                        countText = "(${grp.secondaryCount}/${grp.items.size})",
                        totalPaise = grp.totalPaise,
                        isExpanded = isOpen,
                        onToggle = {
                            collapsedCats = if (isOpen) collapsedCats + grp.categoryCode else collapsedCats - grp.categoryCode
                        }
                    )
                }
                if (isOpen) {
                    items(grp.items, key = { "${it.productId}_${it.tierKey}" }) { line ->
                        renderPackingLine(line)
                    }
                }
            }
        } else {
            items(sortedLines, key = { "${it.productId}_${it.tierKey}" }) { line ->
                renderPackingLine(line)
            }
        }
        item { Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween) { Text("${L.liveBill}:", fontWeight = FontWeight.Bold); Text(CatalogFilterEngine.formatRs(summary.activeBillPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) } } }
        if (receiptQr == null) item {
            val cD = cashStr.toDoubleOrNull() ?: 0.0; val uD = upiStr.toDoubleOrNull() ?: 0.0
            val collP = when (payMode) { "UDHAAR" -> 0L; "SPLIT" -> ((cD + uD) * 100).roundToLong().coerceAtLeast(0L); else -> ((collStr.toDoubleOrNull() ?: 0.0) * 100).roundToLong().coerceAtLeast(0L) }
            val diffP = summary.activeBillPaise - collP; val upiAmtP = if (payMode == "UPI") collP else if (payMode == "SPLIT") (uD * 100).roundToLong().coerceAtLeast(0L) else 0L
            val upiUri = if (upiAmtP > 0L) buildDynamicUpiQr(upiAmtP, "636mecheri") else null
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("1-Tap Payment", "பணம் பெறுதல்"), fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("CASH", "UPI", "SPLIT", "UDHAAR").forEach { m -> FilterChip(payMode == m, { payMode = m; if (m == "CASH" || m == "UPI") collStr = defRs; if (m == "SPLIT" && cashStr.isBlank() && upiStr.isBlank()) { cashStr = ""; upiStr = "" } }, { Text(m) }) } }
                if (payMode == "CASH" || payMode == "UPI") { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(collStr, { collStr = it }, label = { Text("Collected ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)); AssistChip({ collStr = defRs }, { Text("Exact ₹$defRs", fontSize = 11.sp) }) } }
                else if (payMode == "SPLIT") { LinkedCashUpiSlider(summary.activeBillPaise, splitPct, splitLocked, { splitLocked = it }) { p2, cP, uP -> splitPct = p2; cashStr = PillSliderMath.formatCleanDecimal(cP / 100.0); upiStr = PillSliderMath.formatCleanDecimal(uP / 100.0) }; Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedTextField(cashStr, { cashStr = it; if (splitLocked) splitLocked = false }, label = { Text("Cash ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)); OutlinedTextField(upiStr, { upiStr = it; if (splitLocked) splitLocked = false }, label = { Text("UPI ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)) } }
                if (diffP > 0L && payMode != "UDHAAR" && (collStr.isNotBlank() || cashStr.isNotBlank() || upiStr.isNotBlank())) { Text("Variance −${CatalogFilterEngine.formatRs(diffP)}:", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("ROUND_OFF" to "RoundOff", "BARGAIN_DISCOUNT" to "Bargain", "SHORT_FALSE_PAYMENT" to "ShortPay", "FAKE_UPI" to "FakeUPI", "UDHAAR_DUE" to "Udhaar").forEach { (c, l) -> FilterChip(varReason == c, { varReason = c }, { Text(l) }) } } }
                if (payMode == "UPI" || payMode == "SPLIT") { if (upiUri != null) { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) { Text("Live Dynamic UPI: ${CatalogFilterEngine.formatRs(upiAmtP)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary); com.mecheri636.offline.qr.AsyncQrImageBox(upiUri, "UPI QR", 170.dp, 440, 6.dp) } } else Text("Set Shop UPI ID in 'Shop QR' tab for dynamic UPI QR.", style = MaterialTheme.typography.bodySmall); OutlinedTextField(utrNote, { utrNote = it }, label = { Text("UTR / Note") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                val unpacked = summary.lines.count { it.status != LineStatus.SOLD_OUT_OR_HIDDEN && "${it.productId}_${it.tierKey}" !in packedKeys }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) { OutlinedButton(onDone, Modifier.weight(1f)) { Text(L.cancel) }; Button({ onConfirmPacked(collStr.toDoubleOrNull(), payMode, cashStr.toDoubleOrNull(), upiStr.toDoubleOrNull(), if ((payMode != "SPLIT" && collStr.isBlank()) || diffP == 0L) "EXACT" else varReason, utrNote) }, enabled = summary.activeBillPaise > 0L && unpacked == 0, modifier = Modifier.weight(1f)) { Text(if (unpacked == 0) "${L.confirm} ✅" else "Pack $unpacked more") } }
            } }
        } else item {
            val S = PanIndiaStrings.simpleCurrent()
            val rFrames = receiptQrFrames.ifEmpty { listOf(receiptQr) }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onDone, Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp)) {
                    Text("⏭ ${S.skipNextBill}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Text("✅ ${S.receipts} QR", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                com.mecheri636.offline.qr.MultiFrameQrBox(rFrames, "Receipt", 180.dp, { "✅ ${S.receipts} QR" }, { c, t -> "$c/$t" }, 460, 6.dp)
                OutlinedButton(onDone, Modifier.fillMaxWidth()) { Text("${L.done} • ${S.skipNextBill}") }
            }
        }
    }
    if (showAddDlg) SellerPackingAddPickerDialog(allSellerItems, sellerScores, isTamil, onAddPackingLine) { showAddDlg = false }
    editLine?.let { ln -> val lk = "${ln.productId}_${ln.tierKey}"; SellerPackingEditLineDialog(ln, { q, p -> packedKeys = packedKeys - lk; if (onEditPackingLineWithTier != null) onEditPackingLineWithTier(ln.productId, ln.tierKey, q, p) else onEditPackingLine(ln.productId, q, p) }, { packedKeys = packedKeys - lk; if (onEditPackingLineWithTier != null) onEditPackingLineWithTier(ln.productId, ln.tierKey, 0L, ln.liveUnitPricePaise) else onEditPackingLine(ln.productId, 0L, ln.liveUnitPricePaise) }, { packedKeys = packedKeys - lk; if (onDeletePackingLineWithTier != null) onDeletePackingLineWithTier(ln.productId, ln.tierKey) else onDeletePackingLine(ln.productId) }) { editLine = null } }
}
@Composable
fun SellerBusinessOpsScreen(
    profit: DailyProfitReport, enabledItems: List<CatalogDisplayItem>,
    onAddExpense: (String, Double, String, Boolean) -> Unit, onAddWaste: (Int, Double, Double, String) -> Unit,
    onAddStockInward: (Int, Double, Double, String) -> Unit, recentExpenses: List<SellerExpenseEntity> = emptyList(),
    recentWaste: List<SellerWasteEntity> = emptyList(), recentStockLedger: List<SellerStockLedgerEntity> = emptyList(),
    sellerScores: Map<Int, Int> = emptyMap(), isTamil: Boolean = true,
    onEditExpense: (Long, String, Double, String) -> Unit = { _, _, _, _ -> }, onDeleteExpense: (Long) -> Unit = {},
    onEditWaste: (Long, Double, Double, String) -> Unit = { _, _, _, _ -> }, onDeleteWaste: (Long) -> Unit = {},
    onEditStockInward: (Long, Double, Double, String) -> Unit = { _, _, _, _ -> }, onDeleteStockInward: (Long) -> Unit = {}
) {
    val L = PanIndiaStrings.current()
    var openMod by remember { mutableStateOf<String?>(null) }
    var profitExpanded by remember { mutableStateOf(false) }
    var expAmt by remember { mutableStateOf("") }; var expNote by remember { mutableStateOf("") }; var expType by remember { mutableStateOf("MANDI") }; var expCash by remember { mutableStateOf(true) }
    var wQty by remember { mutableStateOf("") }; var wLoss by remember { mutableStateOf("") }; var inQty by remember { mutableStateOf("") }; var inCost by remember { mutableStateOf("") }
    var prodId by remember(enabledItems) { mutableStateOf(enabledItems.firstOrNull()?.productId ?: 1) }; var pickFor by remember { mutableStateOf<String?>(null) }
    var editExp by remember { mutableStateOf<SellerExpenseEntity?>(null) }; var editW by remember { mutableStateOf<SellerWasteEntity?>(null) }; var editIn by remember { mutableStateOf<SellerStockLedgerEntity?>(null) }
    val itemMap = remember(enabledItems) { enabledItems.associateBy { it.productId } }; val active = itemMap[prodId] ?: enabledItems.firstOrNull(); val selId = active?.productId ?: 1
    val pLbl = active?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#1"
    val inwardRows = remember(recentStockLedger) { recentStockLedger.filter { it.deltaMilli > 0L }.take(6) }; val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth().clickable { profitExpanded = !profitExpanded }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("📊 ${CatalogFilterEngine.formatRs(profit.trueNetProfitPaise)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        Text("🧾 ${profit.completedOrders} ${if (profitExpanded) "▴" else "▾"}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Text("💵 ${CatalogFilterEngine.formatRs(profit.cashPaise)} • 📱 ${CatalogFilterEngine.formatRs(profit.upiPaise)} • 💸 −${CatalogFilterEngine.formatRs(profit.totalExpensesPaise)}", style = MaterialTheme.typography.bodySmall)
                    if (profitExpanded) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text("Billed: ${CatalogFilterEngine.formatRs(profit.originalBilledPaise)} • Collected: ${CatalogFilterEngine.formatRs(profit.totalSalesPaise)}", style = MaterialTheme.typography.bodySmall)
                        Text("COGS: −${CatalogFilterEngine.formatRs(profit.totalCogsPaise)} • Waste: −${CatalogFilterEngine.formatRs(profit.totalWasteLossPaise)}", style = MaterialTheme.typography.bodySmall)
                        if (profit.roundOffPaise > 0L) Text("RoundOff: −${CatalogFilterEngine.formatRs(profit.roundOffPaise)}", style = MaterialTheme.typography.bodySmall)
                        if (profit.shortFalsePayPaise > 0L) Text("Short/Fake (${profit.shortFalsePayCount}): −${CatalogFilterEngine.formatRs(profit.shortFalsePayPaise)}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (profit.udhaarPendingPaise > 0L || profit.pendingPaymentCount > 0) Text("📒 Udhaar (${profit.pendingPaymentCount}): ${CatalogFilterEngine.formatRs(profit.udhaarPendingPaise)}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        // Icon-First Collapsible Action Bar (All 3 forms start folded)
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(openMod == "EXP", { openMod = if (openMod == "EXP") null else "EXP" }, { Text("💸 ${L.expense}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                FilterChip(openMod == "WASTE", { openMod = if (openMod == "WASTE") null else "WASTE" }, { Text("🥀 ${L.waste}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                FilterChip(openMod == "IN", { openMod = if (openMod == "IN") null else "IN" }, { Text("🚚 ${L.inward}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
            }
        }
        if (openMod == "EXP") item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("MANDI", "AUTO", "BAGS", "RENT").forEach { t -> FilterChip(expType == t, { expType = t }, { Text(t, fontSize = 11.sp) }) } }
                OutlinedTextField(expAmt, { expAmt = it }, label = { Text("Amount ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                SmartSuggestTextField(expNote, { expNote = it }, com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Note", "குறிப்பு"), suggestions = remember(expNote) { AutoSuggestCatalog.buildRanked(SuggestField.EXPENSE_NOTE, query = expNote) })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(expCash, { expCash = true }, { Text("💵 Cash") }); FilterChip(!expCash, { expCash = false }, { Text("📱 UPI") }) }
                Button({ expAmt.toDoubleOrNull()?.let { onAddExpense(expType, it, expNote, expCash); expAmt = ""; expNote = "" } }, Modifier.fillMaxWidth()) { Text("✅ ${L.save}") }
                recentExpenses.take(6).forEach { e -> Row(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { onDeleteExpense(e.id) }).padding(vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("${e.expenseType}: ${CatalogFilterEngine.formatRs(e.amountPaise)}${if (e.note.isNotBlank()) " (${e.note})" else ""}", fontSize = 12.sp, modifier = Modifier.weight(1f)); TextButton({ editExp = e }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✎") }; TextButton({ onDeleteExpense(e.id) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) } } }
            } }
        }
        if (openMod == "WASTE") item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton({ pickFor = "WASTE" }, Modifier.fillMaxWidth()) { Text("📦 $pLbl (${enabledItems.size})") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedTextField(wQty, { wQty = it }, label = { Text("Spoiled Qty") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)); OutlinedTextField(wLoss, { wLoss = it }, label = { Text("Loss ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)) }
                Button({ val q = wQty.toDoubleOrNull() ?: 0.0; val l = wLoss.toDoubleOrNull() ?: 0.0; if (q > 0 || l > 0) { onAddWaste(selId, q, l, "Spoiled"); wQty = ""; wLoss = "" } }, Modifier.fillMaxWidth()) { Text("✅ ${L.save}") }
                recentWaste.take(6).forEach { w -> val nm = itemMap[w.productId]?.nameTa ?: "#${w.productId}"; Row(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { onDeleteWaste(w.id) }).padding(vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("$nm: ${w.wastedQtyMilli / 1000.0} (${CatalogFilterEngine.formatRs(w.lossPaise)})", fontSize = 12.sp, modifier = Modifier.weight(1f)); TextButton({ editW = w }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✎") }; TextButton({ onDeleteWaste(w.id) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) } } }
            } }
        }
        if (openMod == "IN") item {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton({ pickFor = "INWARD" }, Modifier.fillMaxWidth()) { Text("📦 $pLbl (${enabledItems.size})") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedTextField(inQty, { inQty = it }, label = { Text("Added Qty") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)); OutlinedTextField(inCost, { inCost = it }, label = { Text("Cost ₹/unit") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)) }
                Button({ val q = inQty.toDoubleOrNull() ?: 0.0; val c = inCost.toDoubleOrNull() ?: 0.0; if (q > 0) { onAddStockInward(selId, q, c, "Mandi"); inQty = ""; inCost = "" } }, Modifier.fillMaxWidth()) { Text("✅ ${L.save}") }
                inwardRows.forEach { st -> val nm = itemMap[st.productId]?.nameTa ?: "#${st.productId}"; Row(Modifier.fillMaxWidth().safeEdgeSwipeActions(onSwipeLeft = { onDeleteStockInward(st.id) }).padding(vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("$nm: +${st.deltaMilli / 1000.0} @ ${CatalogFilterEngine.formatRs(st.unitCostPaise)}", fontSize = 12.sp, modifier = Modifier.weight(1f)); TextButton({ editIn = st }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✎") }; TextButton({ onDeleteStockInward(st.id) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 34.dp)) { Text("✕", color = MaterialTheme.colorScheme.error) } } }
            } }
        }
    }
    if (pickFor != null) SellerOpsItemPickerDialog(if (isTamil) "பொருள் தேர்வு" else "Pick Product", enabledItems, sellerScores, isTamil, { prodId = it.productId }, { pickFor = null })
    editExp?.let { e -> EditExpenseDialog(e, { t, r, n -> onEditExpense(e.id, t, r, n) }, { onDeleteExpense(e.id) }) { editExp = null } }
    editW?.let { w -> EditWasteDialog(w, itemMap[w.productId]?.nameTa ?: "#${w.productId}", { q, l, r -> onEditWaste(w.id, q, l, r) }, { onDeleteWaste(w.id) }) { editW = null } }
    editIn?.let { st -> EditStockInwardDialog(st, itemMap[st.productId]?.nameTa ?: "#${st.productId}", { q, c, n -> onEditStockInward(st.id, q, c, n) }, { onDeleteStockInward(st.id) }) { editIn = null } }
}
