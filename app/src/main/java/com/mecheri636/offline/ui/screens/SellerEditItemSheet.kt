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

private fun zNum(v: String): String {
    var dot = false
    val f = buildString {
        for (ch in v) {
            if (ch.isDigit()) append(ch)
            else if (ch == '.' && !dot) { dot = true; append(ch) }
        }
    }
    return if (f.isEmpty()) "0" else if (f.length > 1 && f[0] == '0' && f[1] != '.') f.trimStart('0').ifEmpty { "0" } else f
}

@Composable
fun SellerEditItemDialog(
    item: CatalogDisplayItem,
    onSave: (Double, Double, String, Int, Double, Double, Double, String) -> Unit,
    onDismiss: () -> Unit,
    initialDraft: String? = null,
    onDraftChanged: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val isKg = item.unit == "kg"
    val initPt = remember(item.productId) { EmojiVisualCodec.decode(item.varietyTag, item.stockQtyMilli) }
    var inGrams by remember(item.productId) { mutableStateOf(false) }
    fun toDisp(kgV: Double): String = if (kgV <= 0.0) "0" else if (isKg && inGrams) "${(kgV * 1000.0).roundToLong()}" else PillSliderMath.formatCleanDecimal(kgV)
    fun toKg(s: String): Double { val v = s.toDoubleOrNull() ?: 0.0; return (if (isKg && inGrams) v / 1000.0 else v).coerceAtLeast(0.0) }
    fun toMilli(s: String): Long = (toKg(s) * 1000.0).roundToLong().coerceAtLeast(0L)

    var pr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0) PillSliderMath.formatCleanDecimal(item.pricePaise / 100.0) else "0") }
    var co by remember(item.productId) { mutableStateOf(if (item.costPricePaise > 0) PillSliderMath.formatCleanDecimal(item.costPricePaise / 100.0) else "0") }
    var bMin by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0) PillSliderMath.formatCleanDecimal(item.bulkMinQtyMilli / 1000.0) else "0") }
    var bPr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0) PillSliderMath.formatCleanDecimal(item.bulkPricePaise / 100.0) else "0") }
    var variety by remember(item.productId) { mutableStateOf(initPt.variety) }
    var aOn by remember(item.productId) { mutableStateOf(initPt.aAvail) }
    var bOn by remember(item.productId) { mutableStateOf(initPt.b.isAvail) }
    var cOn by remember(item.productId) { mutableStateOf(initPt.c.isAvail) }
    var dOn by remember(item.productId) { mutableStateOf(initPt.d.isAvail) }
    var bPct by remember(item.productId) { mutableStateOf("${initPt.b.pct}") }
    var cPct by remember(item.productId) { mutableStateOf("${initPt.c.pct}") }
    var dPct by remember(item.productId) { mutableStateOf("${initPt.d.pct}") }
    var stkA by remember(item.productId) { mutableLongStateOf(if (initPt.hasTrackedTierStock) initPt.aStockMilli else item.stockQtyMilli.coerceAtLeast(0L)) }
    var stkB by remember(item.productId) { mutableLongStateOf(initPt.b.stockMilli) }
    var stkC by remember(item.productId) { mutableLongStateOf(initPt.c.stockMilli) }
    var stkD by remember(item.productId) { mutableLongStateOf(initPt.d.stockMilli) }
    var s2Min by remember(item.productId) { mutableStateOf(if (initPt.bulk2MinKg > 0.0) PillSliderMath.formatCleanDecimal(initPt.bulk2MinKg) else "0") }
    var s2Pct by remember(item.productId) { mutableStateOf("${initPt.bulk2Pct}") }
    var st by remember(item.productId) { mutableIntStateOf(item.stockStatus) }
    var showSliders by remember { mutableStateOf(false) }
    var showBagSplit by remember { mutableStateOf(false) }
    var bagStr by remember { mutableStateOf("0") }
    var activePanel by remember { mutableStateOf<Pair<String, String>?>(null) }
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
    val bPrD = bPr.toDoubleOrNull() ?: 0.0; val uLbl = if (isKg && inGrams) "g" else item.unit
    val bPi = (bPct.toIntOrNull() ?: 0).coerceIn(0, 100)
    val cPi = (cPct.toIntOrNull() ?: 0).coerceIn(0, 100)
    val dPi = (dPct.toIntOrNull() ?: 0).coerceIn(0, 100)
    val rB = prD * (1.0 - bPi / 100.0); val rC = prD * (1.0 - cPi / 100.0); val rD = prD * (1.0 - dPi / 100.0)
    val totalMilli = (stkA + stkB + stkC + stkD).coerceAtLeast(0L)
    val bagMilli = toMilli(bagStr)
    val bagLeftMilli = (bagMilli - totalMilli).coerceAtLeast(0L)

    fun stockOf(k: String): Long = when (k) { "A" -> stkA; "B" -> stkB; "C" -> stkC; else -> stkD }
    fun setStockOf(k: String, v: Long) {
        val c = v.coerceAtLeast(0L)
        when (k) {
            "A" -> { stkA = c; aOn = c > 0L }
            "B" -> { stkB = c; bOn = c > 0L }
            "C" -> { stkC = c; cOn = c > 0L }
            else -> { stkD = c; dOn = c > 0L }
        }
    }
    fun isLive(k: String): Boolean = when (k) { "A" -> aOn; "B" -> bOn; "C" -> cOn; else -> dOn }
    fun setLive(k: String, v: Boolean) { when (k) { "A" -> aOn = v; "B" -> bOn = v; "C" -> cOn = v; else -> dOn = v } }
    fun discOf(k: String): Int = when (k) { "B" -> bPi; "C" -> cPi; "D" -> dPi; else -> 0 }
    fun rateOf(k: String): Double = when (k) { "B" -> rB; "C" -> rC; "D" -> rD; else -> prD }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.96f).imePadding().heightIn(max = 680.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(item.nameTa.ifBlank { item.nameEn }, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton({ OfflineVoiceHelper.enabled = !OfflineVoiceHelper.enabled; if (OfflineVoiceHelper.enabled) OfflineVoiceHelper.speak(ctx, "${item.nameTa}, விலை மற்றும் 4 தரம் இருப்பு", "${item.nameEn} setup") }, Modifier.size(32.dp)) { Text(if (OfflineVoiceHelper.enabled) "🔊" else "🔇", fontSize = 15.sp) }
                    if (isKg) {
                        FilterChip(inGrams, {
                            val m1K = toKg(bMin); val m2K = toKg(s2Min); val bK = toKg(bagStr)
                            inGrams = !inGrams
                            bMin = toDisp(m1K); s2Min = toDisp(m2K); bagStr = toDisp(bK)
                        }, { Text(if (inGrams) "⚖️ g" else "⚖️ kg", fontSize = 11.sp) })
                        Spacer(Modifier.width(4.dp))
                    }
                    FilterChip(showSliders, { showSliders = !showSliders }, { Text("🎚️", fontSize = 12.sp) })
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmartSuggestTextField(pr, { pr = zNum(it) }, "🏷️₹ / ${item.unit}", modifier = Modifier.weight(1f), suggestions = remember(coD) { AutoSuggestCatalog.sellPriceFromCostChips(coD) }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                            if (coD > 0.0) TenStopCapsuleSlider("📈%", (((prD - coD) / coD) * 100.0).coerceIn(0.0, 100.0), 0.0, 100.0, 5.0, 0.0, "%", { m -> pr = PillSliderMath.formatCleanDecimal(coD * (1.0 + m / 100.0)) })
                            else TenStopCapsuleSlider("🏷️₹", prD.coerceIn(0.0, maxOf(200.0, prD)), 0.0, maxOf(200.0, prD), 5.0, 0.0, "₹", { v -> pr = PillSliderMath.formatCleanDecimal(v) })
                        })
                        SmartSuggestTextField(co, { co = zNum(it) }, "🚜₹ / ${item.unit}", modifier = Modifier.weight(1f), suggestions = remember(prD) { AutoSuggestCatalog.costFromSellChips(prD) }, keyboardOptions = kb, forceShowControls = showSliders)
                    }
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("📦 Total: ${CatalogFilterEngine.formatQty(totalMilli, item.unit)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                FilterChip(showBagSplit, { showBagSplit = !showBagSplit }, { Text("🚚 Bag Split", fontSize = 11.sp) })
                            }
                            if (showBagSplit) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(bagStr, { bagStr = zNum(it) }, label = { Text("Arrived Sack ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                                    Text("Left: ${CatalogFilterEngine.formatQty(bagLeftMilli, item.unit)}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("10", "20", "25", "50", "100").forEach { sz ->
                                        AssistChip({ bagStr = if (isKg && inGrams) "${sz.toLong() * 1000L}" else sz }, { Text("$sz${item.unit}", fontSize = 10.sp) })
                                    }
                                    if (bagLeftMilli > 0L) EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                                        FilledTonalButton({ setStockOf(tu.key, stockOf(tu.key) + bagLeftMilli); OfflineVoiceHelper.speak(ctx, "${tu.taName} ${CatalogFilterEngine.formatQty(stockOf(tu.key), item.unit)}", tu.enName) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("+Rest→${tu.icon}", fontSize = 10.sp) }
                                    }
                                }
                            }
                        }
                    }

                    EmojiVisualCodec.ALL_TIERS.forEach { tu ->
                        val k = tu.key; val curM = stockOf(k); val on = isLive(k) && (totalMilli == 0L || curM > 0L)
                        val curMode = if (activePanel?.first == k) activePanel?.second else null
                        val stepM = if (isKg) 500L else 1000L
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    FilterChip(on, { val nxt = !isLive(k); setLive(k, nxt); OfflineVoiceHelper.speak(ctx, "${tu.taName}${if (nxt) "உள்ளது" else "இல்லை"}", tu.enName) }, { Text("${tu.icon}${if (on) "👍" else "⛔"}", fontWeight = FontWeight.Bold, fontSize = 11.sp) })
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${CatalogFilterEngine.formatQty(curM, item.unit)}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = if (curM > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                        Text("${if (discOf(k) > 0) "-${discOf(k)}% • " else ""}₹${PillSliderMath.formatCleanDecimal(rateOf(k))}/${item.unit}", fontSize = 10.sp)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FilledTonalButton({ activePanel = if (curMode == "SUB") null else (k to "SUB") }, Modifier.weight(1f).height(32.dp), contentPadding = PaddingValues(0.dp)) { Text("−", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                                    FilledTonalButton({ activePanel = if (curMode == "ADD") null else (k to "ADD") }, Modifier.weight(1f).height(32.dp), contentPadding = PaddingValues(0.dp)) { Text("+", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                                    OutlinedButton({ activePanel = if (curMode == "MOVE") null else (k to "MOVE") }, Modifier.weight(1.3f).height(32.dp), contentPadding = PaddingValues(2.dp), enabled = curM > 0L) { Text("⇄ Move", fontSize = 11.sp) }
                                    OutlinedButton({ activePanel = if (curMode == "EDIT") null else (k to "EDIT") }, Modifier.weight(1.2f).height(32.dp), contentPadding = PaddingValues(2.dp)) { Text("✎ Edit", fontSize = 11.sp) }
                                }
                                if (curMode == "SUB" || curMode == "ADD") {
                                    val isSub = curMode == "SUB"
                                    val maxV = if (isSub) (curM / 1000.0).coerceAtLeast(0.5) else maxOf(50.0, bagLeftMilli / 1000.0)
                                    var deltaKg by remember(k, curMode, curM) { mutableStateOf(if (isSub) minOf(stepM / 1000.0, curM / 1000.0) else (if (bagLeftMilli > 0L) bagLeftMilli / 1000.0 else stepM / 1000.0)) }
                                    TenStopCapsuleSlider(if (isSub) "− Remove ${tu.icon}" else "+ Add ${tu.icon}", deltaKg, 0.0, maxV, if (isKg) 0.25 else 1.0, 0.0, " ${item.unit}", { v -> deltaKg = v })
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val qList = if (isSub) listOf(0.25, 0.5, 1.0, 2.0, curM / 1000.0) else listOf(0.5, 1.0, 2.0, 5.0, 10.0, 25.0, 50.0)
                                        qList.distinct().filter { it > 0.0 }.forEach { qv -> AssistChip({ deltaKg = qv.coerceAtMost(maxV) }, { Text(PillSliderMath.formatCleanDecimal(qv) + item.unit, fontSize = 10.sp) }) }
                                    }
                                    Button({
                                        val dM = (deltaKg * 1000.0).roundToLong().coerceAtLeast(0L)
                                        if (dM > 0L) { setStockOf(k, if (isSub) curM - dM else curM + dM); OfflineVoiceHelper.speak(ctx, "${tu.taName}${CatalogFilterEngine.formatQty(stockOf(k), item.unit)}", tu.enName) }
                                        activePanel = null
                                    }, Modifier.fillMaxWidth()) { Text(if (isSub) "✅ Subtract ${PillSliderMath.formatCleanDecimal(deltaKg)}${item.unit}" else "✅ Add ${PillSliderMath.formatCleanDecimal(deltaKg)}${item.unit}") }
                                } else if (curMode == "MOVE") {
                                    var targetK by remember(k) { mutableStateOf(EmojiVisualCodec.ALL_TIERS.first { it.key != k }.key) }
                                    val maxMove = (curM / 1000.0).coerceAtLeast(0.25)
                                    var moveKg by remember(k, curM) { mutableStateOf(minOf(1.0, curM / 1000.0)) }
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        EmojiVisualCodec.ALL_TIERS.filter { it.key != k }.forEach { t2 -> FilterChip(targetK == t2.key, { targetK = t2.key }, { Text("→ ${t2.icon}", fontSize = 11.sp) }) }
                                        FilterChip(targetK == "WASTE", { targetK = "WASTE" }, { Text("→ 🥀 Waste", fontSize = 11.sp) })
                                    }
                                    TenStopCapsuleSlider("⇄ Move", moveKg, 0.0, maxMove, if (isKg) 0.25 else 1.0, 0.0, " ${item.unit}", { v -> moveKg = v })
                                    val mvM = (moveKg * 1000.0).roundToLong().coerceIn(0L, curM)
                                    val tgtLbl = if (targetK == "WASTE") "🥀 Waste" else EmojiVisualCodec.uiFor(targetK).icon
                                    Text("${tu.icon}: ${CatalogFilterEngine.formatQty(curM, item.unit)} →${CatalogFilterEngine.formatQty(curM - mvM, item.unit)}  |  $tgtLbl: +${CatalogFilterEngine.formatQty(mvM, item.unit)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Button({
                                        if (mvM > 0L) {
                                            setStockOf(k, curM - mvM)
                                            if (targetK != "WASTE") setStockOf(targetK, stockOf(targetK) + mvM)
                                            OfflineVoiceHelper.speak(ctx, "${CatalogFilterEngine.formatQty(mvM, item.unit)} மாற்றப்பட்டது", "Moved")
                                        }
                                        activePanel = null
                                    }, Modifier.fillMaxWidth(), enabled = mvM > 0L) { Text("✅ Move ${CatalogFilterEngine.formatQty(mvM, item.unit)}") }
                                } else if (curMode == "EDIT") {
                                    var exactStr by remember(k, curM, inGrams) { mutableStateOf(toDisp(curM / 1000.0)) }
                                    TenStopCapsuleSlider("${tu.icon} Stock", curM / 1000.0, 0.0, maxOf(50.0, curM / 1000.0), if (isKg) 0.5 else 1.0, 0.0, " ${item.unit}", { v -> setStockOf(k, (v * 1000.0).roundToLong()); exactStr = toDisp(v) })
                                    OutlinedTextField(exactStr, { exactStr = zNum(it); setStockOf(k, toMilli(exactStr)) }, label = { Text("${tu.icon} Exact Stock ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    if (k != "A") {
                                        val dCur = discOf(k).toDouble()
                                        TenStopCapsuleSlider("${tu.icon} Discount", dCur, 0.0, 100.0, 5.0, 0.0, "%", { v -> val s = "${v.toInt()}"; when (k) { "B" -> bPct = s; "C" -> cPct = s; else -> dPct = s } })
                                        val pStr = when (k) { "B" -> bPct; "C" -> cPct; else -> dPct }
                                        OutlinedTextField(pStr, { val cl = zNum(it).substringBefore("."); when (k) { "B" -> bPct = cl; "C" -> cPct = cl; else -> dPct = cl } }, label = { Text("${tu.icon} -% Discount") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }

                    if (coD > 0.0 && ((bOn && rB < coD) || (cOn && rC < coD) || (dOn && rD < coD))) {
                        Text("⚠️📉 < 🚜₹${PillSliderMath.formatCleanDecimal(coD)}", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(bMin, { bMin = zNum(it) }, label = { Text("📦 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bPr, { bPr = zNum(it) }, label = { Text("📦 ₹/${item.unit}") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(s2Min, { s2Min = zNum(it) }, label = { Text("🚚 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(s2Pct, { s2Pct = zNum(it) }, label = { Text("🚚 -%") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(variety, { variety = it }, label = { Text("🌱 Variety") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "🔋 In", 2 to "🪫 Low", 0 to "⛔ Out").forEach { (k, l) -> FilterChip(st == k, { st = k }, { Text(l) }) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton(onDismiss) { Text("✕") }; Spacer(Modifier.width(8.dp))
                    Button({
                        val tracked = totalMilli > 0L || initPt.hasTrackedTierStock
                        val anyLive = (aOn && (!tracked || stkA > 0L)) || (bOn && (!tracked || stkB > 0L)) || (cOn && (!tracked || stkC > 0L)) || (dOn && (!tracked || stkD > 0L))
                        val finalSt = if (!anyLive) 0 else if (st == 0 && totalMilli > 0L) 1 else st
                        val firstGr = when { aOn && (!tracked || stkA > 0L) -> "A"; bOn && (!tracked || stkB > 0L) -> "B"; cOn && (!tracked || stkC > 0L) -> "C"; dOn && (!tracked || stkD > 0L) -> "D"; else -> "A" }
                        val encoded = EmojiVisualCodec.encodeWithStock(variety, aOn, stkA, EmojiVisualCodec.TierState(bPi, bOn, stkB), EmojiVisualCodec.TierState(cPi, cOn, stkC), EmojiVisualCodec.TierState(dPi, dOn, stkD), toKg(s2Min), (s2Pct.toIntOrNull() ?: 0).coerceIn(0, 100), tracked)
                        onSave(prD, coD, firstGr, finalSt, totalMilli / 1000.0, toKg(bMin), bPrD, encoded)
                        onDismiss()
                    }) { Text("✅ Save / சேமி") }
                }
            }
        }
    }
}
