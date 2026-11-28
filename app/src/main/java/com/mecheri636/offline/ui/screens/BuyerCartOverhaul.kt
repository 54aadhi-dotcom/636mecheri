package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong
@Composable internal fun BuyerCartInteractiveRow(
    ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, isHomeList: Boolean, isHeld: Boolean,
    onSetQty: (Int, Long, Long) -> Unit, onRemove: (Int) -> Unit, onToggleHold: (Int) -> Unit,
    onRequestSwap: () -> Unit, onRequestEdit: () -> Unit
) {
    val unavail = prod != null && !prod.isEnabledInShop
    val unit = prod?.unit ?: "kg"; val step = if (unit == "kg") 250L else 1000L
    val priceP = prod?.pricePaise ?: ci.pricePaiseSnapshot
    val (lineTot, isBulk) = BuyerRecipeAndTemplates.computeEffectiveLinePaise(ci, prod)
    val presets = remember(unit) { if (unit == "kg") TouchPresets.WEIGHT_KG else TouchPresets.QTY_UNIT }
    var scrubPrev by remember { mutableStateOf<String?>(null) }
    val ciIdx = presets.indexOfFirst { it.second >= ci.qtyMilli }.let { if (it < 0) presets.lastIndex else it }
    Surface(shape = RoundedCornerShape(10.dp), color = if (isHeld) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, if (isHeld) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().alpha(if (unavail || isHeld) 0.6f else 1f).safeEdgeSwipeActions(onSwipeLeft = { onRemove(ci.productId) }, onSwipeRight = { onToggleHold(ci.productId) })) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { onRequestEdit() }) {
                    Text(prod?.nameTa ?: prod?.nameEn ?: "#${ci.productId}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, lineHeight = 16.sp, overflow = TextOverflow.Ellipsis)
                    if (isHeld) Text("⏸ Held for next visit (excluded from QR)", fontSize = 10.sp, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                    else if (unavail) Text("Not in this shop / கடையில் இல்லை", fontSize = 10.sp, color = MaterialTheme.colorScheme.error)
                    else if (isBulk) Text("Bulk Rate Applied", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    else Text(if (isHomeList) "Tap to edit qty" else "${CatalogFilterEngine.formatRs(priceP)}/$unit • Tap to edit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (unavail || isHomeList || isHeld) "-" else CatalogFilterEngine.formatRs(lineTot), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.height(28.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.fillMaxHeight().width(28.dp).instantTapOrHoldRepeat { val nq = ci.qtyMilli - step; if (nq <= 0L) onRemove(ci.productId) else onSetQty(ci.productId, nq, priceP) }, contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
                            Box(Modifier.fillMaxHeight().touchHoldSlideScrub(presets, ciIdx, onRequestEdit, { scrubPrev = it }, { v -> onSetQty(ci.productId, v, priceP) }).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { Text(scrubPrev ?: CatalogFilterEngine.formatQty(ci.qtyMilli, unit), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                            Box(Modifier.fillMaxHeight().width(28.dp).instantTapOrHoldRepeat { onSetQty(ci.productId, ci.qtyMilli + step, priceP) }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onRequestSwap, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("⇄ Swap", fontSize = 11.sp) }
                OutlinedButton({ onToggleHold(ci.productId) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text(if (isHeld) "▶ Restore" else "⏸ Hold", fontSize = 11.sp) }
                OutlinedButton(onRequestEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("✎ Qty/₹", fontSize = 11.sp) }
                Spacer(Modifier.weight(1f))
                TextButton({ onRemove(ci.productId) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(28.dp)) { Text("✕", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
@Composable internal fun BuyerCartEditDialog(ci: BuyerCartItemEntity, prod: CatalogDisplayItem?, onSaveQty: (Long) -> Unit, onDismiss: () -> Unit) {
    val unit = prod?.unit ?: "kg"; val priceP = prod?.pricePaise ?: ci.pricePaiseSnapshot
    var useGrams by remember { mutableStateOf(unit == "kg" && ci.qtyMilli < 1000L) }
    var qtyStr by remember { mutableStateOf(if (unit == "kg" && ci.qtyMilli < 1000L) "${ci.qtyMilli}" else "${ci.qtyMilli / 1000.0}") }
    var rsStr by remember { mutableStateOf("") }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val computedFromRs = remember(rsStr, priceP) { val rs = rsStr.toDoubleOrNull() ?: 0.0; if (rs > 0.0 && priceP > 0L) ((rs * 100.0 / priceP) * 1000.0).roundToLong().coerceAtLeast(10L) else 0L }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(prod?.nameTa ?: prod?.nameEn ?: "#${ci.productId}", fontWeight = FontWeight.Bold, fontSize = 16.sp) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (unit == "kg") Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(useGrams, { useGrams = true; val v = qtyStr.toDoubleOrNull(); if (v != null && v < 50.0) qtyStr = "${(v * 1000).roundToLong()}" }, { Text("Grams (g)") })
                FilterChip(!useGrams, { useGrams = false; val v = qtyStr.toDoubleOrNull(); if (v != null && v >= 50.0) qtyStr = "${v / 1000.0}" }, { Text("Kilograms (kg)") })
            }
            OutlinedTextField(qtyStr, { qtyStr = it; rsStr = "" }, label = { Text(if (unit == "kg") (if (useGrams) "Weight (g)" else "Weight (kg)") else "Quantity ($unit)") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (priceP > 0L) {
                OutlinedTextField(rsStr, { rsStr = it }, label = { Text("OR Buy for ₹ Budget (Rate ${CatalogFilterEngine.formatRs(priceP)}/$unit)") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (computedFromRs > 0L) Text("₹$rsStr ≈ ${CatalogFilterEngine.formatQty(computedFromRs, unit)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = {
        Button({ val m = if (computedFromRs > 0L) computedFromRs else { val v = qtyStr.toDoubleOrNull() ?: 0.0; if (unit == "kg" && useGrams) v.roundToLong() else (v * 1000.0).roundToLong() }; if (m > 0L) onSaveQty(m); onDismiss() }) { Text("Apply") }
    })
}
@Composable internal fun BuyerCartPickerDialog(title: String, items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp); TextButton(onDismiss) { Text("✕") } }
                UnifiedWheelSearchPicker(items, scores, isTamil, { onPick(it); onDismiss() })
            }
        }
    }
}
@Composable internal fun TemplateRenameDialog(oldName: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(oldName) { mutableStateOf(oldName) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Rename Template") }, text = { OutlinedTextField(name, { name = it }, label = { Text("New Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ if (name.isNotBlank()) onRename(name); onDismiss() }) { Text("Rename") } })
}
