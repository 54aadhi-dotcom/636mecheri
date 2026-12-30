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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.mecheri636.offline.data.db.BuyerCartVariantEntity
import com.mecheri636.offline.data.db.BuyerShopVariantEntity
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.data.db.SellerProductVariantEntity
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.ProductVariantSpec
import com.mecheri636.offline.domain.UniversalConverterEngine
import com.mecheri636.offline.domain.VariantBillingLock
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.ui.catalog.*

data class CatalogVariantDisplayMaps(
    val sellerVariants: Map<Int, List<SellerProductVariantEntity>> = emptyMap(),
    val buyerShopVariants: Map<Int, List<BuyerShopVariantEntity>> = emptyMap(),
    val buyerCartVariants: Map<Int, List<BuyerCartVariantEntity>> = emptyMap()
)

val LocalCatalogVariantMaps = compositionLocalOf { CatalogVariantDisplayMaps() }

private fun compactVariantUnitLabel(spec: ProductVariantSpec): String = when (spec.packMode) {
    VariantPackMode.SINGLE_PACK, VariantPackMode.SACHET_PRICE_POINT ->
        ProductVariantEngine.formatNetMeasure(spec.unitNetMilli, spec.measure)
    VariantPackMode.MULTIPACK ->
        "${ProductVariantEngine.formatNetMeasure(spec.unitNetMilli, spec.measure)}×${spec.packCount}"
    VariantPackMode.WHOLESALE_BALE ->
        "${ProductVariantEngine.formatNetMeasure(ProductVariantEngine.totalNetMilli(spec), spec.measure)} Bale"
    else -> spec.measure.baseUnit
}

private fun formatCatalogCardVariantPrice(
    productId: Int,
    role: UserRole,
    maps: CatalogVariantDisplayMaps
): String? {
    val specs = if (role == UserRole.SELLER) {
        maps.sellerVariants[productId].orEmpty().map { VariantMigrationAndStockHelper.toSpec(it) }
    } else {
        maps.buyerShopVariants[productId].orEmpty().map { VariantMigrationAndStockHelper.toSpec(it) }
    }
    if (specs.isEmpty()) return null
    val live = specs.filter { it.isAvailable && it.sellingPricePaise > 0L }
        .ifEmpty { specs.filter { it.sellingPricePaise > 0L } }
    val cheapest = live.minByOrNull { it.sellingPricePaise } ?: return null
    val unitLbl = compactVariantUnitLabel(cheapest)
    val baseTxt = "₹${ProductVariantEngine.formatPaiseCompact(cheapest.sellingPricePaise)}/$unitLbl"
    return if (live.size == 1) baseTxt else "$baseTxt+ (${live.size})"
}

private fun stepMilliFor(item: CatalogDisplayItem): Long =
    TamilNaduUnitEngine.stepMilliFor(item.unit, item.categoryCode, item.unitStepMode)

@Composable
fun ProductVectorIcon(
    productId: Int,
    contentDescription: String,
    sizeDp: Int,
    categoryCode: String = "",
    nameTa: String = "",
    iconResName: String = ""
) {
    if (productId !in 1..160) {
        val directProdId = remember(iconResName) { ShopVectorRegistry.parseProdIconId(iconResName) }
        if (directProdId != null) {
            val pRes = remember(directProdId) { ProductIconMap.drawableFor(directProdId) }
            Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(pRes), contentDescription, Modifier.fillMaxSize())
            }
            return
        }
        val directShopRes = remember(iconResName) {
            if (ShopVectorRegistry.isDirectShopKey(iconResName)) ShopVectorRegistry.drawableForKey(iconResName) else null
        }
        if (directShopRes != null) {
            val (bgArgb, fgArgb) = remember(categoryCode) { ShopVectorRegistry.categoryTintArgb(categoryCode) }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(bgArgb),
                border = BorderStroke(1.dp, Color(fgArgb).copy(alpha = 0.25f)),
                modifier = Modifier.size(sizeDp.dp)
            ) {
                Image(painterResource(directShopRes), contentDescription, Modifier.fillMaxSize().padding(3.dp))
            }
            return
        }
        SmartHybridProductIcon(productId, categoryCode, contentDescription, nameTa, sizeDp.dp)
        return
    }
    val resId = remember(productId) { ProductIconMap.drawableFor(productId) }
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        Image(painterResource(resId), contentDescription, Modifier.fillMaxSize())
        if (productId in 77..105) {
            GreensVisualTraitBadge(productId, (sizeDp * 0.42f).toInt().coerceIn(14, 28).dp, Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
internal fun InPlaceBuyerStepper(
    item: CatalogDisplayItem,
    mini: Boolean,
    onBuyerSetQty: (Int, Long, Long) -> Unit,
    onOpenExact: () -> Unit
) {
    val variantMaps = LocalCatalogVariantMaps.current
    val shopVars = variantMaps.buyerShopVariants[item.productId].orEmpty()
    val cartVars = variantMaps.buyerCartVariants[item.productId].orEmpty().filter { it.qtyMilli > 0L }

    if (shopVars.size > 1) {
        if (cartVars.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.height(if (mini) 26.dp else 30.dp).clickable { onOpenExact() }
            ) {
                Box(Modifier.padding(horizontal = if (mini) 8.dp else 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (mini) "+" else PanIndiaStrings.biText("+ Add", "+ சேர்"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        } else {
            val badgeTxt = if (cartVars.size == 1) {
                val vl = cartVars.first()
                val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                if (sv != null) {
                    val spec = VariantMigrationAndStockHelper.toSpec(sv)
                    if (vl.billingLockMode == VariantBillingLock.LOCK_RUPEE.name && vl.targetRupeesPaise > 0L) {
                        "₹${ProductVariantEngine.formatPaiseCompact(vl.targetRupeesPaise)}"
                    } else {
                        ProductVariantEngine.formatOrderQty(vl.qtyMilli, spec)
                    }
                } else {
                    PanIndiaStrings.biText("1 picked", "1 தேர்வு")
                }
            } else {
                if (mini) "${cartVars.size}×" else "${cartVars.size} " + PanIndiaStrings.biText("picked", "தேர்வு")
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(if (mini) 26.dp else 30.dp).clickable { onOpenExact() }
            ) {
                Box(Modifier.padding(horizontal = if (mini) 6.dp else 10.dp), contentAlignment = Alignment.Center) {
                    Text(badgeTxt, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (mini) 9.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        return
    }

    val bridge = LocalBuyerCartBridge.current
    val v2Pt = remember(item.varietyTag, item.stockQtyMilli) {
        EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli)
    }
    val v2LiveSlots = remember(item.productId, item.pricePaise, item.varietyTag, item.stockQtyMilli, bridge.isHomeList) {
        if (!bridge.isHomeList && v2Pt.isV2) {
            BuyerSlotPickerMath.visibleShopSlots(item, v2Pt).filter { it.isAvail && it.pricePaise > 0L }
        } else emptyList()
    }
    if (v2LiveSlots.size > 1) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val tierVer by BuyerMultiTierCartStore.version.collectAsState()
        val tierMap = remember(item.productId, item.buyerCartQtyMilli, bridge.shopId, tierVer) {
            BuyerMultiTierCartStore.getTierMap(ctx, bridge.shopId, item.productId, item.buyerCartQtyMilli)
        }
        val activePicked = tierMap.values.any { it > 0L }
        if (!activePicked) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.height(if (mini) 26.dp else 30.dp).clickable { onOpenExact() }
            ) {
                Box(Modifier.padding(horizontal = if (mini) 8.dp else 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (mini) "+" else PanIndiaStrings.biText("+ Add", "+ சேர்"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        } else {
            val badgeTxt = BuyerSlotPickerMath.formatMixedDraftSummary(tierMap, v2Pt, item.unit)
                .ifBlank { PanIndiaStrings.biText("Picked", "தேர்வு") }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(if (mini) 26.dp else 30.dp).clickable { onOpenExact() }
            ) {
                Box(Modifier.padding(horizontal = if (mini) 6.dp else 10.dp), contentAlignment = Alignment.Center) {
                    Text(badgeTxt, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (mini) 9.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        return
    }

    val singleV2Slot = v2LiveSlots.firstOrNull()
    val effUnit = singleV2Slot?.unit?.ifBlank { item.unit } ?: item.unit
    val effPrice = singleV2Slot?.pricePaise?.takeIf { it > 0L } ?: item.pricePaise
    val effStepMode = if (effUnit == item.unit) item.unitStepMode else ""

    val singleFixedSpec = remember(shopVars) {
        if (shopVars.size == 1) {
            val sp = VariantMigrationAndStockHelper.toSpec(shopVars.first())
            if (sp.packMode.isPackagedFixed) sp else null
        } else null
    }
    val step = remember(effUnit, item.categoryCode, effStepMode, singleFixedSpec) {
        if (singleFixedSpec != null) 1000L
        else TamilNaduUnitEngine.stepMilliFor(effUnit, item.categoryCode, effStepMode)
    }
    val rawQty = if (singleFixedSpec != null && cartVars.isNotEmpty()) cartVars.first().qtyMilli else item.buyerCartQtyMilli
    val qty = remember(rawQty, effUnit, item.unit, item.categoryCode, effStepMode, singleFixedSpec) {
        when {
            rawQty <= 0L -> 0L
            singleFixedSpec != null -> rawQty
            TamilNaduUnitEngine.isFixedPackUnit(effUnit) && rawQty in 1L..999L && TamilNaduUnitEngine.isFractionalUnit(item.unit) ->
                TamilNaduUnitEngine.convertQtyAcrossUnits(rawQty, item.unit, effUnit, item.categoryCode, effStepMode)
            else -> TamilNaduUnitEngine.sanitizeQtyMilliForUnit(rawQty, effUnit, item.categoryCode, effStepMode)
        }
    }
    val presets = remember(effUnit, item.categoryCode, effStepMode) {
        TamilNaduUnitEngine.presetsFor(effUnit, item.categoryCode, effStepMode)
    }
    var prev by remember { mutableStateOf<String?>(null) }
    val qtyTxt = remember(qty, effUnit, singleFixedSpec) {
        if (singleFixedSpec != null) ProductVariantEngine.formatOrderQty(qty, singleFixedSpec)
        else TamilNaduUnitEngine.formatQty(qty, effUnit)
    }
    if (prev != null) {
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) {
            Text(prev!!, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        return
    }
    if (qty <= 0L) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .height(if (mini) 26.dp else 30.dp)
                .touchHoldSlideScrub(
                    presets,
                    TamilNaduUnitEngine.defaultStartIndexFor(effUnit, item.categoryCode, effStepMode),
                    { onBuyerSetQty(item.productId, step, effPrice) },
                    { prev = it },
                    { v -> onBuyerSetQty(item.productId, v, effPrice) }
                )
        ) {
            Box(Modifier.padding(horizontal = if (mini) 8.dp else 10.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (mini) "+" else PanIndiaStrings.biText("+ Add", "+ சேர்"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    } else {
        val ci = presets.indexOfFirst { it.second >= qty }.let { if (it < 0) presets.lastIndex else it }
        val bw = if (mini) 20.dp else 28.dp
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(if (mini) 26.dp else 30.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.fillMaxHeight().width(bw).instantTapOrHoldRepeat {
                        onBuyerSetQty(item.productId, (qty - step).coerceAtLeast(0L), effPrice)
                    },
                    contentAlignment = Alignment.Center
                ) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                Box(
                    Modifier.fillMaxHeight()
                        .touchHoldSlideScrub(presets, ci, onOpenExact, { prev = it }, { v -> onBuyerSetQty(item.productId, v, effPrice) })
                        .padding(horizontal = if (mini) 2.dp else 4.dp),
                    contentAlignment = Alignment.Center
                ) { Text(qtyTxt, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (mini) 9.sp else 11.sp, maxLines = 1) }
                Box(
                    Modifier.fillMaxHeight().width(bw).instantTapOrHoldRepeat {
                        onBuyerSetQty(item.productId, qty + step, effPrice)
                    },
                    contentAlignment = Alignment.Center
                ) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CompactProductRow(
    item: CatalogDisplayItem,
    role: UserRole,
    customization: VisualCustomization,
    isExpanded: Boolean,
    onTap: () -> Unit,
    onSellerToggleEnable: (Int, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit,
    onBuyerSetQty: (Int, Long, Long) -> Unit,
    onBuyerHideItem: (Int) -> Unit,
    onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> }
) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop
    val setPriceLbl = PanIndiaStrings.biText("Set ₹", "விலை வை")
    var ratePrev by remember { mutableStateOf<String?>(null) }
    val pt = remember(item.varietyTag, item.stockQtyMilli) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
    val variantMaps = LocalCatalogVariantMaps.current
    val variantPriceStr = remember(item.productId, role, variantMaps) {
        formatCatalogCardVariantPrice(item.productId, role, variantMaps)
    }
    val priceStr = remember(item.pricePaise, item.unit, item.varietyTag, role, setPriceLbl, variantPriceStr) {
        when {
            variantPriceStr != null -> variantPriceStr
            role == UserRole.SELLER && item.pricePaise <= 0L -> "$setPriceLbl / ${item.unit}"
            else -> BuyerSlotPickerMath.cardPriceSummary(item, pt)
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (unavail) 0.45f else 1f)
            .combinedClickable(
                onClick = onTap,
                onLongClick = { if (role == UserRole.SELLER) onSellerEditItem(item) else onTap() }
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = (customization.iconDensity.rowDp - 10).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductVectorIcon(item.productId, item.nameEn, customization.iconDensity.iconDp, item.categoryCode, item.nameTa, item.iconResName)
            Spacer(Modifier.width(10.dp))
            val rowDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)
            val rowNotInShop = PanIndiaStrings.biText("Not in shop", "கடையில் இல்லை")
            val rowHomeWord = PanIndiaStrings.simpleCurrent().home
            Column(Modifier.weight(1f)) {
                Text(
                    rowDispName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    lineHeight = 15.sp,
                    overflow = TextOverflow.Ellipsis
                )
                if (PanIndiaProduceNames.shouldShowEnglishSubtitle(rowDispName, item.nameEn, LocalIndiaLang.current.code, customization.language == AppLanguage.BILINGUAL)) {
                    Text(item.nameEn, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val sub = when {
                    unavail -> rowNotInShop
                    role == UserRole.BUYER && item.pricePaise == 0L -> "$rowHomeWord • ${item.unit}"
                    pt.isV2 -> buildString {
                        append(ratePrev ?: priceStr)
                        // Pure Data Sharing: no stock numbers shown on catalog cards
                        if (item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) {
                            append(" • 📦${CatalogFilterEngine.formatQty(item.bulkMinQtyMilli, item.unit)}+")
                        }
                    }
                    else -> buildString {
                        append(ratePrev ?: priceStr)
                        val live = EmojiVisualCodec.ALL_TIERS.filter { EmojiVisualCodec.isTierAvail(pt, it.key) }
                        if (item.pricePaise > 0L && live.size > 1) {
                            append(" • " + live.joinToString(" ") { tu -> tu.icon })
                        }
                        if (item.bulkMinQtyMilli > 0L && item.bulkPricePaise > 0L) {
                            append(" • 📦${CatalogFilterEngine.formatQty(item.bulkMinQtyMilli, item.unit)}+")
                        }
                    }
                }
                val isUnpricedSeller = role == UserRole.SELLER && item.pricePaise <= 0L && ratePrev == null
                Text(
                    sub,
                    fontSize = 12.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    color = if (ratePrev != null || isUnpricedSeller) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (ratePrev != null || isUnpricedSeller) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (role == UserRole.SELLER) {
                        Modifier.touchHoldSlideScrub(TouchPresets.RATE_DELTA, 2, true, { onSellerEditItem(item) }, { ratePrev = it }, { d -> if (d != 0L) onSellerQuickPriceDelta(item, d) })
                    } else Modifier
                )
            }
            if (role == UserRole.SELLER) {
                FilledTonalButton(
                    { onSellerToggleEnable(item.productId, !item.isEnabledInShop) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 38.dp)
                ) {
                    Text(if (item.isEnabledInShop) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+ Add", "+ சேர்"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else if (unavail) {
                Text("N/A", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            } else {
                InPlaceBuyerStepper(item, false, onBuyerSetQty, onTap)
            }
        }
        AnimatedVisibility(isExpanded, enter = expandVertically(), exit = shrinkVertically()) {
            ExpandedProductDetailPanel(item, role, 96, onSellerToggleEnable, onSellerEditItem, onBuyerSetQty, onBuyerHideItem, null)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GridProductCard(
    item: CatalogDisplayItem,
    role: UserRole,
    customization: VisualCustomization,
    mini: Boolean,
    onTap: () -> Unit,
    onSellerToggleEnable: (Int, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit = {},
    onBuyerSetQty: (Int, Long, Long) -> Unit = { _, _, _ -> },
    onSellerQuickPriceDelta: (CatalogDisplayItem, Long) -> Unit = { _, _ -> },
    isExpanded: Boolean = false,
    onBuyerHideItem: (Int) -> Unit = {},
    onCloseExpand: () -> Unit = {}
) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop
    val gHomeWord = PanIndiaStrings.simpleCurrent().home
    val gSetPrice = com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Set ₹")
    val gLangCode = LocalIndiaLang.current.code
    var ratePrev by remember { mutableStateOf<String?>(null) }
    val pt = remember(item.varietyTag, item.stockQtyMilli) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
    val variantMaps = LocalCatalogVariantMaps.current
    val variantPriceStr = remember(item.productId, role, variantMaps) {
        formatCatalogCardVariantPrice(item.productId, role, variantMaps)
    }
    val priceTxt = remember(item.pricePaise, item.unit, item.varietyTag, unavail, role, gHomeWord, gSetPrice, variantPriceStr, gLangCode) {
        when {
            unavail -> "—"
            variantPriceStr != null -> variantPriceStr
            role == UserRole.BUYER && item.pricePaise == 0L -> gHomeWord
            role == UserRole.SELLER && item.pricePaise <= 0L -> gSetPrice
            else -> BuyerSlotPickerMath.cardPriceSummary(item, pt, gLangCode)
        }
    }
    val gridIconDp = when {
        mini && customization.iconDensity == IconDensity.MEDIUM -> 42
        mini -> 28
        customization.iconDensity == IconDensity.MEDIUM -> 58
        else -> 38
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isExpanded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (isExpanded) 2.dp else 1.dp,
            if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (unavail) 0.45f else 1f)
            .combinedClickable(onClick = onTap, onLongClick = { if (role == UserRole.SELLER) onSellerEditItem(item) else onTap() })
    ) {
        Column(Modifier.fillMaxWidth().padding(if (mini) 5.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProductVectorIcon(item.productId, item.nameEn, gridIconDp, item.categoryCode, item.nameTa, item.iconResName)
            Spacer(Modifier.height(3.dp))
            val gDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)
            Text(gDispName, fontSize = if (mini) 11.sp else 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            if (!mini && PanIndiaProduceNames.shouldShowEnglishSubtitle(gDispName, item.nameEn, LocalIndiaLang.current.code, customization.language == AppLanguage.BILINGUAL)) {
                Text(item.nameEn, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (ratePrev != null) MaterialTheme.colorScheme.primary else Color.Transparent,
                modifier = if (role == UserRole.SELLER && !mini) {
                    Modifier.touchHoldSlideScrub(TouchPresets.RATE_DELTA, 2, true, { onSellerEditItem(item) }, { ratePrev = it }, { d -> if (d != 0L) onSellerQuickPriceDelta(item, d) })
                } else Modifier
            ) {
                Text(
                    com.mecheri636.offline.ui.catalog.PanIndiaLanguageEngine.ltrAmount(ratePrev ?: priceTxt),
                    Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    fontSize = if (mini) 10.sp else 11.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    color = if (ratePrev != null) Color.White else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
            if (!mini && role == UserRole.SELLER) {
                FilledTonalButton(
                    onClick = { onSellerToggleEnable(item.productId, !item.isEnabledInShop) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 28.dp).fillMaxWidth()
                ) {
                    Text(
                        text = if (item.isEnabledInShop) com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("Hide") else com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.quickText("+ Add"),
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (role == UserRole.BUYER && !unavail) {
                InPlaceBuyerStepper(item, mini, onBuyerSetQty, onTap)
            } else if (role == UserRole.BUYER && unavail) {
                Spacer(Modifier.height(if (mini) 26.dp else 30.dp))
            }
        }
    }
}

@Composable
internal fun ExpandedProductDetailPanel(
    item: CatalogDisplayItem,
    role: UserRole,
    largeIconDp: Int,
    onSellerToggleEnable: (Int, Boolean) -> Unit,
    onSellerEditItem: (CatalogDisplayItem) -> Unit,
    onBuyerSetQty: (Int, Long, Long) -> Unit,
    onBuyerHideItem: (Int) -> Unit,
    onClose: (() -> Unit)?
) {
    val unavail = role == UserRole.BUYER && !item.isEnabledInShop
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val L = PanIndiaStrings.current()
    val C = ConverterStrings.current()
    val bridge = LocalBuyerCartBridge.current
    val isHome = bridge.isHomeList || item.pricePaise <= 0L
    val pt = remember(item.varietyTag, item.stockQtyMilli) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }

    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ProductVectorIcon(
            item.productId,
            item.nameEn,
            if (role == UserRole.BUYER && !isHome && !unavail) minOf(largeIconDp, 60) else largeIconDp,
            item.categoryCode,
            item.nameTa,
            item.iconResName
        )
        Spacer(Modifier.height(4.dp))
        val expDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)
        Text("#${item.productId}  $expDispName", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (PanIndiaProduceNames.shouldShowEnglishSubtitle(expDispName, item.nameEn, LocalIndiaLang.current.code, false)) {
            Text(item.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            if (unavail) PanIndiaStrings.biText("Not sold in this shop", "இந்த கடையில் இல்லை")
            else if (role == UserRole.BUYER && isHome) "${PanIndiaStrings.simpleCurrent().home} (/${item.unit})"
            else BuyerSlotPickerMath.cardPriceSummary(item, pt),
            color = if (unavail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(8.dp))

        if (role == UserRole.BUYER && !unavail) {
            val defaultPresets = TamilNaduUnitEngine.presetsFor(item.unit, item.categoryCode, item.unitStepMode)
            if (isHome) {
                val isWeightItem = item.unit == "kg"
                val isLiquidItem = item.unit == "L"
                val isMetricFrac = isWeightItem || isLiquidItem
                val smallUnit = if (isWeightItem) "g" else if (isLiquidItem) "ml" else item.unit
                val bigUnit = if (isWeightItem) "kg" else if (isLiquidItem) "L" else item.unit
                var homeTyped by remember(item.productId) { mutableStateOf("") }
                var homeUseSmall by remember(item.productId) { mutableStateOf(isMetricFrac) }
                val homeSuggestions = remember(item.unit, homeTyped, defaultPresets) {
                    buildBuyerQtySuggestions(item.unit, homeTyped, defaultPresets)
                }

                fun commitHomeQty(milli: Long) {
                    if (milli <= 0L) return
                    if (bridge.onApplyMultiTier != null) bridge.onApplyMultiTier.invoke(item.productId, mapOf("A" to milli), 0L)
                    else onBuyerSetQty(item.productId, milli, 0L)
                    onClose?.invoke()
                }

                // Fill-in-the-Blank Custom Quantity Input + Unit Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = homeTyped,
                        onValueChange = { homeTyped = cleanCardQtyInput(it, allowDot = !homeUseSmall && isMetricFrac) },
                        label = {
                            Text(
                                PanIndiaStrings.biText("Type qty", "அளவு") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(if (homeUseSmall) smallUnit else bigUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")",
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = if (!homeUseSmall && isMetricFrac) KeyboardType.Decimal else KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    if (isMetricFrac) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FilterChip(
                                selected = homeUseSmall,
                                onClick = { homeUseSmall = true; homeTyped = cleanCardQtyInput(homeTyped, allowDot = false) },
                                label = { Text(smallUnit, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.height(28.dp)
                            )
                            FilterChip(
                                selected = !homeUseSmall,
                                onClick = { homeUseSmall = false },
                                label = { Text(bigUnit, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val v = homeTyped.trim().toDoubleOrNull() ?: 0.0
                            val milli = if (isMetricFrac && homeUseSmall) {
                                kotlin.math.round(v).toLong()
                            } else {
                                kotlin.math.round(v * 1000.0).toLong()
                            }
                            if (milli > 0L) commitHomeQty(milli)
                        },
                        enabled = (homeTyped.trim().toDoubleOrNull() ?: 0.0) > 0.0,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(PanIndiaStrings.biText("Add", "சேர்"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(6.dp))

                // All Auto-Suggestion Chips (Live Typed Matches First + Full Quick Sizes)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    homeSuggestions.forEach { (lbl, milli) ->
                        AssistChip({
                            commitHomeQty(milli)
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
                // Scanned Shop: 10-Slot Brand-Free Bidirectional Picker (By ₹ Coins <-> By Qty + Save ₹ + Voice)
                val tracked = false
                val storeVer by BuyerMultiTierCartStore.version.collectAsState()
                val budgetP by BuyerCashBudgetStore.budgetPaise.collectAsState()
                val cartTotP by BuyerCashBudgetStore.cartTotalPaise.collectAsState()
                val visibleSlots = remember(item.productId, item.pricePaise, item.varietyTag, item.stockQtyMilli) {
                    BuyerSlotPickerMath.visibleShopSlots(item, pt)
                }
                val initMap = remember(bridge.shopId, item.productId, item.buyerCartQtyMilli, storeVer) {
                    BuyerMultiTierCartStore.getTierMap(ctx, bridge.shopId, item.productId, item.buyerCartQtyMilli)
                }
                var draftMap by remember(bridge.shopId, item.productId, initMap) {
                    val seed = LinkedHashMap<String, Long>()
                    initMap.forEach { (k, q) ->
                        if (q > 0L) {
                            val kUnit = EmojiVisualCodec.slotUnitFor(pt, k, item.unit)
                            val kMode = if (kUnit == item.unit) item.unitStepMode else ""
                            val effSrc = if (TamilNaduUnitEngine.isFixedPackUnit(kUnit) && q in 1L..999L && TamilNaduUnitEngine.isFractionalUnit(item.unit)) item.unit else kUnit
                            seed[k] = TamilNaduUnitEngine.convertQtyAcrossUnits(q, effSrc, kUnit, item.categoryCode, kMode)
                        }
                    }
                    mutableStateOf(seed.toMap())
                }
                var selKey by remember(bridge.shopId, item.productId) {
                    mutableStateOf(
                        initMap.keys.firstOrNull { EmojiVisualCodec.isTierAvail(pt, it) }
                            ?: visibleSlots.firstOrNull { it.isAvail }?.key
                            ?: EmojiVisualCodec.firstAvailKey(pt)
                    )
                }
                var byRupees by remember(bridge.shopId, item.productId, selKey) { mutableStateOf(false) }

                fun setDraft(k: String, rawM: Long) {
                    val capped = BuyerMultiTierCartStore.capTierQty(item, k, rawM, false)
                    val next = LinkedHashMap(draftMap)
                    if (capped <= 0L) next.remove(k) else next[k] = capped
                    draftMap = next
                }

                val activeSlot = visibleSlots.firstOrNull { it.key == selKey } ?: visibleSlots.first()
                val slotUnit = activeSlot.unit
                val slotIsLoose = TamilNaduUnitEngine.isFractionalUnit(slotUnit)
                val slotStepMode = if (slotUnit == item.unit) item.unitStepMode else ""
                val slotStep = TamilNaduUnitEngine.stepMilliFor(slotUnit, item.categoryCode, slotStepMode)
                val slotPresets = TamilNaduUnitEngine.presetsFor(slotUnit, item.categoryCode, slotStepMode)
                val coinPresets = TamilNaduUnitEngine.coinPresetsFor(slotUnit, item.categoryCode, slotStepMode)
                val curQ = draftMap[selKey] ?: 0L
                val curMax = if (tracked) EmojiVisualCodec.tierStockMilli(pt, selKey, item.stockQtyMilli) else 0L
                val (effP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(item.pricePaise, pt, selKey, curQ.coerceAtLeast(1000L), item.bulkMinQtyMilli, item.bulkPricePaise)
                val totalM = draftMap.values.sum()
                val totalP = BuyerMultiTierCartStore.computeMultiTierTotalPaise(item.pricePaise, pt, draftMap, item.bulkMinQtyMilli, item.bulkPricePaise)
                val existingItemP = BuyerMultiTierCartStore.computeMultiTierTotalPaise(item.pricePaise, pt, initMap, item.bulkMinQtyMilli, item.bulkPricePaise)
                val remBudgetP = BuyerSlotPickerMath.computeRemainingBudgetPaise(budgetP, cartTotP, existingItemP)

                // Shop's Active Options Strip (only what this shop sells!)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visibleSlots.forEach { slot ->
                        val qM = draftMap[slot.key] ?: 0L
                        val sel = selKey == slot.key
                        Surface(
                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else if (qM > 0L) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .widthIn(min = 82.dp)
                                .alpha(if (slot.isAvail) 1f else 0.45f)
                                .clickable(enabled = slot.isAvail) { selKey = slot.key }
                        ) {
                            Column(
                                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    BuyerSlotBadge(slot.key, soldOut = !slot.isAvail, sizeDp = 18.dp)
                                    Text(
                                        slot.label.ifBlank { slot.unit },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    "₹${SellerSlotEditorMath.formatPaiseCompact(slot.pricePaise)}/${slot.unit}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (qM > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (qM > 0L) {
                                    Text(
                                        "✓ ${TamilNaduUnitEngine.formatQty(qM, slot.unit)}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                                when {
                                    slot.savingsVsRefPaise >= 100L -> Text(
                                        "${C.saveAmt} ₹${SellerSlotEditorMath.formatPaiseCompact(slot.savingsVsRefPaise)}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32),
                                        maxLines = 1
                                    )
                                    slot.isBestPerUnitValue -> Text(
                                        "★ ${C.bestValue}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32),
                                        maxLines = 1
                                    )
                                    tracked && slot.isAvail -> Text(
                                        "≤${TamilNaduUnitEngine.formatQty(slot.stockMilli, slot.unit)}",
                                        fontSize = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Selected Slot Rate + Voice Button + Stepper
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                        BuyerSlotBadge(selKey, sizeDp = 20.dp)
                        Column {
                            val titleTxt = buildString {
                                if (activeSlot.label.isNotBlank()) append("${activeSlot.label} • ")
                                append("₹${SellerSlotEditorMath.formatPaiseCompact(effP)}/$slotUnit")
                                if (curMax > 0L) append(" • ≤${TamilNaduUnitEngine.formatQty(curMax, slotUnit)}")
                            }
                            Text(titleTxt, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val isBuyerCardSpeaking = OfflineVoiceHelper.isSpeakingNow()
                    IconButton(
                        onClick = {
                            if (isBuyerCardSpeaking) {
                                OfflineVoiceHelper.stop(ctx)
                            } else {
                                OfflineVoiceHelper.speakCoreProductLine(
                                    ctx = ctx,
                                    displayName = expDispName,
                                    slotLabel = activeSlot.label.ifBlank { slotUnit },
                                    sellingPaise = effP,
                                    forceSpeak = true
                                )
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) { Text(if (isBuyerCardSpeaking) "⏹️" else "🔊", fontSize = 15.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton({ setDraft(selKey, (curQ - slotStep).coerceAtLeast(0L)) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) {
                            Text("−", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                        Text(if (curQ > 0L) TamilNaduUnitEngine.formatQty(curQ, slotUnit) else "0", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        FilledTonalButton({ setDraft(selKey, curQ + slotStep) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) {
                            Text("+", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }

                // 2-Way Toggle (By ₹ Coins <-> By Qty) for loose weight/liquid slots
                if (slotIsLoose && effP > 0L) {
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = byRupees,
                            onClick = { byRupees = true },
                            label = { Text("🪙 ${C.byRupees}", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !byRupees,
                            onClick = { byRupees = false },
                            label = { Text("⚖️ ${C.byQty}", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Big Touch-Friendly Coin Buttons OR Qty Presets + 1-Tap Fill Remaining ₹
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (remBudgetP > 0L && effP > 0L) {
                        val fill = BuyerSlotPickerMath.fillRemainingRupeesForSlot(remBudgetP, effP, slotUnit, curMax, tracked)
                        if (fill.qtyMilli > 0L) {
                            FilledTonalButton(
                                onClick = { setDraft(selKey, fill.qtyMilli) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                Text(
                                    "🎯 ${C.fillRemaining} ₹${SellerSlotEditorMath.formatPaiseCompact(fill.billedPaise)} (${TamilNaduUnitEngine.formatQty(fill.qtyMilli, slotUnit)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (curQ > 0L) {
                        OutlinedButton({ setDraft(selKey, 0L) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.defaultMinSize(minHeight = 40.dp)) {
                            Text("0", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (slotIsLoose && byRupees && effP > 0L) {
                        coinPresets.forEach { rs ->
                            val qM = UniversalConverterEngine.rupeesToQtyMilli(rs * 100L, effP)
                            OutlinedButton(
                                onClick = { setDraft(selKey, qM) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                Text("₹$rs (${TamilNaduUnitEngine.formatQty(qM, slotUnit)})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        val mergedSlotSug = buildBuyerQtySuggestions(slotUnit, "", slotPresets)
                        mergedSlotSug.forEach { (lbl, milli) ->
                            val pP = UniversalConverterEngine.qtyMilliToRupeesPaise(milli, effP)
                            OutlinedButton(
                                onClick = { setDraft(selKey, milli) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                val chipTxt = if (effP > 0L) "$lbl · ₹${SellerSlotEditorMath.formatPaiseCompact(pP)}" else lbl
                                Text(chipTxt, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // Custom Fill-in-the-Blank Quantity / Rupee Box for Scanned Shop Slot
                run {
                    val isW = slotUnit == "kg"
                    val isL = slotUnit == "L"
                    val isMetric = isW || isL
                    val subU = if (isW) "g" else if (isL) "ml" else slotUnit
                    var slotTyped by remember(item.productId, selKey, byRupees) { mutableStateOf("") }
                    var slotUseSmall by remember(item.productId, selKey) { mutableStateOf(isMetric) }
                    val isRsMode = slotIsLoose && byRupees && effP > 0L
                    val unitHint = if (isRsMode) "₹" else if (isMetric && slotUseSmall) subU else slotUnit
                    val inputBoxLabel = when {
                        isRsMode -> PanIndiaStrings.biText("Amount (₹)", "தொகை (₹)")
                        TamilNaduUnitEngine.isFixedPackUnit(slotUnit) -> PanIndiaStrings.biText("Packs", "பேக்") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(slotUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")"
                        !slotIsLoose -> PanIndiaStrings.biText("Count", "எண்ணிக்கை") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(slotUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")"
                        else -> PanIndiaStrings.biText("Custom", "அளவு") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(unitHint, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")"
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = slotTyped,
                            onValueChange = { slotTyped = cleanCardQtyInput(it, allowDot = isRsMode || (isMetric && !slotUseSmall)) },
                            label = { Text(inputBoxLabel, fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (isRsMode || (isMetric && !slotUseSmall)) KeyboardType.Decimal else KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        if (!isRsMode && isMetric) {
                            FilterChip(
                                selected = slotUseSmall,
                                onClick = { slotUseSmall = !slotUseSmall; slotTyped = cleanCardQtyInput(slotTyped, allowDot = !slotUseSmall) },
                                label = { Text(if (slotUseSmall) subU else slotUnit, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.height(34.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                val v = slotTyped.trim().toDoubleOrNull() ?: 0.0
                                if (v > 0.0) {
                                    val m = when {
                                        isRsMode -> UniversalConverterEngine.rupeesToQtyMilli(kotlin.math.round(v * 100.0).toLong(), effP)
                                        isMetric && slotUseSmall -> kotlin.math.round(v).toLong()
                                        else -> kotlin.math.round(v * 1000.0).toLong()
                                    }
                                    if (m > 0L) {
                                        setDraft(selKey, m)
                                        slotTyped = ""
                                    }
                                }
                            },
                            enabled = (slotTyped.trim().toDoubleOrNull() ?: 0.0) > 0.0,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text(PanIndiaStrings.biText("Set", "வை"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    val liveSug = if (!isRsMode && slotTyped.isNotBlank()) buildBuyerQtySuggestions(slotUnit, slotTyped, slotPresets).take(5) else emptyList()
                    if (liveSug.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            liveSug.forEach { (lbl, milli) ->
                                AssistChip(
                                    onClick = { setDraft(selKey, milli); slotTyped = "" },
                                    label = { Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Bottom Summary + Atomic Save
                val mixSummary = BuyerSlotPickerMath.formatMixedDraftSummary(draftMap, pt, item.unit)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        if (totalM > 0L) "$mixSummary • ${CatalogFilterEngine.formatRs(totalP)}" else "${C.byRupees} / ${C.byQty}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Button(
                        onClick = {
                            if (bridge.onApplyMultiTier != null) {
                                bridge.onApplyMultiTier.invoke(item.productId, draftMap, item.pricePaise)
                            } else {
                                val tot = BuyerMultiTierCartStore.saveTierMap(ctx, bridge.shopId, item.productId, draftMap)
                                onBuyerSetQty(item.productId, tot, effP)
                            }
                            onClose?.invoke()
                        },
                        enabled = totalM > 0L || item.buyerCartQtyMilli > 0L,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 42.dp)
                    ) {
                        Text(if (totalM > 0L) "✅ ${L.save}" else "🗑️ ${PanIndiaStrings.simpleCurrent().delete}", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton({ onBuyerHideItem(item.productId) }) {
                Text(PanIndiaStrings.biText("Hide from my view", "பார்வையில் மறை"), fontSize = 12.sp)
            }
        } else if (role == UserRole.BUYER) {
            TextButton({ onBuyerHideItem(item.productId) }) {
                Text(PanIndiaStrings.biText("Hide from my view", "பார்வையில் மறை"), fontSize = 12.sp)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onSellerEditItem(item) }) { Text(PanIndiaStrings.biText("Edit ₹ / Options", "விலை / வகைகள்")) }
                OutlinedButton({ onSellerToggleEnable(item.productId, !item.isEnabledInShop) }) {
                    Text(if (item.isEnabledInShop) PanIndiaStrings.biText("Hide", "மறை") else PanIndiaStrings.biText("+ Add", "+ சேர்"))
                }
            }
        }
        onClose?.let { TextButton(it) { Text(PanIndiaStrings.biText("Close", "மூடு")) } }
    }
}

private fun cleanCardQtyInput(raw: String, allowDot: Boolean): String {
    val sb = StringBuilder()
    var seenDot = false
    for (ch in raw) {
        if (ch in '0'..'9') {
            sb.append(ch)
        } else if (allowDot && ch == '.' && !seenDot) {
            seenDot = true
            sb.append(ch)
        }
        if (sb.length >= 7) break
    }
    return sb.toString()
}

private fun buildBuyerQtySuggestions(
    unit: String,
    typedRaw: String,
    basePresets: List<Pair<String, Long>>
): List<Pair<String, Long>> {
    val isWeight = unit == "kg"
    val isLiquid = unit == "L"
    val isMetric = isWeight || isLiquid
    val smallU = if (isWeight) "g" else if (isLiquid) "ml" else unit
    val bigU = if (isWeight) "kg" else if (isLiquid) "L" else unit

    val defaults: List<Pair<String, Long>> = when {
        isWeight -> listOf(
            "5g" to 5L, "10g" to 10L, "20g" to 20L, "25g" to 25L,
            "50g" to 50L, "75g" to 75L, "100g" to 100L, "150g" to 150L,
            "200g" to 200L, "250g" to 250L, "500g" to 500L, "750g" to 750L,
            "1 kg" to 1000L, "1.5 kg" to 1500L, "2 kg" to 2000L, "5 kg" to 5000L
        )
        isLiquid -> listOf(
            "25ml" to 25L, "50ml" to 50L, "100ml" to 100L, "150ml" to 150L,
            "200ml" to 200L, "250ml" to 250L, "500ml" to 500L, "750ml" to 750L,
            "1 L" to 1000L, "2 L" to 2000L, "5 L" to 5000L
        )
        else -> listOf(
            "1 $unit" to 1000L, "2 $unit" to 2000L, "3 $unit" to 3000L,
            "5 $unit" to 5000L, "6 $unit" to 6000L, "10 $unit" to 10000L,
            "12 $unit" to 12000L, "20 $unit" to 20000L
        )
    }

    val mergedMap = LinkedHashMap<Long, String>()
    (basePresets + defaults).sortedBy { it.second }.forEach { (lbl, m) ->
        if (m > 0L && !mergedMap.containsKey(m)) mergedMap[m] = lbl
    }
    val allStandard = mergedMap.entries.map { it.value to it.key }

    val q = typedRaw.trim()
    val num = q.toDoubleOrNull()
    if (q.isEmpty() || num == null || num <= 0.0) {
        return allStandard
    }

    val live = LinkedHashMap<Long, String>()
    if (isMetric) {
        if (!q.contains('.') && num >= 1.0 && num <= 999.0) {
            val gVal = num.toLong()
            live[gVal] = "$gVal$smallU"
            if (gVal <= 50L) {
                live[gVal * 1000L] = "$gVal $bigU"
            }
        } else if (num > 0.0 && num <= 500.0) {
            val bigMilli = kotlin.math.round(num * 1000.0).toLong()
            if (bigMilli > 0L) live[bigMilli] = "$q $bigU"
        }
    } else {
        val cnt = kotlin.math.round(num).toLong().coerceAtLeast(1L)
        live[cnt * 1000L] = "$cnt $unit"
    }

    val matching = allStandard.filter { (lbl, _) -> lbl.startsWith(q, ignoreCase = true) || lbl.contains(q, ignoreCase = true) }
    val rest = allStandard.filterNot { (lbl, _) -> lbl.startsWith(q, ignoreCase = true) || lbl.contains(q, ignoreCase = true) }

    val ordered = LinkedHashMap<Long, String>()
    live.forEach { (m, l) -> ordered[m] = l }
    matching.forEach { (l, m) -> if (!ordered.containsKey(m)) ordered[m] = l }
    rest.forEach { (l, m) -> if (!ordered.containsKey(m)) ordered[m] = l }
    return ordered.entries.map { it.value to it.key }
}
