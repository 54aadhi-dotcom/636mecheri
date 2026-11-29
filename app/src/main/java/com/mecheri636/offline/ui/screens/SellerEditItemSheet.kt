package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.CatalogDisplayItem
@Composable
fun SellerEditItemDialog(
    item: CatalogDisplayItem,
    onSave: (Double, Double, String, Int, Double, Double, Double, String) -> Unit,
    onDismiss: () -> Unit,
    initialDraft: String? = null,
    onDraftChanged: (String) -> Unit = {}
) {
    var pr by remember(item.productId) { mutableStateOf(if (item.pricePaise > 0) "${item.pricePaise / 100.0}" else "") }
    var co by remember(item.productId) { mutableStateOf(if (item.costPricePaise > 0) "${item.costPricePaise / 100.0}" else "") }
    var qt by remember(item.productId) { mutableStateOf(if (item.stockQtyMilli > 0) "${item.stockQtyMilli / 1000.0}" else "10") }
    var bMin by remember(item.productId) { mutableStateOf(if (item.bulkMinQtyMilli > 0) "${item.bulkMinQtyMilli / 1000.0}" else "") }
    var bPr by remember(item.productId) { mutableStateOf(if (item.bulkPricePaise > 0) "${item.bulkPricePaise / 100.0}" else "") }
    var vTag by remember(item.productId) { mutableStateOf(item.varietyTag) }
    var gr by remember(item.productId) { mutableStateOf(item.qualityGrade) }
    var st by remember(item.productId) { mutableStateOf(item.stockStatus) }
    var hyd by remember(item.productId) { mutableStateOf(false) }
    LaunchedEffect(initialDraft) {
        val d = if (!hyd) initialDraft?.split("|") else null
        if (d != null && d.size >= 8) { hyd = true; pr = d[0]; co = d[1]; qt = d[2]; bMin = d[3]; bPr = d[4]; vTag = d[5]; gr = d[6].ifBlank { gr }; st = d[7].toIntOrNull() ?: st }
    }
    LaunchedEffect(pr, co, qt, bMin, bPr, vTag, gr, st) {
        onDraftChanged(listOf(pr, co, qt, bMin, bPr, vTag.replace("|", ""), gr, "$st").joinToString("|"))
    }
    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.94f).imePadding().heightIn(max = 620.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("${item.nameEn} • ${item.nameTa}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(pr, { pr = it }, label = { Text("Selling ₹/${item.unit}") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(co, { co = it }, label = { Text("Cost ₹/${item.unit}") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(qt, { qt = it }, label = { Text("Stock (${item.unit})") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Bulk Offer / மொத்த விலை:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(bMin, { bMin = it }, label = { Text("Min ${item.unit}") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bPr, { bPr = it }, label = { Text("Bulk ₹") }, keyboardOptions = kb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(vTag, { vTag = it }, label = { Text("Variety (e.g. Naatu)") }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Grade / தரம்:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("A" to "A-Fresh", "B" to "B-Reg", "C" to "C-Offer").forEach { (g, l) -> FilterChip(gr == g, { gr = g }, { Text(l) }) } }
                    Text("Stock / இருப்பு:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(1 to "In", 2 to "Low", 0 to "Out").forEach { (k, l) -> FilterChip(st == k, { st = k }, { Text(l) }) } }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.End) {
                    TextButton(onDismiss) { Text("Cancel") }; Spacer(Modifier.width(8.dp))
                    Button({
                        onSave(pr.toDoubleOrNull() ?: 0.0, co.toDoubleOrNull() ?: 0.0, gr, st, qt.toDoubleOrNull() ?: 0.0, bMin.toDoubleOrNull() ?: 0.0, bPr.toDoubleOrNull() ?: 0.0, vTag)
                        onDismiss()
                    }) { Text("Save / சேமி") }
                }
            }
        }
    }
}
