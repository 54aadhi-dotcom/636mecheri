package com.mecheri636.offline.ui.screens
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.*
private fun stepMilliFor(unit: String): Long = if (unit == "kg") 250L else 1000L
@Composable fun ProductVectorIcon(productId: Int, contentDescription: String, sizeDp: Int) {
    val resId = remember(productId) { ProductIconMap.drawableFor(productId) }
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) { Image(painterResource(resId), contentDescription, Modifier.fillMaxSize()); if (productId in 77..105) GreensVisualTraitBadge(productId, (sizeDp * 0.42f).toInt().coerceIn(14, 28).dp, Modifier.align(Alignment.BottomEnd)) }
}
@Composable internal fun InPlaceBuyerStepper(item: CatalogDisplayItem, mini: Boolean, onBuyerSetQty: (Int, Long, Long) -> Unit, onOpenExact: () -> Unit) {
    val step = remember(item.unit) { stepMilliFor(item.unit) }; val qty = item.buyerCartQtyMilli
    val presets = remember(item.unit) { if (item.unit == "kg") TouchPresets.WEIGHT_KG else TouchPresets.QTY_UNIT }
    var prev by remember { mutableStateOf<String?>(null) }; val qtyTxt = remember(qty, item.unit) { CatalogFilterEngine.formatQty(qty, item.unit) }
    if (prev != null) { Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) { Text(prev!!, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }; return }
    if (qty <= 0L) {
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary), modifier = Modifier.height(if (mini) 26.dp else 30.dp).touchHoldSlideScrub(presets, if (item.unit == "kg") 1 else 0, { onBuyerSetQty(item.productId, step, item.pricePaise) }, { prev = it }, { v -> onBuyerSetQty(item.productId, v, item.pricePaise) })) {
            Box(Modifier.padding(horizontal = if (mini) 8.dp else 10.dp), contentAlignment = Alignment.Center) { Text(if (mini) "+" else "+ Add", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
    } else {
        val ci = presets.indexOfFirst { it.second >= qty }.let { if (it < 0) presets.lastIndex else it }; val bw = if (mini) 20.dp else 28.dp
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(if (mini) 26.dp else 30.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.fillMaxHeight().width(bw).instantTapOrHoldRepeat { onBuyerSetQty(item.productId, (qty - step).coerceAtLeast(0L), item.pricePaise) }, contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }; Box(Modifier.fillMaxHeight().touchHoldSlideScrub(presets, ci, onOpenExact, { prev = it }, { v -> onBuyerSetQty(item.productId, v, item.pricePaise) }).padding(horizontal = if (mini) 2.dp else 4.dp), contentAlignment = Alignment.Center) { Text(qtyTxt, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (mini) 9.sp else 11.sp, maxLines = 1) }; Box(Modifier.fillMaxHeight().width(bw).instantTapOrHoldRepeat { onBuyerSetQty(item.productId, qty + step, item.pricePaise) }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) } } }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun CompactProductRow(item: CatalogDisplayItem, role: UserRole, customization: VisualCustomization, isExpanded: Boolean, onTap: () -> Unit, onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerEditItem: (CatalogDisplayItem) -> Unit, onBuyerSetQty: (Int, Long, Long) -> Unit, onBuyerHideItem: (Int) -> Unit, onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> }) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop; var ratePrev by remember { mutableStateOf<String?>(null) }; val priceStr = remember(item.pricePaise, item.unit) { "${CatalogFilterEngine.formatRs(item.pricePaise)}/${item.unit}" }
    Column(Modifier.fillMaxWidth().alpha(if (unavail) 0.45f else 1f).combinedClickable(onClick = onTap, onLongClick = { if (role == UserRole.SELLER) onSellerEditItem(item) else onTap() }).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = (customization.iconDensity.rowDp - 10).dp), verticalAlignment = Alignment.CenterVertically) {
            ProductVectorIcon(item.productId, item.nameEn, customization.iconDensity.iconDp); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(if (customization.language == AppLanguage.ENGLISH) item.nameEn else item.nameTa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis); if (customization.language == AppLanguage.BILINGUAL) Text(item.nameEn, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis); val st = when (item.stockStatus) { 1 -> "In"; 2 -> "Low"; else -> "Out" }; val sub = when { unavail -> "Not in shop / கடையில் இல்லை"; role == UserRole.BUYER && item.pricePaise == 0L -> "Home List • ${item.unit}"; else -> buildString {
                    append("${ratePrev ?: priceStr} • ${item.qualityGrade}:${String.format(java.util.Locale.US, "%.1f", item.stockQtyMilli / 1000.0)}${item.unit}")
                    val b = item.varietyTag.substringAfter("|B:", "").substringBefore("|"); if (b.contains(":")) { val (bp, bq) = b.split(":"); if (bp.isNotBlank()) append(" | B:-$bp%(${bq.ifBlank { "0" }})") }
                    val c = item.varietyTag.substringAfter("|C:", "").substringBefore("|"); if (c.contains(":")) { val (cp, cq) = c.split(":"); if (cp.isNotBlank()) append(" | C:-$cp%(${cq.ifBlank { "0" }})") }
                    if (item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) append(" • ${item.bulkMinQtyMilli / 1000}+:₹${item.bulkPricePaise / 100}")
                } }; Text(sub, fontSize = 11.sp, color = if (ratePrev != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (ratePrev != null) FontWeight.Bold else FontWeight.Normal, maxLines = 1, modifier = if (role == UserRole.SELLER) Modifier.touchHoldSlideScrub(TouchPresets.RATE_DELTA, 2, true, { onSellerEditItem(item) }, { ratePrev = it }, { d -> if (d != 0L) onSellerQuickPriceDelta(item, d) }) else Modifier) }
            if (role == UserRole.SELLER) FilledTonalButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) { Text(if (item.isEnabledInShop) "Hide" else "+ Add") } else if (unavail) Text("N/A", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) else InPlaceBuyerStepper(item, false, onBuyerSetQty, onTap)
        }
        AnimatedVisibility(isExpanded, enter = expandVertically(), exit = shrinkVertically()) { ExpandedProductDetailPanel(item, role, 96, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onBuyerHideItem, null) }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun GridProductCard(item: CatalogDisplayItem, role: UserRole, customization: VisualCustomization, mini: Boolean, onTap: () -> Unit, onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerEditItem: (CatalogDisplayItem) -> Unit = {}, onBuyerSetQty: (Int, Long, Long) -> Unit = { _, _, _ -> }, onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> }) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop; var ratePrev by remember { mutableStateOf<String?>(null) }; val priceTxt = remember(item.pricePaise, item.unit, unavail, role) { when { unavail -> "N/A"; role == UserRole.BUYER && item.pricePaise == 0L -> "Home"; else -> "${CatalogFilterEngine.formatRs(item.pricePaise)}/${item.unit}" } }
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth().alpha(if (unavail) 0.45f else 1f).combinedClickable(onClick = onTap, onLongClick = { if (role == UserRole.SELLER) onSellerEditItem(item) else onTap() })) {
        Column(Modifier.fillMaxWidth().padding(if (mini) 5.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProductVectorIcon(item.productId, item.nameEn, if (mini) 32 else 44); Spacer(Modifier.height(3.dp))
            Text(if (customization.language == AppLanguage.ENGLISH) item.nameEn else item.nameTa, fontSize = if (mini) 11.sp else 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            if (!mini && customization.language == AppLanguage.BILINGUAL) Text(item.nameEn, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Surface(shape = RoundedCornerShape(6.dp), color = if (ratePrev != null) MaterialTheme.colorScheme.primary else Color.Transparent, modifier = if (role == UserRole.SELLER && !mini) Modifier.touchHoldSlideScrub(TouchPresets.RATE_DELTA, 2, true, { onSellerEditItem(item) }, { ratePrev = it }, { d -> if (d != 0L) onSellerQuickPriceDelta(item, d) }) else Modifier) { Text(ratePrev ?: priceTxt, Modifier.padding(horizontal = 4.dp, vertical = 1.dp), fontSize = if (mini) 10.sp else 11.sp, color = if (ratePrev != null) Color.White else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1) }
            Spacer(Modifier.height(3.dp)); if (!mini && role == UserRole.SELLER) FilledTonalButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(if (item.isEnabledInShop) "Hide" else "+ Add", fontSize = 11.sp) } else if (role == UserRole.BUYER && !unavail) InPlaceBuyerStepper(item, mini, onBuyerSetQty, onTap)
        }
    }
}
@Composable
internal fun ExpandedProductDetailPanel(
    item: CatalogDisplayItem, role: UserRole, largeIconDp: Int,
    onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerEditItem: (CatalogDisplayItem) -> Unit,
    onBuyerSetQty: (Int, Long, Long) -> Unit, onBuyerHideItem: (Int) -> Unit, onClose: (() -> Unit)?
) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop
    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ProductVectorIcon(item.productId, item.nameEn, largeIconDp)
        Spacer(Modifier.height(6.dp))
        Text("#${item.productId}  ${item.nameEn}", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(item.nameTa, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Text(
            if (unavail) "Not sold in this shop / இந்த கடையில் இல்லை"
            else if (role == UserRole.BUYER && item.pricePaise == 0L) "Pre-Shop Home List (/${item.unit})"
            else "${CatalogFilterEngine.formatRs(item.pricePaise)} / ${item.unit}  •  Grade ${item.qualityGrade}",
            color = if (unavail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        if (role == UserRole.BUYER) {
            val gPrefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("mecheri636_grades", android.content.Context.MODE_PRIVATE)
            val gKey = "${if (item.pricePaise > 0L) "SHOP" else "HOME_LIST"}_${item.productId}"
            val vt = item.varietyTag; val bDisc = vt.substringAfter("|B:", "").substringBefore("|").substringBefore(":").toIntOrNull() ?: 0; val cDisc = vt.substringAfter("|C:", "").substringBefore("|").substringBefore(":").toIntOrNull() ?: 0
            val s2R = vt.substringAfter("|S2:", "").substringBefore("|"); val s2Q = ((s2R.substringBefore(":").toDoubleOrNull() ?: 0.0) * 1000.0).toLong(); val s2P = s2R.substringAfter(":", "").toIntOrNull() ?: 0
            var selGr by remember(item.productId) { mutableStateOf(gPrefs.getString(gKey, null) ?: gPrefs.getString("HOME_LIST_${item.productId}", "A") ?: "A") }
            val grP = when (selGr) { "B" -> (item.pricePaise * (100 - bDisc)) / 100L; "C" -> (item.pricePaise * (100 - cDisc)) / 100L; else -> item.pricePaise }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selGr == "A", { selGr = "A"; gPrefs.edit().putString(gKey, "A").putString("HOME_LIST_${item.productId}", "A").apply() }, { Text("Gr A (Fresh)", fontSize = 11.sp) })
                FilterChip(selGr == "B", { selGr = "B"; gPrefs.edit().putString(gKey, "B").putString("HOME_LIST_${item.productId}", "B").apply() }, { Text(if (bDisc > 0) "Gr B (-$bDisc%)" else "Gr B (Reg)", fontSize = 11.sp) })
                FilterChip(selGr == "C", { selGr = "C"; gPrefs.edit().putString(gKey, "C").putString("HOME_LIST_${item.productId}", "C").apply() }, { Text(if (cDisc > 0) "Gr C (-$cDisc%)" else "Gr C (Offer)", fontSize = 11.sp) })
            }
            if ((item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) || (s2Q > 0L && s2P > 0)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) AssistChip({ onBuyerSetQty(item.productId, item.bulkMinQtyMilli, minOf(grP, item.bulkPricePaise)) }, { Text("Bulk 1: ${CatalogFilterEngine.formatQty(item.bulkMinQtyMilli, item.unit)}+", fontSize = 11.sp) })
                    if (s2Q > 0L && s2P > 0) AssistChip({ onBuyerSetQty(item.productId, s2Q, (grP * (100 - s2P)) / 100L) }, { Text("Bulk 2: ${CatalogFilterEngine.formatQty(s2Q, item.unit)}+ (-$s2P%)", fontSize = 11.sp) })
                }
            }
            val presets = if (item.unit == "kg") listOf("100g" to 100L, "250g" to 250L, "500g" to 500L, "1kg" to 1000L, "2kg" to 2000L)
            else listOf("1" to 1000L, "2" to 2000L, "3" to 3000L, "5" to 5000L)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { (lbl, milli) -> AssistChip({ onBuyerSetQty(item.productId, milli, grP) }, { Text(lbl) }) }
                if (item.buyerCartQtyMilli > 0L) AssistChip({ onBuyerSetQty(item.productId, 0L, grP) }, { Text("Remove") })
            }
            Spacer(Modifier.height(4.dp))
            TextButton({ onBuyerHideItem(item.productId) }) { Text("Hide from my view / பார்வையில் மறை") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onSellerEditItem(item) }) { Text("Edit ₹ / Grade / Stock") }
                OutlinedButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }) { Text(if (item.isEnabledInShop) "Hide" else "+ Add") }
            }
        }
        onClose?.let { TextButton(it) { Text("Close / மூடு") } }
    }
}
