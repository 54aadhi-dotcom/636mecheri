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
    onDraftChanged: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val isKg = item.unit == "kg"
    val initPt = remember(item.productId) { EmojiVisualCodec.decode(item.varietyTag) }
    var inGrams by remember(item.productId) { mutableStateOf(false) }
    fun toDisp(kgV: Double): String = if (kgV <= 0.0) "" else if (isKg && inGrams) "${(kgV * 1000.0).roundToLong()}" else PillSliderMath.formatCleanDecimal(kgV)
    fun toKg(s: String): Double { val v = s.toDoubleOrNull() ?: 0.0; return if (isKg && inGrams) v / 1000.0 else v }

    var pr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0) PillSliderMath.formatCleanDecimal(item.pricePaise / 100.0) else "0") }
    var co by remember(item.productId) { mutableStateOf(if (item.costPricePaise > 0) PillSliderMath.formatCleanDecimal(item.costPricePaise / 100.0) else "0") }
    var qt by remember(item.productId) { mutableStateOf(if (item.stockQtyMilli > 0) PillSliderMath.formatCleanDecimal(item.stockQtyMilli / 1000.0) else "") }
    var bMin by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0) PillSliderMath.formatCleanDecimal(item.bulkMinQtyMilli / 1000.0) else "") }
    var bPr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0) PillSliderMath.formatCleanDecimal(item.bulkPricePaise / 100.0) else "0") }
    var variety by remember(item.productId) { mutableStateOf(initPt.variety) }
    var aOn by remember(item.productId) { mutableStateOf(initPt.aAvail) }
    var bPct by remember(item.productId) { mutableStateOf(if (initPt.b.pct > 0) "${initPt.b.pct}" else "0") }
    var bOn by remember(item.productId) { mutableStateOf(initPt.b.isAvail) }
    var cPct by remember(item.productId) { mutableStateOf(if (initPt.c.pct > 0) "${initPt.c.pct}" else "0") }
    var cOn by remember(item.productId) { mutableStateOf(initPt.c.isAvail) }
    var dPct by remember(item.productId) { mutableStateOf(if (initPt.d.pct > 0) "${initPt.d.pct}" else "0") }
    var dOn by remember(item.productId) { mutableStateOf(initPt.d.isAvail) }
    var s2Min by remember(item.productId) { mutableStateOf(if (initPt.bulk2MinKg > 0.0) PillSliderMath.formatCleanDecimal(initPt.bulk2MinKg) else "") }
    var s2Pct by remember(item.productId) { mutableStateOf(if (initPt.bulk2Pct > 0) "${initPt.bulk2Pct}" else "0") }
    var st by remember(item.productId) { mutableStateOf(item.stockStatus) }
    var showSliders by remember { mutableStateOf(false) }

    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
    val prD = pr.toDoubleOrNull() ?: 0.0; val coD = co.toDoubleOrNull() ?: 0.0
    val bPrD = bPr.toDoubleOrNull() ?: 0.0; val uLbl = if (isKg && inGrams) "g" else item.unit
    fun zNum(v: String): String { val f = v.filter { it.isDigit() || it == '.' }; return if (f.isEmpty()) "0" else if (f.length > 1 && f[0] == '0' && f[1] != '.') f.trimStart('0').ifEmpty { "0" } else f }
    val bPi = (bPct.toIntOrNull() ?: 0).coerceIn(0, 100)
    val cPi = (cPct.toIntOrNull() ?: 0).coerceIn(0, 100)
    val dPi = (dPct.toIntOrNull() ?: 0).coerceIn(0, 100)
    val rB = prD * (1.0 - bPi / 100.0); val rC = prD * (1.0 - cPi / 100.0); val rD = prD * (1.0 - dPi / 100.0)

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.95f).imePadding().heightIn(max = 660.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${item.nameTa.ifBlank { item.nameEn }}", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton({ OfflineVoiceHelper.enabled = !OfflineVoiceHelper.enabled; if (OfflineVoiceHelper.enabled) OfflineVoiceHelper.speak(ctx, "${item.nameTa}, விலை மற்றும் இருப்பு அமைப்பு", "${item.nameEn} setup") }, Modifier.size(32.dp)) { Text(if (OfflineVoiceHelper.enabled) "🔊" else "🔇", fontSize = 15.sp) }
                    if (isKg) {
                        FilterChip(inGrams, {
                            val qK = toKg(qt); val m1K = toKg(bMin); val m2K = toKg(s2Min)
                            inGrams = !inGrams
                            qt = toDisp(qK); bMin = toDisp(m1K); s2Min = toDisp(m2K)
                        }, { Text(if (inGrams) "⚖️ g" else "⚖️ kg", fontSize = 11.sp) })
                        Spacer(Modifier.width(4.dp))
                    }
                    FilterChip(showSliders, { showSliders = !showSliders }, { Text("🎚️", fontSize = 12.sp) })
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmartSuggestTextField(pr, { pr = zNum(it) }, "🏷️₹ / ${item.unit}", suggestions = remember(coD) { AutoSuggestCatalog.sellPriceFromCostChips(coD) }, keyboardOptions = kb, forceShowControls = showSliders, sliderSlot = {
                        if (coD > 0.0) TenStopCapsuleSlider("📈%", (((prD - coD) / coD) * 100.0).coerceIn(0.0, 100.0), 0.0, 100.0, 5.0, 0.0, "%", { m -> pr = PillSliderMath.formatCleanDecimal(coD * (1.0 + m / 100.0)) })
                        else TenStopCapsuleSlider("🏷️₹", prD.coerceIn(0.0, maxOf(200.0, prD)), 0.0, maxOf(200.0, prD), 5.0, 0.0, "₹", { v -> pr = PillSliderMath.formatCleanDecimal(v) })
                    })
                    SmartSuggestTextField(co, { co = zNum(it) }, "🚜₹ / ${item.unit}", suggestions = remember(prD) { AutoSuggestCatalog.costFromSellChips(prD) }, keyboardOptions = kb, forceShowControls = showSliders)
                    SmartSuggestTextField(qt, { qt = it }, "📦⚖️ ($uLbl)", suggestions = remember(inGrams, isKg) { if (isKg && inGrams) listOf("0", "250", "500", "750", "1000", "2000", "5000").map { SuggestChip("${it}g", if (it == "0") "" else it) } else listOf("0", "0.5", "1", "2", "5", "10", "25").map { SuggestChip("$it ${item.unit}", if (it == "0") "" else it) } }, keyboardOptions = kb, forceShowControls = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(bMin, { bMin = it }, label = { Text("📦 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bPr, { bPr = zNum(it) }, label = { Text("📦 ₹/${item.unit}") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(s2Min, { s2Min = it }, label = { Text("🚚 Min ($uLbl)") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(s2Pct, { s2Pct = zNum(it) }, label = { Text("🚚 -%") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("🟢1 • 🟡2 • 🟠3 • 🟤4  (👍 = Live  |  ⛔ = Off)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple("🟢1", aOn to { aOn = !aOn; OfflineVoiceHelper.speak(ctx, "முதல் தரம் ${if (aOn) "உள்ளது" else "இல்லை"}", "Tier 1") }, "₹${PillSliderMath.formatCleanDecimal(prD)}"),
                            Triple("🟡2", bOn to { bOn = !bOn; OfflineVoiceHelper.speak(ctx, "இரண்டாம் தரம் ${if (bOn) "உள்ளது" else "இல்லை"}", "Tier 2") }, "-$bPi% ₹${PillSliderMath.formatCleanDecimal(rB)}"),
                            Triple("🟠3", cOn to { cOn = !cOn; OfflineVoiceHelper.speak(ctx, "மூன்றாம் தரம் ${if (cOn) "உள்ளது" else "இல்லை"}", "Tier 3") }, "-$cPi% ₹${PillSliderMath.formatCleanDecimal(rC)}"),
                            Triple("🟤4", dOn to { dOn = !dOn; OfflineVoiceHelper.speak(ctx, "நான்காம் தரம் ${if (dOn) "உள்ளது" else "இல்லை"}", "Tier 4") }, "-$dPi% ₹${PillSliderMath.formatCleanDecimal(rD)}")
                        ).forEach { (ico, stPair, sub) ->
                            val (on, toggle) = stPair
                            FilterChip(on, toggle, { Column(Modifier.padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("$ico${if (on) "👍" else "⛔"}", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1); Text(sub, fontSize = 9.sp, maxLines = 1) } }, modifier = Modifier.weight(1f))
                        }
                    }
                    if (coD > 0.0 && ((bOn && rB < coD) || (cOn && rC < coD) || (dOn && rD < coD))) {
                        Text("⚠️📉 < 🚜₹${PillSliderMath.formatCleanDecimal(coD)}", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(bPct, { bPct = zNum(it); if ((bPct.toIntOrNull() ?: 0) > 0) bOn = true }, label = { Text("🟡2 -%") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(cPct, { cPct = zNum(it); if ((cPct.toIntOrNull() ?: 0) > 0) cOn = true }, label = { Text("🟠3 -%") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(dPct, { dPct = zNum(it); if ((dPct.toIntOrNull() ?: 0) > 0) dOn = true }, label = { Text("🟤4 -%") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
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
                        val anyTier = aOn || bOn || cOn || dOn
                        val qKg = toKg(qt)
                        val finalSt = if (!anyTier) 0 else if (st == 0 && qKg > 0.0) 1 else st
                        val firstGr = when { aOn -> "A"; bOn -> "B"; cOn -> "C"; dOn -> "D"; else -> "A" }
                        val encoded = EmojiVisualCodec.encode(variety, aOn, EmojiVisualCodec.TierState(bPi, bOn), EmojiVisualCodec.TierState(cPi, cOn), EmojiVisualCodec.TierState(dPi, dOn), toKg(s2Min), (s2Pct.toIntOrNull() ?: 0).coerceIn(0, 100))
                        onSave(prD, coD, firstGr, finalSt, qKg, toKg(bMin), bPrD, encoded)
                        onDismiss()
                    }) { Text("✅ Save / சேமி") }
                }
            }
        }
    }
}
