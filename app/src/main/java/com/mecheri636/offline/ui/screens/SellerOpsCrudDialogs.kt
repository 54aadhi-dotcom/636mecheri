package com.mecheri636.offline.ui.screens
import androidx.compose.foundation.*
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
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.ui.catalog.*
@Composable internal fun SellerOpsItemPickerDialog(title: String, items: List<CatalogDisplayItem>, scores: Map<Int, Int>, isTamil: Boolean, onPick: (CatalogDisplayItem) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) { Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(title, fontWeight = FontWeight.Bold); TextButton(onDismiss) { Text("✕") } }; UnifiedWheelSearchPicker(items, scores, isTamil, { onPick(it); onDismiss() }) } } }
}
@Composable internal fun EditExpenseDialog(e: SellerExpenseEntity, onSave: (String, Double, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var type by remember(e) { mutableStateOf(e.expenseType) }; var rs by remember(e) { mutableStateOf("${e.amountPaise / 100.0}") }; var note by remember(e) { mutableStateOf(e.note) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(onDismiss, title = { Text("Edit Expense") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("MANDI", "AUTO", "BAGS", "RENT").forEach { t -> FilterChip(type == t, { type = t }, { Text(t) }) } }; OutlinedTextField(rs, { rs = it }, label = { Text("Amount ₹") }, keyboardOptions = numKb, singleLine = true); OutlinedTextField(note, { note = it }, label = { Text("Note") }, singleLine = true); OutlinedButton({ onDelete(); onDismiss() }, Modifier.fillMaxWidth()) { Text("Delete Expense", color = MaterialTheme.colorScheme.error) } } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ rs.toDoubleOrNull()?.let { onSave(type, it, note) }; onDismiss() }) { Text("Save") } })
}
@Composable internal fun EditWasteDialog(w: SellerWasteEntity, prodName: String, onSave: (Double, Double, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var qty by remember(w) { mutableStateOf("${w.wastedQtyMilli / 1000.0}") }; var loss by remember(w) { mutableStateOf("${w.lossPaise / 100.0}") }; var rsn by remember(w) { mutableStateOf(w.reason) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(onDismiss, title = { Text("Edit Waste: $prodName") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(qty, { qty = it }, label = { Text("Qty") }, keyboardOptions = numKb, singleLine = true); OutlinedTextField(loss, { loss = it }, label = { Text("Loss ₹") }, keyboardOptions = numKb, singleLine = true); OutlinedTextField(rsn, { rsn = it }, label = { Text("Reason") }, singleLine = true); OutlinedButton({ onDelete(); onDismiss() }, Modifier.fillMaxWidth()) { Text("Delete Waste", color = MaterialTheme.colorScheme.error) } } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ onSave(qty.toDoubleOrNull() ?: 0.0, loss.toDoubleOrNull() ?: 0.0, rsn); onDismiss() }) { Text("Save") } })
}
@Composable internal fun EditStockInwardDialog(s: SellerStockLedgerEntity, prodName: String, onSave: (Double, Double, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var qty by remember(s) { mutableStateOf("${s.deltaMilli / 1000.0}") }; var cost by remember(s) { mutableStateOf("${s.unitCostPaise / 100.0}") }; var note by remember(s) { mutableStateOf(s.note) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(onDismiss, title = { Text("Edit Inward: $prodName") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(qty, { qty = it }, label = { Text("Qty") }, keyboardOptions = numKb, singleLine = true); OutlinedTextField(cost, { cost = it }, label = { Text("Cost ₹/unit") }, keyboardOptions = numKb, singleLine = true); OutlinedTextField(note, { note = it }, label = { Text("Note") }, singleLine = true); OutlinedButton({ onDelete(); onDismiss() }, Modifier.fillMaxWidth()) { Text("Delete Entry", color = MaterialTheme.colorScheme.error) } } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ onSave(qty.toDoubleOrNull() ?: 0.0, cost.toDoubleOrNull() ?: 0.0, note); onDismiss() }) { Text("Save") } })
}
@Composable internal fun EditUdhaarDialog(c: CustomerUdhaarEntity, onSave: (String, String, Double, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var alias by remember(c) { mutableStateOf(c.alias) }; var area by remember(c) { mutableStateOf(c.areaNote) }; var bal by remember(c) { mutableStateOf("${c.balancePaise / 100.0}") }; var risk by remember(c) { mutableStateOf(c.riskTag) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(onDismiss, title = { Text("Edit Udhaar: ${c.alias}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(alias, { alias = it }, label = { Text("Name") }, singleLine = true); OutlinedTextField(area, { area = it }, label = { Text("Area") }, singleLine = true); OutlinedTextField(bal, { bal = it }, label = { Text("Exact Balance ₹") }, keyboardOptions = numKb, singleLine = true); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("NORMAL", "WATCH", "HIGH_RISK").forEach { r -> FilterChip(risk == r, { risk = r }, { Text(r, fontSize = 11.sp) }) } }; OutlinedButton({ onDelete(); onDismiss() }, Modifier.fillMaxWidth()) { Text("Delete Customer", color = MaterialTheme.colorScheme.error) } } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ if (alias.isNotBlank()) onSave(alias, area, bal.toDoubleOrNull() ?: 0.0, risk); onDismiss() }) { Text("Save") } })
}
@Composable internal fun EditZReportDialog(z: CashZReportEntity, onSave: (Double, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var cnt by remember(z) { mutableStateOf("${z.countedCashPaise / 100.0}") }; var note by remember(z) { mutableStateOf(z.note) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(onDismiss, title = { Text("Edit Z-Report (${z.dayKey})") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(cnt, { cnt = it }, label = { Text("Counted Cash ₹") }, keyboardOptions = numKb, singleLine = true); OutlinedTextField(note, { note = it }, label = { Text("Note") }, singleLine = true); OutlinedButton({ onDelete(); onDismiss() }, Modifier.fillMaxWidth()) { Text("Delete Z-Report", color = MaterialTheme.colorScheme.error) } } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ onSave(cnt.toDoubleOrNull() ?: 0.0, note); onDismiss() }) { Text("Save") } })
}
@Composable internal fun EditOrderPaymentDialog(o: SellerOrderEntity, onSave: (String, Double, Double, String, String) -> Unit, onDismiss: () -> Unit) {
    var mode by remember(o) { mutableStateOf(o.paymentMode) }; var cashS by remember(o) { mutableStateOf("${o.cashPaise / 100.0}") }; var upiS by remember(o) { mutableStateOf("${o.upiPaise / 100.0}") }; var utr4 by remember(o) { mutableStateOf(o.utrLast4) }; var note by remember(o) { mutableStateOf(o.utrNote) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal); val totRs = "${o.totalPaise / 100.0}"
    AlertDialog(onDismiss, title = { Text("Edit Payment: ${o.receiptCode}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("CASH", "UPI", "SPLIT", "UDHAAR").forEach { m -> FilterChip(mode == m, { mode = m; if (m == "CASH") { cashS = totRs; upiS = "0" } else if (m == "UPI") { cashS = "0"; upiS = totRs } else if (m == "UDHAAR") { cashS = "0"; upiS = "0" } }, { Text(m) }) } }; Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedTextField(cashS, { cashS = it }, label = { Text("Cash ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)); OutlinedTextField(upiS, { upiS = it }, label = { Text("UPI ₹") }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f)) }; OutlinedTextField(utr4, { utr4 = it.take(8) }, label = { Text("UTR Last 4") }, singleLine = true); OutlinedTextField(note, { note = it }, label = { Text("Note") }, singleLine = true) } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, confirmButton = { Button({ onSave(mode, cashS.toDoubleOrNull() ?: 0.0, upiS.toDoubleOrNull() ?: 0.0, utr4, note); onDismiss() }) { Text("Save") } })
}
