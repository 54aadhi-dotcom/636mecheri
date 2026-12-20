package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong

@Composable
fun SellerEditItemDialog(
    item: CatalogDisplayItem,
    onSave: (Double, Double, String, Int, Double, Double, Double, String) -> Unit,
    onDismiss: () -> Unit,
    initialDraft: String? = null,
    onDraftChanged: (String) -> Unit = {},
    onSaveWithWaste: ((Double, Double, String, Int, Double, Double, Double, String, List<Pair<String, Long>>) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val L = PanIndiaStrings.current()
    val isKg = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFractionalUnit(item.unit); val subU = com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.subUnitLabel(item.unit)
    val isBrandPack = com.mecheri636.offline.ui.catalog.SmartHybridIconEngine.usesBrandPackMode(item.categoryCode)
    val initPt = remember(item.productId) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
    var inGrams by remember(item.productId) { mutableStateOf(false) }
    fun toDisp(kgV: Double): String = if (kgV <= 0.0) "" else if (isKg && inGrams) "${(kgV * 1000.0).roundToLong()}" else PillSliderMath.formatCleanDecimal(kgV)
    fun toKg(s: String): Double { val v = s.toDoubleOrNull() ?: 0.0; return (if (isKg && inGrams) v / 1000.0 else v).coerceAtLeast(0.0) }
    fun toMilli(s: String): Long = (toKg(s) * 1000.0).roundToLong().coerceAtLeast(0L)

    var pr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0) PillSliderMath.formatCleanDecimal(item.pricePaise / 100.0) else "") }
    var co by remember(item.productId) { mutableStateOf(if (item.costPricePaise > 0) PillSliderMath.formatCleanDecimal(item.costPricePaise / 100.0) else "") }
    var bMin by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0) PillSliderMath.formatCleanDecimal(item.bulkMinQtyMilli / 1000.0) else "") }
    var bPr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0) PillSliderMath.formatCleanDecimal(item.bulkPricePaise / 100.0) else "") }
    var variety by remember(item.productId) { mutableStateOf(initPt.variety) }
    var aOn by remember(item.productId) { mutableStateOf(initPt.aAvail) }
    var bOn by remember(item.productId) { mutableStateOf(initPt.b.isAvail) }
    var cOn by remember(item.productId) { mutableStateOf(initPt.c.isAvail) }
    var dOn by remember(item.productId) { mutableStateOf(initPt.d.isAvail) }
    var bPct by remember(item.productId) { mutableStateOf(if (initPt.b.pct > 0) "${initPt.b.pct}" else "") }
    var cPct by remember(item.productId) { mutableStateOf(if (initPt.c.pct > 0) "${initPt.c.pct}" else "") }
    var dPct by remember(item.productId) { mutableStateOf(if (initPt.d.pct > 0) "${initPt.d.pct}" else "") }
    var stkA by remember(item.productId) { mutableLongStateOf(if (initPt.hasTrackedTierStock) initPt.aStockMilli else item.stockQtyMilli.coerceAtLeast(0L)) }
    var stkB by remember(item.productId) { mutableLongStateOf(initPt.b.stockMilli) }
    var stkC by remember(item.productId) { mutableLongStateOf(initPt.c.stockMilli) }
    var stkD by remember(item.productId) { mutableLongStateOf(initPt.d.stockMilli) }
    var s2Min by remember(item.productId) { mutableStateOf(if (initPt.bulk2MinKg > 0.0) PillSliderMath.formatCleanDecimal(initPt.bulk2MinKg) else "") }
    var s2Pct by remember(item.productId) { mutableStateOf(if (initPt.bulk2Pct > 0) "${initPt.bulk2Pct}" else "") }
    var st by remember(item.productId) { mutableIntStateOf(item.stockStatus) }
    var userPickedOut by remember(item.productId) { mutableStateOf(false) }
    var pendingWaste by remember(item.productId) { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var bagStr by remember { mutableStateOf("") }
    var openMod by remember(item.productId) { mutableStateOf<String?>(null) }
    var hyd by remember(item.productId) { mutableStateOf(false) }

    LaunchedEffect(initialDraft) {
        val d = if (!hyd) initialDraft?.split("~") else null
        if (d != null && d.size >= 10) {
            hyd = true; pr = d[0]; co = d[1]; bMin = d[2]; bPr = d[3]; variety = d[4]
            stkA = d[5].toLongOrNull() ?: stkA; stkB = d[6].toLongOrNull() ?: stkB
            stkC = d[7].toLongOrNull() ?: stkC; stkD = d[8].toLongOrNull() ?: stkD; st = d[9].toIntOrNull() ?: st
        }
    }
    LaunchedEffect(pr, co, bMin, bPr, variety, stkA, stkB, stkC, stkD, st) {
        onDraftChanged(listOf(pr, co, bMin, bPr, variety.replace("~", ""), "$stkA", "$stkB", "$stkC", "$stkD", "$st").joinToString("~"))
    }

    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
    val prD = pr.toDoubleOrNull() ?: 0.0; val coD = co.toDoubleOrNull() ?: 0.0
    val bPrD = bPr.toDoubleOrNull() ?: 0.0; val uLbl = if (isKg && inGrams) subU else item.unit
    val totalMilli = (stkA + stkB + stkC + stkD).coerceAtLeast(0L)
    val liveTotalMilli = ((if (aOn) stkA else 0L) + (if (bOn) stkB else 0L) + (if (cOn) stkC else 0L) + (if (dOn) stkD else 0L)).coerceAtLeast(0L)
    val bagLeftMilli = (toMilli(bagStr) - totalMilli).coerceAtLeast(0L)

    fun stockOf(k: String): Long = when (k) { "A" -> stkA; "B" -> stkB; "C" -> stkC; else -> stkD }
    fun setStockOf(k: String, v: Long) {
        val c = v.coerceAtLeast(0L)
        when (k) { "A" -> { stkA = c; aOn = c > 0L }; "B" -> { stkB = c; bOn = c > 0L }; "C" -> { stkC = c; cOn = c > 0L }; else -> { stkD = c; dOn = c > 0L } }
    }
    fun isLive(k: String): Boolean = when (k) { "A" -> aOn; "B" -> bOn; "C" -> cOn; else -> dOn }
    fun setLive(k: String, v: Boolean) { when (k) { "A" -> aOn = v; "B" -> bOn = v; "C" -> cOn = v; else -> dOn = v } }
    fun discStrOf(k: String): String = when (k) { "B" -> bPct; "C" -> cPct; "D" -> dPct; else -> "" }
    fun setDiscStrOf(k: String, s: String) { when (k) { "B" -> bPct = s; "C" -> cPct = s; "D" -> dPct = s } }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.95f).imePadding().heightIn(max = 660.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(PanIndiaProduceNames.displayName(item.productId, item.nameEn, item.nameTa), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                        val sum = buildString {
                            if (prD > 0.0) append("₹${PillSliderMath.formatCleanDecimal(prD)}/${item.unit}")
                            if (liveTotalMilli > 0L) { if (isNotEmpty()) append(" • "); append(CatalogFilterEngine.formatQty(liveTotalMilli, item.unit)) }
                            val wTot = pendingWaste.sumOf { it.second }
                            if (wTot > 0L) { if (isNotEmpty()) append(" • "); append("🥀${CatalogFilterEngine.formatQty(wTot, item.unit)}") }
                        }
                        if (sum.isNotEmpty()) Text(sum, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    IconButton({ OfflineVoiceHelper.enabled = !OfflineVoiceHelper.enabled }, Modifier.size(30.dp)) { Text(if (OfflineVoiceHelper.enabled) "🔊" else "🔇", fontSize = 14.sp) }
                    if (isKg) FilterChip(inGrams, {
                        val m1K = toKg(bMin); val m2K = toKg(s2Min); val bK = toKg(bagStr); inGrams = !inGrams
                        bMin = toDisp(m1K); s2Min = toDisp(m2K); bagStr = toDisp(bK)
                    }, { Text(if (inGrams) subU else item.unit, fontSize = 11.sp) })
                }

                // Icon-First Row 1: 4 Tier Pills (Pop-on-Touch)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val curM = stockOf(tu.key); val live = isLive(tu.key) && (totalMilli == 0L || curM > 0L)
                        val sel = openMod == tu.key
                        Surface(
                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.weight(1f).clickable { openMod = if (sel) null else tu.key }
                        ) {
                            Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                TierCanvasBadge(tu.key, soldOut = !live, sizeDp = 22.dp)
                                if (isBrandPack) Text(when (tu.key) { "A" -> "Std"; "B" -> "P2"; "C" -> "P3"; else -> "Offer" }, fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                Text(if (curM > 0L) CatalogFilterEngine.formatQty(curM, item.unit) else "—", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }

                // Icon-First Row 2: 4 Collapsed Module Icons
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("RATE" to (if (prD > 0.0) "🏷️₹${PillSliderMath.formatCleanDecimal(prD)}" else "🏷️ ₹"), "BAG" to (if (isBrandPack) "📦 Stock" else "🚚 Bag"), "BULK" to "📦 Bulk", "INFO" to (if (isBrandPack) "🏷️ Brand" else "🌱 Info")).forEach { (id, lbl) ->
                        FilterChip(openMod == id, { openMod = if (openMod == id) null else id }, { Text(lbl, fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
                    }
                }

                // Pop-on-Touch Active Panel (1 module at a time)
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (openMod) {
                        "A", "B", "C", "D" -> {
                            val k = openMod!!
                            SellerTierPopPanel(
                                tierKey = k, unit = item.unit, isKg = isKg, inGrams = inGrams,
                                curMilli = stockOf(k), isLive = isLive(k) && (totalMilli == 0L || stockOf(k) > 0L),
                                discPctStr = discStrOf(k), baseRateD = prD, costRateD = coD, bagLeftMilli = bagLeftMilli,
                                onSwitchTier = { openMod = it },
                                onToggleLive = { setLive(k, !isLive(k)) },
                                onSetStock = { setStockOf(k, it) },
                                onMoveTo = { tgt, mv -> setStockOf(k, stockOf(k) - mv); if (tgt == "WASTE") pendingWaste = pendingWaste + (k to mv) else setStockOf(tgt, stockOf(tgt) + mv) },
                                onDiscChange = { setDiscStrOf(k, it) },
                                onClose = { openMod = null }
                            )
                        }
                        "RATE" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmartSuggestTextField(pr, { pr = cleanBlankDec(it) }, "🏷️ Sell ₹/${item.unit}", modifier = Modifier.weight(1f), suggestions = remember(coD) { AutoSuggestCatalog.sellPriceFromCostChips(coD) }, keyboardOptions = kb, forceShowControls = true, sliderSlot = {
                                        if (coD > 0.0) TenStopCapsuleSlider("📈%", (((prD - coD) / coD) * 100.0).coerceIn(0.0, 100.0), 0.0, 100.0, 5.0, 0.0, "%", { m -> pr = PillSliderMath.formatCleanDecimal(coD * (1.0 + m / 100.0)) })
                                        else TenStopCapsuleSlider("🏷️₹", prD.coerceIn(0.0, maxOf(200.0, prD)), 0.0, maxOf(200.0, prD), 5.0, 0.0, "₹", { v -> pr = if (v <= 0.0) "" else PillSliderMath.formatCleanDecimal(v) })
                                    })
                                    SmartSuggestTextField(co, { co = cleanBlankDec(it) }, "🚜 Cost ₹/${item.unit}", modifier = Modifier.weight(1f), suggestions = remember(prD) { AutoSuggestCatalog.costFromSellChips(prD) }, keyboardOptions = kb, forceShowControls = true)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton({ val n = (prD - 5.0).coerceAtLeast(0.0); pr = if (n <= 0.0) "" else PillSliderMath.formatCleanDecimal(n) }, Modifier.weight(1f)) { Text("↓ -₹5") }
                                    FilledTonalButton({ pr = PillSliderMath.formatCleanDecimal(prD + 5.0) }, Modifier.weight(1f)) { Text("↑ +₹5") }
                                }
                            }
                        }
                        "BAG" -> Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(bagStr, { bagStr = cleanBlankDec(it) }, label = { Text(if (isBrandPack) "Arrived Stock ($uLbl)" else "Arrived Sack ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                                    if (bagLeftMilli > 0L) Text("Left: ${CatalogFilterEngine.formatQty(bagLeftMilli, item.unit)}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("10", "20", "25", "50", "100").forEach { sz -> AssistChip({ bagStr = if (isKg && inGrams) "${sz.toLong() * 1000L}" else sz }, { Text("$sz${item.unit}", fontSize = 10.sp) }) }
                                }
                                if (bagLeftMilli > 0L) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                                        FilledTonalButton({ setStockOf(tu.key, stockOf(tu.key) + bagLeftMilli) }, contentPadding = PaddingValues(4.dp), modifier = Modifier.weight(1f).height(34.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) { Text("+", fontSize = 11.sp); TierCanvasBadge(tu.key, sizeDp = 16.dp) }
                                        }
                                    }
                                }
                            }
                        }
                        "BULK" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(bMin, { bMin = cleanBlankDec(it) }, label = { Text("B1 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(bPr, { bPr = cleanBlankDec(it) }, label = { Text("B1 ₹/${item.unit}") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(s2Min, { s2Min = cleanBlankDec(it) }, label = { Text("B2 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(s2Pct, { s2Pct = cleanBlankDec(it).substringBefore(".") }, label = { Text("B2 -%") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        "INFO" -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(variety, { variety = it }, label = { Text("🌱 Variety") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(1 to "In", 2 to "Low", 0 to "Out").forEach { (k, l) -> FilterChip(st == k, { st = k; userPickedOut = (k == 0) }, { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { StockBatteryCanvas(k, 16.dp); Text(l, fontSize = 11.sp) } }) }
                                }
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onDismiss) { Text("✕") }
                    Button({
                        val bPi = (bPct.toIntOrNull() ?: 0).coerceIn(0, 100)
                        val cPi = (cPct.toIntOrNull() ?: 0).coerceIn(0, 100)
                        val dPi = (dPct.toIntOrNull() ?: 0).coerceIn(0, 100)
                        val tracked = totalMilli > 0L || initPt.hasTrackedTierStock || pendingWaste.isNotEmpty()
                        val anyLive = (aOn && (!tracked || stkA > 0L)) || (bOn && (!tracked || stkB > 0L)) || (cOn && (!tracked || stkC > 0L)) || (dOn && (!tracked || stkD > 0L))
                        val finalSt = when {
                            !anyLive || userPickedOut -> 0
                            tracked && liveTotalMilli <= 0L -> 0
                            tracked && liveTotalMilli <= 2000L -> 2
                            else -> 1
                        }
                        val firstGr = when { aOn && (!tracked || stkA > 0L) -> "A"; bOn && (!tracked || stkB > 0L) -> "B"; cOn && (!tracked || stkC > 0L) -> "C"; dOn && (!tracked || stkD > 0L) -> "D"; else -> "A" }
                        val encoded = EmojiVisualCodec.encodeWithStock(variety, aOn, stkA, EmojiVisualCodec.TierState(bPi, bOn, stkB), EmojiVisualCodec.TierState(cPi, cOn, stkC), EmojiVisualCodec.TierState(dPi, dOn, stkD), toKg(s2Min), (s2Pct.toIntOrNull() ?: 0).coerceIn(0, 100), tracked)
                        if (onSaveWithWaste != null) onSaveWithWaste(prD, coD, firstGr, finalSt, liveTotalMilli / 1000.0, toKg(bMin), bPrD, encoded, pendingWaste)
                        else onSave(prD, coD, firstGr, finalSt, liveTotalMilli / 1000.0, toKg(bMin), bPrD, encoded)
                        onDismiss()
                    }) { Text("✅ ${L.save}") }
                }
            }
        }
    }
}
