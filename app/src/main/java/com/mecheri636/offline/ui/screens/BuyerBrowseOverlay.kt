package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.mecheri636.offline.data.db.*
import java.text.SimpleDateFormat
import java.util.*
@Composable fun BuyerBrowseHeaderAndOverlays(
    activeShop: BuyerSavedShopEntity?, buyerCart: List<BuyerCartItemEntity>, catalogMap: Map<Int, CatalogDisplayItem>,
    buyerProfile: BuyerProfileEntity?, bundleUndoLabel: String?, onApplyBundle: (RecipeBundleDef) -> Unit,
    onUndoBundle: () -> Unit, onOpenCart: () -> Unit, onScanShopQr: () -> Unit, content: @Composable () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.getDefault()) }
    var packsOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val shopBanner = if (activeShop == null) "Home Market List (160) — Scan QR" else { val st = (System.currentTimeMillis() - activeShop.lastSyncedAt) > SAVINGS_FRESHNESS_MAX_MS; "${activeShop.shopName} • ${fmt.format(Date(activeShop.lastSyncedAt))}${if (st) " (Old)" else ""}" }
                Text(shopBanner, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                TextButton({ packsOpen = !packsOpen }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text(if (packsOpen) "🍲 தொகுப்புகள் ▴" else "🍲 தொகுப்புகள் ▾", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                TextButton(onScanShopQr, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) { Text("Scan QR", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (packsOpen) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            BuyerRecipeAndTemplates.CONTEXTUAL_BUNDLES.forEach { b -> AssistChip({ onApplyBundle(b); packsOpen = false }, { Text("+ ${b.nameTa}", fontSize = 11.sp) }) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}
