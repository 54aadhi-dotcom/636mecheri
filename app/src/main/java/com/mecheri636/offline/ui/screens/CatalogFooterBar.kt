package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
@Composable internal fun CatalogDockedFooterBar(
    showPager: Boolean, currentPage: Int, totalPages: Int, onStepPage: (Int) -> Unit,
    buyerCartLabel: String? = null, buyerOverBudget: Boolean = false, onOpenCart: (() -> Unit)? = null,
    undoLabel: String? = null, onUndo: (() -> Unit)? = null
) {
    val isCompactLandFooter = com.mecheri636.offline.ui.theme.rememberAdaptiveLayout().isCompactHeight
    val isImeOpenFooter = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    if (isCompactLandFooter && isImeOpenFooter) return
    val showLeft = undoLabel != null || buyerCartLabel != null
    if (!showPager && !showLeft) return
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().height(40.dp)) {
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (undoLabel != null && onUndo != null) Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.clickable { onUndo() }) { Text("Undo $undoLabel", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    else if (buyerCartLabel != null && onOpenCart != null) Surface(shape = RoundedCornerShape(12.dp), color = if (buyerOverBudget) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.clickable { onOpenCart() }) { Text(buyerCartLabel, Modifier.padding(horizontal = 9.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (showPager) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton({ onStepPage(-1) }, enabled = currentPage > 1, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text("▲", fontSize = 12.sp) }
                    Text("$currentPage/$totalPages", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                    FilledTonalButton({ onStepPage(1) }, enabled = currentPage < totalPages, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text("▼", fontSize = 12.sp) }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
