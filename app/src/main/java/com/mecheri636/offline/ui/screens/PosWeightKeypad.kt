package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

@Composable
fun PosWeightKeypadDialog(
    itemName: String, unit: String, unitStepMode: String, unitPricePaise: Long,
    initialQtyMilli: Long, onConfirm: (qtyMilli: Long, overrideLineTotalPaise: Long?) -> Unit,
    onDismiss: () -> Unit, tareEnabled: Boolean = true, tarePresetsGrams: List<Int> = listOf(150, 200),
    kooruEnabled: Boolean = false, kooruPresetsRs: List<Int> = emptyList(),
    varietyTag: String = "", stockAMilli: Long = -1L,
    bulk1MinMilli: Long = 0L, bulk1Paise: Long = 0L,
    initialTierKey: String? = null,
    reservedByTier: Map<String, Long> = emptyMap(),
    stockStatus: Int = 1,
    onConfirmWithTier: ((qtyMilli: Long, overrideLineTotalPaise: Long?, tierKey: String) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val isWeight = unitStepMode == CatalogMetadataV3.STEP_WEIGHT_GRAMS
    val isHalfPc = unitStepMode == CatalogMetadataV3.STEP_HALF_ALLOWED_PC
    val pt = remember(varietyTag, stockAMilli) { EmojiVisualCodec.decode(varietyTag, stockAMilli.coerceAtLeast(0L)) }
    var selKey by remember(varietyTag, initialTierKey) { mutableStateOf(initialTierKey?.takeIf { EmojiVisualCodec.isTierAvail(pt, it) } ?: EmojiVisualCodec.firstAvailKey(pt)) }
    var byRs by remember { mutableStateOf(false) }
    var inputInKg by remember { mutableStateOf(false) }
    var rawInput by remember { mutableStateOf(if (initialQtyMilli <= 0L) "" else if (isWeight) "$initialQtyMilli" else PillSliderMath.formatCleanDecimal(initialQtyMilli / 1000.0)) }
    var bonusQtyPct by remember { mutableStateOf(0) }
    var tareStr by remember { mutableStateOf("0") }
    var tareInKg by remember { mutableStateOf(false) }
    var editTare by remember { mutableStateOf(false) }
    val tareGrams = remember(tareStr, tareInKg) { val tv = tareStr.toDoubleOrNull() ?: 0.0; if (tareInKg) (tv * 1000.0).roundToLong().coerceAtLeast(0L) else tv.roundToLong().coerceAtLeast(0L) }
    val tierOnlyPaise = (unitPricePaise * (100L - EmojiVisualCodec.tierDiscPct(pt, selKey))) / 100L
    LaunchedEffect(tierOnlyPaise) { if (tierOnlyPaise <= 0L && byRs) byRs = false }
    val reqRsPaise = if (byRs) com.mecheri636.offline.domain.AccountingMath.safeRsToPaise(com.mecheri636.offline.domain.AccountingMath.safeParseDecimal(rawInput) ?: 0.0) else 0L
    val grossMilli: Long = remember(rawInput, inputInKg, byRs, isWeight, tierOnlyPaise, selKey, reqRsPaise) {
        val num = com.mecheri636.offline.domain.AccountingMath.safeParseDecimal(rawInput) ?: 0.0
        if (num <= 0.0) 0L
        else if (byRs) { if (tierOnlyPaise > 0L && reqRsPaise > 0L) BuyerMultiTierCartStore.rupeesToTierMilliQty(reqRsPaise, unitPricePaise, pt, selKey, bulk1MinMilli, bulk1Paise).coerceAtLeast(10L) else 0L }
        else if (isWeight) { if (inputInKg) com.mecheri636.offline.domain.AccountingMath.safeQtyToMilli(num) else com.mecheri636.offline.domain.AccountingMath.safeQtyToMilli(num / 1000.0) }
        else com.mecheri636.offline.domain.AccountingMath.safeQtyToMilli(num)
    }
    val computedMilli = if (isWeight && !byRs) (grossMilli - tareGrams).coerceAtLeast(0L) else grossMilli.coerceAtLeast(0L)
    val finalMilli = (computedMilli * (100L + bonusQtyPct)) / 100L
    val (effUnitP, activeBadge) = EmojiVisualCodec.unitPriceWithBulkPaise(unitPricePaise, pt, selKey, computedMilli, bulk1MinMilli, bulk1Paise)
    val estPaise = if (byRs && reqRsPaise > 0L) reqRsPaise else SellerOperationsEngine.computeLinePaise(computedMilli, effUnitP)
    val isTrackedStock = pt.hasTrackedTierStock || stockAMilli > 0L || stockStatus == 0
    val selTierTotalStk = if (stockStatus == 0 || !EmojiVisualCodec.isTierAvail(pt, selKey)) 0L else EmojiVisualCodec.tierStockMilli(pt, selKey, stockAMilli.coerceAtLeast(0L))
    val selTierRemStk = (selTierTotalStk - (reservedByTier[selKey] ?: 0L)).coerceAtLeast(0L)
    val exceedsTierStock = isTrackedStock && finalMilli > selTierRemStk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("$activeBadge $itemName", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                if (isTrackedStock) Text("📦${CatalogFilterEngine.formatQty(selTierRemStk, unit)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selTierRemStk <= 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (unitPricePaise <= 0L) Text("⚠️ 🏷️₹0 — Set Selling Rate First", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (exceedsTierStock) Text("⛔ Exceeds Tier $selKey stock (Left: ${CatalogFilterEngine.formatQty(selTierRemStk, unit)})", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column {
                        Text(CatalogFilterEngine.formatQty(finalMilli, unit), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        if (isWeight && tareGrams > 0L) Text(if (byRs) "⚖️${CatalogFilterEngine.formatQty(finalMilli + tareGrams, unit)} (${CatalogFilterEngine.formatQty(finalMilli, unit)} ➕ 🥣${CatalogFilterEngine.formatQty(tareGrams, unit)})" else "⚖️${CatalogFilterEngine.formatQty(grossMilli, unit)} ➖ 🥣${CatalogFilterEngine.formatQty(tareGrams, unit)}", fontSize = 10.sp)
                    }
                    Text(CatalogFilterEngine.formatRs(estPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                if (isWeight && unitPricePaise > 0L) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(!byRs && !inputInKg, { byRs = false; inputInKg = false; rawInput = "" }, { Text("⚖️ g", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(!byRs && inputInKg, { byRs = false; inputInKg = true; rawInput = "" }, { Text("⚖️ kg", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(byRs, { if (tierOnlyPaise > 0L) { byRs = true; rawInput = "" } }, { Text("₹➡️⚖️", fontSize = 11.sp, maxLines = 1) }, enabled = tierOnlyPaise > 0L, modifier = Modifier.weight(1f))
                    }
                }
                if (isWeight && tareEnabled) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        AssistChip({ editTare = !editTare }, { Text(if (tareGrams > 0L) "🥣➖ ${CatalogFilterEngine.formatQty(tareGrams, unit)} ✎" else "🥣➖ 0g ✎", fontSize = 11.sp) })
                        if (tareGrams > 0L) TextButton({ tareStr = "0"; editTare = false }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("↺ 0g", fontSize = 11.sp) }
                    }
                    if (editTare) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(tareStr, { tareStr = it }, label = { Text(if (tareInKg) "🥣 kg" else "🥣 g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            FilterChip(tareInKg, { tareInKg = !tareInKg }, { Text(if (tareInKg) "kg" else "g", fontSize = 11.sp) })
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val presetGrams = (listOf(0) + tarePresetsGrams.filter { it > 0 } + listOf(50, 100, 500, 1000)).distinct().sorted()
                            presetGrams.forEach { gVal ->
                                val kgM = gVal >= 1000 && gVal % 1000 == 0
                                val v = if (kgM) "${gVal / 1000}" else "$gVal"
                                AssistChip({ tareInKg = kgM; tareStr = v }, { Text(if (kgM) "${v}kg" else "${v}g", fontSize = 10.sp) })
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val av = EmojiVisualCodec.isTierAvail(pt, tu.key)
                        val dPct = EmojiVisualCodec.tierDiscPct(pt, tu.key)
                        val tPaise = (unitPricePaise * (100L - dPct)) / 100L
                        val rawTStk = EmojiVisualCodec.tierStockMilli(pt, tu.key, stockAMilli.coerceAtLeast(0L))
                        val tRem = (rawTStk - (reservedByTier[tu.key] ?: 0L)).coerceAtLeast(0L)
                        val canPick = av && (!isTrackedStock || tRem > 0L)
                        FilterChip(selKey == tu.key, { if (canPick) { selKey = tu.key; OfflineVoiceHelper.speak(ctx, "${tu.taName}, ${CatalogFilterEngine.formatRs(tPaise)}", tu.enName) } }, { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(if (canPick) tu.icon else "${tu.icon}⛔", fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1); Text(CatalogFilterEngine.formatRs(tPaise), fontSize = 9.sp, maxLines = 1); if (isTrackedStock) Text(if (tRem > 0L) CatalogFilterEngine.formatQty(tRem, unit) else "0", fontSize = 8.sp, maxLines = 1) } }, enabled = canPick, modifier = Modifier.weight(1f))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val chips = if (byRs) listOf("0" to "0", "10" to "₹10", "20" to "₹20", "30" to "₹30", "50" to "₹50", "100" to "₹100")
                    else if (isWeight) listOf("0" to "0", "100" to "100g", "250" to "250g", "500" to "500g", "1000" to "1kg", "2000" to "2kg")
                    else if (isHalfPc) listOf("0" to "0", "0.5" to "½", "1" to "1", "1.5" to "1½", "2" to "2", "5" to "5")
                    else listOf("0" to "0", "1" to "1", "2" to "2", "3" to "3", "5" to "5", "10" to "10")
                    chips.forEach { (v, l) -> AssistChip({ if (!byRs && isWeight) inputInKg = false; rawInput = if (v == "0") "" else v }, { Text(l, fontSize = 11.sp) }) }
                    listOf(25 to "🎁+25%", 50 to "🎁+50%").forEach { (b, l) -> FilterChip(bonusQtyPct == b, { bonusQtyPct = if (bonusQtyPct == b) 0 else b }, { Text(l, fontSize = 10.sp) }) }
                }
                if (kooruEnabled && tierOnlyPaise > 0L) {
                    val kList = kooruPresetsRs.filter { it > 0 }.ifEmpty { listOf(10, 20, 50) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        kList.forEach { rs ->
                            AssistChip({ byRs = true; rawInput = "$rs" }, { Text("🧺 ₹$rs", fontSize = 11.sp, fontWeight = FontWeight.Bold) })
                        }
                    }
                }
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", ".", "⌫")).forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        r.forEach { k ->
                            FilledTonalButton({
                                when (k) {
                                    "C" -> rawInput = ""
                                    "⌫" -> rawInput = rawInput.dropLast(1)
                                    "." -> if ("." !in rawInput && (byRs || inputInKg || !isWeight)) rawInput = if (rawInput.isEmpty()) "0." else "$rawInput."
                                    else -> if (rawInput.length < 6) rawInput += k
                                }
                            }, Modifier.weight(1f).height(42.dp), contentPadding = PaddingValues(0.dp)) { Text(k, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("✕") } },
        confirmButton = {
            Button({
                if (computedMilli > 0L) {
                    OfflineVoiceHelper.speak(ctx, "$itemName, ${CatalogFilterEngine.formatQty(finalMilli, unit)}, ${CatalogFilterEngine.formatRs(estPaise)}", itemName)
                    val isCustomPrice = effUnitP != unitPricePaise || bonusQtyPct > 0 || byRs
                    val ov = if (isCustomPrice) estPaise else null; if (onConfirmWithTier != null) onConfirmWithTier(finalMilli, ov, selKey) else onConfirm(finalMilli, ov)
                }
            }, enabled = computedMilli > 0L && !exceedsTierStock) { Text("✅") }
        }
    )
}
