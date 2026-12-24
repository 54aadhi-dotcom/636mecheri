package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.data.db.SellerProductVariantEntity
import com.mecheri636.offline.domain.CanonicalMeasure
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.VariantMigrationAndStockHelper
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.domain.VariantSubType
import com.mecheri636.offline.ui.catalog.PanIndiaProduceNames
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import kotlin.math.roundToLong

@Composable
private fun subTypeTitle(subType: VariantSubType): String = when (subType) {
    VariantSubType.STANDARD -> PanIndiaStrings.biText("Standard", "சாதாரணம்")
    VariantSubType.CULINARY -> PanIndiaStrings.biText("Cooking", "சமையல்")
    VariantSubType.POOJA_NON_EDIBLE -> PanIndiaStrings.biText("Pooja (Non-Edible)", "பூஜை (சாப்பிடாதது)")
    VariantSubType.COSMETIC_BATH -> PanIndiaStrings.biText("Bath / Herbal", "குளியல் / மூலிகை")
    VariantSubType.ORGANIC_SPECIALTY -> PanIndiaStrings.biText("Organic", "இயற்கை")
}

@Composable
private fun packModeTitle(mode: VariantPackMode): String = when (mode) {
    VariantPackMode.LOOSE_WEIGHT -> PanIndiaStrings.biText("Loose", "உதிரி")
    VariantPackMode.SINGLE_PACK -> PanIndiaStrings.biText("Pack", "பாக்கெட்")
    VariantPackMode.SACHET_PRICE_POINT -> PanIndiaStrings.biText("Sachet ₹", "சஷே ₹")
    VariantPackMode.MULTIPACK -> PanIndiaStrings.biText("Multipack", "மல்டிபேக்")
    VariantPackMode.WHOLESALE_BALE -> PanIndiaStrings.biText("Bale", "மூட்டை")
    else -> mode.name
}

private fun cleanDecimalInput(raw: String): String {
    val sb = StringBuilder(raw.length)
    var seenDot = false
    for (ch in raw) {
        if (ch in '0'..'9') {
            sb.append(ch)
        } else if (ch == '.' && !seenDot) {
            seenDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun cleanIntInput(raw: String): String = raw.filter { it in '0'..'9' }.take(5)

private fun quickSizesForMeasure(measure: CanonicalMeasure): List<Long> = when (measure) {
    CanonicalMeasure.WEIGHT -> listOf(5L, 10L, 20L, 25L, 50L, 75L, 100L, 200L, 250L, 500L, 1000L, 2000L, 5000L)
    CanonicalMeasure.VOLUME -> listOf(25L, 50L, 100L, 200L, 250L, 500L, 1000L, 2000L, 5000L)
    else -> listOf(1000L, 2000L, 5000L, 6000L, 10000L, 12000L)
}

/**
 * Seller Unlimited Variant Matrix Editor (Pure Honest Data Sharing: Selling ₹, Exact Pack Size, Stock, 1-Tap Bale Break).
 */
@Composable
fun SellerVariantMatrixDialog(
    item: CatalogDisplayItem,
    variants: List<SellerProductVariantEntity>,
    onSaveVariant: (
        variantCode: Int,
        subTypeCode: Int,
        brandName: String,
        variantStyle: String,
        packModeCode: Int,
        measureCode: Int,
        unitNetMilli: Long,
        packCount: Int,
        sellingPricePaise: Long,
        stockTracked: Boolean,
        stockQtyMilli: Long,
        isAvailable: Boolean
    ) -> Unit,
    onReplaceVariants: (List<SellerProductVariantEntity>) -> Unit,
    onDeleteVariant: (Int) -> Unit,
    onBreakBale: (baleVariantCode: Int, targetSingleVariantCode: Int, balesToBreak: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val L = PanIndiaStrings.current()
    val inferred = remember(item.unit) { VariantMigrationAndStockHelper.inferPackModeAndMeasure(item.unit) }
    val defaultMeasure = inferred.second
    val sizePresets = remember(defaultMeasure) { quickSizesForMeasure(defaultMeasure) }
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val intKb = KeyboardOptions(keyboardType = KeyboardType.Number)

    var activeTab by remember { mutableIntStateOf(0) } // 0=List, 1=Add/Edit, 2=Quick Matrix

    // Single Add/Edit form state
    var editCode by remember { mutableIntStateOf(0) }
    var subType by remember { mutableStateOf(VariantSubType.STANDARD) }
    var packMode by remember { mutableStateOf(inferred.first) }
    var brandStr by remember { mutableStateOf("") }
    var styleStr by remember { mutableStateOf("") }
    var netMilli by remember { mutableStateOf(inferred.third.coerceAtLeast(10L)) }
    var netInputStr by remember { mutableStateOf(inferred.third.coerceAtLeast(10L).toString()) }
    var packCountStr by remember { mutableStateOf("1") }
    var sellRsStr by remember { mutableStateOf("") }
    var stockTracked by remember { mutableStateOf(false) }
    var stockQtyStr by remember { mutableStateOf("") }
    var isAvailable by remember { mutableStateOf(true) }

    // Quick Brand x Size Matrix state
    var matrixBrand by remember { mutableStateOf("") }
    var matrixSubType by remember { mutableStateOf(VariantSubType.CULINARY) }
    var matrixSelectedSizes by remember(defaultMeasure) {
        mutableStateOf(sizePresets.take(4).toSet())
    }
    var matrixPrices by remember { mutableStateOf(emptyMap<Long, String>()) }

    fun loadForEdit(v: SellerProductVariantEntity) {
        editCode = v.variantCode
        subType = VariantSubType.fromCode(v.subTypeCode)
        packMode = VariantPackMode.fromCode(v.packModeCode)
        brandStr = v.brandName
        styleStr = v.variantStyle
        netMilli = v.unitNetMilli.coerceAtLeast(1L)
        netInputStr = v.unitNetMilli.coerceAtLeast(1L).toString()
        packCountStr = v.packCount.coerceAtLeast(1).toString()
        sellRsStr = if (v.sellingPricePaise > 0L) (v.sellingPricePaise / 100.0).let {
            if (v.sellingPricePaise % 100L == 0L) (v.sellingPricePaise / 100L).toString() else "%.2f".format(it)
        } else ""
        stockTracked = v.stockTracked
        stockQtyStr = if (v.stockQtyMilli > 0L) (v.stockQtyMilli / 1000.0).let {
            if (v.stockQtyMilli % 1000L == 0L) (v.stockQtyMilli / 1000L).toString() else "%.2f".format(it)
        } else ""
        isAvailable = v.isAvailable
        activeTab = 1
    }

    fun resetFormForNew() {
        editCode = 0
        subType = VariantSubType.STANDARD
        packMode = inferred.first
        brandStr = ""
        styleStr = ""
        netMilli = inferred.third.coerceAtLeast(10L)
        netInputStr = inferred.third.coerceAtLeast(10L).toString()
        packCountStr = "1"
        sellRsStr = ""
        stockTracked = false
        stockQtyStr = ""
        isAvailable = true
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = PanIndiaStrings.biText(
                                "Brands & Sizes (${variants.size})",
                                "பிராண்ட் & எடை (${variants.size})"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Text("✕", fontWeight = FontWeight.Bold)
                    }
                }

                // 3-Tab Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text(PanIndiaStrings.biText("List (${variants.size})", "பட்டியல் (${variants.size})"), fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = {
                            if (activeTab != 1) resetFormForNew()
                            activeTab = 1
                        },
                        label = {
                            Text(
                                if (editCode > 0) PanIndiaStrings.biText("Edit Option", "வகையைத் திருத்து")
                                else PanIndiaStrings.biText("+ Add One", "+ சேர்"),
                                fontSize = 11.sp
                            )
                        }
                    )
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        label = { Text(PanIndiaStrings.biText("Add Sizes Fast", "விரைவாகச் சேர்"), fontSize = 11.sp) }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // Tab Content
                when (activeTab) {
                    0 -> {
                        if (variants.isEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = PanIndiaStrings.biText(
                                            "No variations added yet. Add brands, sizes, sachets, loose weight, or wholesale bales.",
                                            "இன்னும் வகைகள் சேர்க்கப்படவில்லை. பிராண்ட், எடை, சஷே, உதிரி அல்லது மூட்டை வகைகளைச் சேர்க்கவும்."
                                        ),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { resetFormForNew(); activeTab = 1 }) {
                                            Text(PanIndiaStrings.biText("+ Add Option", "+ வகை சேர்"), fontSize = 12.sp)
                                        }
                                        FilledTonalButton(onClick = { activeTab = 2 }) {
                                            Text(PanIndiaStrings.biText("Add Sizes Fast", "விரைவாகச் சேர்"), fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(max = 460.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(variants, key = { "${it.productId}_${it.variantCode}" }) { v ->
                                    val spec = VariantMigrationAndStockHelper.toSpec(v)
                                    val packLbl = v.displayLabel.ifBlank { ProductVariantEngine.formatPackSpecLabel(spec) }
                                    val sub = VariantSubType.fromCode(v.subTypeCode)
                                    val mode = VariantPackMode.fromCode(v.packModeCode)
                                    val matchingSingle = if (mode == VariantPackMode.WHOLESALE_BALE) {
                                        variants.firstOrNull { cand ->
                                            cand.variantCode != v.variantCode &&
                                                cand.packModeCode == VariantPackMode.SINGLE_PACK.code &&
                                                cand.subTypeCode == v.subTypeCode &&
                                                cand.measureCode == v.measureCode &&
                                                cand.unitNetMilli == v.unitNetMilli &&
                                                cand.brandName.equals(v.brandName, ignoreCase = true)
                                        }
                                    } else {
                                        null
                                    }

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (!v.isAvailable) {
                                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            }
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val head = listOf(v.brandName, packLbl, v.variantStyle)
                                                        .filter { it.isNotBlank() }
                                                        .joinToString(" • ")
                                                    Text(
                                                        text = head.ifBlank { PanIndiaStrings.biText("Option ${v.variantCode}", "வகை ${v.variantCode}") },
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val stockTxt = if (!v.stockTracked) {
                                                        PanIndiaStrings.biText("Always Available", "எப்போதும் இருக்கு")
                                                    } else {
                                                        val qtyFmt = ProductVariantEngine.formatNetMeasure(v.stockQtyMilli, spec.measure)
                                                        PanIndiaStrings.biText("Stock: $qtyFmt", "ஸ்டாக்: $qtyFmt")
                                                    }
                                                    Text(
                                                        text = "${subTypeTitle(sub)} • $stockTxt",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (!sub.isEdible) {
                                                        Text(
                                                            text = PanIndiaStrings.biText("⚠ NON-EDIBLE ITEM", "⚠ சாப்பிடக் கூடாதது"),
                                                            color = MaterialTheme.colorScheme.error,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = "₹${ProductVariantEngine.formatPaiseCompact(v.sellingPricePaise)}",
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 14.sp,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        TextButton(
                                                            onClick = { loadForEdit(v) },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(26.dp)
                                                        ) { Text("✎", fontSize = 12.sp) }
                                                        TextButton(
                                                            onClick = { onDeleteVariant(v.variantCode) },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(26.dp)
                                                        ) { Text("✕", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                                                    }
                                                }
                                            }
                                            if (matchingSingle != null) {
                                                val canBreak = !v.stockTracked || v.stockQtyMilli >= 1000L
                                                FilledTonalButton(
                                                    onClick = { onBreakBale(v.variantCode, matchingSingle.variantCode, 1) },
                                                    enabled = canBreak,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = PanIndiaStrings.biText(
                                                            "Open 1 Bale → +${v.packCount} Packs",
                                                            "1 மூட்டை பிரி → +${v.packCount} பாக்கெட்டுகள்"
                                                        ),
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 460.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = PanIndiaStrings.biText("1. Quality / Type", "1. தரம் / வகை"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    VariantSubType.STANDARD,
                                    VariantSubType.CULINARY,
                                    VariantSubType.POOJA_NON_EDIBLE,
                                    VariantSubType.COSMETIC_BATH,
                                    VariantSubType.ORGANIC_SPECIALTY
                                ).forEach { opt ->
                                    FilterChip(
                                        selected = subType == opt,
                                        onClick = { subType = opt },
                                        label = { Text(subTypeTitle(opt), fontSize = 11.sp) }
                                    )
                                }
                            }

                            Text(
                                text = PanIndiaStrings.biText("2. Pack Type", "2. பாக்கெட் வகை"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    VariantPackMode.SINGLE_PACK,
                                    VariantPackMode.SACHET_PRICE_POINT,
                                    VariantPackMode.MULTIPACK,
                                    VariantPackMode.LOOSE_WEIGHT,
                                    VariantPackMode.WHOLESALE_BALE
                                ).forEach { pm ->
                                    FilterChip(
                                        selected = packMode == pm,
                                        onClick = {
                                            packMode = pm
                                            if (pm == VariantPackMode.LOOSE_WEIGHT) {
                                                netMilli = 1000L
                                                netInputStr = "1000"
                                                packCountStr = "1"
                                            } else if (pm == VariantPackMode.MULTIPACK && (packCountStr.toIntOrNull() ?: 1) < 2) {
                                                packCountStr = "3"
                                            } else if (pm == VariantPackMode.WHOLESALE_BALE && (packCountStr.toIntOrNull() ?: 1) < 2) {
                                                packCountStr = "20"
                                            }
                                        },
                                        label = { Text(packModeTitle(pm), fontSize = 11.sp) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = brandStr,
                                    onValueChange = { brandStr = it.take(28) },
                                    label = { Text(PanIndiaStrings.biText("Brand (Optional)", "பிராண்ட்")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = styleStr,
                                    onValueChange = { styleStr = it.take(28) },
                                    label = { Text(PanIndiaStrings.biText("Style / Note", "குறிப்பு")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = PanIndiaStrings.biText("3. Size (g / ml / unit)", "3. எடை / அளவு"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sizePresets.forEach { sz ->
                                    FilterChip(
                                        selected = netMilli == sz,
                                        onClick = {
                                            netMilli = sz
                                            netInputStr = sz.toString()
                                        },
                                        label = { Text(ProductVariantEngine.formatNetMeasure(sz, defaultMeasure), fontSize = 11.sp) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = netInputStr,
                                    onValueChange = {
                                        val c = cleanIntInput(it)
                                        netInputStr = c
                                        c.toLongOrNull()?.takeIf { v -> v > 0L }?.let { v -> netMilli = v }
                                    },
                                    label = { Text(PanIndiaStrings.biText("Size in g / ml (e.g. 100, 500)", "அளவு g / ml (எ.கா. 100, 500)")) },
                                    keyboardOptions = intKb,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (packMode == VariantPackMode.MULTIPACK || packMode == VariantPackMode.WHOLESALE_BALE) {
                                    OutlinedTextField(
                                        value = packCountStr,
                                        onValueChange = { packCountStr = cleanIntInput(it) },
                                        label = { Text(PanIndiaStrings.biText("Pack Count", "பாக்கெட் எண்ணிக்கை")) },
                                        keyboardOptions = intKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = sellRsStr,
                                onValueChange = { sellRsStr = cleanDecimalInput(it) },
                                label = { Text(PanIndiaStrings.biText("Selling Price ₹", "விற்பனை விலை ₹")) },
                                keyboardOptions = decKb,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = PanIndiaStrings.biText("Track Stock Count", "ஸ்டாக் கணக்கிடு"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(checked = stockTracked, onCheckedChange = { stockTracked = it })
                            }

                            if (stockTracked) {
                                OutlinedTextField(
                                    value = stockQtyStr,
                                    onValueChange = { stockQtyStr = cleanDecimalInput(it) },
                                    label = {
                                        Text(
                                            if (packMode == VariantPackMode.LOOSE_WEIGHT) {
                                                PanIndiaStrings.biText("Stock Qty (kg / L)", "ஸ்டாக் (kg / L)")
                                            } else {
                                                PanIndiaStrings.biText("Stock Packs / Bales", "ஸ்டாக் எண்ணிக்கை")
                                            }
                                        )
                                    },
                                    keyboardOptions = decKb,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = PanIndiaStrings.biText("Available Today", "இன்று கையிருப்பு உள்ளது"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(checked = isAvailable, onCheckedChange = { isAvailable = it })
                            }

                            val parsedPrice = ((sellRsStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                            Button(
                                onClick = {
                                    val pCount = if (packMode == VariantPackMode.MULTIPACK || packMode == VariantPackMode.WHOLESALE_BALE) {
                                        (packCountStr.toIntOrNull() ?: 2).coerceAtLeast(2)
                                    } else {
                                        1
                                    }
                                    val sMilli = if (stockTracked) {
                                        ((stockQtyStr.toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong().coerceAtLeast(0L)
                                    } else {
                                        0L
                                    }
                                    onSaveVariant(
                                        editCode,
                                        subType.code,
                                        brandStr.trim(),
                                        styleStr.trim(),
                                        packMode.code,
                                        defaultMeasure.code,
                                        netMilli.coerceAtLeast(1L),
                                        pCount,
                                        parsedPrice.coerceAtLeast(0L),
                                        stockTracked,
                                        sMilli,
                                        isAvailable
                                    )
                                    resetFormForNew()
                                    activeTab = 0
                                },
                                enabled = parsedPrice > 0L,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("✅ ${L.save}")
                            }
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 460.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = PanIndiaStrings.biText(
                                    "Enter 1 brand, pick sizes, fill ₹ selling prices, and save all in 1 tap.",
                                    "1 பிராண்ட் பெயர், எடைகளைத் தேர்வு செய்து விற்பனை விலை ₹ போட்டு ஒரே தட்டில் சேமிக்கவும்."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = matrixBrand,
                                onValueChange = { matrixBrand = it.take(28) },
                                label = { Text(PanIndiaStrings.biText("Brand Name (Optional)", "பிராண்ட் பெயர் (விருப்பம்)")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    VariantSubType.CULINARY,
                                    VariantSubType.STANDARD,
                                    VariantSubType.POOJA_NON_EDIBLE,
                                    VariantSubType.COSMETIC_BATH,
                                    VariantSubType.ORGANIC_SPECIALTY
                                ).forEach { opt ->
                                    FilterChip(
                                        selected = matrixSubType == opt,
                                        onClick = { matrixSubType = opt },
                                        label = { Text(subTypeTitle(opt), fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sizePresets.forEach { sz ->
                                    val checked = sz in matrixSelectedSizes
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            matrixSelectedSizes = if (checked) matrixSelectedSizes - sz else matrixSelectedSizes + sz
                                        },
                                        label = { Text(ProductVariantEngine.formatNetMeasure(sz, defaultMeasure), fontSize = 11.sp) }
                                    )
                                }
                            }

                            sizePresets.filter { it in matrixSelectedSizes }.forEach { sz ->
                                val lbl = ProductVariantEngine.formatNetMeasure(sz, defaultMeasure)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = lbl,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(0.35f)
                                    )
                                    OutlinedTextField(
                                        value = matrixPrices[sz] ?: "",
                                        onValueChange = { raw ->
                                            matrixPrices = matrixPrices + (sz to cleanDecimalInput(raw))
                                        },
                                        label = { Text("₹ $lbl") },
                                        keyboardOptions = decKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(0.65f)
                                    )
                                }
                            }

                            val readyRows = sizePresets.filter { it in matrixSelectedSizes }.mapNotNull { sz ->
                                val paise = (((matrixPrices[sz] ?: "").toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                if (paise > 0L) sz to paise else null
                            }

                            Button(
                                onClick = {
                                    var nextCode = (variants.maxOfOrNull { it.variantCode } ?: 0) + 1
                                    val added = readyRows.map { (sz, paise) ->
                                        val mode = if (defaultMeasure == CanonicalMeasure.WEIGHT && sz <= 20L) {
                                            VariantPackMode.SACHET_PRICE_POINT
                                        } else {
                                            VariantPackMode.SINGLE_PACK
                                        }
                                        val code = nextCode++
                                        SellerProductVariantEntity(
                                            productId = item.productId,
                                            variantCode = code,
                                            subTypeCode = matrixSubType.code,
                                            brandName = matrixBrand.trim(),
                                            variantStyle = "",
                                            packModeCode = mode.code,
                                            measureCode = defaultMeasure.code,
                                            unitNetMilli = sz,
                                            packCount = 1,
                                            displayLabel = "",
                                            sellingPricePaise = paise,
                                            costPricePaise = 0L,
                                            stockTracked = false,
                                            stockQtyMilli = 0L,
                                            isAvailable = true,
                                            sortOrder = code
                                        )
                                    }
                                    onReplaceVariants(variants + added)
                                    matrixPrices = emptyMap()
                                    activeTab = 0
                                },
                                enabled = readyRows.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    PanIndiaStrings.biText(
                                        "✅ Save ${readyRows.size} Checked Size(s)",
                                        "✅ ${readyRows.size} அளவுகளைச் சேமி"
                                    )
                                )
                            }
                        }
                    }
                }

                // Bottom Close Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text(PanIndiaStrings.biText("Done", "முடிந்தது"))
                    }
                }
            }
        }
    }
}
