package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.catalog.CategoryRailEntry
import com.mecheri636.offline.ui.catalog.PanIndiaStrings

/**
 * Modular 72dp collapsible Left Category Rail (Blinkit/Zepto style).
 * Multi-language safe: dedicated 3dp left indicator lane + centered 69dp tile
 * with generous lineHeight (+3sp) and 2-line Ellipsis for all Indian scripts.
 */
@Composable
fun CategorySideRail(
    entries: List<CategoryRailEntry>,
    totalCount: Int,
    activeCategoryCode: String?,
    onSelectCategory: (String?) -> Unit,
    modifier: Modifier = Modifier,
    railWidth: Dp = 72.dp
) {
    val safeEntries = remember(entries) { entries.distinctBy { it.code } }
    val railState = rememberLazyListState()

    LaunchedEffect(activeCategoryCode, safeEntries) {
        if (activeCategoryCode == null) {
            if (railState.firstVisibleItemIndex > 0) {
                railState.animateScrollToItem(0)
            }
        } else {
            val idx = safeEntries.indexOfFirst { it.code == activeCategoryCode }
            if (idx >= 0) {
                val target = (idx + 1 - 1).coerceAtLeast(0)
                val visible = railState.layoutInfo.visibleItemsInfo.map { it.index }
                if ((idx + 1) !in visible) {
                    railState.animateScrollToItem(target)
                }
            }
        }
    }

    LazyColumn(
        state = railState,
        contentPadding = PaddingValues(top = 4.dp, bottom = 76.dp),
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
    ) {
        item(key = "RAIL_ALL") {
            CategoryRailTile(
                icon = "🏪",
                label = PanIndiaStrings.biText("All", "அனைத்து"),
                count = totalCount,
                selected = activeCategoryCode == null,
                onClick = { onSelectCategory(null) }
            )
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
        items(safeEntries, key = { "RAIL_${it.code}" }) { entry ->
            CategoryRailTile(
                icon = entry.icon,
                label = PanIndiaStrings.categoryText(entry.code, entry.labelEn, entry.labelTa),
                count = entry.count,
                selected = activeCategoryCode == entry.code,
                onClick = { onSelectCategory(entry.code) }
            )
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
    }
}

@Composable
private fun CategoryRailTile(
    icon: String,
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(38.dp)
                .background(
                    if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                    RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
                )
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = icon,
                fontSize = 17.sp,
                lineHeight = 20.sp,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                lineHeight = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "$count",
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
