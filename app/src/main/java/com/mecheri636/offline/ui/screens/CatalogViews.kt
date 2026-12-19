package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.ui.catalog.*
import kotlinx.coroutines.launch
@Composable fun CatalogToolbar(
    role: UserRole, filter: CatalogFilterState, onUpdateFilter: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    onOpenSortSheet: () -> Unit, onOpenFilterSheet: () -> Unit, onOpenCustomizeDialog: () -> Unit,
    allItems: List<CatalogDisplayItem> = emptyList(), suggestionScores: Map<Int, Int> = emptyMap(),
    isTamil: Boolean = true, onPickSuggestion: (CatalogDisplayItem) -> Unit = {}
) {
    var searchOpen by remember { mutableStateOf(false) }
    val hasQ = filter.searchQuery.isNotBlank()
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (searchOpen) CollapsibleSearchInput(filter.searchQuery, { q -> onUpdateFilter { it.copy(searchQuery = q) } }, { searchOpen = false }, allItems, suggestionScores, isTamil) { it -> onPickSuggestion(it); searchOpen = false }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = if (hasQ) Color(0xFF1B5E20) else MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.defaultMinSize(minWidth = 40.dp).height(34.dp).clickable { searchOpen = !searchOpen }) {
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.Search, "Search", tint = if (hasQ) Color.White else MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    if (hasQ && !searchOpen) { Spacer(Modifier.width(4.dp)); Text("\"${filter.searchQuery.trim().take(8)}\"", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val isTaBar = LocalIndiaLang.current.code == "ta"
                if (role == UserRole.SELLER) { FilterChip(filter.sellerShowAddedOnly, { onUpdateFilter { it.copy(sellerShowAddedOnly = true) } }, { Text(if (isTaBar) "என் கடை" else "My Shop", fontSize = 12.sp) }); FilterChip(!filter.sellerShowAddedOnly, { onUpdateFilter { it.copy(sellerShowAddedOnly = false) } }, { Text("+160", fontSize = 12.sp) }) }
                AssistChip({ val m = ViewMode.values(); onUpdateFilter { it.copy(viewMode = m[(it.viewMode.ordinal + 1) % m.size]) } }, { Text(if (isTaBar) filter.viewMode.labelTa else filter.viewMode.labelEn, fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.GridView, null, Modifier.size(15.dp)) })
                AssistChip(onOpenSortSheet, { Text(if (isTaBar) "வரிசை" else "Sort", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.Sort, null, Modifier.size(15.dp)) })
                AssistChip(onOpenFilterSheet, { Text(if (isTaBar) "வடிகட்டி" else "Filter", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.FilterList, null, Modifier.size(15.dp)) })
                AssistChip(onOpenCustomizeDialog, { Text(PanIndiaStrings.biText("UI", "தோற்றம்"), fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(15.dp)) })
            }
        }
    }
}
@Composable fun MultiViewCatalogBrowser(
    items: List<CatalogDisplayItem>, role: UserRole, filter: CatalogFilterState, customization: VisualCustomization,
    onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerBulkCategory: (String, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit, onBuyerSetQty: (Int, Long, Long) -> Unit, onBuyerHideItem: (Int) -> Unit,
    volumeKeyStepEnabled: Boolean = false, onToggleVolumeKeyStep: ((Boolean) -> Unit)? = null, volumeStepEvent: Pair<Int, Int> = 0 to 0,
    onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> }, onUpdateViewMode: (ViewMode) -> Unit = {},
    onStatusToast: (String) -> Unit = {}, scrollToTopTick: Int = 0, buyerCartLabel: String? = null,
    buyerOverBudget: Boolean = false, onOpenCart: (() -> Unit)? = null, undoLabel: String? = null, onUndo: (() -> Unit)? = null
) {
    var expandedId by remember { mutableStateOf<Int?>(null) }; var zoomedItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var wheelFiltered by remember(role) { mutableStateOf<List<CatalogDisplayItem>?>(null) }
    var azOpen by remember(role) { mutableStateOf(false) }
    var azLetter by remember(role) { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState(); val listState = rememberLazyListState(); val scope = rememberCoroutineScope()
    val kb = LocalSoftwareKeyboardController.current
    val baseItems = if (items.isEmpty()) emptyList() else (wheelFiltered ?: items)
    val azLetters = remember(baseItems) { AZIndexHelper.letterCounts(baseItems, { it.nameEn }, { it.nameTa }) }
    LaunchedEffect(azLetters) { if (azLetter != null && azLetter !in azLetters.keys) azLetter = null }
    val displayItems = remember(baseItems, azLetter) {
        if (azLetter == null) baseItems else AZIndexHelper.filterAndSortAZ(baseItems, azLetter, "", { it.nameEn }, { it.nameTa })
    }
    val span = when (filter.viewMode) { ViewMode.GRID_2_COL -> 2; ViewMode.GRID_3_MINI -> 4; ViewMode.COMPACT_LIST -> 1; else -> 3 }
    val pageItems = when (filter.viewMode) { ViewMode.GRID_2_COL -> 6; ViewMode.GRID_3_MINI -> 12; ViewMode.COMPACT_LIST -> 6; else -> 9 }
    val minForPager = if (filter.viewMode == ViewMode.GRID_3_MINI) 8 else 6
    var targetIdx by remember(displayItems.size, filter.viewMode) { mutableStateOf(0) }
    val liveFirst = if (filter.viewMode == ViewMode.COMPACT_LIST) listState.firstVisibleItemIndex else gridState.firstVisibleItemIndex
    LaunchedEffect(liveFirst) { targetIdx = liveFirst }
    LaunchedEffect(scrollToTopTick) { if (scrollToTopTick > 0) { targetIdx = 0; gridState.animateScrollToItem(0); listState.animateScrollToItem(0) } }
    fun stepPage(delta: Int) { if (displayItems.isEmpty()) return; val base = (targetIdx / span) * span; val maxBase = ((displayItems.lastIndex / span) * span).coerceAtLeast(0); val nxt = (base + delta * pageItems).coerceIn(0, maxBase); targetIdx = nxt; scope.launch { if (filter.viewMode == ViewMode.COMPACT_LIST) listState.animateScrollToItem(nxt) else gridState.animateScrollToItem(nxt) } }
    val hideKb = remember(kb) { object : NestedScrollConnection { override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { if (source == NestedScrollSource.Drag) kb?.hide(); return Offset.Zero } } }
    val pinchMod = Modifier.twoFingerPinchAndUndo({ val m = when (filter.viewMode) { ViewMode.GRID_2_COL -> ViewMode.ADAPTIVE_GRID; ViewMode.ADAPTIVE_GRID -> ViewMode.GRID_3_MINI; else -> filter.viewMode }; if (m != filter.viewMode) onUpdateViewMode(m) }, { val m = when (filter.viewMode) { ViewMode.GRID_3_MINI -> ViewMode.ADAPTIVE_GRID; ViewMode.ADAPTIVE_GRID -> ViewMode.GRID_2_COL; else -> filter.viewMode }; if (m != filter.viewMode) onUpdateViewMode(m) }, { onUndo?.invoke() })
    val onTap: (CatalogDisplayItem) -> Unit = { item -> if (customization.expandStyle == ExpandStyle.ZOOM_PREVIEW_CARD || (filter.viewMode != ViewMode.ACCORDION_HEADERS && filter.viewMode != ViewMode.COMPACT_LIST)) zoomedItem = item else expandedId = if (expandedId == item.productId) null else item.productId }
    Column(Modifier.fillMaxSize()) {
        // Untouched Tamil MozhiMuthal Wheel + compact 1-tap A-Z Jump Strip
        if (items.isNotEmpty()) {
            MozhiMuthalWheelPanel(items, LocalIndiaLang.current.code == "ta", true, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { it.nameTa }, { it.nameEn }, { it.categoryCode }, { it.shapeCode }, { wheelFiltered = it }, ::stepPage, if (role == UserRole.SELLER) "sellerWheelExpanded" else "buyerWheelExpanded", true, onStatusToast)
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(azOpen || azLetter != null, { azOpen = !azOpen }, { Text(if (azLetter != null) "🔤 A-Z: $azLetter ${if (azOpen) "▴" else "▾"}" else if (azOpen) "🔤 A-Z ▴" else "🔤 A-Z ▾", fontSize = 10.sp) })
                    if (azLetter != null) AssistChip({ azLetter = null }, { Text("✕ All", fontSize = 10.sp) })
                }
                FilterChip(filter.viewMode == ViewMode.ACCORDION_HEADERS, { onUpdateViewMode(if (filter.viewMode == ViewMode.ACCORDION_HEADERS) ViewMode.ADAPTIVE_GRID else ViewMode.ACCORDION_HEADERS) }, { Text(PanIndiaStrings.biText("📁 Folders (${displayItems.size})", "📁 பிரிவுகள் (${displayItems.size})"), fontSize = 10.sp) })
            }
            if (azOpen && azLetters.isNotEmpty()) {
                Box(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                    CompactAZLetterGrid(azLetters, azLetter, { sel -> azLetter = sel; if (sel != null) azOpen = false })
                }
            }
        }
        if (displayItems.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text(if (role == UserRole.SELLER && filter.sellerShowAddedOnly && items.isEmpty()) PanIndiaStrings.biText("No items added yet.\nTap '+160' above!", "பொருட்கள் இல்லை.\nமேலே '+160' தட்டி சேர்க்கவும்.") else PanIndiaStrings.biText("No matching items found.", "பொருந்தும் பொருட்கள் இல்லை."), textAlign = TextAlign.Center) }
        else Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(hideKb).then(pinchMod)) {
            when (filter.viewMode) {
                ViewMode.ACCORDION_HEADERS -> AccordionHeadersBrowser(CatalogFilterEngine.groupByCategory(displayItems), role, customization, expandedId, onTap, onSellerToggleEnable, onSellerBulkCategory, onSellerEditItem, onBuyerSetQty, onBuyerHideItem, filter.searchQuery.isNotBlank() || azLetter != null, "${role.name}|${filter.searchQuery.trim()}|${azLetter.orEmpty()}")
                ViewMode.COMPACT_LIST -> LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 8.dp), modifier = Modifier.fillMaxSize()) { items(displayItems, key = { it.productId }, contentType = { it.categoryCode }) { it -> CompactProductRow(it, role, customization, expandedId == it.productId, { onTap(it) }, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onBuyerHideItem, onSellerQuickPriceDelta); HorizontalDivider(thickness = 0.5.dp) } }
                else -> LazyVerticalGrid(columns = GridCells.Fixed(span), state = gridState, contentPadding = PaddingValues(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) { items(displayItems, key = { it.productId }, contentType = { it.categoryCode }) { it -> GridProductCard(it, role, customization, span == 4, { onTap(it) }, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onSellerQuickPriceDelta) } }
            }
        }
        val showPager = filter.viewMode != ViewMode.ACCORDION_HEADERS && displayItems.size > minForPager
        val totP = ((displayItems.size + pageItems - 1) / pageItems).coerceAtLeast(1)
        val curP = ((targetIdx / pageItems) + 1).coerceIn(1, totP)
        CatalogDockedFooterBar(showPager, curP, totP, ::stepPage, buyerCartLabel, buyerOverBudget, onOpenCart, undoLabel, onUndo)
    }
    zoomedItem?.let { item -> Dialog({ zoomedItem = null }) { Card(Modifier.fillMaxWidth()) { ExpandedProductDetailPanel(item, role, 112, { id, en -> onSellerToggleEnable(id, en); zoomedItem = null }, { zoomedItem = null; onSellerEditItem(it) }, { id, m, p -> onBuyerSetQty(id, m, p); zoomedItem = null }, { onBuyerHideItem(it); zoomedItem = null }, { zoomedItem = null }) } } }
}
@Composable
private fun AccordionHeadersBrowser(
    sections: List<CategorySection>, role: UserRole, customization: VisualCustomization, expandedProductId: Int?,
    onTapItem: (CatalogDisplayItem) -> Unit, onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerBulkCategory: (String, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit, onBuyerSetQty: (Int, Long, Long) -> Unit, onBuyerHideItem: (Int) -> Unit,
    autoExpandAll: Boolean = false,
    autoExpandKey: String = ""
) {
    val listState = rememberLazyListState()
    val sortedSections = remember(sections) { sections.sortedBy { it.titleEn.lowercase() } }
    // Keeps user's Open/Fold taps working even while A-Z / Search filter is active, and never collapses when tapping + Add
    var expandedHeaders by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(autoExpandKey) {
        expandedHeaders = if (autoExpandAll) sortedSections.map { it.code }.toSet() else emptySet()
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(PanIndiaStrings.biText("📁 Categories A–Z (${sortedSections.size})", "📁 பிரிவுகள் (${sortedSections.size})"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ expandedHeaders = sortedSections.map { it.code }.toSet() }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.defaultMinSize(minHeight = 30.dp)) { Text(PanIndiaStrings.biText("▼ Open", "▼ திற"), fontSize = 10.sp) }
                TextButton({ expandedHeaders = emptySet() }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.defaultMinSize(minHeight = 30.dp)) { Text(PanIndiaStrings.biText("▲ Fold", "▲ மடி"), fontSize = 10.sp) }
            }
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxSize()) {
            sortedSections.forEach { sec ->
                val isOpen = sec.code in expandedHeaders
                val azItems = sec.items.sortedBy { it.nameEn.lowercase() }
                item(key = "hdr_${sec.code}") {
                    val lcSec = LocalIndiaLang.current.code
                    val title = when {
                        lcSec == "ta" && customization.language == AppLanguage.TAMIL -> sec.titleTa
                        lcSec == "ta" -> sec.titleTa
                        else -> sec.titleEn
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CompactSubfolderHeader(
                            title = title,
                            countBadge = "${sec.items.size}",
                            expanded = isOpen,
                            onToggle = { expandedHeaders = if (sec.code in expandedHeaders) expandedHeaders - sec.code else expandedHeaders + sec.code },
                            modifier = Modifier.weight(1f)
                        )
                        if (role == UserRole.SELLER) {
                            val allOn = sec.items.all { it.isEnabledInShop }
                            OutlinedButton({ onSellerBulkCategory(sec.code, !allOn) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(34.dp)) {
                                Text(if (allOn) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+All", "+அனை"), fontSize = 10.sp)
                            }
                        }
                    }
                }
                if (isOpen) items(azItems, key = { "item_${it.productId}" }) { item ->
                    CompactProductRow(item, role, customization, expandedProductId == item.productId, { onTapItem(item) }, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onBuyerHideItem)
                    HorizontalDivider(thickness = 0.5.dp)
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}
