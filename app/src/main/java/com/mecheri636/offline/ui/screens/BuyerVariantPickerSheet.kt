package com.mecheri636.offline.ui.screens

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.mecheri636.offline.ui.catalog.OfflineVoiceHelper
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mecheri636.offline.data.db.BuyerCartVariantEntity
import com.mecheri636.offline.data.db.BuyerShopVariantEntity
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.domain.VariantBillingLock
import com.mecheri636.offline.domain.VariantFilterState
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantSubType
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import com.mecheri636.offline.ui.catalog.PanIndiaStrings

@Composable
private fun buyerSubTypeLabel(subType: VariantSubType): String =
    PanIndiaStrings.biText(subType.labelEn, subType.labelTa)

/**
 * Buyer Adaptive Variant Picker (100% True Direct Shop Data):
 * - 1..4 variants: Direct 1-tap cards (zero clutter).
 * - 5..100+ variants: 3-level progressive filter (Sub-Type -> Brand -> Size + Search).
 * - Red Non-Edible warning for Pooja/Bath items, fair per-kg/per-L Save Rs comparison,
 *   whole-pack guard for fixed pouches/bales, and exact Rs lock for loose items.
 */
@Composable
fun BuyerVariantPickerDialog(
    item: CatalogDisplayItem,
    variants: List<BuyerShopVariantEntity>,
    cartLines: List<BuyerCartVariantEntity>,
    onSetVariantQty: (
        variantCode: Int,
        rawQtyMilli: Long,
        sellingPricePaise: Long,
        packModeCode: Int,
        lockMode: VariantBillingLock,
        targetRupeesPaise: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val specs = remember(variants) {
        variants.map { VariantMigrationAndStockHelper.toSpec(it) }
    }
    val compByCode = remember(specs) {
        ProductVariantEngine.evaluateComparisons(specs).associateBy { it.variant.variantCode }
    }
    val cartByCode = remember(cartLines) {
        cartLines.associateBy { it.variantCode }
    }
    val showProgressiveFilters = specs.size >= 5

    var selectedSubType by remember(item.productId) { mutableStateOf<VariantSubType?>(null) }
    var selectedBrand by remember(item.productId) { mutableStateOf<String?>(null) }
    var selectedSizeMilli by remember(item.productId) { mutableStateOf<Long?>(null) }
    var searchQuery by remember(item.productId) { mutableStateOf("") }

    val filterRes = remember(specs, selectedSubType, selectedBrand, selectedSizeMilli, searchQuery) {
        ProductVariantEngine.filterVariants(
            specs,
            VariantFilterState(
                subType = selectedSubType,
                brandName = selectedBrand,
                unitNetMilli = selectedSizeMilli,
                query = searchQuery
            )
        )
    }

    val activeLines = remember(cartLines, specs) {
        val specMap = specs.associateBy { it.variantCode }
        cartLines.filter { it.qtyMilli > 0L }.mapNotNull { line ->
            val sp = specMap[line.variantCode] ?: return@mapNotNull null
            val totalPaise = if (line.billingLockMode == VariantBillingLock.LOCK_RUPEE.name && line.targetRupeesPaise > 0L) {
                line.targetRupeesPaise
            } else {
                SellerOperationsEngine.computeLinePaise(line.qtyMilli, sp.sellingPricePaise)
            }
            line to totalPaise
        }
    }
    val totalSelectedPaise = remember(activeLines) { activeLines.sumOf { it.second } }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(0.95f)
                .imePadding()
                .heightIn(max = 690.dp),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val vpCtx = LocalContext.current
                val vpDispName = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa)
                val vpSpeaking = OfflineVoiceHelper.isSpeakingNow()
                val vpNonEdible = remember(specs, selectedSubType) {
                    selectedSubType == VariantSubType.POOJA_NON_EDIBLE ||
                        selectedSubType == VariantSubType.COSMETIC_BATH ||
                        (specs.isNotEmpty() && specs.all { it.subType == VariantSubType.POOJA_NON_EDIBLE || it.subType == VariantSubType.COSMETIC_BATH })
                }
                DisposableEffect(Unit) {
                    onDispose { OfflineVoiceHelper.stop(vpCtx) }
                }
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = vpDispName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = PanIndiaStrings.biText(
                                "Shop Options (${specs.size}) • Pick Exact Brand & Size",
                                "கடை வகைகள் (${specs.size}) • பிராண்ட் & எடை தேர்வு"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            if (vpSpeaking) {
                                OfflineVoiceHelper.stop(vpCtx)
                            } else {
                                val speakPaise = if (totalSelectedPaise > 0L) totalSelectedPaise else (specs.firstOrNull()?.sellingPricePaise ?: 0L)
                                val slotLbl = if (totalSelectedPaise > 0L) {
                                    PanIndiaStrings.bi("Total", "மொத்தம்", OfflineVoiceHelper.activeLangCode)
                                } else {
                                    specs.firstOrNull()?.let { ProductVariantEngine.formatPackSpecLabel(it) } ?: ""
                                }
                                OfflineVoiceHelper.speakCoreProductLine(
                                    ctx = vpCtx,
                                    displayName = vpDispName,
                                    slotLabel = slotLbl,
                                    sellingPaise = speakPaise,
                                    isNonEdible = vpNonEdible,
                                    forceSpeak = true
                                )
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text(if (vpSpeaking) "⏹️" else "🔊", fontSize = 15.sp)
                    }
                    IconButton(onClick = { OfflineVoiceHelper.stop(vpCtx); onDismiss() }, modifier = Modifier.size(32.dp)) {
                        Text("✕", fontWeight = FontWeight.Bold)
                    }
                }

                // 3-Level Progressive Filters (Auto-shown only when 5+ variants exist)
                if (showProgressiveFilters) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(32) },
                        label = { Text(PanIndiaStrings.biText("Search brand / size", "பிராண்ட் / எடை தேடு"), fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (filterRes.availableSubTypes.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedSubType == null,
                                onClick = {
                                    selectedSubType = null
                                    selectedBrand = null
                                    selectedSizeMilli = null
                                },
                                label = { Text(PanIndiaStrings.biText("All Types", "அனைத்தும்"), fontSize = 11.sp) }
                            )
                            filterRes.availableSubTypes.forEach { st ->
                                FilterChip(
                                    selected = selectedSubType == st,
                                    onClick = {
                                        selectedSubType = if (selectedSubType == st) null else st
                                        selectedBrand = null
                                        selectedSizeMilli = null
                                    },
                                    label = { Text(buyerSubTypeLabel(st), fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    if (filterRes.availableBrands.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedBrand == null,
                                onClick = {
                                    selectedBrand = null
                                    selectedSizeMilli = null
                                },
                                label = { Text(PanIndiaStrings.biText("All Brands", "எல்லா பிராண்ட்"), fontSize = 11.sp) }
                            )
                            filterRes.availableBrands.forEach { br ->
                                FilterChip(
                                    selected = selectedBrand.equals(br, ignoreCase = true),
                                    onClick = {
                                        selectedBrand = if (selectedBrand.equals(br, ignoreCase = true)) null else br
                                        selectedSizeMilli = null
                                    },
                                    label = { Text(br, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    if (filterRes.availableUnitNetMillis.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val refMeasure = filterRes.items.firstOrNull()?.measure ?: specs.first().measure
                            FilterChip(
                                selected = selectedSizeMilli == null,
                                onClick = { selectedSizeMilli = null },
                                label = { Text(PanIndiaStrings.biText("All Sizes", "எல்லா எடை"), fontSize = 11.sp) }
                            )
                            filterRes.availableUnitNetMillis.forEach { sz ->
                                FilterChip(
                                    selected = selectedSizeMilli == sz,
                                    onClick = { selectedSizeMilli = if (selectedSizeMilli == sz) null else sz },
                                    label = { Text(ProductVariantEngine.formatNetMeasure(sz, refMeasure), fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    val hasAnyFilter = selectedSubType != null || selectedBrand != null || selectedSizeMilli != null || searchQuery.isNotBlank()
                    if (hasAnyFilter) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = PanIndiaStrings.biText(
                                    "Showing ${filterRes.items.size} of ${specs.size}",
                                    "${specs.size}-இல் ${filterRes.items.size} காட்டுகிறது"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    selectedSubType = null
                                    selectedBrand = null
                                    selectedSizeMilli = null
                                    searchQuery = ""
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text(PanIndiaStrings.biText("Reset", "அனைத்தும்"), fontSize = 11.sp)
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // Variant Cards List
                if (filterRes.items.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = PanIndiaStrings.biText(
                                "No matching variants for this filter.",
                                "இந்தத் தேர்விற்குப் பொருத்தமான வகை இல்லை."
                            ),
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 430.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filterRes.items.distinctBy { "${it.productId}_${it.variantCode}" }, key = { "${it.productId}_${it.variantCode}" }) { spec ->
                            val comp = compByCode[spec.variantCode]
                            val cartLine = cartByCode[spec.variantCode]
                            val curQty = cartLine?.qtyMilli ?: 0L
                            val isLockRs = cartLine?.billingLockMode == VariantBillingLock.LOCK_RUPEE.name &&
                                (cartLine.targetRupeesPaise > 0L)
                            val isSoldOut = !spec.isAvailable
                            val maxAvail = Long.MAX_VALUE
                            val packLbl = ProductVariantEngine.formatPackSpecLabel(spec)
                            val titleText = listOf(spec.brandName, packLbl, spec.variantStyle)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isSoldOut -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                        curQty > 0L -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Red Non-Edible Safety Warning
                                    if (!spec.subType.isEdible) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = PanIndiaStrings.biText(
                                                    "⚠ NON-EDIBLE (${spec.subType.labelEn}) — NOT FOR COOKING",
                                                    "⚠ சாப்பிடக் கூடாது (${spec.subType.labelTa}) — சமையலுக்கு அல்ல"
                                                ),
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = titleText.ifBlank { PanIndiaStrings.biText("Option", "வகை") + " ${spec.variantCode}" },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val metaParts = mutableListOf<String>()
                                            if (comp != null && comp.normalizedPerBasePaise > 0L) {
                                                val locBaseU = com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(spec.measure.baseUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code)
                                                metaParts.add(
                                                    "₹${ProductVariantEngine.formatPaiseCompact(comp.normalizedPerBasePaise)}/$locBaseU"
                                                )
                                            }
                                            if (comp != null && comp.isBestValueInGroup) {
                                                metaParts.add(PanIndiaStrings.biText("Best Value", "சிறந்த விலை"))
                                            } else if (comp != null && comp.savingsVsRefPaise >= 100L) {
                                                val sv = ProductVariantEngine.formatPaiseCompact(comp.savingsVsRefPaise)
                                                metaParts.add(PanIndiaStrings.biText("Save", "மிச்சம்") + " ₹$sv")
                                            }
                                            // Pure Data Sharing: no stock count badge
                                            if (metaParts.isNotEmpty()) {
                                                Text(
                                                    text = metaParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "₹${ProductVariantEngine.formatPaiseCompact(spec.sellingPricePaise)}",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp,
                                                color = if (isSoldOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                            if (isSoldOut) {
                                                Text(
                                                    text = PanIndiaStrings.biText("SOLD OUT", "இல்லை"),
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    // Quantity Controls
                                    if (!isSoldOut && spec.sellingPricePaise > 0L) {
                                        val isFixedPack = spec.packMode.isPackagedFixed || !spec.packMode.isFractionalAllowed
                                        val stepMilli = if (isFixedPack) 1000L else 250L

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (curQty <= 0L) {
                                                Button(
                                                    onClick = {
                                                        val addQty = stepMilli.coerceAtMost(maxAvail)
                                                        if (addQty > 0L) {
                                                            onSetVariantQty(
                                                                spec.variantCode,
                                                                addQty,
                                                                spec.sellingPricePaise,
                                                                spec.packMode.code,
                                                                VariantBillingLock.LOCK_QTY,
                                                                0L
                                                            )
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text(
                                                        text = if (isFixedPack) {
                                                            PanIndiaStrings.biText("+ Add 1", "+ 1 சேர்")
                                                        } else {
                                                            PanIndiaStrings.biText("+ Add", "+ சேர்") + " 250 " + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(spec.measure.subUnit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code)
                                                        },
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            } else {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            val nextQty = (curQty - stepMilli).coerceAtLeast(0L)
                                                            onSetVariantQty(
                                                                spec.variantCode,
                                                                nextQty,
                                                                spec.sellingPricePaise,
                                                                spec.packMode.code,
                                                                VariantBillingLock.LOCK_QTY,
                                                                0L
                                                            )
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) { Text("−", fontWeight = FontWeight.Bold, fontSize = 14.sp) }

                                                    val qtyText = if (isLockRs && cartLine != null) {
                                                        "₹${ProductVariantEngine.formatPaiseCompact(cartLine.targetRupeesPaise)} (${ProductVariantEngine.formatOrderQty(curQty, spec)})"
                                                    } else {
                                                        ProductVariantEngine.formatOrderQty(curQty, spec)
                                                    }
                                                    Text(
                                                        text = qtyText,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp
                                                    )

                                                    FilledTonalButton(
                                                        onClick = {
                                                            val nextQty = (curQty + stepMilli).coerceAtMost(maxAvail)
                                                            onSetVariantQty(
                                                                spec.variantCode,
                                                                nextQty,
                                                                spec.sellingPricePaise,
                                                                spec.packMode.code,
                                                                VariantBillingLock.LOCK_QTY,
                                                                0L
                                                            )
                                                        },
                                                        enabled = curQty < maxAvail,
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) { Text("+", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                                                }
                                            }

                                            if (curQty > 0L) {
                                                val lineRs = if (isLockRs && cartLine != null) {
                                                    cartLine.targetRupeesPaise
                                                } else {
                                                    SellerOperationsEngine.computeLinePaise(curQty, spec.sellingPricePaise)
                                                }
                                                Text(
                                                    text = "₹${ProductVariantEngine.formatPaiseCompact(lineRs)}",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        // Fill-in-the-Blank Custom Quantity + Live Auto-Suggestions (Both Sealed Packs & Loose Items)
                                        var customInput by remember(spec.variantCode) { mutableStateOf("") }
                                        var looseInputMode by remember(spec.variantCode) { mutableStateOf(0) } // 0=subUnit(g/ml), 1=baseUnit(kg/L), 2=Rs

                                        if (isFixedPack) {
                                            val typedPackCount = customInput.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                                            val suggestedPacks = remember(typedPackCount, maxAvail) {
                                                val base = listOf(1L, 2L, 3L, 5L, 10L, 12L, 20L)
                                                val list = mutableListOf<Long>()
                                                if (typedPackCount > 0L) list.add(typedPackCount)
                                                if (typedPackCount > 0L) {
                                                    val qStr = typedPackCount.toString()
                                                    base.filter { it.toString().startsWith(qStr) }.forEach { list.add(it) }
                                                }
                                                base.forEach { list.add(it) }
                                                list.distinct().filter { (it * 1000L) in 1000L..maxAvail }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = customInput,
                                                    onValueChange = { customInput = cleanPickerQtyInput(it, allowDot = false) },
                                                    label = { Text(PanIndiaStrings.biText("Type packs (e.g. 3, 12)", "எண்ணிக்கை (எ.கா. 3, 12)"), fontSize = 10.sp) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                FilledTonalButton(
                                                    onClick = {
                                                        val qtyM = (typedPackCount * 1000L).coerceAtMost(maxAvail)
                                                        if (qtyM >= 1000L) {
                                                            onSetVariantQty(
                                                                spec.variantCode,
                                                                qtyM,
                                                                spec.sellingPricePaise,
                                                                spec.packMode.code,
                                                                VariantBillingLock.LOCK_QTY,
                                                                0L
                                                            )
                                                            customInput = ""
                                                        }
                                                    },
                                                    enabled = typedPackCount > 0L && (typedPackCount * 1000L) <= maxAvail,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(40.dp)
                                                ) { Text(PanIndiaStrings.biText("Set", "வை"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            }
                                            if (suggestedPacks.isNotEmpty()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    suggestedPacks.forEach { cnt ->
                                                        val qtyM = cnt * 1000L
                                                        val chipRs = SellerOperationsEngine.computeLinePaise(qtyM, spec.sellingPricePaise)
                                                        AssistChip(
                                                            onClick = {
                                                                onSetVariantQty(
                                                                    spec.variantCode,
                                                                    qtyM,
                                                                    spec.sellingPricePaise,
                                                                    spec.packMode.code,
                                                                    VariantBillingLock.LOCK_QTY,
                                                                    0L
                                                                )
                                                                customInput = ""
                                                            },
                                                            label = {
                                                                Text(
                                                                    "${cnt}× · ₹${ProductVariantEngine.formatPaiseCompact(chipRs)}",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            val unitHint = when (looseInputMode) {
                                                0 -> spec.measure.subUnit
                                                1 -> spec.measure.baseUnit
                                                else -> "₹"
                                            }
                                            val typedNum = customInput.trim().toDoubleOrNull() ?: 0.0
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = customInput,
                                                    onValueChange = { customInput = cleanPickerQtyInput(it, allowDot = looseInputMode != 0) },
                                                    label = { Text(PanIndiaStrings.biText("Type qty", "அளவு") + " (" + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(unitHint, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")", fontSize = 10.sp) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = if (looseInputMode == 0) KeyboardType.Number else KeyboardType.Decimal),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                FilterChip(
                                                    selected = looseInputMode == 0,
                                                    onClick = { looseInputMode = 0; customInput = cleanPickerQtyInput(customInput, allowDot = false) },
                                                    label = { Text(spec.measure.subUnit, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.height(32.dp)
                                                )
                                                FilterChip(
                                                    selected = looseInputMode == 1,
                                                    onClick = { looseInputMode = 1 },
                                                    label = { Text(spec.measure.baseUnit, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.height(32.dp)
                                                )
                                                FilterChip(
                                                    selected = looseInputMode == 2,
                                                    onClick = { looseInputMode = 2 },
                                                    label = { Text("₹", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.height(32.dp)
                                                )
                                                FilledTonalButton(
                                                    onClick = {
                                                        if (typedNum > 0.0) {
                                                            when (looseInputMode) {
                                                                0 -> {
                                                                    val qm = kotlin.math.round(typedNum).toLong().coerceIn(1L, maxAvail)
                                                                    onSetVariantQty(spec.variantCode, qm, spec.sellingPricePaise, spec.packMode.code, VariantBillingLock.LOCK_QTY, 0L)
                                                                    customInput = ""
                                                                }
                                                                1 -> {
                                                                    val qm = kotlin.math.round(typedNum * 1000.0).toLong().coerceIn(1L, maxAvail)
                                                                    onSetVariantQty(spec.variantCode, qm, spec.sellingPricePaise, spec.packMode.code, VariantBillingLock.LOCK_QTY, 0L)
                                                                    customInput = ""
                                                                }
                                                                else -> {
                                                                    val rsP = kotlin.math.round(typedNum * 100.0).toLong()
                                                                    val calcQ = SellerOperationsEngine.rupeesToMilliQty(rsP, spec.sellingPricePaise)
                                                                    if (calcQ in 1L..maxAvail) {
                                                                        onSetVariantQty(spec.variantCode, calcQ, spec.sellingPricePaise, spec.packMode.code, VariantBillingLock.LOCK_RUPEE, rsP)
                                                                        customInput = ""
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    enabled = typedNum > 0.0,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(40.dp)
                                                ) { Text(PanIndiaStrings.biText("Set", "வை"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            }

                                            // Live Typed Auto-Suggestions + Full Standard Weights & Rupee Locks
                                            val liveQtyChoices = remember(customInput, maxAvail) {
                                                val base = listOf(10L, 25L, 50L, 100L, 250L, 500L, 1000L, 2000L)
                                                val out = mutableListOf<Long>()
                                                val q = customInput.trim()
                                                val v = q.toDoubleOrNull()
                                                if (v != null && v > 0.0) {
                                                    if (!q.contains('.') && v <= 999.0) out.add(v.toLong())
                                                    if (v <= 50.0) out.add(kotlin.math.round(v * 1000.0).toLong())
                                                }
                                                base.forEach { out.add(it) }
                                                out.distinct().filter { it in 1L..maxAvail }
                                            }
                                            val liveRsChoices = remember(customInput) {
                                                val base = listOf(1000L, 2000L, 5000L, 10000L)
                                                val out = mutableListOf<Long>()
                                                val v = customInput.trim().toDoubleOrNull()
                                                if (v != null && v >= 1.0 && v <= 50000.0) {
                                                    out.add(kotlin.math.round(v * 100.0).toLong())
                                                }
                                                base.forEach { out.add(it) }
                                                out.distinct()
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                liveQtyChoices.forEach { qm ->
                                                    AssistChip(
                                                        onClick = {
                                                            onSetVariantQty(
                                                                spec.variantCode,
                                                                qm,
                                                                spec.sellingPricePaise,
                                                                spec.packMode.code,
                                                                VariantBillingLock.LOCK_QTY,
                                                                0L
                                                            )
                                                            customInput = ""
                                                        },
                                                        label = {
                                                            Text(
                                                                ProductVariantEngine.formatNetMeasure(qm, spec.measure),
                                                                fontSize = 11.sp
                                                            )
                                                        }
                                                    )
                                                }
                                                liveRsChoices.forEach { rsPaise ->
                                                    val calcQty = SellerOperationsEngine.rupeesToMilliQty(rsPaise, spec.sellingPricePaise)
                                                    if (calcQty in 1L..maxAvail) {
                                                        AssistChip(
                                                            onClick = {
                                                                onSetVariantQty(
                                                                    spec.variantCode,
                                                                    calcQty,
                                                                    spec.sellingPricePaise,
                                                                    spec.packMode.code,
                                                                    VariantBillingLock.LOCK_RUPEE,
                                                                    rsPaise
                                                                )
                                                                customInput = ""
                                                            },
                                                            label = {
                                                                Text(
                                                                    "₹${ProductVariantEngine.formatPaiseCompact(rsPaise)}",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Summary & Done Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeLines.isEmpty()) {
                            PanIndiaStrings.biText("Nothing selected yet", "இன்னும் தேர்வு செய்யவில்லை")
                        } else {
                            PanIndiaStrings.biText(
                                "${activeLines.size} picked • ₹${ProductVariantEngine.formatPaiseCompact(totalSelectedPaise)}",
                                "${activeLines.size} தேர்வு • ₹${ProductVariantEngine.formatPaiseCompact(totalSelectedPaise)}"
                            )
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(onClick = onDismiss) {
                        Text(PanIndiaStrings.biText("Done", "முடிந்தது"))
                    }
                }
            }
        }
    }
}

private fun cleanPickerQtyInput(raw: String, allowDot: Boolean): String {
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
