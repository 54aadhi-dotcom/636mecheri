package com.mecheri636.offline.ui.catalog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.SmartSuggestionEngine
@Composable fun InlineSuggestionStrip(items: List<CatalogDisplayItem>, scores: Map<Int, Int>, query: String, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit) {
    val ranked = remember(items, scores, query) { SmartSuggestionEngine.rankSuggestions(items, scores, query, 10) }
    if (ranked.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ranked.forEach { it ->
            val out = !it.isEnabledInShop || it.stockStatus == 0
            val pTxt = if (it.pricePaise > 0L) " • ${CatalogFilterEngine.formatRs(it.pricePaise)}" else ""
            val lbl = "${PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa)}$pTxt${if (out) " • —" else ""}"
            Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, if (out) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline), color = if (out) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface, modifier = Modifier.clickable { onPick(it) }) {
                Text(lbl, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
@Composable fun CollapsibleSearchInput(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit, items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPickSuggestion: (CatalogDisplayItem) -> Unit) {
    BackHandler(enabled = true) { onClose() }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos {}; runCatching { fr.requestFocus() } }
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(value = query, onValueChange = onQueryChange, singleLine = true, placeholder = { Text(PanIndiaStrings.biText("Search...", "தேடு..."), fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Default.Search, "Search", Modifier.size(18.dp)) }, trailingIcon = { IconButton({ if (query.isNotEmpty()) onQueryChange("") else onClose() }) { Icon(Icons.Default.Close, "Clear/Close", Modifier.size(18.dp)) } }, modifier = Modifier.fillMaxWidth().focusRequester(fr))
        InlineSuggestionStrip(items, scores, query, isTamil, onPickSuggestion)
    }
}
@Composable fun UnifiedWheelSearchPicker(items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPickItem: (CatalogDisplayItem) -> Unit, showShapeToggle: Boolean = true, volumeKeyStepEnabled: Boolean = false, onToggleVolumeKeyStep: ((Boolean) -> Unit)? = null, volumeStepEvent: Pair<Int, Int> = 0 to 0) {
    var open by remember { mutableStateOf(false) }; var q by remember { mutableStateOf("") }; var wItems by remember(items) { mutableStateOf(items) }
    val matched = remember(wItems, q) { if (q.isBlank()) wItems else wItems.filter { SmartSuggestionEngine.matchesQuery(it, q) } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = if (q.isNotBlank()) Color(0xFF1B5E20) else MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.height(36.dp).clickable { open = !open }) {
                Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Search, "Search", tint = if (q.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp)); if (q.isNotBlank()) { Spacer(Modifier.width(4.dp)); Text("\"${q.take(8)}\"", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) } }
            }
            Text("${PanIndiaStrings.biText("Pick Item", "பொருள் தேர்வு")} (${matched.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        if (open) CollapsibleSearchInput(q, { q = it }, { open = false }, items, scores, isTamil) { onPickItem(it); open = false }
        val curWheelLang = LocalIndiaLang.current.code
        MozhiMuthalWheelPanel(items, isTamil, showShapeToggle, volumeKeyStepEnabled, onToggleVolumeKeyStep, volumeStepEvent, { it.nameTa }, { it.nameEn }, { it.categoryCode }, { it.shapeCode }, { wItems = it }, displayLabel = { PanIndiaProduceNames.nameForCode(curWheelLang, it.productId, it.nameEn, it.nameTa) })
        InlineSuggestionStrip(matched, scores, q, isTamil, onPickItem)
    }
}
