package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CompactSubfolderHeader(
    title: String,
    countBadge: String,
    trailingText: String = "",
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (expanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        border = if (expanded) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (expanded) "▾" else "▸", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                if (countBadge.isNotBlank()) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(countBadge, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
            }
            if (trailingText.isNotBlank()) {
                Text(trailingText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            }
        }
    }
}

@Composable
fun CompactAZLetterGrid(
    letterCounts: Map<String, Int>,
    selectedLetter: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 7
) {
    if (letterCounts.isEmpty()) return
    val totalCount = letterCounts.values.sum()
    val allWord = com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("All", "அனை")
    val entries = listOf<Pair<String?, String>>(null to "$allWord($totalCount)") +
        letterCounts.entries.map { (k, c) -> k to "$k$c" }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        entries.chunked(columns.coerceAtLeast(4)).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (letterKey, lbl) ->
                    val active = selectedLetter == letterKey
                    Surface(
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.weight(if (letterKey == null) 1.55f else 1f).clickable { onSelect(if (active && letterKey != null) null else letterKey) }
                    ) {
                        Box(Modifier.padding(vertical = 5.dp, horizontal = 2.dp), contentAlignment = Alignment.Center) {
                            Text(
                                lbl,
                                fontSize = if (letterKey == null) 8.5.sp else 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun CompactSearchAndAZBar(
    query: String,
    onQueryChange: (String) -> Unit,
    letterCounts: Map<String, Int>,
    selectedLetter: String?,
    onSelectLetter: (String?) -> Unit,
    placeholder: String = "🔍 Search A-Z",
    modifier: Modifier = Modifier
) {
    var showGrid by remember { mutableStateOf(true) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(placeholder, placeholder), fontSize = 12.sp, maxLines = 1) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            if (letterCounts.isNotEmpty()) {
                FilledTonalButton(
                    onClick = { showGrid = !showGrid },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    val azRng = com.mecheri636.offline.ui.catalog.MozhiMuthalEngine.scriptRangeLabel(com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code)
                    Text(if (selectedLetter != null) "$azRng:$selectedLetter" else if (showGrid) "$azRng ▴" else "$azRng ▾", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (showGrid && letterCounts.isNotEmpty()) {
            CompactAZLetterGrid(letterCounts, selectedLetter, onSelectLetter)
        }
    }
}
