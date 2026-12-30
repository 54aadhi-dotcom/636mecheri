package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import com.mecheri636.offline.domain.AZIndexHelper
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.VariantBillingLock
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantSubType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.mecheri636.offline.security.OfflineAuditReport
import com.mecheri636.offline.ui.catalog.*

@Composable
fun SimpleBuyerCartScreen(
    shopName: String,
    isHomeList: Boolean,
    cartItems: List<BuyerCartItemEntity>,
    catalogMap: Map<Int, CatalogDisplayItem>,
    cartQrPayload: String?,
    cartQrFrames: List<String>,
    heldCartIds: Set<Int>,
    allBuyerItems: List<CatalogDisplayItem>,
    buyerScores: Map<Int, Int>,
    isTamil: Boolean,
    buyerReceipts: List<BuyerReceiptEntity> = emptyList(),
    onSetCartQty: (Int, Long, Long) -> Unit,
    onRemoveCartItem: (Int) -> Unit,
    onToggleHoldItem: (Int) -> Unit,
    onSwapCartItem: (Int, Int, Long, Long) -> Unit = { _, _, _, _ -> },
    onClearCart: () -> Unit,
    onScanShopQr: () -> Unit,
    onScanReceiptQr: () -> Unit = {},
    shopVariantsByProduct: Map<Int, List<BuyerShopVariantEntity>> = emptyMap(),
    cartVariantsByProduct: Map<Int, List<BuyerCartVariantEntity>> = emptyMap(),
    lastSyncedAtMs: Long = 0L,
    onSetVariantCartQty: ((Int, Int, Long, Long, Int, VariantBillingLock, Long) -> Unit)? = null,
    onOpenVariantPicker: ((CatalogDisplayItem) -> Unit)? = null
) {
    val simpleCartVoiceCtx = LocalContext.current
    DisposableEffect(Unit) {
        onDispose { OfflineVoiceHelper.stop(simpleCartVoiceCtx) }
    }
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val S = PanIndiaStrings.simpleCurrent()
    var gradeTick by remember { mutableIntStateOf(0) }
    val storeVer by BuyerMultiTierCartStore.version.collectAsState()
    LaunchedEffect(storeVer) { if (storeVer > 0) gradeTick++ }

    LaunchedEffect(cartItems, shopVariantsByProduct, cartVariantsByProduct, isHomeList) {
        if (!isHomeList && onSetVariantCartQty != null) {
            cartItems.forEach { ci ->
                val vLines = cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
                val availVars = shopVariantsByProduct[ci.productId].orEmpty().filter { it.isAvailable && it.sellingPricePaise > 0L }
                if (vLines.isEmpty() && availVars.size == 1) {
                    val only = availVars.first()
                    val prod = catalogMap[ci.productId]
                    val spec = VariantMigrationAndStockHelper.toSpec(only)
                    val rawTarget = if (spec.packMode.isPackagedFixed) {
                        if (ci.qtyMilli in 1L..999L && prod != null && com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFractionalUnit(prod.unit) && only.unitNetMilli in 1L..999L) {
                            (((ci.qtyMilli + only.unitNetMilli - 1L) / only.unitNetMilli).coerceAtLeast(1L)) * 1000L
                        } else {
                            (((ci.qtyMilli.coerceAtLeast(1000L) + 500L) / 1000L).coerceAtLeast(1L)) * 1000L
                        }
                    } else ci.qtyMilli.coerceAtLeast(1L)
                    val capped = if (only.stockTracked && only.stockQtyMilli > 0L) {
                        val c = rawTarget.coerceAtMost(only.stockQtyMilli)
                        if (spec.packMode.isPackagedFixed && c > 0L) ((c / 1000L).coerceAtLeast(1L)) * 1000L else c
                    } else rawTarget
                    if (capped > 0L) {
                        onSetVariantCartQty(ci.productId, only.variantCode, capped, only.sellingPricePaise, only.packModeCode, VariantBillingLock.LOCK_QTY, 0L)
                    }
                }
            }
        }
    }

    val activeCart = remember(cartItems, heldCartIds) { cartItems.filter { it.productId !in heldCartIds } }
    val activeLineCount = remember(activeCart, cartVariantsByProduct, isHomeList) {
        activeCart.sumOf { ci ->
            val vc = if (isHomeList) 0 else cartVariantsByProduct[ci.productId].orEmpty().count { it.qtyMilli > 0L }
            if (vc > 0) vc else 1
        }
    }
    val estTotal = remember(activeCart, catalogMap, shopVariantsByProduct, cartVariantsByProduct, isHomeList, gradeTick) {
        activeCart.sumOf { ci ->
            val vLines = if (isHomeList) emptyList() else cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
            val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
            if (vLines.isNotEmpty() && shopVars.isNotEmpty()) {
                vLines.sumOf { vl ->
                    val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                    if (sv == null || !sv.isAvailable) 0L
                    else if (vl.billingLockMode == VariantBillingLock.LOCK_RUPEE.name && vl.targetRupeesPaise > 0L) vl.targetRupeesPaise
                    else SellerOperationsEngine.computeLinePaise(vl.qtyMilli, sv.sellingPricePaise.takeIf { it > 0L } ?: vl.snapshotPricePaise)
                }
            } else if (!isHomeList && shopVars.isNotEmpty()) {
                0L
            } else {
                BuyerMultiTierCartStore.computeItemTotalPaise(ctx, ci, catalogMap[ci.productId])
            }
        }
    }
    val mismatchItems = remember(activeCart, catalogMap, shopVariantsByProduct, cartVariantsByProduct, isHomeList, gradeTick) {
        if (isHomeList) emptyList() else activeCart.filter { ci ->
            val vLines = cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
            val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
            if (vLines.isNotEmpty() && shopVars.isNotEmpty()) {
                vLines.any { vl ->
                    val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                    sv == null || !sv.isAvailable || (sv.stockTracked && vl.qtyMilli > sv.stockQtyMilli)
                }
            } else if (shopVars.isNotEmpty()) {
                false
            } else {
                BuyerMultiTierCartStore.hasMismatch(ctx, ci, catalogMap[ci.productId])
            }
        }
    }
    val qrFrames = remember(cartQrFrames, cartQrPayload) { if (cartQrFrames.isNotEmpty()) cartQrFrames else listOfNotNull(cartQrPayload) }
    var showAddPicker by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<BuyerCartItemEntity?>(null) }
    var swapTarget by remember { mutableStateOf<BuyerCartItemEntity?>(null) }
    var showQrBox by remember { mutableStateOf(true) }
    val langCode = com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code
    val O = PanIndiaStrings.orgCurrent()
    var search by remember { mutableStateOf("") }
    var selLetter by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf(com.mecheri636.offline.domain.BuyerCartFilter.ALL) }
    var sortMode by remember { mutableStateOf(com.mecheri636.offline.domain.OrderSortMode.CATEGORY) }
    var groupByCategory by remember { mutableStateOf(true) }
    var showWheel by remember { mutableStateOf(false) }
    var compactMode by remember { mutableStateOf(false) }
    var wheelIds by remember { mutableStateOf<Set<Int>?>(null) }
    var collapsedCats by remember { mutableStateOf(emptySet<String>()) }
    var expandedCompactIds by remember { mutableStateOf(emptySet<Int>()) }

    fun cartItemTotalPaise(ci: BuyerCartItemEntity): Long {
        if (ci.productId in heldCartIds) return 0L
        val vLines = if (isHomeList) emptyList() else cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
        val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
        return if (vLines.isNotEmpty() && shopVars.isNotEmpty()) {
            vLines.sumOf { vl ->
                val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                if (sv == null || !sv.isAvailable) 0L
                else if (vl.billingLockMode == VariantBillingLock.LOCK_RUPEE.name && vl.targetRupeesPaise > 0L) vl.targetRupeesPaise
                else SellerOperationsEngine.computeLinePaise(vl.qtyMilli, sv.sellingPricePaise.takeIf { it > 0L } ?: vl.snapshotPricePaise)
            }
        } else if (!isHomeList && shopVars.isNotEmpty()) {
            0L
        } else {
            BuyerMultiTierCartStore.computeItemTotalPaise(ctx, ci, catalogMap[ci.productId])
        }
    }

    fun cartItemNeedsFix(ci: BuyerCartItemEntity): Boolean {
        if (isHomeList) return false
        val vLines = cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
        val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
        return if (vLines.isNotEmpty() && shopVars.isNotEmpty()) {
            vLines.any { vl ->
                val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                sv == null || !sv.isAvailable || (sv.stockTracked && vl.qtyMilli > sv.stockQtyMilli)
            }
        } else if (shopVars.isNotEmpty()) {
            true
        } else {
            BuyerMultiTierCartStore.hasMismatch(ctx, ci, catalogMap[ci.productId])
        }
    }

    fun cartItemLocalizedName(ci: BuyerCartItemEntity): String {
        val prod = catalogMap[ci.productId]
        return if (prod != null) com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode(langCode, prod.productId, prod.nameEn, prod.nameTa) else "#${ci.productId}"
    }

    fun cartItemCategoryLabel(ci: BuyerCartItemEntity): String {
        val prod = catalogMap[ci.productId]
        return if (prod != null) PanIndiaStrings.categoryLabel(prod.categoryCode, prod.categoryEn, prod.categoryTa, langCode) else PanIndiaStrings.categoryLabel("CUSTOM", "Other", "பிற", langCode)
    }

    fun cartItemCompactQty(ci: BuyerCartItemEntity): String {
        val prod = catalogMap[ci.productId]
        val vLines = if (isHomeList) emptyList() else cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
        val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
        if (vLines.size == 1 && shopVars.isNotEmpty()) {
            val vl = vLines.first()
            val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
            if (sv != null && VariantMigrationAndStockHelper.toSpec(sv).packMode.isPackagedFixed) {
                val cnt = (vl.qtyMilli / 1000L).coerceAtLeast(1L)
                return if (sv.displayLabel.isNotBlank()) "${cnt}× ${takeSafeGraphemes(sv.displayLabel, 10)}" else "${cnt}×"
            }
            return com.mecheri636.offline.ui.catalog.CatalogFilterEngine.formatQty(vl.qtyMilli, prod?.unit ?: "kg")
        }
        if (vLines.size > 1) return "${vLines.size}×"
        val baseUnit = prod?.unit ?: "kg"
        if (prod != null) {
            val pt = com.mecheri636.offline.ui.catalog.EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
            val tierLines = com.mecheri636.offline.ui.catalog.BuyerMultiTierCartStore.resolveLines(ctx, ci)
            if (tierLines.size == 1) {
                val ln = tierLines.first()
                val slotUnit = com.mecheri636.offline.ui.catalog.EmojiVisualCodec.slotUnitFor(pt, ln.tierKey, baseUnit)
                return com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(ln.qtyMilli, slotUnit)
            }
            if (tierLines.size > 1) {
                val first = tierLines.first()
                val firstUnit = com.mecheri636.offline.ui.catalog.EmojiVisualCodec.slotUnitFor(pt, first.tierKey, baseUnit)
                return "${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(first.qtyMilli, firstUnit)} +${tierLines.size - 1}"
            }
        }
        return com.mecheri636.offline.ui.catalog.CatalogFilterEngine.formatQty(ci.qtyMilli, baseUnit)
    }

    val needsFixCount = remember(cartItems, catalogMap, shopVariantsByProduct, cartVariantsByProduct, isHomeList, gradeTick) {
        cartItems.count { cartItemNeedsFix(it) }
    }
    val pausedCount = remember(cartItems, heldCartIds) { cartItems.count { it.productId in heldCartIds } }
    val activeCount = remember(cartItems, heldCartIds) { cartItems.count { it.productId !in heldCartIds } }

    val statusFilteredCart = remember(cartItems, statusFilter, heldCartIds, catalogMap, shopVariantsByProduct, cartVariantsByProduct, isHomeList, gradeTick) {
        when (statusFilter) {
            com.mecheri636.offline.domain.BuyerCartFilter.ALL -> cartItems
            com.mecheri636.offline.domain.BuyerCartFilter.NEEDS_FIX -> cartItems.filter { cartItemNeedsFix(it) }
            com.mecheri636.offline.domain.BuyerCartFilter.ACTIVE -> cartItems.filter { it.productId !in heldCartIds }
            com.mecheri636.offline.domain.BuyerCartFilter.PAUSED -> cartItems.filter { it.productId in heldCartIds }
        }
    }

    val wheelFilteredCart = remember(statusFilteredCart, showWheel, wheelIds) {
        if (showWheel && wheelIds != null) statusFilteredCart.filter { it.productId in wheelIds!! } else statusFilteredCart
    }

    val scriptBuckets = remember(wheelFilteredCart, catalogMap, langCode) {
        com.mecheri636.offline.domain.OrderListOrganizer.scriptBuckets(
            items = wheelFilteredCart,
            langCode = langCode,
            localizedNameOf = { cartItemLocalizedName(it) },
            fallbackEnOf = { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" }
        )
    }
    LaunchedEffect(scriptBuckets, langCode) {
        if (selLetter != null && !scriptBuckets.containsKey(selLetter)) selLetter = null
    }

    val sortedCart = remember(wheelFilteredCart, catalogMap, search, selLetter, sortMode, langCode, heldCartIds, shopVariantsByProduct, cartVariantsByProduct, isHomeList, gradeTick) {
        com.mecheri636.offline.domain.OrderListOrganizer.filterAndSort(
            items = wheelFilteredCart,
            langCode = langCode,
            query = search,
            selectedBucket = if (showWheel) null else selLetter,
            selectedCategoryCode = null,
            sortMode = sortMode,
            localizedNameOf = { cartItemLocalizedName(it) },
            nameEnOf = { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" },
            nameTaOf = { catalogMap[it.productId]?.nameTa ?: "" },
            categoryCodeOf = { catalogMap[it.productId]?.categoryCode ?: "CUSTOM" },
            categoryLabelOf = { cartItemCategoryLabel(it) },
            lineTotalPaiseOf = { cartItemTotalPaise(it) },
            qtyMilliOf = { it.qtyMilli },
            keywordsOf = { catalogMap[it.productId]?.searchKeywords.orEmpty() }
        )
    }

    val groupedCart = remember(sortedCart, catalogMap, langCode, heldCartIds, shopVariantsByProduct, cartVariantsByProduct, isHomeList, gradeTick) {
        com.mecheri636.offline.domain.OrderListOrganizer.groupByCategory(
            items = sortedCart,
            langCode = langCode,
            categoryCodeOf = { catalogMap[it.productId]?.categoryCode ?: "CUSTOM" },
            categoryLabelOf = { cartItemCategoryLabel(it) },
            lineTotalPaiseOf = { cartItemTotalPaise(it) },
            secondaryCountPredicate = { it.productId !in heldCartIds }
        )
    }
    val allCatsCollapsed = groupedCart.isNotEmpty() && groupedCart.all { it.categoryCode in collapsedCats }

    LazyColumn(Modifier.fillMaxSize().padding(10.dp), contentPadding = PaddingValues(bottom = 80.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isHomeList) "🏠 ${S.home}" else "🏪 $shopName",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isHomeList && lastSyncedAtMs > 0L) {
                                val ageMs = (System.currentTimeMillis() - lastSyncedAtMs).coerceAtLeast(0L)
                                val isStale = ageMs > 24L * 3600L * 1000L
                                val syncLabel = remember(lastSyncedAtMs) {
                                    SimpleDateFormat("dd-MM • HH:mm", Locale.US).format(Date(lastSyncedAtMs))
                                }
                                Text(
                                    PanIndiaStrings.biText("Scanned", "ஸ்கேன்") + ": $syncLabel",
                                    fontSize = 11.sp,
                                    color = if (isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                if (isHomeList) "$activeLineCount" else "${S.total}: ${CatalogFilterEngine.formatRs(estTotal)} ($activeLineCount)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val isSimpleCartSpeaking = OfflineVoiceHelper.isSpeakingNow()
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if ((!isHomeList && estTotal > 0L) || (isHomeList && activeLineCount > 0)) {
                                IconButton(
                                    onClick = {
                                        if (isSimpleCartSpeaking) {
                                            OfflineVoiceHelper.stop(simpleCartVoiceCtx)
                                        } else if (isHomeList) {
                                            val code = OfflineVoiceHelper.activeLangCode
                                            val msg = PanIndiaStrings.bi("$activeLineCount items", "$activeLineCount பொருட்கள்", code)
                                            OfflineVoiceHelper.speakNow(simpleCartVoiceCtx, msg, code)
                                        } else {
                                            val lbl = PanIndiaStrings.bi("Total", "மொத்தம்", OfflineVoiceHelper.activeLangCode)
                                            OfflineVoiceHelper.speakAmount(simpleCartVoiceCtx, lbl, estTotal, forceSpeak = true)
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) { Text(if (isSimpleCartSpeaking) "⏹️" else "🔊", fontSize = 15.sp) }
                            }
                            FilledTonalButton({ showAddPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("+ ${S.add}", fontSize = 12.sp, maxLines = 1)
                            }
                            if (cartItems.isNotEmpty()) {
                                OutlinedButton({
                                    BuyerMultiTierCartStore.clearShop(ctx, activeCart.firstOrNull()?.shopId ?: HOME_MARKET_SHOP_ID)
                                    onClearCart()
                                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text(S.clear, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (isHomeList && cartItems.isNotEmpty()) {
                        Button(onScanShopQr, Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp)) {
                            Text("📷 ${L.scanShop}", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (cartItems.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            PanIndiaStrings.biText(
                                "Scan a shop's QR for live rates, pick your items and quantity, and show your Cart QR at the counter.",
                                "கடை கியூஆர் ஸ்கேன் செய்து நேரடி விலையைப் பார்த்து, கூடை கியூஆர்-ஐ விற்பனையாளரிடம் காட்டுங்கள்."
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onScanShopQr, Modifier.weight(1f)) { Text("📷 ${L.scanShop}", maxLines = 1) }
                            OutlinedButton({ showAddPicker = true }, Modifier.weight(1f)) { Text("+ ${S.add}", maxLines = 1) }
                        }
                    }
                }
            }
        } else {
            if (!isHomeList && mismatchItems.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("⚠ ${mismatchItems.size} item(s) out of stock or exceed shop limit.", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 12.sp)
                            Button({
                                mismatchItems.forEach { ci ->
                                    val vLines = cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
                                    val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
                                    if (vLines.isNotEmpty() && shopVars.isNotEmpty() && onSetVariantCartQty != null) {
                                        var anyKept = false
                                        vLines.forEach { vl ->
                                            val sv = shopVars.firstOrNull { it.variantCode == vl.variantCode }
                                            if (sv == null || !sv.isAvailable || (sv.stockTracked && sv.stockQtyMilli <= 0L)) {
                                                onSetVariantCartQty(ci.productId, vl.variantCode, 0L, vl.snapshotPricePaise, sv?.packModeCode ?: 0, VariantBillingLock.LOCK_QTY, 0L)
                                            } else {
                                                val maxQ = if (sv.stockTracked) vl.qtyMilli.coerceAtMost(sv.stockQtyMilli) else vl.qtyMilli
                                                val lk = runCatching { VariantBillingLock.valueOf(vl.billingLockMode) }.getOrDefault(VariantBillingLock.LOCK_QTY)
                                                onSetVariantCartQty(ci.productId, sv.variantCode, maxQ, sv.sellingPricePaise, sv.packModeCode, lk, vl.targetRupeesPaise)
                                                if (maxQ > 0L) anyKept = true
                                            }
                                        }
                                        if (!anyKept) onRemoveCartItem(ci.productId)
                                    } else {
                                        val fixed = BuyerMultiTierCartStore.autoFixItem(ctx, ci, catalogMap[ci.productId])
                                        if (fixed == null) onToggleHoldItem(ci.productId)
                                        else onSetCartQty(ci.productId, fixed.first, fixed.second)
                                    }
                                }
                                gradeTick++
                            }, Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("✅ Auto-Fix & QR", "✅ Auto-Fix & QR")) }
                        }
                    }
                }
            } else if (!isHomeList && qrFrames.isNotEmpty()) {
                item {
                    val qrLbl = PanIndiaStrings.biText("QR", "கியூஆர்")
                    CompactSubfolderHeader("📲 ${L.cart} $qrLbl", "$activeLineCount", CatalogFilterEngine.formatRs(estTotal), showQrBox, { showQrBox = !showQrBox })
                    if (showQrBox) Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            com.mecheri636.offline.qr.MultiFrameQrBox(qrFrames, "${L.cart} $qrLbl", 210.dp, { "" }, { c, t -> "$c/$t" }, 512, 6.dp)
                        }
                    }
                }
            }

            if (cartItems.size >= 2) {
                item(key = "buyer_cart_organizer_bar") {
                    val statusOpts = buildList {
                        add(OrganizerStatusOption(com.mecheri636.offline.domain.BuyerCartFilter.ALL.name, O.all, cartItems.size))
                        if (!isHomeList && needsFixCount > 0) {
                            add(OrganizerStatusOption(com.mecheri636.offline.domain.BuyerCartFilter.NEEDS_FIX.name, O.needsFix, needsFixCount, isAlert = true))
                        }
                        add(OrganizerStatusOption(com.mecheri636.offline.domain.BuyerCartFilter.ACTIVE.name, O.active, activeCount))
                        if (pausedCount > 0) {
                            add(OrganizerStatusOption(com.mecheri636.offline.domain.BuyerCartFilter.PAUSED.name, O.paused, pausedCount))
                        }
                    }
                    OrderOrganizerControlsBar(
                        statusOptions = statusOpts,
                        selectedStatusKey = statusFilter.name,
                        onSelectStatus = { k -> statusFilter = com.mecheri636.offline.domain.BuyerCartFilter.valueOf(k) },
                        searchQuery = search,
                        onSearchQueryChange = { search = it },
                        showWheel = showWheel,
                        onToggleWheel = {
                            showWheel = !showWheel
                            if (!showWheel) wheelIds = null
                        },
                        groupByCategory = groupByCategory,
                        onToggleGroupByCategory = { groupByCategory = !groupByCategory },
                        allCategoriesCollapsed = allCatsCollapsed,
                        onToggleExpandCollapseAll = {
                            collapsedCats = if (allCatsCollapsed) emptySet() else groupedCart.map { it.categoryCode }.toSet()
                        },
                        sortMode = sortMode,
                        onCycleSort = { sortMode = nextOrderSortMode(sortMode, includeQty = false) },
                        compactMode = compactMode,
                        onToggleCompactMode = {
                            compactMode = !compactMode
                            if (!compactMode) expandedCompactIds = emptySet()
                        },
                        scriptBuckets = scriptBuckets,
                        selectedBucket = selLetter,
                        onSelectBucket = { selLetter = it },
                        totalItemCount = wheelFilteredCart.size
                    )
                }
                if (showWheel) {
                    item(key = "buyer_cart_wheel_panel") {
                        com.mecheri636.offline.ui.catalog.MozhiMuthalWheelPanel(
                            items = statusFilteredCart,
                            isTamilMode = langCode.equals("ta", ignoreCase = true),
                            showShapeToggle = false,
                            tamilLabel = { catalogMap[it.productId]?.nameTa ?: "#${it.productId}" },
                            displayLabel = { val p = catalogMap[it.productId]; if (p != null) com.mecheri636.offline.ui.catalog.PanIndiaProduceNames.nameForCode(langCode, p.productId, p.nameEn, p.nameTa) else "#${it.productId}" },
                            englishLabel = { catalogMap[it.productId]?.nameEn ?: "#${it.productId}" },
                            categoryCode = { catalogMap[it.productId]?.categoryCode ?: "CUSTOM" },
                            shapeCode = { catalogMap[it.productId]?.shapeCode ?: "ROUND" },
                            onFilteredChange = { list -> wheelIds = list.map { it.productId }.toSet() },
                            defaultExpanded = true
                        )
                    }
                }
            }

            val renderBuyerCartCard: @Composable (BuyerCartItemEntity) -> Unit = { ci ->
                val prod = catalogMap[ci.productId]
                val vLines = if (isHomeList) emptyList() else cartVariantsByProduct[ci.productId].orEmpty().filter { it.qtyMilli > 0L }
                val shopVars = shopVariantsByProduct[ci.productId].orEmpty()
                val isPaused = ci.productId in heldCartIds
                if (compactMode && ci.productId !in expandedCompactIds) {
                    CompactBuyerCartRow(
                        displayName = cartItemLocalizedName(ci),
                        qtyText = cartItemCompactQty(ci),
                        totalPaise = if (isHomeList || (vLines.isEmpty() && shopVars.isNotEmpty())) null else cartItemTotalPaise(ci),
                        isPaused = isPaused,
                        needsFix = cartItemNeedsFix(ci),
                        onExpand = { expandedCompactIds = expandedCompactIds + ci.productId }
                    )
                } else {
                    if (vLines.isNotEmpty() && shopVars.isNotEmpty() && onSetVariantCartQty != null) {
                        BuyerVariantCartCard(
                            ci = ci,
                            prod = prod,
                            shopVariants = shopVars,
                            cartVariants = vLines,
                            isHeld = isPaused,
                            onSetVariantQty = onSetVariantCartQty,
                            onRemoveProduct = { onRemoveCartItem(ci.productId) },
                            onToggleHold = { onToggleHoldItem(ci.productId) },
                            onEditProduct = {
                                if (prod != null && onOpenVariantPicker != null) onOpenVariantPicker(prod)
                                else editTarget = ci
                            }
                        )
                    } else if (!isHomeList && shopVars.isNotEmpty() && onOpenVariantPicker != null) {
                        BuyerPickShopOptionCard(
                            ci = ci,
                            prod = prod,
                            optionCount = shopVars.count { it.isAvailable && it.sellingPricePaise > 0L },
                            onPickOption = { if (prod != null) onOpenVariantPicker(prod) },
                            onRemoveProduct = { onRemoveCartItem(ci.productId) }
                        )
                    } else {
                        BuyerCartInteractiveRow(
                            ci, prod, isHomeList, isPaused,
                            onSetCartQty, onRemoveCartItem, onToggleHoldItem,
                            { swapTarget = ci }, { editTarget = ci }, emptyList()
                        ) { gradeTick++ }
                    }
                }
            }

            if (groupByCategory && groupedCart.size > 1) {
                groupedCart.forEach { grp ->
                    val isOpen = grp.categoryCode !in collapsedCats
                    item(key = "cat_hdr_${grp.categoryCode}") {
                        CollapsibleCategoryHeader(
                            categoryLabel = grp.categoryLabel,
                            countText = "(${grp.items.size})",
                            totalPaise = if (isHomeList) null else grp.totalPaise,
                            isExpanded = isOpen,
                            onToggle = {
                                collapsedCats = if (isOpen) collapsedCats + grp.categoryCode else collapsedCats - grp.categoryCode
                            }
                        )
                    }
                    if (isOpen) {
                        items(grp.items.distinctBy { "${it.shopId}_${it.productId}" }, key = { "${it.shopId}_${it.productId}" }) { ci ->
                            renderBuyerCartCard(ci)
                        }
                    }
                }
            } else {
                items(sortedCart.distinctBy { "${it.shopId}_${it.productId}" }, key = { "${it.shopId}_${it.productId}" }) { ci ->
                    renderBuyerCartCard(ci)
                }
            }
        }
    }

    if (showAddPicker) {
        BuyerCartPickerDialog(
            "+ ${S.add}",
            allBuyerItems, buyerScores, isTamil,
            { it ->
                if (!isHomeList && shopVariantsByProduct[it.productId].orEmpty().isNotEmpty() && onOpenVariantPicker != null) {
                    showAddPicker = false
                    onOpenVariantPicker(it)
                } else {
                    val st = if (it.unit == "kg") 250L else 1000L
                    onSetCartQty(it.productId, it.buyerCartQtyMilli + st, it.pricePaise)
                }
            },
            { showAddPicker = false }
        )
    }
    swapTarget?.let { oldCi ->
        val oldNm = catalogMap[oldCi.productId]?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${oldCi.productId}"
        val candidates = remember(allBuyerItems, oldCi.productId, isHomeList) {
            allBuyerItems.filter { it.productId != oldCi.productId && (isHomeList || (it.isEnabledInShop && it.stockStatus > 0)) }
        }
        BuyerCartPickerDialog(
            "🔄 ${S.swap}: $oldNm",
            candidates, buyerScores, isTamil,
            { picked ->
                BuyerMultiTierCartStore.clearProduct(ctx, oldCi.shopId, oldCi.productId)
                onSwapCartItem(oldCi.productId, picked.productId, oldCi.qtyMilli.coerceAtLeast(if (picked.unit == "kg") 250L else 1000L), picked.pricePaise)
                gradeTick++
            },
            { swapTarget = null }
        )
    }
    editTarget?.let { ci ->
        BuyerCartEditDialog(ci, catalogMap[ci.productId], { m, uP -> onSetCartQty(ci.productId, m, uP); gradeTick++ }, { editTarget = null })
    }
}

@Composable
fun SimpleSellerRateDialog(
    item: CatalogDisplayItem,
    onSave: (sellRs: Double, outToday: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onOpenAdvanced: (() -> Unit)? = null
) {
    val L = PanIndiaStrings.current()
    val C = com.mecheri636.offline.ui.catalog.ConverterStrings.current()
    val isFrac = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFractionalUnit(item.unit)
    val packBridge = remember(item.unit) { com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.packBridgeChoicesFor(item.unit) }
    var entryUnit by remember(item.productId) { mutableStateOf(item.unit) }
    var sellStr by remember(item.productId) {
        mutableStateOf(
            if (item.pricePaise > 0L) com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.formatPaiseCompact(item.pricePaise) else ""
        )
    }
    var outToday by remember(item.productId) { mutableStateOf(item.stockStatus == 0) }
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val curVal = AccountingMath.safeParseDecimal(sellStr) ?: 0.0
    val entryPaise = kotlin.math.round(curVal * 100.0).toLong().coerceAtLeast(0L)
    val baseRatePaise = if (isFrac && entryPaise > 0L) {
        com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.effectiveBaseRatePerKgOrL(entryPaise, entryUnit, item.unit)
    } else entryPaise

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)} (/${item.unit})",
                fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isFrac && packBridge.size > 1) {
                    Text(C.enterPackPrice, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        packBridge.forEach { u ->
                            FilterChip(
                                selected = entryUnit == u,
                                onClick = {
                                    if (baseRatePaise > 0L) {
                                        val uMilli = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.packUnitToMilli(u)
                                        val convP = com.mecheri636.offline.domain.UniversalConverterEngine.baseRateToPackPricePaise(baseRatePaise, uMilli)
                                        sellStr = com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.formatPaiseCompact(convP)
                                    }
                                    entryUnit = u
                                },
                                label = { Text(u, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = sellStr,
                    onValueChange = { sellStr = it },
                    label = { Text("${C.sellingRs} / $entryUnit") },
                    keyboardOptions = decKb,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isFrac && entryUnit != item.unit && baseRatePaise > 0L) {
                    Text(
                        "= ₹${com.mecheri636.offline.ui.catalog.SellerSlotEditorMath.formatPaiseCompact(baseRatePaise)} / ${item.unit}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-10, -5, 5, 10, 20).forEach { d ->
                        AssistChip({
                            val nxt = (curVal + d).coerceAtLeast(0.0)
                            sellStr = if (nxt % 1.0 == 0.0) "${nxt.toInt()}" else "%.2f".format(nxt)
                        }, { Text(if (d > 0) "+₹$d" else "-₹${-d}", fontSize = 11.sp) })
                    }
                }
                if (isFrac && baseRatePaise > 0L) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.coinPresetsFor(item.unit, item.categoryCode, item.unitStepMode).take(4).forEach { rs ->
                            val qM = com.mecheri636.offline.domain.UniversalConverterEngine.rupeesToQtyMilli(rs * 100L, baseRatePaise)
                            AssistChip(
                                onClick = {},
                                label = { Text("₹$rs→${com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.formatQty(qM, item.unit)}", fontSize = 10.sp) }
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(if (outToday) "⛔ ${C.outToday}" else "✅ ${C.inStock}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(checked = !outToday, onCheckedChange = { inStk -> outToday = !inStk })
                }
                if (onOpenAdvanced != null) {
                    TextButton({ onDismiss(); onOpenAdvanced() }, Modifier.fillMaxWidth()) {
                        Text("⚙️ ${C.addOption} (1–10)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(L.cancel) } },
        confirmButton = {
            Button({
                onSave(baseRatePaise / 100.0, outToday)
                onDismiss()
            }) { Text("✅ ${L.save}") }
        }
    )
}

private fun takeSafeGraphemes(text: String, maxClusters: Int): String {
    if (text.length <= maxClusters) return text
    val bi = java.text.BreakIterator.getCharacterInstance()
    bi.setText(text)
    var end = bi.first()
    var count = 0
    while (count < maxClusters) {
        val next = bi.next()
        if (next == java.text.BreakIterator.DONE) return text
        end = next
        count++
    }
    return if (end < text.length) text.substring(0, end) + "…" else text
}

@Composable
fun SimpleSellerPackAndPayHome(
    shopName: String,
    activeDraftCount: Int,
    onScanBuyerCartQr: () -> Unit,
    onOpenWalkInQuickBill: () -> Unit = {},
    onUpgradePro: () -> Unit = {}
) {
    val L = PanIndiaStrings.current()
    val S = PanIndiaStrings.simpleCurrent()
    LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("🛍️ $shopName — ${S.packAndPay}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        PanIndiaStrings.biText(
                            "Scan the buyer's Cart QR to see every item, quality, and exact weight for fast packing.",
                            "விரைவாகப் பேக் செய்ய வாங்குபவரின் கூடை கியூஆர்-ஐ ஸ்கேன் செய்து பொருள், தரம் மற்றும் எடையைப் பார்க்கவும்."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onScanBuyerCartQr, Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)) {
                        Text("📷 ${L.scanCart}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
        item {
            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("💵 ₹ Change", "💵 ₹ Change"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            ChangeReturnToolCard()
        }
    }
}

@Composable
fun SimpleTrustInfoDialog(
    report: OfflineAuditReport?,
    onReRun: () -> Unit,
    onUpgradePro: () -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🛡️ 100% Offline • 0% Net", "🛡️ 100% Offline • 0% Net"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("636mecheri uses 0% Mobile Data, 0% Wi-Fi, and 0 cloud servers.", "636mecheri uses 0% Mobile Data, 0% Wi-Fi, and 0 cloud servers."), style = MaterialTheme.typography.bodySmall)
                if (report != null) {
                    Text(if (report.isManifestZeroNetwork) "PASS ✅ Zero Network Permissions" else "Check Manifest", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Text(report.kernelSocketProofMessage, fontSize = 11.sp)
                }
            }
        },
        dismissButton = { TextButton(onReRun) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Re-Check", "Re-Check")) } },
        confirmButton = { Button(onDismiss) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("OK", "OK")) } }
    )
}

@Composable
private fun BuyerVariantCartCard(
    ci: BuyerCartItemEntity,
    prod: CatalogDisplayItem?,
    shopVariants: List<BuyerShopVariantEntity>,
    cartVariants: List<BuyerCartVariantEntity>,
    isHeld: Boolean,
    onSetVariantQty: (Int, Int, Long, Long, Int, VariantBillingLock, Long) -> Unit,
    onRemoveProduct: () -> Unit,
    onToggleHold: () -> Unit,
    onEditProduct: () -> Unit
) {
    val name = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${ci.productId}"
    val varByCode = remember(shopVariants) { shopVariants.associateBy { it.variantCode } }
    val itemTotalP = remember(cartVariants, varByCode) {
        cartVariants.sumOf { vl ->
            val sv = varByCode[vl.variantCode]
            if (sv == null || !sv.isAvailable) 0L
            else if (vl.billingLockMode == VariantBillingLock.LOCK_RUPEE.name && vl.targetRupeesPaise > 0L) vl.targetRupeesPaise
            else SellerOperationsEngine.computeLinePaise(vl.qtyMilli, sv.sellingPricePaise.takeIf { it > 0L } ?: vl.snapshotPricePaise)
        }
    }

    Card(Modifier.fillMaxWidth().alpha(if (isHeld) 0.58f else 1f)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(enabled = !isHeld, onClick = onEditProduct),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                    if (isHeld) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                            Text("⏸️", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                        }
                    }
                }
                Text(CatalogFilterEngine.formatRs(itemTotalP), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }

            cartVariants.forEach { vl ->
                val sv = varByCode[vl.variantCode]
                if (sv != null) {
                    val spec = VariantMigrationAndStockHelper.toSpec(sv)
                    val packLbl = ProductVariantEngine.formatPackSpecLabel(spec)
                    val brandPackTitle = listOf(spec.brandName, packLbl).filter { it.isNotBlank() }.joinToString(" • ")
                    val isNonEdible = spec.subType == VariantSubType.POOJA_NON_EDIBLE || spec.subType == VariantSubType.COSMETIC_BATH
                    val isRupeeLock = vl.billingLockMode == VariantBillingLock.LOCK_RUPEE.name && vl.targetRupeesPaise > 0L
                    val qtyText = if (isRupeeLock) {
                        "₹${ProductVariantEngine.formatPaiseCompact(vl.targetRupeesPaise)} (${ProductVariantEngine.formatOrderQty(vl.qtyMilli, spec)})"
                    } else {
                        ProductVariantEngine.formatOrderQty(vl.qtyMilli, spec)
                    }
                    val rateUnit = if (spec.packMode.isPackagedFixed) packLbl else spec.measure.baseUnit
                    val rateText = "₹${ProductVariantEngine.formatPaiseCompact(spec.sellingPricePaise)} / $rateUnit"
                    val lineP = if (!sv.isAvailable) 0L else if (isRupeeLock) vl.targetRupeesPaise else SellerOperationsEngine.computeLinePaise(vl.qtyMilli, spec.sellingPricePaise)
                    val stepMilli = if (spec.packMode.isPackagedFixed) 1000L else 250L
                    val maxAvail = if (spec.stockTracked) spec.stockQtyMilli.coerceAtLeast(0L) else Long.MAX_VALUE

                    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isNonEdible) {
                                Text(
                                    "⚠ " + PanIndiaStrings.biText("NON-EDIBLE", "சாப்பிடக் கூடாது") + " (" + PanIndiaStrings.biText(spec.subType.labelEn, spec.subType.labelTa) + ")",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            } else if (spec.subType != VariantSubType.STANDARD) {
                                Text(
                                    PanIndiaStrings.biText(spec.subType.labelEn, spec.subType.labelTa),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(brandPackTitle, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$qtyText  •  $rateText", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            val nextQ = (vl.qtyMilli - stepMilli).coerceAtLeast(0L)
                                            onSetVariantQty(ci.productId, sv.variantCode, nextQ, sv.sellingPricePaise, sv.packModeCode, VariantBillingLock.LOCK_QTY, 0L)
                                        },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(28.dp)
                                    ) { Text("−", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                    FilledTonalButton(
                                        onClick = {
                                            val nextQ = (vl.qtyMilli + stepMilli).coerceAtMost(maxAvail)
                                            onSetVariantQty(ci.productId, sv.variantCode, nextQ, sv.sellingPricePaise, sv.packModeCode, VariantBillingLock.LOCK_QTY, 0L)
                                        },
                                        enabled = sv.isAvailable && (!spec.stockTracked || vl.qtyMilli < maxAvail),
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(28.dp)
                                    ) { Text("+", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                    Text(
                                        CatalogFilterEngine.formatRs(lineP),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (sv.isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onEditProduct,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) { Text("✎ " + PanIndiaStrings.biText("Edit", "திருத்து"), fontSize = 11.sp) }
                OutlinedButton(
                    onClick = onToggleHold,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) { Text(if (isHeld) "▶ " + PanIndiaStrings.biText("Resume", "தொடர்") else "⏸ " + PanIndiaStrings.biText("Hold", "நிறுத்து"), fontSize = 11.sp) }
                TextButton(
                    onClick = onRemoveProduct,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) { Text("🗑 " + PanIndiaStrings.biText("Delete", "நீக்கு"), color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
            }
        }
    }
}

@Composable
private fun BuyerPickShopOptionCard(
    ci: BuyerCartItemEntity,
    prod: CatalogDisplayItem?,
    optionCount: Int,
    onPickOption: () -> Unit,
    onRemoveProduct: () -> Unit
) {
    val name = prod?.let { PanIndiaProduceNames.displayName(it.productId, it.nameEn, it.nameTa) } ?: "#${ci.productId}"
    val wantedQty = TamilNaduUnitEngine.formatQty(ci.qtyMilli, prod?.unit ?: "kg")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("—", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                PanIndiaStrings.biText(
                    "Wanted: $wantedQty • Pick exact brand & size ($optionCount available)",
                    "தேவை: $wantedQty • கடையின் பிராண்ட் & எடையைத் தேர்ந்தெடு ($optionCount உள்ளன)"
                ),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onPickOption,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Text(PanIndiaStrings.biText("Pick Brand & Size", "பிராண்ட் & எடை தேர்வு"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onRemoveProduct,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Text("🗑 " + PanIndiaStrings.simpleCurrent().delete, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
