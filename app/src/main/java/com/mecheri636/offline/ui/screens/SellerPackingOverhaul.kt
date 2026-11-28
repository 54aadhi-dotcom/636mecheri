package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.*
import com.mecheri636.offline.ui.catalog.*
import kotlin.math.roundToLong
@Composable internal fun SellerPackingEditLineDialog(
    line: CounterPackingLine, onSave: (Long, Long) -> Unit, onOutOfStock: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit
) {
    val isKg = line.unit == "kg"
    var useG by remember(line) { mutableStateOf(isKg) }
    var qStr by remember(line) { mutableStateOf(if (isKg) "${line.qtyMilli}" else "${line.qtyMilli / 1000.0}") }
    var pStr by remember(line) { mutableStateOf("${line.liveUnitPricePaise / 100.0}") }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val qM = remember(qStr, useG, isKg) { val v = qStr.toDoubleOrNull() ?: 0.0; (if (isKg && useG) v.roundToLong() else (v * 1000.0).roundToLong()).coerceAtLeast(0L) }
    val uP = remember(pStr) { ((pStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L) }
    val totP = remember(qM, uP) { SellerOperationsEngine.computeLinePaise(qM, uP) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("${line.nameTa} • ${line.nameEn}", fontWeight = FontWeight.Bold, fontSize = 15.sp) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isKg) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(useG, { useG = true; qStr = "$qM" }, { Text("Grams (g)") })
                FilterChip(!useG, { useG = false; qStr = "${qM / 1000.0}" }, { Text("kg") })
                AssistChip({ val nq = (qM + 40L).coerceAtLeast(0L); qStr = if (useG) "$nq" else "${nq / 1000.0}" }, { Text("+40g") })
            }
            OutlinedTextField(qStr, { qStr = it }, label = { Text(if (isKg) (if (useG) "Actual Weighed (g)" else "Actual Weighed (kg)") else "Quantity (${line.unit})") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pStr, { pStr = it }, label = { Text("Unit Rate ₹ / ${line.unit}") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Live Line Total: ${CatalogFilterEngine.formatRs(totP)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton({ onOutOfStock(); onDismiss() }, Modifier.weight(1f)) { Text("Out (0g)", fontSize = 11.sp) }
                OutlinedButton({ onDelete(); onDismiss() }, Modifier.weight(1f)) { Text("Delete", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
            }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ onSave(qM, uP); onDismiss() }) { Text("Save") } })
}
@Composable internal fun SellerPackingAddPickerDialog(items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(if (isTamil) "கூடுதல் பொருள் சேர்" else "Add Packing Item", fontWeight = FontWeight.Bold, fontSize = 15.sp); TextButton(onDismiss) { Text("✕") } }
                UnifiedWheelSearchPicker(items, scores, isTamil, { onPick(it); onDismiss() })
            }
        }
    }
}
