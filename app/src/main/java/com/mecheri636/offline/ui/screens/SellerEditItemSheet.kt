package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.UniversalConverterEngine
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

@Composable
private fun SlotNumberBadge(slotKey: String, soldOut: Boolean = false, sizeDp: Dp = 22.dp) {
    val idx = EmojiVisualCodec.slotIndexOf(slotKey) + 1
    val baseColor = if (soldOut) MaterialTheme.colorScheme.outline else EmojiVisualCodec.uiFor(slotKey).color
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(baseColor)
    ) {
        Text(
            text = "$idx",
            color = Color.White,
            fontSize = if (idx >= 10) 9.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

/**
 * Pure Selling ₹ 10-Slot Bidirectional Seller Editor (Zero MRP / Zero Cost / Zero Profit Clutter).
 * Keeps exact backward-compatible signature for all callers.
 */
@Composable
fun SellerEditItemDialog(
    item: CatalogDisplayItem,
    onSave: (Double, Double, String, Int, Double, Double, Double, String) -> Unit,
    onDismiss: () -> Unit,
    initialDraft: String? = null,
    onDraftChanged: (String) -> Unit = {},
    onSaveWithWaste: ((Double, Double, String, Int, Double, Double, Double, String, List<Pair<String, Long>>) -> Unit)? = null,
    variantCount: Int = 0,
    onOpenVariantMatrix: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val C = ConverterStrings.current()
    val initPt = remember(item.productId) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
    val canonicalBase = remember(item.unit) { TamilNaduUnitEngine.canonicalBaseUnit(item.unit) }
    val isWeightOrLiquid = canonicalBase == "kg" || canonicalBase == "L"
    val packChoices = remember(item.unit) { SellerSlotEditorMath.packChoicesFor(item.unit) }
    val recentLabels = remember(item.categoryCode) { LocalSlotLabelStore.getRecentForCategory(ctx, item.categoryCode) }

    var slots by remember(item.productId) {
        mutableStateOf(
            SellerSlotEditorMath.initialSlotsFor(
                defaultUnit = item.unit,
                pricePaise = item.pricePaise,
                stockQtyMilli = item.stockQtyMilli,
                varietyTag = item.varietyTag
            )
        )
    }
    var selectedKey by remember(item.productId) { mutableStateOf(slots.firstOrNull()?.key ?: "A") }
    var b1MinStr by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0L) PillSliderMath.formatCleanDecimal(item.bulkMinQtyMilli / 1000.0) else "") }
    var b1PrStr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0L) SellerSlotEditorMath.formatPaiseCompact(item.bulkPricePaise) else "") }
    var b1PctStr by remember(item.productId) {
        val pct = if (item.pricePaise > 0L && item.bulkPricePaise in 1L until item.pricePaise) {
            UniversalConverterEngine.priceToSignedBps(item.pricePaise, item.bulkPricePaise)
        } else 0L
        mutableStateOf(if (pct != 0L) SellerSlotEditorMath.formatBpsInput(pct) else "")
    }
    var s2MinStr by remember(item.productId) { mutableStateOf(if (initPt.bulk2MinKg > 0.0) PillSliderMath.formatCleanDecimal(initPt.bulk2MinKg) else "") }
    var s2PctStr by remember(item.productId) { mutableStateOf(if (initPt.bulk2Pct > 0) "${initPt.bulk2Pct}" else "") }
    var outToday by remember(item.productId) { mutableStateOf(item.stockStatus == 0) }
    var openTab by remember(item.productId) { mutableStateOf("PRICE") } // PRICE | STOCK | BULK
    var checkModeByRs by remember(item.productId) { mutableStateOf(true) }
    var hyd by remember(item.productId) { mutableStateOf(false) }

    val selectedSlot = slots.firstOrNull { it.key == selectedKey } ?: slots.first()
    val refSlot = slots.firstOrNull { it.key == "A" } ?: slots.first()
    val isRefSlot = selectedSlot.key == refSlot.key

    var priceInput by remember(item.productId, selectedKey) {
        mutableStateOf(if (selectedSlot.directPaise > 0L) SellerSlotEditorMath.formatPaiseCompact(selectedSlot.directPaise) else "")
    }
    var pctInput by remember(item.productId, selectedKey) {
        mutableStateOf(if (!isRefSlot && selectedSlot.signedBps != 0L) SellerSlotEditorMath.formatBpsInput(selectedSlot.signedBps) else "")
    }
    var labelInput by remember(item.productId, selectedKey) { mutableStateOf(selectedSlot.label) }
    var stockInput by remember(item.productId, selectedKey) {
        mutableStateOf(if (selectedSlot.stockMilli > 0L) EmojiVisualCodec.fmtKgCompact(selectedSlot.stockMilli) else "")
    }

    fun updateSlot(key: String, transform: (EmojiVisualCodec.SlotSpec) -> EmojiVisualCodec.SlotSpec) {
        slots = slots.map { if (it.key == key) transform(it) else it }
    }

    fun selectSlot(key: String) {
        val tgt = slots.firstOrNull { it.key == key } ?: return
        selectedKey = tgt.key
        priceInput = if (tgt.directPaise > 0L) SellerSlotEditorMath.formatPaiseCompact(tgt.directPaise) else ""
        pctInput = if (tgt.key != refSlot.key && tgt.signedBps != 0L) SellerSlotEditorMath.formatBpsInput(tgt.signedBps) else ""
        labelInput = tgt.label
        stockInput = if (tgt.stockMilli > 0L) EmojiVisualCodec.fmtKgCompact(tgt.stockMilli) else ""
    }

    // Restore unsaved V2 draft on process death if present
    LaunchedEffect(initialDraft) {
        if (!hyd && !initialDraft.isNullOrBlank() && initialDraft.startsWith("V2D~")) {
            hyd = true
            val p = initialDraft.split("~")
            if (p.size >= 4) {
                val restored = EmojiVisualCodec.decode(p[1])
                if (restored.isV2 && restored.slots.isNotEmpty()) {
                    slots = EmojiVisualCodec.SLOT_KEYS.mapNotNull { restored.slots[it] }
                    selectSlot(slots.first().key)
                }
                b1MinStr = p[2]
                b1PrStr = p[3]
            }
        }
    }
    LaunchedEffect(slots, b1MinStr, b1PrStr) {
        val enc = EmojiVisualCodec.encodeV2("", slots, s2MinStr.toDoubleOrNull() ?: 0.0, s2PctStr.toIntOrNull() ?: 0, slots.any { it.stockMilli > 0L })
        onDraftChanged("V2D~${enc.replace("~", "")}~$b1MinStr~$b1PrStr")
    }

    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
    val signedKb = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done)
    val activeUnit = selectedSlot.packUnit.ifBlank { item.unit }
    val effBaseRateP = SellerSlotEditorMath.effectiveBaseRatePerKgOrL(selectedSlot.directPaise, activeUnit, item.unit)
    val linearEquivP = if (!isRefSlot) SellerSlotEditorMath.linearEquivalentPaise(refSlot, activeUnit, item.unit) else 0L
    val savingsP = if (!isRefSlot) SellerSlotEditorMath.savingsVsRefPaise(refSlot, activeUnit, selectedSlot.directPaise, item.unit) else 0L
    val canAddMore = SellerSlotEditorMath.nextFreeSlotKey(slots) != null

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.96f).imePadding().heightIn(max = 690.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header: Product Name + Active Selling ₹ Summary + Voice Toggle
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val liveCount = slots.count { it.isAvail }
                        val headPrice = if (selectedSlot.directPaise > 0L) {
                            "₹${SellerSlotEditorMath.formatPaiseCompact(selectedSlot.directPaise)}/$activeUnit"
                        } else C.sellingRs
                        Text(
                            "$headPrice • $liveCount/${slots.size}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton({ OfflineVoiceHelper.enabled = !OfflineVoiceHelper.enabled }, Modifier.size(32.dp)) {
                        Text(if (OfflineVoiceHelper.enabled) "🔊" else "🔇", fontSize = 15.sp)
                    }
                    IconButton(onDismiss, Modifier.size(30.dp)) {
                        Text("✕", fontSize = 14.sp)
                    }
                }

                // 10-Slot Variation Strip (A..J) + 1-Tap Add
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slots.forEach { slot ->
                        val isSel = slot.key == selectedKey
                        val sUnit = slot.packUnit.ifBlank { item.unit }
                        val sPrice = if (slot.directPaise > 0L) "₹${SellerSlotEditorMath.formatPaiseCompact(slot.directPaise)}" else "₹—"
                        Surface(
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = if (isSel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.widthIn(min = 78.dp).clickable { selectSlot(slot.key) }
                        ) {
                            Column(
                                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SlotNumberBadge(slot.key, soldOut = !slot.isAvail, sizeDp = 18.dp)
                                    Text(
                                        slot.label.ifBlank { sUnit },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("$sPrice/$sUnit", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                if (slot.key != refSlot.key && slot.signedBps != 0L) {
                                    Text(
                                        UniversalConverterEngine.formatBpsAsPct(slot.signedBps),
                                        fontSize = 9.sp,
                                        color = if (slot.signedBps < 0L) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    if (canAddMore) {
                        OutlinedButton(
                            onClick = {
                                val nextK = SellerSlotEditorMath.nextFreeSlotKey(slots) ?: return@OutlinedButton
                                val fresh = EmojiVisualCodec.SlotSpec(
                                    key = nextK,
                                    isAvail = true,
                                    packUnit = item.unit,
                                    directPaise = 0L,
                                    signedBps = 0L,
                                    stockMilli = 0L,
                                    label = ""
                                )
                                slots = slots + fresh
                                selectSlot(nextK)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("+ ${C.addOption}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Compact Module Tabs: Selling ₹ (Default) | Stock | Bulk ₹ ↔ %
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(openTab == "PRICE", { openTab = "PRICE" }, { Text("🏷️ ${C.sellingRs}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                    FilterChip(openTab == "STOCK", { openTab = "STOCK" }, { Text("📦 ${C.stockQty}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                    FilterChip(openTab == "BULK", { openTab = "BULK" }, { Text("📦 ${C.bulkOffer}", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                }

                // Active Panel
                Column(
                    Modifier.weight(1f, false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (openTab) {
                        "PRICE" -> Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Slot Toolbar: Badge + Live Switch + 1-Tap Copy + Remove Slot
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SlotNumberBadge(selectedSlot.key, soldOut = !selectedSlot.isAvail, sizeDp = 22.dp)
                                        Text("${C.optionPrefix} ${EmojiVisualCodec.slotIndexOf(selectedSlot.key) + 1}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (canAddMore) {
                                            FilledTonalButton(
                                                onClick = {
                                                    val nextK = SellerSlotEditorMath.nextFreeSlotKey(slots) ?: return@FilledTonalButton
                                                    val copied = selectedSlot.copy(key = nextK)
                                                    slots = slots + copied
                                                    selectSlot(nextK)
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(30.dp)
                                            ) {
                                                Text("📄 ${C.copySlot}", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        FilterChip(
                                            selected = selectedSlot.isAvail,
                                            onClick = { updateSlot(selectedSlot.key) { it.copy(isAvail = !it.isAvail) } },
                                            label = { Text(if (selectedSlot.isAvail) "✅" else "⛔", fontSize = 11.sp) }
                                        )
                                        if (slots.size > 1 && selectedSlot.key != "A") {
                                            IconButton(
                                                onClick = {
                                                    val rem = slots.filterNot { it.key == selectedSlot.key }
                                                    slots = rem
                                                    selectSlot(rem.first().key)
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) { Text("🗑️", fontSize = 12.sp) }
                                        }
                                    }
                                }

                                // Optional Seller-Typed Label (Zero Hardcoded Brands — Uses Only Seller's Local Memory)
                                OutlinedTextField(
                                    value = labelInput,
                                    onValueChange = { raw ->
                                        val clean = LocalSlotLabelStore.normalizeLabel(raw)
                                        labelInput = clean
                                        updateSlot(selectedSlot.key) { it.copy(label = clean) }
                                    },
                                    label = { Text(C.labelHint) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val labelSuggestions = (recentLabels + listOf(C.loose)).distinct().take(6)
                                if (labelSuggestions.isNotEmpty()) {
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        labelSuggestions.forEach { sug ->
                                            AssistChip(
                                                onClick = {
                                                    val clean = LocalSlotLabelStore.normalizeLabel(sug)
                                                    labelInput = clean
                                                    updateSlot(selectedSlot.key) { it.copy(label = clean) }
                                                },
                                                label = { Text(sug, fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }

                                // Pack / Unit Selector Pills + Custom Fill-in-the-Blank + Live Auto-Suggestions
                                val basePackUnit = TamilNaduUnitEngine.canonicalBaseUnit(item.unit)
                                val isMetricPack = basePackUnit == "kg" || basePackUnit == "L"
                                val smallPackU = if (basePackUnit == "kg") "g" else "ml"
                                var customPackStr by remember(item.productId, selectedSlot.key) { mutableStateOf("") }
                                var customPackSmall by remember(item.productId, selectedSlot.key) { mutableStateOf(true) }
                                val allPackChips = remember(packChoices, activeUnit, basePackUnit, customPackStr) {
                                    buildSellerPackUnitSuggestions(basePackUnit, activeUnit, customPackStr, packChoices)
                                }
                                fun applyPackUnit(u: String) {
                                    val newBps = if (!isRefSlot && selectedSlot.directPaise > 0L) {
                                        SellerSlotEditorMath.priceToSlotBps(refSlot, u, selectedSlot.directPaise, item.unit)
                                    } else selectedSlot.signedBps
                                    updateSlot(selectedSlot.key) { it.copy(packUnit = u, signedBps = newBps) }
                                    if (!isRefSlot) pctInput = SellerSlotEditorMath.formatBpsInput(newBps)
                                }

                                Text(C.packUnit, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (isMetricPack) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = customPackStr,
                                            onValueChange = { customPackStr = cleanSellerPackDigits(it) },
                                            label = {
                                                Text(
                                                    PanIndiaStrings.biText(
                                                        "Custom size (${if (customPackSmall) smallPackU else basePackUnit})",
                                                        "எடை (${if (customPackSmall) smallPackU else basePackUnit})"
                                                    ),
                                                    fontSize = 10.sp
                                                )
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilterChip(
                                            selected = customPackSmall,
                                            onClick = { customPackSmall = true },
                                            label = { Text(smallPackU, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.height(34.dp)
                                        )
                                        FilterChip(
                                            selected = !customPackSmall,
                                            onClick = { customPackSmall = false },
                                            label = { Text(basePackUnit, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.height(34.dp)
                                        )
                                        FilledTonalButton(
                                            onClick = {
                                                val n = customPackStr.trim().toLongOrNull() ?: 0L
                                                if (n > 0L) {
                                                    val nextU = "$n${if (customPackSmall) smallPackU else basePackUnit}"
                                                    applyPackUnit(nextU)
                                                    customPackStr = ""
                                                }
                                            },
                                            enabled = (customPackStr.trim().toLongOrNull() ?: 0L) > 0L,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(42.dp)
                                        ) { Text(PanIndiaStrings.biText("Set", "வை"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    allPackChips.forEach { u ->
                                        val selU = activeUnit.equals(u, ignoreCase = true)
                                        val dispU = if (u == "kg" || u == "L") "$u (${C.loose})" else u
                                        FilterChip(
                                            selected = selU,
                                            onClick = {
                                                applyPackUnit(u)
                                                customPackStr = ""
                                            },
                                            label = { Text(dispU, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                // Non-Linear Cross-Size Copy Helper (e.g., 100g ₹17 -> 1kg shows "10× = ₹170", tap -₹10 -> ₹160!)
                                if (!isRefSlot && linearEquivP > 0L && !activeUnit.equals(refSlot.packUnit.ifBlank { item.unit }, ignoreCase = true)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            val refU = refSlot.packUnit.ifBlank { item.unit }
                                            val saveTxt = if (savingsP > 0L) " • ${C.saveAmt} ₹${SellerSlotEditorMath.formatPaiseCompact(savingsP)}" else ""
                                            Text(
                                                "#1 ($refU ₹${SellerSlotEditorMath.formatPaiseCompact(refSlot.directPaise)}) → $activeUnit = ₹${SellerSlotEditorMath.formatPaiseCompact(linearEquivP)}$saveTxt",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                listOf(0L to "₹${SellerSlotEditorMath.formatPaiseCompact(linearEquivP)}", -500L to "-₹5", -1000L to "-₹10", -2000L to "-₹20").forEach { (delta, lbl) ->
                                                    val targetP = (linearEquivP + delta).coerceAtLeast(100L)
                                                    AssistChip(
                                                        onClick = {
                                                            val newBps = SellerSlotEditorMath.priceToSlotBps(refSlot, activeUnit, targetP, item.unit)
                                                            priceInput = SellerSlotEditorMath.formatPaiseCompact(targetP)
                                                            pctInput = SellerSlotEditorMath.formatBpsInput(newBps)
                                                            updateSlot(selectedSlot.key) { it.copy(directPaise = targetP, signedBps = newBps) }
                                                        },
                                                        label = { Text(lbl, fontSize = 10.sp) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Bidirectional Selling ₹  <--->  ±% (vs Slot #1)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = priceInput,
                                        onValueChange = { raw ->
                                            val cl = cleanBlankDec(raw)
                                            priceInput = cl
                                            val newP = SellerSlotEditorMath.parseRsToPaise(cl)
                                            val newBps = if (!isRefSlot) SellerSlotEditorMath.priceToSlotBps(refSlot, activeUnit, newP, item.unit) else 0L
                                            if (!isRefSlot) pctInput = SellerSlotEditorMath.formatBpsInput(newBps)
                                            updateSlot(selectedSlot.key) { it.copy(directPaise = newP, signedBps = newBps) }
                                        },
                                        label = { Text("${C.sellingRs} / $activeUnit") },
                                        keyboardOptions = decKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(1.25f)
                                    )
                                    if (!isRefSlot && refSlot.directPaise > 0L) {
                                        OutlinedTextField(
                                            value = pctInput,
                                            onValueChange = { raw ->
                                                val cl = SellerSlotEditorMath.cleanSignedDecimal(raw)
                                                pctInput = cl
                                                val newBps = SellerSlotEditorMath.parsePctToBps(cl)
                                                val newP = SellerSlotEditorMath.bpsToSlotPricePaise(refSlot, activeUnit, newBps, item.unit)
                                                priceInput = if (newP > 0L) SellerSlotEditorMath.formatPaiseCompact(newP) else ""
                                                updateSlot(selectedSlot.key) { it.copy(directPaise = newP, signedBps = newBps) }
                                            },
                                            label = { Text("±% (#1)") },
                                            keyboardOptions = signedKb,
                                            singleLine = true,
                                            modifier = Modifier.weight(0.9f)
                                        )
                                    }
                                }

                                // Quick Selling ₹ Step Chips or Quick ±% Chips
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (!isRefSlot && refSlot.directPaise > 0L) {
                                        SellerSlotEditorMath.QUICK_PCT_CHIPS.forEach { bps ->
                                            AssistChip(
                                                onClick = {
                                                    val newP = SellerSlotEditorMath.bpsToSlotPricePaise(refSlot, activeUnit, bps, item.unit)
                                                    priceInput = SellerSlotEditorMath.formatPaiseCompact(newP)
                                                    pctInput = SellerSlotEditorMath.formatBpsInput(bps)
                                                    updateSlot(selectedSlot.key) { it.copy(directPaise = newP, signedBps = bps) }
                                                },
                                                label = { Text(UniversalConverterEngine.formatBpsAsPct(bps), fontSize = 10.sp) }
                                            )
                                        }
                                    } else {
                                        listOf(-10, -5, 5, 10, 20, 50).forEach { d ->
                                            AssistChip(
                                                onClick = {
                                                    val nxt = (selectedSlot.directPaise + d * 100L).coerceAtLeast(0L)
                                                    priceInput = if (nxt > 0L) SellerSlotEditorMath.formatPaiseCompact(nxt) else ""
                                                    updateSlot(selectedSlot.key) { it.copy(directPaise = nxt) }
                                                },
                                                label = { Text(if (d > 0) "+₹$d" else "-₹${-d}", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }

                                // Live Pack <-> Base Rate Bridge & ₹ <-> Qty Quick Check Strip
                                if (isWeightOrLiquid && effBaseRateP > 0L) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                Text(
                                                    "${C.quickCheck}: ₹${SellerSlotEditorMath.formatPaiseCompact(effBaseRateP)}/$canonicalBase",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    FilterChip(checkModeByRs, { checkModeByRs = true }, { Text(C.byRupees, fontSize = 9.sp) })
                                                    FilterChip(!checkModeByRs, { checkModeByRs = false }, { Text(C.byQty, fontSize = 9.sp) })
                                                }
                                            }
                                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (checkModeByRs) {
                                                    TamilNaduUnitEngine.coinPresetsFor(canonicalBase, item.categoryCode, item.unitStepMode).take(5).forEach { rs ->
                                                        val qM = UniversalConverterEngine.rupeesToQtyMilli(rs * 100L, effBaseRateP)
                                                        Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(8.dp)) {
                                                            Text(
                                                                "₹$rs → ${TamilNaduUnitEngine.formatQty(qM, canonicalBase)}",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    TamilNaduUnitEngine.presetsFor(canonicalBase, item.categoryCode, item.unitStepMode).take(6).forEach { (qLbl, qM) ->
                                                        val pP = UniversalConverterEngine.qtyMilliToRupeesPaise(qM, effBaseRateP)
                                                        Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(8.dp)) {
                                                            Text(
                                                                "$qLbl → ₹${SellerSlotEditorMath.formatPaiseCompact(pP)}",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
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

                        "STOCK" -> Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(if (outToday) "⛔ ${C.outToday}" else "✅ ${C.inStock}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Switch(checked = !outToday, onCheckedChange = { inStk -> outToday = !inStk })
                                }
                                OutlinedTextField(
                                    value = stockInput,
                                    onValueChange = { raw ->
                                        val cl = cleanBlankDec(raw)
                                        stockInput = cl
                                        val m = ((cl.toDoubleOrNull() ?: 0.0) * 1000.0).roundToLong().coerceAtLeast(0L)
                                        updateSlot(selectedSlot.key) { it.copy(stockMilli = m, isAvail = if (m > 0L) true else it.isAvail) }
                                    },
                                    label = { Text("${C.optionPrefix} ${EmojiVisualCodec.slotIndexOf(selectedSlot.key) + 1} ${C.stockQty} ($activeUnit)") },
                                    keyboardOptions = decKb,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf(1, 5, 10, 25, 50).forEach { q ->
                                        AssistChip(
                                            onClick = {
                                                stockInput = "$q"
                                                updateSlot(selectedSlot.key) { it.copy(stockMilli = q * 1000L, isAvail = true) }
                                            },
                                            label = { Text("$q $activeUnit", fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        "BULK" -> Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val baseRefP = refSlot.directPaise
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = b1MinStr,
                                        onValueChange = { b1MinStr = cleanBlankDec(it) },
                                        label = { Text("B1 Min (${refSlot.packUnit.ifBlank { item.unit }})") },
                                        keyboardOptions = decKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = b1PrStr,
                                        onValueChange = { raw ->
                                            val cl = cleanBlankDec(raw)
                                            b1PrStr = cl
                                            val bp = SellerSlotEditorMath.parseRsToPaise(cl)
                                            b1PctStr = if (baseRefP > 0L && bp > 0L) SellerSlotEditorMath.formatBpsInput(UniversalConverterEngine.priceToSignedBps(baseRefP, bp)) else ""
                                        },
                                        label = { Text("B1 ${C.sellingRs}") },
                                        keyboardOptions = decKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (baseRefP > 0L) {
                                        OutlinedTextField(
                                            value = b1PctStr,
                                            onValueChange = { raw ->
                                                val cl = SellerSlotEditorMath.cleanSignedDecimal(raw)
                                                b1PctStr = cl
                                                val bps = SellerSlotEditorMath.parsePctToBps(cl)
                                                val bp = UniversalConverterEngine.signedBpsToPricePaise(baseRefP, bps)
                                                b1PrStr = if (bp > 0L) SellerSlotEditorMath.formatPaiseCompact(bp) else ""
                                            },
                                            label = { Text("B1 %") },
                                            keyboardOptions = signedKb,
                                            singleLine = true,
                                            modifier = Modifier.weight(0.85f)
                                        )
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = s2MinStr,
                                        onValueChange = { s2MinStr = cleanBlankDec(it) },
                                        label = { Text("B2 Min (${refSlot.packUnit.ifBlank { item.unit }})") },
                                        keyboardOptions = decKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = s2PctStr,
                                        onValueChange = { s2PctStr = cleanBlankDec(it).substringBefore(".") },
                                        label = { Text("B2 -%") },
                                        keyboardOptions = decKb,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onOpenVariantMatrix != null) {
                    FilledTonalButton(
                        onClick = onOpenVariantMatrix,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = PanIndiaStrings.biText(
                                "Brands & Sizes ($variantCount) • Packs / Bales",
                                "பிராண்ட் & எடைகள் ($variantCount) • பாக்கெட் / மூட்டை"
                            ),
                            fontSize = 12.sp
                        )
                    }
                }

                // Bottom Action Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onDismiss) { Text(L.cancel) }
                    Button(
                        onClick = {
                            val tracked = slots.any { it.stockMilli > 0L } || initPt.hasTrackedTierStock
                            val liveTotMilli = slots.filter { it.isAvail }.sumOf { it.stockMilli.coerceAtLeast(0L) }
                            val encoded = EmojiVisualCodec.encodeV2(
                                variety = slots.firstOrNull { it.key == "A" }?.label.orEmpty(),
                                slots = slots,
                                s2MinKg = s2MinStr.toDoubleOrNull() ?: 0.0,
                                s2Pct = (s2PctStr.toIntOrNull() ?: 0).coerceIn(0, 100),
                                tracked = tracked
                            )
                            slots.forEach { s ->
                                if (s.label.isNotBlank()) LocalSlotLabelStore.rememberForCategory(ctx, item.categoryCode, s.label)
                            }
                            val primary = slots.firstOrNull { it.isAvail && it.directPaise > 0L }
                                ?: slots.firstOrNull { it.directPaise > 0L }
                                ?: slots.first()
                            val finalSellRs = primary.directPaise / 100.0
                            val preservedCostRs = item.costPricePaise / 100.0
                            val finalSt = when {
                                outToday || slots.none { it.isAvail } -> 0
                                tracked && liveTotMilli <= 0L -> 0
                                tracked && liveTotMilli <= 2000L -> 2
                                else -> 1
                            }
                            val b1MinD = b1MinStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            val b1PrD = b1PrStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            if (onSaveWithWaste != null) {
                                onSaveWithWaste(finalSellRs, preservedCostRs, primary.key, finalSt, liveTotMilli / 1000.0, b1MinD, b1PrD, encoded, emptyList())
                            } else {
                                onSave(finalSellRs, preservedCostRs, primary.key, finalSt, liveTotMilli / 1000.0, b1MinD, b1PrD, encoded)
                            }
                            onDismiss()
                        }
                    ) { Text("✅ ${L.save}") }
                }
            }
        }
    }
}

private fun cleanSellerPackDigits(raw: String): String =
    raw.filter { it in '0'..'9' }.take(5)

private fun buildSellerPackUnitSuggestions(
    baseUnit: String,
    activeUnit: String,
    typedRaw: String,
    baseChoices: List<String>
): List<String> {
    val isWeight = baseUnit == "kg"
    val isLiquid = baseUnit == "L"
    val defaults = when {
        isWeight -> listOf("kg", "5g", "10g", "20g", "25g", "50g", "75g", "100g", "150g", "200g", "250g", "500g", "1kg", "2kg", "5kg")
        isLiquid -> listOf("L", "25ml", "50ml", "100ml", "150ml", "200ml", "250ml", "500ml", "1L", "2L", "5L")
        else -> emptyList()
    }
    val seen = LinkedHashSet<String>()
    val q = typedRaw.trim()
    val n = q.toLongOrNull()
    if ((isWeight || isLiquid) && n != null && n > 0L) {
        val subU = if (isWeight) "g" else "ml"
        if (n <= 9999L) seen.add("$n$subU")
        if (n <= 50L) seen.add("$n$baseUnit")
    }
    if (activeUnit.isNotBlank()) seen.add(activeUnit)
    if (q.isNotEmpty()) {
        (baseChoices + defaults).filter { it.startsWith(q, ignoreCase = true) || it.contains(q, ignoreCase = true) }.forEach { seen.add(it) }
    }
    baseChoices.forEach { seen.add(it) }
    defaults.forEach { seen.add(it) }
    return seen.toList()
}
