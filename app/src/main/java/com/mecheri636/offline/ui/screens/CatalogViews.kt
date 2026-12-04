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
                if (role == UserRole.SELLER) { FilterChip(filter.sellerShowAddedOnly, { onUpdateFilter { it.copy(sellerShowAddedOnly = true) } }, { Text("My Shop", fontSize = 12.sp) }); FilterChip(!filter.sellerShowAddedOnly, { onUpdateFilter { it.copy(sellerShowAddedOnly = false) } }, { Text("+160", fontSize = 12.sp) }) }
                AssistChip({ val m = ViewMode.values(); onUpdateFilter { it.copy(viewMode = m[(it.viewMode.ordinal + 1) % m.size]) } }, { Text(filter.viewMode.labelEn, fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.GridView, null, Modifier.size(15.dp)) })
                AssistChip(onOpenSortSheet, { Text("Sort", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.Sort, null, Modifier.size(15.dp)) })
                AssistChip(onOpenFilterSheet, { Text("Filter", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.FilterList, null, Modifier.size(15.dp)) })
                AssistChip(onOpenCustomizeDialog, { Text("UI", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(15.dp)) })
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
    val gridState = rememberLazyGridState(); val listState = rememberLazyListState(); val scope = rememberCoroutineScope()
    val kb = LocalSoftwareKeyboardController.current; val displayItems = if (items.isEmpty()) emptyList() else (wheelFiltered ?: items)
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
        if (items.isNotEmpty()) MozhiMuthalWheelPanel(items, LocalIndiaLang.current.code == "ta", true, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { it.nameTa }, { it.nameEn }, { it.categoryCode }, { it.shapeCode }, { wheelFiltered = it }, ::stepPage, if (role == UserRole.SELLER) "sellerWheelExpanded" else "buyerWheelExpanded", true, onStatusToast)
        if (displayItems.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text(if (role == UserRole.SELLER && filter.sellerShowAddedOnly && items.isEmpty()) "No items added yet.\nTap '+ Pick 160' above!\n\nமேலே '+ Pick 160' தட்டி பொருட்களைச் சேர்க்கவும்." else "No matching items found.\nபொருந்தும் பொருட்கள் எதுவும் இல்லை.", textAlign = TextAlign.Center) }
        else Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(hideKb).then(pinchMod)) {
            when (filter.viewMode) {
                ViewMode.ACCORDION_HEADERS -> AccordionHeadersBrowser(CatalogFilterEngine.groupByCategory(displayItems), role, customization, expandedId, onTap, onSellerToggleEnable, onSellerBulkCategory, onSellerEditItem, onBuyerSetQty, onBuyerHideItem)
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
    onSellerEditItem: (CatalogDisplayItem) -> Unit, onBuyerSetQty: (Int, Long, Long) -> Unit, onBuyerHideItem: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var expandedHeaders by remember(sections) { mutableStateOf(sections.map { it.code }.toSet()) }
    var currentHeaderIdx by remember { mutableStateOf(0) }
    val headerIndices = remember(sections, expandedHeaders) {
        val list = mutableListOf<Int>(); var cursor = 0
        sections.forEach { sec -> list.add(cursor); cursor += 1; if (sec.code in expandedHeaders) cursor += sec.items.size }
        list
    }
    Column(Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton({ if (headerIndices.isNotEmpty()) { currentHeaderIdx = (currentHeaderIdx - 1).coerceAtLeast(0); scope.launch { listState.animateScrollToItem(headerIndices[currentHeaderIdx]) } } }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("▲ Prev") }
                    FilledTonalButton({ if (headerIndices.isNotEmpty()) { currentHeaderIdx = (currentHeaderIdx + 1).coerceAtMost(headerIndices.lastIndex); scope.launch { listState.animateScrollToItem(headerIndices[currentHeaderIdx]) } } }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text("▼ Next") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton({ expandedHeaders = sections.map { it.code }.toSet() }) { Text("▼ Open") }
                    TextButton({ expandedHeaders = emptySet() }) { Text("▲ Fold") }
                }
            }
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 88.dp), modifier = Modifier.fillMaxSize()) {
            sections.forEach { sec ->
                val isOpen = sec.code in expandedHeaders
                item(key = "hdr_${sec.code}") {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().height(48.dp).clickable { expandedHeaders = if (isOpen) expandedHeaders - sec.code else expandedHeaders + sec.code }) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            val lcSec = LocalIndiaLang.current.code; val title = when { lcSec == "ta" && customization.language == AppLanguage.TAMIL -> "${sec.titleTa} (${sec.items.size})"; lcSec == "ta" -> "${sec.titleEn} / ${sec.titleTa} (${sec.items.size})"; else -> "${sec.titleEn} (${sec.items.size})" }
                            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (role == UserRole.SELLER) { val allOn = sec.items.all { it.isEnabledInShop }; TextButton({ onSellerBulkCategory(sec.code, !allOn) }) { Text(if (allOn) "Hide All" else "Add All", style = MaterialTheme.typography.labelSmall) } }
                            Text(if (isOpen) "▲" else "▼", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (isOpen) items(sec.items, key = { "item_${it.productId}" }) { item ->
                    CompactProductRow(item, role, customization, expandedProductId == item.productId, { onTapItem(item) }, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onBuyerHideItem)
                    HorizontalDivider(thickness = 0.5.dp)
                }
            }
        }
    }
}
