@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.domain.OrderSortMode
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import com.mecheri636.offline.ui.catalog.LocalIndiaLang
import com.mecheri636.offline.ui.catalog.OrganizerLabels
import com.mecheri636.offline.ui.catalog.PanIndiaStrings

data class OrganizerStatusOption(
    val key: String,
    val label: String,
    val count: Int,
    val isAlert: Boolean = false
)

fun organizerSortShortLabel(mode: OrderSortMode, o: OrganizerLabels, langCode: String): String = when (mode) {
    OrderSortMode.CATEGORY -> o.category
    OrderSortMode.NAME -> if (langCode.lowercase() == "ta") "அ-ன" else "A-Z"
    OrderSortMode.PRICE_DESC -> o.highPrice
    OrderSortMode.PRICE_ASC -> o.lowPrice
    OrderSortMode.QTY_DESC -> o.qtySort
}

fun nextOrderSortMode(current: OrderSortMode, includeQty: Boolean): OrderSortMode {
    val cycle = if (includeQty) {
        listOf(OrderSortMode.CATEGORY, OrderSortMode.NAME, OrderSortMode.PRICE_DESC, OrderSortMode.PRICE_ASC, OrderSortMode.QTY_DESC)
    } else {
        listOf(OrderSortMode.CATEGORY, OrderSortMode.NAME, OrderSortMode.PRICE_DESC, OrderSortMode.PRICE_ASC)
    }
    val idx = cycle.indexOf(current)
    return cycle[(idx + 1) % cycle.size]
}

@Composable
fun OrderOrganizerControlsBar(
    statusOptions: List<OrganizerStatusOption>,
    selectedStatusKey: String,
    onSelectStatus: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    showWheel: Boolean,
    onToggleWheel: () -> Unit,
    groupByCategory: Boolean,
    onToggleGroupByCategory: () -> Unit,
    allCategoriesCollapsed: Boolean,
    onToggleExpandCollapseAll: () -> Unit,
    sortMode: OrderSortMode,
    onCycleSort: () -> Unit,
    compactMode: Boolean,
    onToggleCompactMode: () -> Unit,
    scriptBuckets: LinkedHashMap<String, Int>,
    selectedBucket: String?,
    onSelectBucket: (String?) -> Unit,
    totalItemCount: Int,
    modifier: Modifier = Modifier
) {
    val O = PanIndiaStrings.orgCurrent()
    val langCode = LocalIndiaLang.current.code

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: Single-line scrollable Status Filter Chips
        if (statusOptions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                statusOptions.forEach { opt ->
                    val picked = opt.key == selectedStatusKey
                    FilterChip(
                        selected = picked,
                        onClick = { onSelectStatus(opt.key) },
                        label = {
                            Text(
                                "${opt.label} (${opt.count})",
                                fontSize = 11.sp,
                                fontWeight = if (picked || opt.isAlert) FontWeight.Bold else FontWeight.Medium,
                                color = if (!picked && opt.isAlert && opt.count > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }

        // Row 2: Search Box (localized placeholder, zero hardcoded A-Z)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    O.searchHint,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = O.searchHint, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp)
        )

        // Row 3: Single-line scrollable Action Tools (Wheel | Group | Open/Fold | Sort | Compact)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = showWheel,
                onClick = onToggleWheel,
                label = {
                    Text(
                        "🎡 ${O.wheel}",
                        fontSize = 11.sp,
                        fontWeight = if (showWheel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
            FilterChip(
                selected = groupByCategory,
                onClick = onToggleGroupByCategory,
                label = {
                    Text(
                        "📁 ${O.category}",
                        fontSize = 11.sp,
                        fontWeight = if (groupByCategory) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
            if (groupByCategory) {
                FilterChip(
                    selected = false,
                    onClick = onToggleExpandCollapseAll,
                    label = {
                        Text(
                            if (allCategoriesCollapsed) "▾ ${O.expandAll}" else "▴ ${O.collapseAll}",
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
            FilterChip(
                selected = sortMode != OrderSortMode.CATEGORY,
                onClick = onCycleSort,
                label = {
                    Text(
                        "↕ ${organizerSortShortLabel(sortMode, O, langCode)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
            FilterChip(
                selected = compactMode,
                onClick = onToggleCompactMode,
                label = {
                    Text(
                        "☰ ${O.compact}",
                        fontSize = 11.sp,
                        fontWeight = if (compactMode) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
        }

        // Row 4: Native-script single-row scrollable index chips (hidden while Wheel is open)
        if (!showWheel && scriptBuckets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val allSelected = selectedBucket == null
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 34.dp)
                        .clickable { onSelectBucket(null) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${O.all}($totalItemCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                scriptBuckets.forEach { (bucket, count) ->
                    val picked = selectedBucket == bucket
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = if (picked) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 34.dp)
                            .clickable { onSelectBucket(if (picked) null else bucket) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "$bucket($count)",
                                fontSize = 11.sp,
                                fontWeight = if (picked) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CollapsibleCategoryHeader(
    categoryLabel: String,
    countText: String,
    totalPaise: Long?,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 38.dp)
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isExpanded) "▾" else "▸",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(6.dp))
            Text(
                categoryLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                countText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            if (totalPaise != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    CatalogFilterEngine.formatRs(totalPaise),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun CompactBuyerCartRow(
    displayName: String,
    qtyText: String,
    totalPaise: Long?,
    isPaused: Boolean,
    needsFix: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        needsFix -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        isPaused -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }
    val statusIcon = when {
        needsFix -> "⚠"
        isPaused -> "⏸"
        else -> "•"
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                statusIcon,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (needsFix) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(6.dp))
            Text(
                displayName,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                qtyText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (totalPaise != null && !isPaused) CatalogFilterEngine.formatRs(totalPaise) else "—",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (needsFix) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "▾",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
@Composable
fun CompactSellerPackRow(
    displayName: String,
    qtyText: String,
    totalPaise: Long,
    isSoldOut: Boolean,
    isClamped: Boolean,
    isHazard: Boolean,
    isPacked: Boolean,
    isTap1: Boolean,
    showPackAction: Boolean,
    onTapPack: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isSoldOut || isHazard -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        isClamped -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        isPacked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surface
    }
    val statusIcon = when {
        isHazard || isSoldOut || isClamped -> "⚠"
        isPacked -> "✔"
        else -> "•"
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                statusIcon,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isHazard || isSoldOut || isClamped -> MaterialTheme.colorScheme.error
                    isPacked -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(6.dp))
            Text(
                displayName,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSoldOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                qtyText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (isSoldOut) "₹0" else CatalogFilterEngine.formatRs(totalPaise),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSoldOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
            if (showPackAction && !isSoldOut) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isPacked -> MaterialTheme.colorScheme.primary
                        isTap1 -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 32.dp)
                        .clickable(onClick = onTapPack)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when {
                                isPacked -> "✔"
                                isTap1 -> "✔?"
                                else -> "○"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
