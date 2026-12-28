package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.CatalogMetadataV3
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

data class PosTierBatchLine(
    val tierKey: String,
    val qtyMilli: Long,
    val overrideLineTotalPaise: Long?
)

private data class PosTierEval(
    val key: String,
    val grossMilli: Long,
    val computedMilli: Long,
    val finalMilli: Long,
    val effUnitP: Long,
    val estPaise: Long,
    val isCustomPrice: Boolean,
    val remStk: Long,
    val canPick: Boolean,
    val exceeds: Boolean
)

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
    initialTierQtys: Map<String, Long> = emptyMap(),
    onConfirmAllTiers: ((List<PosTierBatchLine>) -> Unit)? = null,
    onConfirmWithTier: ((qtyMilli: Long, overrideLineTotalPaise: Long?, tierKey: String) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val allKeys = listOf("A", "B", "C", "D")
    val isWeight = unitStepMode == CatalogMetadataV3.STEP_WEIGHT_GRAMS || unitStepMode == CatalogMetadataV3.STEP_FINE_GRAMS || unitStepMode == CatalogMetadataV3.STEP_LIQUID_ML || unit == "kg" || unit == "L"
    val isHalfPc = unitStepMode == CatalogMetadataV3.STEP_HALF_ALLOWED_PC
    val pt = remember(varietyTag, stockAMilli) { EmojiVisualCodec.decode(varietyTag, stockAMilli.coerceAtLeast(0L)) }
    val isTrackedStock = pt.hasTrackedTierStock || stockAMilli > 0L || stockStatus == 0

    val initMap = remember(varietyTag, initialTierQtys, initialQtyMilli, initialTierKey) {
        if (initialTierQtys.isNotEmpty()) initialTierQtys
        else if (initialQtyMilli > 0L) mapOf((initialTierKey ?: EmojiVisualCodec.firstAvailKey(pt)) to initialQtyMilli)
        else emptyMap()
    }
    var selKey by remember(varietyTag, initialTierKey) {
        mutableStateOf(
            initialTierKey?.takeIf { EmojiVisualCodec.isTierAvail(pt, it) }
                ?: initMap.keys.firstOrNull { (initMap[it] ?: 0L) > 0L && EmojiVisualCodec.isTierAvail(pt, it) }
                ?: EmojiVisualCodec.firstAvailKey(pt)
        )
    }

    // Per-tier draft state: switch between 1/2/3/4 freely and save all at once
    val rawByTier = remember(varietyTag, initMap) {
        mutableStateMapOf<String, String>().apply {
            allKeys.forEach { k ->
                val q = initMap[k] ?: 0L
                put(k, if (q <= 0L) "" else if (isWeight) "$q" else PillSliderMath.formatCleanDecimal(q / 1000.0))
            }
        }
    }
    val byRsByTier = remember(varietyTag, initMap) { mutableStateMapOf<String, Boolean>().apply { allKeys.forEach { put(it, false) } } }
    val inKgByTier = remember(varietyTag, initMap) { mutableStateMapOf<String, Boolean>().apply { allKeys.forEach { put(it, false) } } }
    val bonusByTier = remember(varietyTag, initMap) { mutableStateMapOf<String, Int>().apply { allKeys.forEach { put(it, 0) } } }
    val tareByTier = remember(varietyTag, initMap) { mutableStateMapOf<String, Long>().apply { allKeys.forEach { put(it, 0L) } } }

    var tareStr by remember { mutableStateOf("0") }
    var tareInKg by remember { mutableStateOf(false) }
    var editTare by remember { mutableStateOf(false) }

    fun syncTareEditorFrom(k: String) {
        val g = tareByTier[k] ?: 0L
        if (g >= 1000L && g % 1000L == 0L) { tareInKg = true; tareStr = "${g / 1000L}" }
        else { tareInKg = false; tareStr = "$g" }
    }

    fun applyTareStr(raw: String, kgMode: Boolean) {
        tareStr = raw; tareInKg = kgMode
        val tv = AccountingMath.safeParseDecimal(raw) ?: 0.0
        val g = if (kgMode) AccountingMath.safeQtyToMilli(tv) else AccountingMath.safeQtyToMilli(tv / 1000.0)
        tareByTier[selKey] = g
    }

    fun evalTier(k: String): PosTierEval {
        val raw = rawByTier[k] ?: ""
        val kByRs = byRsByTier[k] ?: false
        val kInKg = inKgByTier[k] ?: false
        val kBonus = bonusByTier[k] ?: 0
        val kTare = tareByTier[k] ?: 0L
        val tOnlyP = (unitPricePaise * (100L - EmojiVisualCodec.tierDiscPct(pt, k))) / 100L
        val reqRsP = if (kByRs) AccountingMath.safeRsToPaise(AccountingMath.safeParseDecimal(raw) ?: 0.0) else 0L
        val num = AccountingMath.safeParseDecimal(raw) ?: 0.0
        val grossM = if (num <= 0.0) 0L
        else if (kByRs) { if (tOnlyP > 0L && reqRsP > 0L) BuyerMultiTierCartStore.rupeesToTierMilliQty(reqRsP, unitPricePaise, pt, k, bulk1MinMilli, bulk1Paise).coerceAtLeast(10L) else 0L }
        else if (isWeight) { if (kInKg) AccountingMath.safeQtyToMilli(num) else AccountingMath.safeQtyToMilli(num / 1000.0) }
        else AccountingMath.safeQtyToMilli(num)
        val compM = if (isWeight && !kByRs) (grossM - kTare).coerceAtLeast(0L) else grossM.coerceAtLeast(0L)
        val finM = (compM * (100L + kBonus)) / 100L
        val (effU, _) = EmojiVisualCodec.unitPriceWithBulkPaise(unitPricePaise, pt, k, compM, bulk1MinMilli, bulk1Paise)
        val estP = if (kByRs && reqRsP > 0L) reqRsP else SellerOperationsEngine.computeLinePaise(compM, effU)
        val av = stockStatus > 0 && EmojiVisualCodec.isTierAvail(pt, k)
        val rawStk = if (!av) 0L else EmojiVisualCodec.tierStockMilli(pt, k, stockAMilli.coerceAtLeast(0L))
        val rem = (rawStk - (reservedByTier[k] ?: 0L)).coerceAtLeast(0L)
        val canPick = av && (!isTrackedStock || rem > 0L)
        val exceeds = isTrackedStock && finM > rem
        val isCust = effU != unitPricePaise || kBonus > 0 || kByRs
        return PosTierEval(k, grossM, compM, finM, effU, estP, isCust, rem, canPick, exceeds)
    }

    val evals = allKeys.associateWith { evalTier(it) }
    val curEval = evals[selKey]!!
    val rawInput = rawByTier[selKey] ?: ""
    val byRs = byRsByTier[selKey] ?: false
    val inputInKg = inKgByTier[selKey] ?: false
    val bonusQtyPct = bonusByTier[selKey] ?: 0
    val tareGrams = tareByTier[selKey] ?: 0L
    val tierOnlyPaise = (unitPricePaise * (100L - EmojiVisualCodec.tierDiscPct(pt, selKey))) / 100L
    LaunchedEffect(tierOnlyPaise, selKey) { if (tierOnlyPaise <= 0L && (byRsByTier[selKey] == true)) byRsByTier[selKey] = false }

    val activeLines = evals.values.filter { it.finalMilli > 0L }
    val combinedMilli = activeLines.sumOf { it.finalMilli }
    val combinedPaise = activeLines.sumOf { it.estPaise }
    val anyExceeds = evals.values.any { it.exceeds }
    val hadInitial = initMap.values.any { it > 0L }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    TierCanvasBadge(selKey, sizeDp = 22.dp)
                    Column {
                        Text(itemName, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (activeLines.size > 1) {
                            Text("All (${activeLines.size}): ${CatalogFilterEngine.formatQty(combinedMilli, unit)} • ${CatalogFilterEngine.formatRs(combinedPaise)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (isTrackedStock) Text("📦${CatalogFilterEngine.formatQty(curEval.remStk, unit)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (curEval.remStk <= 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (unitPricePaise <= 0L) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚠️ 🏷️₹0 — Set Selling Rate First", "⚠️ 🏷️₹0 — Set Selling Rate First"), color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (curEval.exceeds) Text("⛔ Exceeds Tier $selKey stock (Left: ${CatalogFilterEngine.formatQty(curEval.remStk, unit)})", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                else if (anyExceeds) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⛔ One of the selected qualities exceeds stock", "⛔ One of the selected qualities exceeds stock"), color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column {
                        Text(CatalogFilterEngine.formatQty(curEval.finalMilli, unit), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        if (isWeight && tareGrams > 0L) Text(if (byRs) "⚖️${CatalogFilterEngine.formatQty(curEval.finalMilli + tareGrams, unit)} (${CatalogFilterEngine.formatQty(curEval.finalMilli, unit)} ➕ 🥣${CatalogFilterEngine.formatQty(tareGrams, unit)})" else "⚖️${CatalogFilterEngine.formatQty(curEval.grossMilli, unit)} ➖ 🥣${CatalogFilterEngine.formatQty(tareGrams, unit)}", fontSize = 10.sp)
                    }
                    Text(CatalogFilterEngine.formatRs(curEval.estPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }

                // 4-Tile All-at-Once Quality Selector (mirrors Seller Edit)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val ev = evals[tu.key]!!
                        val dPct = EmojiVisualCodec.tierDiscPct(pt, tu.key)
                        val tPaise = (unitPricePaise * (100L - dPct)) / 100L
                        val isSel = selKey == tu.key
                        Surface(
                            color = when {
                                ev.exceeds -> MaterialTheme.colorScheme.errorContainer
                                isSel -> MaterialTheme.colorScheme.primaryContainer
                                ev.finalMilli > 0L -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = if (isSel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.weight(1f).alpha(if (ev.canPick || ev.finalMilli > 0L) 1f else 0.45f).clickable(enabled = ev.canPick || ev.finalMilli > 0L) {
                                selKey = tu.key
                                syncTareEditorFrom(tu.key)
                                OfflineVoiceHelper.speak(ctx, "${tu.taName}, ${CatalogFilterEngine.formatRs(tPaise)}", tu.enName)
                            }
                        ) {
                            Column(Modifier.padding(vertical = 5.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                TierCanvasBadge(tu.key, soldOut = !ev.canPick, sizeDp = 18.dp)
                                Text(
                                    if (ev.finalMilli > 0L) CatalogFilterEngine.formatQty(ev.finalMilli, unit) else CatalogFilterEngine.formatRs(tPaise),
                                    fontSize = 9.sp,
                                    fontWeight = if (ev.finalMilli > 0L) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (ev.exceeds) MaterialTheme.colorScheme.error else if (ev.finalMilli > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (isTrackedStock) Text(if (ev.remStk > 0L) CatalogFilterEngine.formatQty(ev.remStk, unit) else "0", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }

                if (isWeight && unitPricePaise > 0L) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(!byRs && !inputInKg, { byRsByTier[selKey] = false; inKgByTier[selKey] = false; rawByTier[selKey] = "" }, { Text("⚖️ g", fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(!byRs && inputInKg, { byRsByTier[selKey] = false; inKgByTier[selKey] = true; rawByTier[selKey] = "" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚖️ kg", "⚖️ kg"), fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(byRs, { if (tierOnlyPaise > 0L) { byRsByTier[selKey] = true; rawByTier[selKey] = "" } }, { Text("₹➡️⚖️", fontSize = 11.sp, maxLines = 1) }, enabled = tierOnlyPaise > 0L, modifier = Modifier.weight(1f))
                    }
                }
                if (isWeight && tareEnabled) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        AssistChip({ editTare = !editTare }, { Text(if (tareGrams > 0L) "🥣➖ ${CatalogFilterEngine.formatQty(tareGrams, unit)} ✎" else "🥣➖ 0g ✎", fontSize = 11.sp) })
                        if (tareGrams > 0L) TextButton({ applyTareStr("0", false); editTare = false }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("↺ 0g", fontSize = 11.sp) }
                    }
                    if (editTare) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(tareStr, { applyTareStr(it, tareInKg) }, label = { Text(if (tareInKg) "🥣 kg" else "🥣 g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            FilterChip(tareInKg, { applyTareStr(tareStr, !tareInKg) }, { Text(if (tareInKg) "kg" else "g", fontSize = 11.sp) })
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val presetGrams = (listOf(0) + tarePresetsGrams.filter { it > 0 } + listOf(50, 100, 500, 1000)).distinct().sorted()
                            presetGrams.forEach { gVal ->
                                val kgM = gVal >= 1000 && gVal % 1000 == 0
                                val v = if (kgM) "${gVal / 1000}" else "$gVal"
                                AssistChip({ applyTareStr(v, kgM) }, { Text(if (kgM) "${v}kg" else "${v}g", fontSize = 10.sp) })
                            }
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val chips = if (byRs) listOf("0" to "0", "10" to "₹10", "20" to "₹20", "30" to "₹30", "50" to "₹50", "100" to "₹100")
                    else if (isWeight) listOf("0" to "0", "100" to "100g", "250" to "250g", "500" to "500g", "1000" to "1kg", "2000" to "2kg")
                    else if (isHalfPc) listOf("0" to "0", "0.5" to "½", "1" to "1", "1.5" to "1½", "2" to "2", "5" to "5")
                    else listOf("0" to "0", "1" to "1", "2" to "2", "3" to "3", "5" to "5", "10" to "10")
                    chips.forEach { (v, l) -> AssistChip({ if (!byRs && isWeight) inKgByTier[selKey] = false; rawByTier[selKey] = if (v == "0") "" else v }, { Text(l, fontSize = 11.sp) }) }
                    listOf(25 to "🎁+25%", 50 to "🎁+50%").forEach { (b, l) -> FilterChip(bonusQtyPct == b, { bonusByTier[selKey] = if (bonusQtyPct == b) 0 else b }, { Text(l, fontSize = 10.sp) }) }
                }
                if (kooruEnabled && tierOnlyPaise > 0L) {
                    val kList = kooruPresetsRs.filter { it > 0 }.ifEmpty { listOf(10, 20, 50) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        kList.forEach { rs ->
                            AssistChip({ byRsByTier[selKey] = true; rawByTier[selKey] = "$rs" }, { Text("🧺 ₹$rs", fontSize = 11.sp, fontWeight = FontWeight.Bold) })
                        }
                    }
                }
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", ".", "⌫")).forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        r.forEach { k ->
                            FilledTonalButton({
                                val cur = rawByTier[selKey] ?: ""
                                when (k) {
                                    "C" -> rawByTier[selKey] = ""
                                    "⌫" -> rawByTier[selKey] = cur.dropLast(1)
                                    "." -> if ("." !in cur && (byRs || inputInKg || !isWeight)) rawByTier[selKey] = if (cur.isEmpty()) "0." else "$cur."
                                    else -> if (cur.length < 6) rawByTier[selKey] = cur + k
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
                if (onConfirmAllTiers != null) {
                    val batch = allKeys.map { k ->
                        val e = evals[k]!!
                        PosTierBatchLine(k, e.finalMilli, if (e.finalMilli > 0L && e.isCustomPrice) e.estPaise else null)
                    }
                    if (combinedMilli > 0L) OfflineVoiceHelper.speak(ctx, "$itemName, ${CatalogFilterEngine.formatQty(combinedMilli, unit)}, ${CatalogFilterEngine.formatRs(combinedPaise)}", itemName)
                    onConfirmAllTiers(batch)
                } else if (curEval.computedMilli > 0L) {
                    OfflineVoiceHelper.speak(ctx, "$itemName, ${CatalogFilterEngine.formatQty(curEval.finalMilli, unit)}, ${CatalogFilterEngine.formatRs(curEval.estPaise)}", itemName)
                    val ov = if (curEval.isCustomPrice) curEval.estPaise else null
                    if (onConfirmWithTier != null) onConfirmWithTier(curEval.finalMilli, ov, selKey) else onConfirm(curEval.finalMilli, ov)
                }
            }, enabled = !anyExceeds && (activeLines.isNotEmpty() || (onConfirmAllTiers != null && hadInitial))) {
                Text(
                    when {
                        activeLines.isEmpty() && hadInitial -> "🗑️ Clear"
                        activeLines.size > 1 -> "✅ ${L.save} (${activeLines.size})"
                        else -> "✅ ${L.save}"
                    }
                )
            }
        }
    )
}
