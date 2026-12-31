package com.mecheri636.offline.ui.screens

import androidx.compose.animation.AnimatedVisibility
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

@Composable
fun CatalogToolbar(
    role: UserRole,
    filter: CatalogFilterState,
    onUpdateFilter: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    onOpenSortSheet: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenCustomizeDialog: () -> Unit,
    allItems: List<CatalogDisplayItem> = emptyList(),
    suggestionScores: Map<Int, Int> = emptyMap(),
    isTamil: Boolean = true,
    toolsOpen: Boolean = false,
    onToggleTools: (() -> Unit)? = null,
    buyerMiddleSlot: (@Composable RowScope.() -> Unit)? = null,
    onOpenVoice: (() -> Unit)? = null,
    compactCollapsed: Boolean = false,
    showSideRailToggle: Boolean = false,
    sideRailOpen: Boolean = false,
    onToggleSideRail: (() -> Unit)? = null,
    onSearchOpenChange: ((Boolean) -> Unit)? = null,
    onPickSuggestion: (CatalogDisplayItem) -> Unit = {}
) {
    var searchOpen by remember { mutableStateOf(false) }
    LaunchedEffect(searchOpen) { onSearchOpenChange?.invoke(searchOpen) }
    DisposableEffect(Unit) { onDispose { onSearchOpenChange?.invoke(false) } }
    var localToolsOpen by remember { mutableStateOf(false) }
    val effectiveToolsOpen = if (onToggleTools != null) toolsOpen else localToolsOpen
    val toggleTools: () -> Unit = { if (onToggleTools != null) onToggleTools() else localToolsOpen = !localToolsOpen }

    val hasQ = filter.searchQuery.isNotBlank()
    val activeFacetCount = filter.activeFacetCount()
    val activeFilterCount = activeFacetCount + (if (filter.sortOption != SortOption.CATALOG_ID_ASC) 1 else 0)
    val isVegOn = DietFilter.VEG in filter.selectedDiets
    val isPriceAsc = filter.sortOption == SortOption.PRICE_LOW_HIGH
    val isAvailQuickOn = if (role == UserRole.SELLER) {
        filter.availabilityFilter == AvailabilityFilter.ON_ONLY
    } else {
        filter.availabilityFilter == AvailabilityFilter.IN_CART_ONLY
    }
    val L = PanIndiaStrings.current()
    val isCompactLandscape = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout().isCompactHeight
    val toolsLabel = buildString {
        append(L.tools)
        if (activeFilterCount > 0) append(" ($activeFilterCount)")
        append(if (effectiveToolsOpen) " ▴" else " ▾")
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 8.dp,
                vertical = if (isCompactLandscape || (compactCollapsed && !searchOpen)) 1.dp else 2.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (compactCollapsed && !searchOpen) 2.dp else 4.dp)
    ) {
        if (searchOpen) {
            CollapsibleSearchInput(
                filter.searchQuery,
                { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                { searchOpen = false },
                allItems,
                suggestionScores,
                isTamil
            ) { it ->
                onPickSuggestion(it)
                searchOpen = false
            }
        }

        if (isCompactLandscape && searchOpen) {
            // Compact Landscape Search Focus Mode: maximize room for Search + Suggestions + Product Cards
            return@Column
        } else if (isCompactLandscape) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasQ) Color(0xFF1B5E20) else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 38.dp)
                        .heightIn(min = 32.dp)
                        .clickable { searchOpen = !searchOpen }
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            tint = if (hasQ) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (role == UserRole.SELLER) {
                    if (onOpenVoice != null) {
                        AssistChip(
                            onClick = onOpenVoice,
                            modifier = Modifier.heightIn(min = 32.dp),
                            label = { Text("🎤", fontSize = 12.sp, maxLines = 1) }
                        )
                    }
                    FilterChip(
                        selected = filter.sellerShowAddedOnly,
                        onClick = { onUpdateFilter { it.copy(sellerShowAddedOnly = true) } },
                        modifier = Modifier.heightIn(min = 32.dp),
                        label = { Text(PanIndiaStrings.biText("My Shop", "என் கடை"), fontSize = 10.5.sp, fontWeight = if (filter.sellerShowAddedOnly) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    )
                    FilterChip(
                        selected = !filter.sellerShowAddedOnly,
                        onClick = { onUpdateFilter { it.copy(sellerShowAddedOnly = false) } },
                        modifier = Modifier.heightIn(min = 32.dp),
                        label = { Text("${PanIndiaStrings.biText("All", "அனைத்தும்")} (${allItems.size})", fontSize = 10.5.sp, fontWeight = if (!filter.sellerShowAddedOnly) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    )
                } else {
                    buyerMiddleSlot?.invoke(this)
                }
                FilterChip(
                    selected = effectiveToolsOpen || activeFilterCount > 0,
                    onClick = toggleTools,
                    modifier = Modifier.heightIn(min = 32.dp),
                    leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(14.dp)) },
                    label = { Text(toolsLabel, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                if (showSideRailToggle && onToggleSideRail != null) {
                    FilterChip(
                        selected = sideRailOpen,
                        onClick = onToggleSideRail,
                        modifier = Modifier.heightIn(min = 32.dp),
                        label = { Text(if (sideRailOpen) "◀" else "◧", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    )
                }
                FilterChip(
                    selected = activeFacetCount > 0,
                    onClick = onOpenFilterSheet,
                    modifier = Modifier.heightIn(min = 32.dp),
                    leadingIcon = { Icon(Icons.Default.FilterList, null, Modifier.size(14.dp)) },
                    label = {
                        Text(
                            if (activeFacetCount > 0) "${com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Filter")} ($activeFacetCount)"
                            else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Filter"),
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                FilterChip(
                    selected = filter.sortOption != SortOption.CATALOG_ID_ASC,
                    onClick = onOpenSortSheet,
                    modifier = Modifier.heightIn(min = 32.dp),
                    leadingIcon = { Icon(Icons.Default.Sort, null, Modifier.size(14.dp)) },
                    label = {
                        Text(
                            if (filter.sortOption == SortOption.CATALOG_ID_ASC) com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Sort")
                            else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickTextOrFallback(filter.sortOption.labelEn, filter.sortOption.labelTa),
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                FilterChip(
                    selected = isVegOn,
                    onClick = {
                        onUpdateFilter { cur ->
                            val nextDiets = if (DietFilter.VEG in cur.selectedDiets) cur.selectedDiets - DietFilter.VEG else cur.selectedDiets + DietFilter.VEG
                            cur.copy(selectedDiets = nextDiets)
                        }
                    },
                    modifier = Modifier.heightIn(min = 32.dp),
                    label = { Text("🟢 ${com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Veg")}", fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                FilterChip(
                    selected = isAvailQuickOn,
                    onClick = {
                        onUpdateFilter { cur ->
                            val target = if (role == UserRole.SELLER) AvailabilityFilter.ON_ONLY else AvailabilityFilter.IN_CART_ONLY
                            cur.copy(availabilityFilter = if (cur.availabilityFilter == target) AvailabilityFilter.ALL else target)
                        }
                    },
                    modifier = Modifier.heightIn(min = 32.dp),
                    label = {
                        Text(
                            if (role == UserRole.SELLER) com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("ON Only")
                            else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("In Cart"),
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                FilterChip(
                    selected = isPriceAsc,
                    onClick = {
                        onUpdateFilter { cur ->
                            cur.copy(sortOption = if (cur.sortOption == SortOption.PRICE_LOW_HIGH) SortOption.CATALOG_ID_ASC else SortOption.PRICE_LOW_HIGH)
                        }
                    },
                    modifier = Modifier.heightIn(min = 32.dp),
                    label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("₹ Low"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                if (activeFilterCount > 0) {
                    AssistChip(
                        onClick = { onUpdateFilter { it.resetFacets().copy(sortOption = SortOption.CATALOG_ID_ASC) } },
                        modifier = Modifier.heightIn(min = 32.dp),
                        label = { Text("✕ ${L.reset}", fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    )
                }
                AssistChip(
                    onClick = {
                        val m = ViewMode.values()
                        onUpdateFilter { it.copy(viewMode = m[(it.viewMode.ordinal + 1) % m.size]) }
                    },
                    modifier = Modifier.heightIn(min = 32.dp),
                    leadingIcon = { Icon(Icons.Default.GridView, null, Modifier.size(14.dp)) },
                    label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickTextOrFallback(filter.viewMode.labelEn, filter.viewMode.labelTa), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                AssistChip(
                    onClick = onOpenCustomizeDialog,
                    modifier = Modifier.heightIn(min = 32.dp),
                    leadingIcon = { Icon(Icons.Default.Palette, null, Modifier.size(14.dp)) },
                    label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("UI"), fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
            }
            return@Column
        }

        // Stage 1 (Expanded Header Row): Search + Role Shop Tabs + Tools toggle
        AnimatedVisibility(visible = !compactCollapsed || searchOpen) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasQ) Color(0xFF1B5E20) else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 38.dp)
                        .heightIn(min = 36.dp)
                        .clickable { searchOpen = !searchOpen }
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            tint = if (hasQ) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        if (hasQ && !searchOpen) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "'${filter.searchQuery.trim().take(8)}'",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        } else if (role == UserRole.BUYER && !searchOpen && buyerMiddleSlot == null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                PanIndiaStrings.biText("Search...", "தேடு..."),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                Row(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (role == UserRole.SELLER) {
                        if (onOpenVoice != null) {
                            AssistChip(
                                onClick = onOpenVoice,
                                label = { Text("🎤", fontSize = 12.sp, maxLines = 1) }
                            )
                        }
                        Surface(
                            onClick = { onUpdateFilter { it.copy(sellerShowAddedOnly = true) } },
                            shape = RoundedCornerShape(8.dp),
                            color = if (filter.sellerShowAddedOnly) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            border = BorderStroke(
                                width = if (filter.sellerShowAddedOnly) 2.dp else 1.dp,
                                color = if (filter.sellerShowAddedOnly) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    PanIndiaStrings.biText("My Shop", "என் கடை"),
                                    fontSize = 10.sp,
                                    lineHeight = 1.35.em,
                                    color = if (filter.sellerShowAddedOnly) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (filter.sellerShowAddedOnly) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = { onUpdateFilter { it.copy(sellerShowAddedOnly = false) } },
                            shape = RoundedCornerShape(8.dp),
                            color = if (!filter.sellerShowAddedOnly) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            border = BorderStroke(
                                width = if (!filter.sellerShowAddedOnly) 2.dp else 1.dp,
                                color = if (!filter.sellerShowAddedOnly) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${PanIndiaStrings.biText("All", "அனைத்தும்")} (${allItems.size})",
                                    fontSize = 10.sp,
                                    lineHeight = 1.35.em,
                                    color = if (!filter.sellerShowAddedOnly) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (!filter.sellerShowAddedOnly) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        buyerMiddleSlot?.invoke(this)
                    }
                }
                FilterChip(
                    selected = effectiveToolsOpen || activeFilterCount > 0,
                    onClick = toggleTools,
                    leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(14.dp)) },
                    label = { Text(toolsLabel, fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        // Amazon 1-Tap Quick-Pill Bar (Always sticky; becomes compact 1-line bar when header collapses on scroll)
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (compactCollapsed && !searchOpen) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasQ) Color(0xFF1B5E20) else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clickable { searchOpen = true }
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            tint = if (hasQ) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        if (hasQ) {
                            Spacer(Modifier.width(3.dp))
                            Text(
                                filter.searchQuery.trim().take(6),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (showSideRailToggle && onToggleSideRail != null) {
                FilterChip(
                    selected = sideRailOpen,
                    onClick = onToggleSideRail,
                    modifier = Modifier.heightIn(min = 32.dp),
                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = sideRailOpen, borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.onSurface, borderWidth = 1.dp, selectedBorderWidth = 2.dp),
                    label = {
                        Text(
                            text = if (sideRailOpen) "◀" else "◧",
                            fontSize = 12.sp,
                            fontWeight = if (sideRailOpen) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
            FilterChip(
                selected = activeFacetCount > 0,
                onClick = onOpenFilterSheet,
                modifier = Modifier.heightIn(min = 32.dp),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = activeFacetCount > 0, borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.onSurface, borderWidth = 1.dp, selectedBorderWidth = 2.dp),
                leadingIcon = { Icon(Icons.Default.FilterList, null, Modifier.size(14.dp)) },
                label = {
                    Text(
                        if (activeFacetCount > 0) "${com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Filter")} ($activeFacetCount)"
                        else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Filter"),
                        fontSize = 11.sp,
                        fontWeight = if (activeFacetCount > 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            )
            FilterChip(
                selected = filter.sortOption != SortOption.CATALOG_ID_ASC,
                onClick = onOpenSortSheet,
                modifier = Modifier.heightIn(min = 32.dp),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = filter.sortOption != SortOption.CATALOG_ID_ASC, borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.onSurface, borderWidth = 1.dp, selectedBorderWidth = 2.dp),
                leadingIcon = { Icon(Icons.Default.Sort, null, Modifier.size(14.dp)) },
                label = {
                    Text(
                        if (filter.sortOption == SortOption.CATALOG_ID_ASC) com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Sort")
                        else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickTextOrFallback(filter.sortOption.labelEn, filter.sortOption.labelTa),
                        fontSize = 11.sp,
                        fontWeight = if (filter.sortOption != SortOption.CATALOG_ID_ASC) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            )
            FilterChip(
                selected = isVegOn,
                onClick = {
                    onUpdateFilter { cur ->
                        val nextDiets = if (DietFilter.VEG in cur.selectedDiets) cur.selectedDiets - DietFilter.VEG else cur.selectedDiets + DietFilter.VEG
                        cur.copy(selectedDiets = nextDiets)
                    }
                },
                modifier = Modifier.heightIn(min = 32.dp),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = isVegOn, borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.onSurface, borderWidth = 1.dp, selectedBorderWidth = 2.dp),
                label = {
                    Text(
                        "🟢 ${com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Veg")}",
                        fontSize = 11.sp,
                        fontWeight = if (isVegOn) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            )
            FilterChip(
                selected = isAvailQuickOn,
                onClick = {
                    onUpdateFilter { cur ->
                        val target = if (role == UserRole.SELLER) AvailabilityFilter.ON_ONLY else AvailabilityFilter.IN_CART_ONLY
                        cur.copy(availabilityFilter = if (cur.availabilityFilter == target) AvailabilityFilter.ALL else target)
                    }
                },
                modifier = Modifier.heightIn(min = 32.dp),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = isAvailQuickOn, borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.onSurface, borderWidth = 1.dp, selectedBorderWidth = 2.dp),
                label = {
                    Text(
                        if (role == UserRole.SELLER) com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("ON Only")
                        else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("In Cart"),
                        fontSize = 11.sp,
                        fontWeight = if (isAvailQuickOn) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            )
            FilterChip(
                selected = isPriceAsc,
                onClick = {
                    onUpdateFilter { cur ->
                        cur.copy(
                            sortOption = if (cur.sortOption == SortOption.PRICE_LOW_HIGH) SortOption.CATALOG_ID_ASC
                            else SortOption.PRICE_LOW_HIGH
                        )
                    }
                },
                modifier = Modifier.heightIn(min = 32.dp),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = isPriceAsc, borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.onSurface, borderWidth = 1.dp, selectedBorderWidth = 2.dp),
                label = {
                    Text(
                        com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("₹ Low"),
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            )
            if (activeFilterCount > 0) {
                AssistChip(
                    onClick = { onUpdateFilter { it.resetFacets().copy(sortOption = SortOption.CATALOG_ID_ASC) } },
                    modifier = Modifier.heightIn(min = 32.dp),
                    label = {
                        Text(
                            "✕ ${L.reset}",
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        AnimatedVisibility(visible = effectiveToolsOpen && !compactCollapsed) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = {
                        val m = ViewMode.values()
                        onUpdateFilter { it.copy(viewMode = m[(it.viewMode.ordinal + 1) % m.size]) }
                    },
                    label = {
                        Text(
                            com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickTextOrFallback(filter.viewMode.labelEn, filter.viewMode.labelTa),
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.GridView, null, Modifier.size(15.dp)) }
                )
                AssistChip(
                    onClick = onOpenCustomizeDialog,
                    label = {
                        Text(
                            com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("UI"),
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Palette, null, Modifier.size(15.dp)) }
                )
            }
        }
    }
}

@Composable
fun MultiViewCatalogBrowser(
    items: List<CatalogDisplayItem>,
    role: UserRole,
    filter: CatalogFilterState,
    customization: VisualCustomization,
    onSellerToggleEnable: (Int, Boolean) -> Unit,
    onSellerBulkCategory: (String, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit,
    onBuyerSetQty: (Int, Long, Long) -> Unit,
    onBuyerHideItem: (Int) -> Unit,
    volumeKeyStepEnabled: Boolean = false,
    onToggleVolumeKeyStep: ((Boolean) -> Unit)? = null,
    volumeStepEvent: Pair<Int, Int> = 0 to 0,
    onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> },
    onUpdateViewMode: (ViewMode) -> Unit = {},
    onStatusToast: (String) -> Unit = {},
    scrollToTopTick: Int = 0,
    buyerCartLabel: String? = null,
    buyerOverBudget: Boolean = false,
    onOpenCart: (() -> Unit)? = null,
    undoLabel: String? = null,
    onUndo: (() -> Unit)? = null,
    showAdvancedControls: Boolean = false,
    onBuyerOpenVariants: ((CatalogDisplayItem) -> Boolean)? = null,
    onHeaderCollapseChange: ((Boolean) -> Unit)? = null,
    sideRailOpen: Boolean = false,
    onSideRailAvailabilityChange: ((Boolean) -> Unit)? = null,
    activeHorizontalShopType: String = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.ALL_SHOP_TYPE,
    onActiveSubCategorySync: ((String?) -> Unit)? = null,
    onResetAllFilters: (() -> Unit)? = null
) {
    var expandedId by remember { mutableStateOf<Int?>(null) }
    var zoomedItem by remember { mutableStateOf<CatalogDisplayItem?>(null) }
    var wheelFiltered by remember(role) { mutableStateOf<List<CatalogDisplayItem>?>(null) }
    var azOpen by remember(role) { mutableStateOf(false) }
    var azLetter by remember(role) { mutableStateOf<String?>(null) }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val kb = LocalSoftwareKeyboardController.current

    LaunchedEffect(showAdvancedControls) {
        if (!showAdvancedControls) {
            wheelFiltered = null
            azOpen = false
            azLetter = null
        }
    }

    val baseItems = if (items.isEmpty()) emptyList() else (if (showAdvancedControls) (wheelFiltered ?: items) else items)
    val azLangCode = LocalIndiaLang.current.code
    val azI18nRev = com.mecheri636.offline.ui.catalog.PanIndiaI18nStore.currentRevision()
    val azBucketOf: (CatalogDisplayItem) -> String = { item ->
        if (azLangCode.equals("en", ignoreCase = true)) {
            com.mecheri636.offline.ui.catalog.MozhiMuthalEngine.firstEnglishLetter(item.nameEn)
        } else {
            val disp = com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode(azLangCode, item.productId, item.nameEn, item.nameTa)
            val ch = disp.firstOrNull { it.isLetter() }
            if (ch == null) "#" else if (ch.code < 128) ch.uppercaseChar().toString() else ch.toString()
        }
    }
    val azLetters = remember(baseItems, azLangCode, azI18nRev) {
        val counts = linkedMapOf<String, Int>()
        baseItems.forEach { item ->
            val k = azBucketOf(item)
            counts[k] = (counts[k] ?: 0) + 1
        }
        val sorted = linkedMapOf<String, Int>()
        counts.keys.filter { it != "#" }.sorted().forEach { k -> sorted[k] = counts[k]!! }
        counts["#"]?.let { sorted["#"] = it }
        sorted
    }
    LaunchedEffect(azLetters) { if (azLetter != null && azLetter !in azLetters.keys) azLetter = null }
    val displayItems = remember(baseItems, azLetter, azLangCode, azI18nRev) {
        if (azLetter == null) baseItems else baseItems.filter { azBucketOf(it) == azLetter }
    }
    val span = when (filter.viewMode) {
        ViewMode.GRID_2_COL -> 2
        ViewMode.GRID_3_MINI -> 4
        ViewMode.COMPACT_LIST -> 1
        else -> 3
    }
    val pageItems = when (filter.viewMode) {
        ViewMode.GRID_2_COL -> 6
        ViewMode.GRID_3_MINI -> 12
        ViewMode.COMPACT_LIST -> 6
        else -> 9
    }
    val minForPager = if (filter.viewMode == ViewMode.GRID_3_MINI) 8 else 6
    var targetIdx by remember(displayItems.size, filter.viewMode) { mutableStateOf(0) }
    val liveFirst = if (filter.viewMode == ViewMode.COMPACT_LIST) listState.firstVisibleItemIndex else gridState.firstVisibleItemIndex
    LaunchedEffect(liveFirst) { targetIdx = liveFirst }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick > 0) {
            targetIdx = 0
            gridState.animateScrollToItem(0)
            listState.animateScrollToItem(0)
        }
    }
    fun stepPage(delta: Int) {
        if (displayItems.isEmpty()) return
        val base = (targetIdx / span) * span
        val maxBase = ((displayItems.lastIndex / span) * span).coerceAtLeast(0)
        val nxt = (base + delta * pageItems).coerceIn(0, maxBase)
        targetIdx = nxt
        scope.launch {
            if (filter.viewMode == ViewMode.COMPACT_LIST) listState.animateScrollToItem(nxt)
            else gridState.animateScrollToItem(nxt)
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val collapseThresholdPx = remember(density) { with(density) { 24.dp.toPx() } }
    val expandThresholdPx = remember(density) { with(density) { 16.dp.toPx() } }
    var headerCollapsed by remember(role) { mutableStateOf(false) }
    val scrollAccumState = remember(role) { mutableStateOf(0f) }
    val canCollapseHeader = displayItems.size > pageItems
    val canCollapseRef = rememberUpdatedState(canCollapseHeader)
    val onCollapseRef = rememberUpdatedState(onHeaderCollapseChange)

    LaunchedEffect(liveFirst, canCollapseHeader) {
        if ((!canCollapseHeader || liveFirst == 0) && headerCollapsed) {
            headerCollapsed = false
            scrollAccumState.value = 0f
            onCollapseRef.value?.invoke(false)
        }
    }
    DisposableEffect(role) {
        onDispose { onCollapseRef.value?.invoke(false) }
    }

    val hideKb = remember(kb, collapseThresholdPx, expandThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag) {
                    kb?.hide()
                    if (onCollapseRef.value != null && canCollapseRef.value) {
                        val dy = available.y
                        if (dy < 0f) {
                            val acc = if (scrollAccumState.value > 0f) dy else scrollAccumState.value + dy
                            scrollAccumState.value = acc
                            if (acc <= -collapseThresholdPx && !headerCollapsed) {
                                headerCollapsed = true
                                scrollAccumState.value = 0f
                                onCollapseRef.value?.invoke(true)
                            }
                        } else if (dy > 0f) {
                            val acc = if (scrollAccumState.value < 0f) dy else scrollAccumState.value + dy
                            scrollAccumState.value = acc
                            if (acc >= expandThresholdPx && headerCollapsed) {
                                headerCollapsed = false
                                scrollAccumState.value = 0f
                                onCollapseRef.value?.invoke(false)
                            }
                        }
                    }
                }
                return Offset.Zero
            }
        }
    }
    val pinchMod = Modifier.twoFingerPinchAndUndo(
        {
            val m = when (filter.viewMode) {
                ViewMode.GRID_2_COL -> ViewMode.ADAPTIVE_GRID
                ViewMode.ADAPTIVE_GRID -> ViewMode.GRID_3_MINI
                else -> filter.viewMode
            }
            if (m != filter.viewMode) onUpdateViewMode(m)
        },
        {
            val m = when (filter.viewMode) {
                ViewMode.GRID_3_MINI -> ViewMode.ADAPTIVE_GRID
                ViewMode.ADAPTIVE_GRID -> ViewMode.GRID_2_COL
                else -> filter.viewMode
            }
            if (m != filter.viewMode) onUpdateViewMode(m)
        },
        { onUndo?.invoke() }
    )
    LaunchedEffect(customization.expandStyle) {
        expandedId = null
        zoomedItem = null
    }
    val onTap: (CatalogDisplayItem) -> Unit = { item ->
        if (role == UserRole.BUYER && onBuyerOpenVariants?.invoke(item) == true) {
            // Opened adaptive BuyerVariantPickerDialog
        } else if (customization.expandStyle == ExpandStyle.ZOOM_PREVIEW_CARD) {
            zoomedItem = item
        } else {
            expandedId = if (expandedId == item.productId) null else item.productId
        }
    }

    val isCompactLandscape = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout().isCompactHeight
    val powerToolsContent: @Composable () -> Unit = {
        val wheelDispLang = com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code
        MozhiMuthalWheelPanel(
            items,
            LocalIndiaLang.current.code == "ta",
            true,
            volumeKeyStepEnabled,
            onToggleVolumeKeyStep,
            volumeStepEvent,
            { it.nameTa },
            { it.nameEn },
            { it.categoryCode },
            { it.shapeCode },
            { wheelFiltered = it },
            ::stepPage,
            if (role == UserRole.SELLER) "sellerWheelExpanded" else "buyerWheelExpanded",
            false,
            onStatusToast,
            displayLabel = { com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode(wheelDispLang, it.productId, it.nameEn, it.nameTa) }
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    azOpen || azLetter != null,
                    { azOpen = !azOpen },
                    { val azRng = com.mecheri636.offline.ui.catalog.MozhiMuthalEngine.scriptRangeLabel(com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code); Text(if (azLetter != null) "$azRng: $azLetter ${if (azOpen) "▴" else "▾"}" else if (azOpen) "$azRng ▴" else "$azRng ▾", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                if (azLetter != null) {
                    AssistChip({ azLetter = null }, { Text(PanIndiaStrings.biText("✕ All", "✕ அனை"), fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
                }
            }
            FilterChip(
                filter.viewMode == ViewMode.ACCORDION_HEADERS,
                { onUpdateViewMode(if (filter.viewMode == ViewMode.ACCORDION_HEADERS) ViewMode.ADAPTIVE_GRID else ViewMode.ACCORDION_HEADERS) },
                { Text("📁 ${PanIndiaStrings.biText("Items", "பொருட்கள்")} (${displayItems.size})", fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
            )
        }
        if (azOpen && azLetters.isNotEmpty()) {
            Box(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                CompactAZLetterGrid(azLetters, azLetter, { sel -> azLetter = sel; if (sel != null) azOpen = false })
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Power tools (MozhiMuthal Wheel + A-Z Strip) stay above list in Portrait, side-by-side in Landscape
        AnimatedVisibility(visible = !isCompactLandscape && showAdvancedControls && items.isNotEmpty()) {
            Column(Modifier.fillMaxWidth()) {
                powerToolsContent()
            }
        }

        val isContiguousSort = filter.sortOption == SortOption.CATALOG_ID_ASC && azLetter == null
        val railIndex = remember(displayItems, isContiguousSort) {
            CategoryRailEngine.buildIndex(
                items = displayItems,
                idSelector = { it.productId },
                categoryCodeSelector = { it.categoryCode },
                categoryEnSelector = { it.categoryEn },
                categoryTaSelector = { it.categoryTa },
                groupContiguously = isContiguousSort
            )
        }
        val canShowRail = com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.shouldAllowSideRail(filter.viewMode)
        val onRailAvailRef = rememberUpdatedState(onSideRailAvailabilityChange)
        LaunchedEffect(canShowRail) {
            onRailAvailRef.value?.invoke(canShowRail)
        }

        var localRailCategory by remember(role, filter.sortOption, filter.selectedCategories, azLetter, activeHorizontalShopType) {
            mutableStateOf<String?>(null)
        }
        LaunchedEffect(railIndex.railEntries) {
            if (localRailCategory != null && railIndex.railEntries.none { it.code == localRailCategory }) {
                localRailCategory = null
            }
        }

        val safeDisplayItems = remember(railIndex, isContiguousSort, localRailCategory) {
            if (!isContiguousSort && localRailCategory != null) {
                railIndex.orderedItems.filter { it.categoryCode == localRailCategory }
            } else {
                railIndex.orderedItems
            }
        }

        var tapLockUntilMs by remember(role) { mutableStateOf(0L) }
        var activeRailCategory by remember(role) { mutableStateOf<String?>(null) }
        LaunchedEffect(activeHorizontalShopType) {
            tapLockUntilMs = System.currentTimeMillis() + com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.SYNC_LOCK_MS
            localRailCategory = null
            activeRailCategory = null
            targetIdx = 0
            if (filter.viewMode == ViewMode.COMPACT_LIST) listState.scrollToItem(0)
            else gridState.scrollToItem(0)
        }
        val liveVisibleCategory by remember(railIndex, filter.viewMode, isContiguousSort, localRailCategory) {
            derivedStateOf {
                if (!isContiguousSort) {
                    localRailCategory
                } else {
                    val idx = if (filter.viewMode == ViewMode.COMPACT_LIST) listState.firstVisibleItemIndex else gridState.firstVisibleItemIndex
                    if (idx <= 0 && activeRailCategory == null) null else railIndex.categoryAtItemIndex(idx)
                }
            }
        }
        LaunchedEffect(liveVisibleCategory, isContiguousSort, localRailCategory) {
            if (!isContiguousSort) {
                activeRailCategory = localRailCategory
            } else if (com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.shouldAcceptScrollSpy(System.currentTimeMillis(), tapLockUntilMs, isContiguousSort)) {
                activeRailCategory = liveVisibleCategory
            }
        }

        val syncedSubCatForHorizontal by remember(railIndex, filter.viewMode, isContiguousSort, activeRailCategory) {
            derivedStateOf {
                val idx = if (filter.viewMode == ViewMode.COMPACT_LIST) listState.firstVisibleItemIndex else gridState.firstVisibleItemIndex
                com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.resolveSyncedSubCategory(
                    activeRailCategory = activeRailCategory,
                    railEntries = railIndex.railEntries,
                    isContiguousSort = isContiguousSort,
                    firstVisibleIndex = idx,
                    categoryAtFirstVisible = railIndex.categoryAtItemIndex(idx)
                )
            }
        }
        val onSubCatSyncRef = rememberUpdatedState(onActiveSubCategorySync)
        LaunchedEffect(syncedSubCatForHorizontal) {
            onSubCatSyncRef.value?.invoke(syncedSubCatForHorizontal)
        }

        val onSelectRailCategory: (String?) -> Unit = { catCode ->
            if (isContiguousSort) {
                tapLockUntilMs = System.currentTimeMillis() + com.mecheri636.offline.ui.catalog.DualAxisNavigationEngine.SYNC_LOCK_MS
                activeRailCategory = catCode
                val destIdx = if (catCode == null) 0 else (railIndex.categoryStartIndex[catCode] ?: 0)
                val safeDest = destIdx.coerceIn(0, (safeDisplayItems.lastIndex).coerceAtLeast(0))
                targetIdx = safeDest
                scope.launch {
                    if (filter.viewMode == ViewMode.COMPACT_LIST) listState.animateScrollToItem(safeDest)
                    else gridState.animateScrollToItem(safeDest)
                }
            } else {
                val nextCat = if (catCode == null || localRailCategory == catCode) null else catCode
                localRailCategory = nextCat
                activeRailCategory = nextCat
                targetIdx = 0
                scope.launch {
                    if (filter.viewMode == ViewMode.COMPACT_LIST) listState.scrollToItem(0)
                    else gridState.scrollToItem(0)
                }
            }
        }

        val isGridMode = filter.viewMode != ViewMode.ACCORDION_HEADERS && filter.viewMode != ViewMode.COMPACT_LIST
        val inlineGridItem = remember(safeDisplayItems, expandedId, isGridMode, customization.expandStyle) {
            if (isGridMode && customization.expandStyle == ExpandStyle.INLINE_EXPAND && expandedId != null) {
                safeDisplayItems.firstOrNull { it.productId == expandedId }
            } else null
        }

        inlineGridItem?.let { item ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .heightIn(max = 300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    ExpandedProductDetailPanel(
                        item = item,
                        role = role,
                        largeIconDp = if (customization.iconDensity == IconDensity.MEDIUM) 76 else 52,
                        onSellerToggleEnable = onSellerToggleEnable,
                        onSellerEditItem = onSellerEditItem,
                        onBuyerSetQty = onBuyerSetQty,
                        onBuyerHideItem = onBuyerHideItem,
                        onClose = { expandedId = null }
                    )
                }
            }
        }

        if (safeDisplayItems.isEmpty()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedVisibility(visible = isCompactLandscape && showAdvancedControls && items.isNotEmpty()) {
                    Row(Modifier.fillMaxHeight()) {
                        Column(
                            Modifier
                                .width(304.dp)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 8.dp)
                        ) {
                            powerToolsContent()
                        }
                        VerticalDivider(thickness = 1.dp)
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (role == UserRole.SELLER && filter.sellerShowAddedOnly && items.isEmpty())
                                PanIndiaStrings.biText("No items added yet.", "பொருட்கள் இல்லை.")
                            else
                                PanIndiaStrings.biText("No matching items found.", "பொருந்தும் பொருட்கள் இல்லை."),
                            textAlign = TextAlign.Center
                        )
                        if (onResetAllFilters != null) {
                            FilledTonalButton(
                                onClick = onResetAllFilters,
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Text(
                                    com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Show All"),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val showRailNow = sideRailOpen && canShowRail
            Row(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedVisibility(visible = isCompactLandscape && showAdvancedControls && items.isNotEmpty()) {
                    Row(Modifier.fillMaxHeight()) {
                        Column(
                            Modifier
                                .width(304.dp)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 8.dp)
                        ) {
                            powerToolsContent()
                        }
                        VerticalDivider(thickness = 1.dp)
                    }
                }
                AnimatedVisibility(visible = showRailNow) {
                    Row(Modifier.fillMaxHeight()) {
                        CategorySideRail(
                            entries = railIndex.railEntries,
                            totalCount = railIndex.orderedItems.size,
                            activeCategoryCode = activeRailCategory,
                            onSelectCategory = onSelectRailCategory
                        )
                        VerticalDivider(thickness = 1.dp)
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .nestedScroll(hideKb)
                        .then(pinchMod)
                ) {
                    val effectiveSpan = CategoryRailEngine.computeResponsiveColumns(
                        availableWidthDp = maxWidth.value.toInt(),
                        requestedColumns = span,
                        isMini = filter.viewMode == ViewMode.GRID_3_MINI
                    )
                    when (filter.viewMode) {
                        ViewMode.ACCORDION_HEADERS -> AccordionHeadersBrowser(
                            CatalogFilterEngine.groupByCategory(safeDisplayItems),
                            role,
                            customization,
                            expandedId,
                            onTap,
                            onSellerToggleEnable,
                            onSellerBulkCategory,
                            onSellerEditItem,
                            onBuyerSetQty,
                            onBuyerHideItem,
                            filter.searchQuery.isNotBlank() || azLetter != null,
                            "${role.name}|${filter.searchQuery.trim()}|${azLetter.orEmpty()}"
                        )
                        ViewMode.COMPACT_LIST -> LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 76.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(safeDisplayItems, key = { it.productId }, contentType = { "COMPACT_ROW" }) { it ->
                                CompactProductRow(
                                    it, role, customization, expandedId == it.productId,
                                    { onTap(it) }, onSellerToggleEnable, onSellerEditItem,
                                    onBuyerSetQty, onBuyerHideItem, onSellerQuickPriceDelta
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(effectiveSpan),
                            state = gridState,
                            contentPadding = PaddingValues(start = 8.dp, top = 6.dp, end = 8.dp, bottom = 76.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = safeDisplayItems,
                                key = { it.productId },
                                contentType = { "GRID_CARD" }
                            ) { it ->
                                GridProductCard(
                                    item = it,
                                    role = role,
                                    customization = customization,
                                    mini = effectiveSpan >= 4,
                                    onTap = { onTap(it) },
                                    onSellerToggleEnable = onSellerToggleEnable,
                                    onSellerEditItem = onSellerEditItem,
                                    onBuyerSetQty = onBuyerSetQty,
                                    onSellerQuickPriceDelta = onSellerQuickPriceDelta,
                                    isExpanded = expandedId == it.productId && customization.expandStyle == ExpandStyle.INLINE_EXPAND,
                                    onBuyerHideItem = onBuyerHideItem,
                                    onCloseExpand = { expandedId = null }
                                )
                            }
                        }
                    }
                }
            }
        }
        val showPager = filter.viewMode != ViewMode.ACCORDION_HEADERS && safeDisplayItems.size > minForPager
        val totP = ((safeDisplayItems.size + pageItems - 1) / pageItems).coerceAtLeast(1)
        val curP = ((targetIdx / pageItems) + 1).coerceIn(1, totP)
        CatalogDockedFooterBar(showPager, curP, totP, ::stepPage, buyerCartLabel, buyerOverBudget, onOpenCart, undoLabel, onUndo)
    }

    zoomedItem?.let { item ->
        val zoomAdaptive = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout()
        val zoomIconDp = if (zoomAdaptive.isCompactHeight) 64 else if (customization.iconDensity == IconDensity.MEDIUM) 124 else 88
        Dialog({ zoomedItem = null }) {
            Card(Modifier.fillMaxWidth().imePadding()) {
                Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    ExpandedProductDetailPanel(
                        item, role, zoomIconDp,
                        { id, en -> onSellerToggleEnable(id, en); zoomedItem = null },
                        { zoomedItem = null; onSellerEditItem(it) },
                        { id, m, p -> onBuyerSetQty(id, m, p); zoomedItem = null },
                        { onBuyerHideItem(it); zoomedItem = null },
                        { zoomedItem = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun AccordionHeadersBrowser(
    sections: List<CategorySection>,
    role: UserRole,
    customization: VisualCustomization,
    expandedProductId: Int?,
    onTapItem: (CatalogDisplayItem) -> Unit,
    onSellerToggleEnable: (Int, Boolean) -> Unit,
    onSellerBulkCategory: (String, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit,
    onBuyerSetQty: (Int, Long, Long) -> Unit,
    onBuyerHideItem: (Int) -> Unit,
    autoExpandAll: Boolean = false,
    autoExpandKey: String = ""
) {
    val listState = rememberLazyListState()
    val sortedSections = remember(sections) { sections.sortedBy { it.titleEn.lowercase() } }
    var expandedHeaders by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(autoExpandKey) {
        expandedHeaders = if (autoExpandAll) sortedSections.map { it.code }.toSet() else emptySet()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically
        ) {
            Text(
                "📁 ${PanIndiaStrings.biText("Categories", "பிரிவுகள்")} (${sortedSections.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    { expandedHeaders = sortedSections.map { it.code }.toSet() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 30.dp)
                ) { Text(PanIndiaStrings.biText("▼ Open", "▼ திற"), fontSize = 11.sp) }
                TextButton(
                    { expandedHeaders = emptySet() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 30.dp)
                ) { Text(PanIndiaStrings.biText("▲ Fold", "▲ மடி"), fontSize = 11.sp) }
            }
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            sortedSections.forEach { sec ->
                val isOpen = sec.code in expandedHeaders
                val azItems = sec.items.sortedBy { it.nameEn.lowercase() }
                item(key = "hdr_${sec.code}") {
                    val title = PanIndiaStrings.categoryText(sec.code, sec.titleEn, sec.titleTa)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOpen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    expandedHeaders = if (sec.code in expandedHeaders) expandedHeaders - sec.code else expandedHeaders + sec.code
                                }
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    if (isOpen) "▾" else "▸",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        "${sec.items.size}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (role == UserRole.SELLER) {
                            val allOn = sec.items.all { it.isEnabledInShop }
                            OutlinedButton(
                                onClick = { onSellerBulkCategory(sec.code, !allOn) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text(
                                    if (allOn) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+All", "+அனை"),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
                if (isOpen) {
                    items(azItems, key = { "item_${it.productId}" }) { item ->
                        CompactProductRow(
                            item, role, customization, expandedProductId == item.productId,
                            { onTapItem(item) }, onSellerToggleEnable, onSellerEditItem,
                            onBuyerSetQty, onBuyerHideItem
                        )
                        HorizontalDivider(thickness = 0.5.dp)
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}
