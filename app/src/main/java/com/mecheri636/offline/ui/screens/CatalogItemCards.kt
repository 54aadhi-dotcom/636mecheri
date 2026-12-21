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
private fun stepMilliFor(item: CatalogDisplayItem): Long = TamilNaduUnitEngine.stepMilliFor(item.unit, item.categoryCode, item.unitStepMode)
@Composable fun ProductVectorIcon(productId: Int, contentDescription: String, sizeDp: Int, categoryCode: String = "", nameTa: String = "", iconResName: String = "") {
    if (productId !in 1..160) {
        val directProdId = remember(iconResName) { ShopVectorRegistry.parseProdIconId(iconResName) }
        if (directProdId != null) {
            val pRes = remember(directProdId) { ProductIconMap.drawableFor(directProdId) }
            Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) { Image(painterResource(pRes), contentDescription, Modifier.fillMaxSize()) }
            return
        }
        val directShopRes = remember(iconResName) { if (ShopVectorRegistry.isDirectShopKey(iconResName)) ShopVectorRegistry.drawableForKey(iconResName) else null }
        if (directShopRes != null) {
            val (bgArgb, fgArgb) = remember(categoryCode) { ShopVectorRegistry.categoryTintArgb(categoryCode) }
            Surface(shape = RoundedCornerShape(8.dp), color = Color(bgArgb), border = BorderStroke(1.dp, Color(fgArgb).copy(alpha = 0.25f)), modifier = Modifier.size(sizeDp.dp)) {
                Image(painterResource(directShopRes), contentDescription, Modifier.fillMaxSize().padding(3.dp))
            }
            return
        }
        SmartHybridProductIcon(productId, categoryCode, contentDescription, nameTa, sizeDp.dp)
        return
    }
    val resId = remember(productId) { ProductIconMap.drawableFor(productId) }
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) { Image(painterResource(resId), contentDescription, Modifier.fillMaxSize()); if (productId in 77..105) GreensVisualTraitBadge(productId, (sizeDp * 0.42f).toInt().coerceIn(14, 28).dp, Modifier.align(Alignment.BottomEnd)) }
}
@Composable internal fun InPlaceBuyerStepper(item: CatalogDisplayItem, mini: Boolean, onBuyerSetQty: (Int, Long, Long) -> Unit, onOpenExact: () -> Unit) {
    val step = remember(item.unit, item.categoryCode, item.unitStepMode) { stepMilliFor(item) }; val qty = item.buyerCartQtyMilli
    val presets = remember(item.unit, item.categoryCode, item.unitStepMode) { TamilNaduUnitEngine.presetsFor(item.unit, item.categoryCode, item.unitStepMode) }
    var prev by remember { mutableStateOf<String?>(null) }; val qtyTxt = remember(qty, item.unit) { CatalogFilterEngine.formatQty(qty, item.unit) }
    if (prev != null) { Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) { Text(prev!!, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }; return }
    if (qty <= 0L) {
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary), modifier = Modifier.height(if (mini) 26.dp else 30.dp).touchHoldSlideScrub(presets, TamilNaduUnitEngine.defaultStartIndexFor(item.unit, item.categoryCode, item.unitStepMode), { onBuyerSetQty(item.productId, step, item.pricePaise) }, { prev = it }, { v -> onBuyerSetQty(item.productId, v, item.pricePaise) })) {
            Box(Modifier.padding(horizontal = if (mini) 8.dp else 10.dp), contentAlignment = Alignment.Center) { Text(if (mini) "+" else PanIndiaStrings.biText("+ Add", "+ சேர்"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
    } else {
        val ci = presets.indexOfFirst { it.second >= qty }.let { if (it < 0) presets.lastIndex else it }; val bw = if (mini) 20.dp else 28.dp
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(if (mini) 26.dp else 30.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.fillMaxHeight().width(bw).instantTapOrHoldRepeat { onBuyerSetQty(item.productId, (qty - step).coerceAtLeast(0L), item.pricePaise) }, contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }; Box(Modifier.fillMaxHeight().touchHoldSlideScrub(presets, ci, onOpenExact, { prev = it }, { v -> onBuyerSetQty(item.productId, v, item.pricePaise) }).padding(horizontal = if (mini) 2.dp else 4.dp), contentAlignment = Alignment.Center) { Text(qtyTxt, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (mini) 9.sp else 11.sp, maxLines = 1) }; Box(Modifier.fillMaxHeight().width(bw).instantTapOrHoldRepeat { onBuyerSetQty(item.productId, qty + step, item.pricePaise) }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) } } }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun CompactProductRow(item: CatalogDisplayItem, role: UserRole, customization: VisualCustomization, isExpanded: Boolean, onTap: () -> Unit, onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerEditItem: (CatalogDisplayItem) -> Unit, onBuyerSetQty: (Int, Long, Long) -> Unit, onBuyerHideItem: (Int) -> Unit, onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> }) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop; val setPriceLbl = PanIndiaStrings.biText("Set ₹", "விலை வை"); var ratePrev by remember { mutableStateOf<String?>(null) }; val priceStr = remember(item.pricePaise, item.unit, role, setPriceLbl) { if (role == UserRole.SELLER && item.pricePaise <= 0L) "$setPriceLbl / ${item.unit}" else "${CatalogFilterEngine.formatRsClean(item.pricePaise)}/${item.unit}" }
    Column(Modifier.fillMaxWidth().alpha(if (unavail) 0.45f else 1f).combinedClickable(onClick = onTap, onLongClick = { if (role == UserRole.SELLER) onSellerEditItem(item) else onTap() }).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = (customization.iconDensity.rowDp - 10).dp), verticalAlignment = Alignment.CenterVertically) {
            ProductVectorIcon(item.productId, item.nameEn, customization.iconDensity.iconDp, item.categoryCode, item.nameTa, item.iconResName); Spacer(Modifier.width(10.dp))
            val rowDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa); val rowNotInShop = PanIndiaStrings.biText("Not in shop", "கடையில் இல்லை"); val rowHomeWord = PanIndiaStrings.simpleCurrent().home; Column(Modifier.weight(1f)) { Text(rowDispName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis); if (PanIndiaProduceNames.shouldShowEnglishSubtitle(rowDispName, item.nameEn, LocalIndiaLang.current.code, customization.language == AppLanguage.BILINGUAL)) Text(item.nameEn, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis); val sub = when { unavail -> rowNotInShop; role == UserRole.BUYER && item.pricePaise == 0L -> "$rowHomeWord • ${item.unit}"; else -> buildString {
                    val pt = EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli)
                    append("${ratePrev ?: priceStr}")
                    val live = EmojiVisualCodec.ALL_TIERS.filter { EmojiVisualCodec.isTierAvail(pt, it.key) }
                    if (item.pricePaise > 0L && (pt.hasTrackedTierStock || live.size > 1)) append(" • " + live.joinToString(" ") { tu -> val s = EmojiVisualCodec.tierStockMilli(pt, tu.key, item.stockQtyMilli); if (pt.hasTrackedTierStock) "${tu.icon}:${CatalogFilterEngine.formatQty(s, item.unit)}" else tu.icon })
                    if (item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) append(" • 📦${CatalogFilterEngine.formatQty(item.bulkMinQtyMilli, item.unit)}+")
                } }; val isUnpricedSeller = role == UserRole.SELLER && item.pricePaise <= 0L && ratePrev == null; Text(sub, fontSize = 12.sp, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), color = if (ratePrev != null || isUnpricedSeller) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (ratePrev != null || isUnpricedSeller) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, modifier = if (role == UserRole.SELLER) Modifier.touchHoldSlideScrub(TouchPresets.RATE_DELTA, 2, true, { onSellerEditItem(item) }, { ratePrev = it }, { d -> if (d != 0L) onSellerQuickPriceDelta(item, d) }) else Modifier) }
            if (role == UserRole.SELLER) FilledTonalButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 38.dp)) { Text(if (item.isEnabledInShop) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+ Add", "+ சேர்"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) } else if (unavail) Text("N/A", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) else InPlaceBuyerStepper(item, false, onBuyerSetQty, onTap)
        }
        AnimatedVisibility(isExpanded, enter = expandVertically(), exit = shrinkVertically()) { ExpandedProductDetailPanel(item, role, 96, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onBuyerHideItem, null) }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun GridProductCard(item: CatalogDisplayItem, role: UserRole, customization: VisualCustomization, mini: Boolean, onTap: () -> Unit, onSellerToggleEnable: (Int, Boolean) -> Unit, onSellerEditItem: (CatalogDisplayItem) -> Unit = {}, onBuyerSetQty: (Int, Long, Long) -> Unit = { _, _, _ -> }, onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> }) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop; val gHomeWord = PanIndiaStrings.simpleCurrent().home; val gSetPrice = PanIndiaStrings.biText("Set ₹", "விலை வை"); var ratePrev by remember { mutableStateOf<String?>(null) }; val priceTxt = remember(item.pricePaise, item.unit, unavail, role, gHomeWord, gSetPrice) { when { unavail -> "—"; role == UserRole.BUYER && item.pricePaise == 0L -> gHomeWord; role == UserRole.SELLER && item.pricePaise <= 0L -> gSetPrice; else -> "${CatalogFilterEngine.formatRsClean(item.pricePaise)}/${item.unit}" } }
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth().alpha(if (unavail) 0.45f else 1f).combinedClickable(onClick = onTap, onLongClick = { if (role == UserRole.SELLER) onSellerEditItem(item) else onTap() })) {
        Column(Modifier.fillMaxWidth().padding(if (mini) 5.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProductVectorIcon(item.productId, item.nameEn, if (mini) 32 else 44, item.categoryCode, item.nameTa, item.iconResName); Spacer(Modifier.height(3.dp))
            val gDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)
            Text(gDispName, fontSize = if (mini) 11.sp else 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            if (!mini && PanIndiaProduceNames.shouldShowEnglishSubtitle(gDispName, item.nameEn, LocalIndiaLang.current.code, customization.language == AppLanguage.BILINGUAL)) Text(item.nameEn, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Surface(shape = RoundedCornerShape(6.dp), color = if (ratePrev != null) MaterialTheme.colorScheme.primary else Color.Transparent, modifier = if (role == UserRole.SELLER && !mini) Modifier.touchHoldSlideScrub(TouchPresets.RATE_DELTA, 2, true, { onSellerEditItem(item) }, { ratePrev = it }, { d -> if (d != 0L) onSellerQuickPriceDelta(item, d) }) else Modifier) { Text(ratePrev ?: priceTxt, Modifier.padding(horizontal = 4.dp, vertical = 1.dp), fontSize = if (mini) 10.sp else 11.sp, color = if (ratePrev != null) Color.White else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1) }
            Spacer(Modifier.height(3.dp)); if (!mini && role == UserRole.SELLER) FilledTonalButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(if (item.isEnabledInShop) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+ Add", "+ சேர்"), fontSize = 11.sp) } else if (role == UserRole.BUYER && !unavail) InPlaceBuyerStepper(item, mini, onBuyerSetQty, onTap)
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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val L = PanIndiaStrings.current()
    val bridge = LocalBuyerCartBridge.current
    val isHome = bridge.isHomeList || item.pricePaise <= 0L
    val step = remember(item.unit, item.categoryCode, item.unitStepMode) { stepMilliFor(item) }

    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ProductVectorIcon(item.productId, item.nameEn, if (role == UserRole.BUYER && !isHome && !unavail) minOf(largeIconDp, 64) else largeIconDp, item.categoryCode, item.nameTa, item.iconResName)
        Spacer(Modifier.height(4.dp))
        val expDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)
        Text("#${item.productId}  $expDispName", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (PanIndiaProduceNames.shouldShowEnglishSubtitle(expDispName, item.nameEn, LocalIndiaLang.current.code, true)) Text(item.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (unavail) com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Not sold in this shop", "இந்த கடையில் இல்லை")
            else if (role == UserRole.BUYER && isHome) "${PanIndiaStrings.simpleCurrent().home} (/${item.unit})"
            else "${CatalogFilterEngine.formatRs(item.pricePaise)} / ${item.unit}",
            color = if (unavail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold, fontSize = 13.sp
        )
        Spacer(Modifier.height(8.dp))
        if (role == UserRole.BUYER && !unavail) {
            val presets = TamilNaduUnitEngine.presetsFor(item.unit, item.categoryCode, item.unitStepMode)
            if (isHome) {
                // Option A: Clean weight-only Home List (no color quality confusion before scanning a shop)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (lbl, milli) ->
                        AssistChip({
                            if (bridge.onApplyMultiTier != null) bridge.onApplyMultiTier.invoke(item.productId, mapOf("A" to milli), 0L)
                            else onBuyerSetQty(item.productId, milli, 0L)
                            onClose?.invoke()
                        }, { Text(lbl, fontWeight = FontWeight.SemiBold) })
                    }
                    if (item.buyerCartQtyMilli > 0L) {
                        AssistChip({
                            if (bridge.onApplyMultiTier != null) bridge.onApplyMultiTier.invoke(item.productId, emptyMap(), 0L)
                            else onBuyerSetQty(item.productId, 0L, 0L)
                            onClose?.invoke()
                        }, { Text("🗑️ ${PanIndiaStrings.biText("Remove", "நீக்கு")}", color = MaterialTheme.colorScheme.error) })
                    }
                }
            } else {
                // Scanned Shop: Seller-Edit-Style 4-Tile All-at-Once Editor (loads & saves all 4 colors accurately)
                val pt = remember(item.varietyTag, item.stockQtyMilli) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
                val tracked = pt.hasTrackedTierStock || item.stockQtyMilli > 0L
                val storeVer by BuyerMultiTierCartStore.version.collectAsState()
                val initMap = remember(bridge.shopId, item.productId, item.buyerCartQtyMilli, storeVer) {
                    BuyerMultiTierCartStore.getTierMap(ctx, bridge.shopId, item.productId, item.buyerCartQtyMilli)
                }
                var dA by remember(bridge.shopId, item.productId, initMap) { mutableLongStateOf(initMap["A"] ?: 0L) }
                var dB by remember(bridge.shopId, item.productId, initMap) { mutableLongStateOf(initMap["B"] ?: 0L) }
                var dC by remember(bridge.shopId, item.productId, initMap) { mutableLongStateOf(initMap["C"] ?: 0L) }
                var dD by remember(bridge.shopId, item.productId, initMap) { mutableLongStateOf(initMap["D"] ?: 0L) }
                var selGr by remember(bridge.shopId, item.productId) {
                    mutableStateOf(initMap.keys.firstOrNull { EmojiVisualCodec.isTierAvail(pt, it) } ?: EmojiVisualCodec.firstAvailKey(pt))
                }
                fun draftOf(k: String): Long = when (k) { "A" -> dA; "B" -> dB; "C" -> dC; else -> dD }
                fun setDraftOf(k: String, rawM: Long) {
                    val capped = BuyerMultiTierCartStore.capTierQty(item, k, rawM, false)
                    when (k) { "A" -> dA = capped; "B" -> dB = capped; "C" -> dC = capped; else -> dD = capped }
                }
                val draftMap = linkedMapOf("A" to dA, "B" to dB, "C" to dC, "D" to dD)
                val totalM = dA + dB + dC + dD
                val totalP = BuyerMultiTierCartStore.computeMultiTierTotalPaise(item.pricePaise, pt, draftMap, item.bulkMinQtyMilli, item.bulkPricePaise)
                val s2Q = (pt.bulk2MinKg * 1000.0).toLong(); val s2P = pt.bulk2Pct

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val av = EmojiVisualCodec.isTierAvail(pt, tu.key)
                        val qM = draftOf(tu.key)
                        val mxM = if (tracked) EmojiVisualCodec.tierStockMilli(pt, tu.key, item.stockQtyMilli) else 0L
                        val dPct = EmojiVisualCodec.tierDiscPct(pt, tu.key)
                        val tP = (item.pricePaise * (100L - dPct)) / 100L
                        val sel = selGr == tu.key
                        Surface(
                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else if (qM > 0L) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.weight(1f).alpha(if (av) 1f else 0.45f).clickable(enabled = av) { selGr = tu.key }
                        ) {
                            Column(Modifier.padding(vertical = 5.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                TierCanvasBadge(tu.key, soldOut = !av, sizeDp = 20.dp)
                                Text(if (qM > 0L) CatalogFilterEngine.formatQty(qM, item.unit) else CatalogFilterEngine.formatRs(tP), fontSize = 9.sp, fontWeight = if (qM > 0L) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (qM > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                if (tracked && av) Text(if (mxM > 0L) "≤${CatalogFilterEngine.formatQty(mxM, item.unit)}" else "0", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                val curQ = draftOf(selGr)
                val curMax = if (tracked) EmojiVisualCodec.tierStockMilli(pt, selGr, item.stockQtyMilli) else 0L
                val (effP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(item.pricePaise, pt, selGr, curQ.coerceAtLeast(1000L), item.bulkMinQtyMilli, item.bulkPricePaise)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TierCanvasBadge(selGr, sizeDp = 18.dp)
                        Text("${CatalogFilterEngine.formatRs(effP)}/${item.unit}${if (curMax > 0L) " • ≤${CatalogFilterEngine.formatQty(curMax, item.unit)}" else ""}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton({ setDraftOf(selGr, (curQ - step).coerceAtLeast(0L)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(28.dp)) { Text("−", fontWeight = FontWeight.Bold) }
                        Text(if (curQ > 0L) CatalogFilterEngine.formatQty(curQ, item.unit) else "0", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        FilledTonalButton({ setDraftOf(selGr, curQ + step) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(28.dp)) { Text("+", fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (curQ > 0L) AssistChip({ setDraftOf(selGr, 0L) }, { Text("0", fontSize = 11.sp) })
                    presets.forEach { (lbl, milli) -> AssistChip({ setDraftOf(selGr, milli) }, { Text(lbl, fontSize = 11.sp) }) }
                    if (item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) AssistChip({ setDraftOf(selGr, item.bulkMinQtyMilli) }, { Text("B1 ${CatalogFilterEngine.formatQty(item.bulkMinQtyMilli, item.unit)}+", fontSize = 10.sp) })
                    if (s2Q > 0L && s2P > 0) AssistChip({ setDraftOf(selGr, s2Q) }, { Text("B2 ${CatalogFilterEngine.formatQty(s2Q, item.unit)}+", fontSize = 10.sp) })
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(if (totalM > 0L) "${CatalogFilterEngine.formatQty(totalM, item.unit)} • ${CatalogFilterEngine.formatRs(totalP)}" else "Tap 1/2/3/4 & weight", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Button({
                        if (bridge.onApplyMultiTier != null) {
                            bridge.onApplyMultiTier.invoke(item.productId, draftMap, item.pricePaise)
                        } else {
                            val tot = BuyerMultiTierCartStore.saveTierMap(ctx, bridge.shopId, item.productId, draftMap)
                            onBuyerSetQty(item.productId, tot, effP)
                        }
                        onClose?.invoke()
                    }, enabled = totalM > 0L || item.buyerCartQtyMilli > 0L, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                        Text(if (totalM > 0L) "✅ ${L.save}" else "🗑️ Remove", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton({ onBuyerHideItem(item.productId) }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Hide from my view", "பார்வையில் மறை"), fontSize = 12.sp) }
        } else if (role == UserRole.BUYER) {
            TextButton({ onBuyerHideItem(item.productId) }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Hide from my view", "பார்வையில் மறை"), fontSize = 12.sp) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onSellerEditItem(item) }) { Text(PanIndiaStrings.biText("Edit ₹ / Grade / Stock", "விலை / தரம் / இருப்பு")) }
                OutlinedButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }) { Text(if (item.isEnabledInShop) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+ Add", "+ சேர்")) }
            }
        }
        onClose?.let { TextButton(it) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Close", "மூடு")) } }
    }
}
