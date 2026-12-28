package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.domain.AccountingMath
import com.mecheri636.offline.domain.StaffBataAndRadarEngine
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine
import kotlin.math.roundToLong

@Composable
fun OrderPaymentReconcileDialog(
    order: SellerOrderEntity, customers: List<CustomerUdhaarEntity>,
    onCheckDayZReported: (Long, (Boolean) -> Unit) -> Unit,
    onAddUdhaarCustomer: (String, String, (Long) -> Unit) -> Unit,
    onSave: (String, Double, Double, String, Long, String, String, String) -> Unit, onDismiss: () -> Unit
) {
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val lockedStaff = remember(order.orderId, order.utrNote) { StaffBataAndRadarEngine.extractStaffName(order.utrNote, "Owner") }
    var mode by remember(order.orderId) { mutableStateOf(order.paymentMode.ifBlank { "CASH" }) }
    var cashStr by remember(order.orderId) { mutableStateOf("%.2f".format(order.cashPaise / 100.0)) }
    var upiStr by remember(order.orderId) { mutableStateOf("%.2f".format(order.upiPaise / 100.0)) }
    var reason by remember(order.orderId) { mutableStateOf(if (order.varianceReason in setOf("SHORT_CASH", "FAKE_UPI", "DISCOUNT_GIVEN")) order.varianceReason else "NONE") }
    var custId by remember(order.orderId) { mutableStateOf(order.customerId) }
    var custAlias by remember(order.orderId) { mutableStateOf(customers.firstOrNull { it.customerId == order.customerId }?.alias ?: order.buyerAlias) }
    var utr4 by remember(order.orderId) { mutableStateOf(order.utrLast4) }
    var note by remember(order.orderId) { mutableStateOf(StaffBataAndRadarEngine.stripStaffTag(order.utrNote)) }
    var zReported by remember(order.orderId) { mutableStateOf(false) }; var showNewCust by remember { mutableStateOf(false) }
    var newAlias by remember { mutableStateOf("") }; var newArea by remember { mutableStateOf("") }
    LaunchedEffect(order.orderId) { onCheckDayZReported(order.createdAt) { zReported = it } }
    val cashP = ((cashStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val upiP = ((upiStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val calc = remember(order.totalPaise, mode, cashP, upiP, reason) { AccountingMath.computeSettlement(order.totalPaise, mode, cashP, upiP, reason) }
    val needsCust = mode == "UDHAAR" && custId <= 0L
    val showVarReasons = mode != "UDHAAR" && (calc.variancePaise > 0L || mode == "SPLIT" || mode == "UPI")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth(0.94f).imePadding().heightIn(max = 620.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("Edit Bill ${order.receiptCode} • ${CatalogFilterEngine.formatRs(order.totalPaise)}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Text("🔒 Billed by: $lockedStaff (Locked)", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (zReported) Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚠ IST day already Z-Reported! Re-check Cash Drawer after saving.", "⚠ IST day already Z-Reported! Re-check Cash Drawer after saving."), Modifier.padding(8.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE65100))
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "UPI", "SPLIT", "UDHAAR").forEach { m ->
                            FilterChip(mode == m, {
                                mode = m
                                if (m == "CASH") { cashStr = "%.2f".format(order.totalPaise / 100.0); upiStr = "0.00" }
                                else if (m == "UPI") { upiStr = "%.2f".format(order.totalPaise / 100.0); cashStr = "0.00" }
                                else if (m == "UDHAAR") { cashStr = "0.00"; upiStr = "0.00" }
                            }, { Text(m, fontSize = 12.sp) })
                        }
                    }
                    if (mode == "CASH" || mode == "SPLIT") OutlinedTextField(cashStr, { cashStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cash ₹", "Cash ₹")) }, keyboardOptions = decKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (mode == "UPI" || mode == "SPLIT") {
                        OutlinedTextField(upiStr, { upiStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("UPI ₹", "UPI ₹")) }, keyboardOptions = decKb, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(utr4, { utr4 = it.take(4) }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("UTR Last 4 Digits", "UTR Last 4 Digits")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    if (calc.isOverpaid) Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))) {
                        Text("⚠ Overpayment (+${CatalogFilterEngine.formatRs(-calc.variancePaise)}). Logged as OVERPAID.", Modifier.padding(8.dp), fontSize = 11.sp, color = Color(0xFFE65100), fontWeight = FontWeight.SemiBold)
                    }
                    if (showVarReasons) {
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Variance Reason", "வேறுபாடு காரணம்"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("NONE", "SHORT_CASH", "FAKE_UPI", "DISCOUNT_GIVEN").forEach { vr -> FilterChip(reason == vr, { reason = vr }, { Text(vr.replace("_", " "), fontSize = 11.sp) }) }
                        }
                    }
                    if (mode == "UDHAAR" || order.customerId > 0L) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Udhaar Customer", "கடன் வாடிக்கையாளர்"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            TextButton({ showNewCust = !showNewCust }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text(if (showNewCust) "Close" else "+ New") }
                        }
                        if (showNewCust) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(newAlias, { newAlias = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Name", "Name")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(newArea, { newArea = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Area", "Area")) }, singleLine = true, modifier = Modifier.weight(1f))
                            Button({ val a = newAlias.trim(); if (a.isNotBlank()) onAddUdhaarCustomer(a, newArea.trim()) { id -> custId = id; custAlias = a; showNewCust = false; newAlias = ""; newArea = "" } }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Add", "Add")) }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            customers.forEach { c -> FilterChip(custId == c.customerId, { custId = c.customerId; custAlias = c.alias }, { Text("${c.alias} (${CatalogFilterEngine.formatRs(c.balancePaise)})", fontSize = 11.sp) }) }
                        }
                        if (needsCust) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Select or add a customer before saving Udhaar.", "Select or add a customer before saving Udhaar."), fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedTextField(note, { note = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Note", "குறிப்பு")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Result: ${calc.paymentStatus} • ${calc.varianceReason} • Collected ${CatalogFilterEngine.formatRs(calc.collectedPaise)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                    TextButton(onDismiss) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) }; Spacer(Modifier.width(8.dp))
                    Button({
                        val lockedNote = StaffBataAndRadarEngine.preserveStaffTag(order.utrNote, note)
                        onSave(mode, cashP / 100.0, upiP / 100.0, reason, if (mode == "UDHAAR") custId else order.customerId, custAlias, utr4, lockedNote)
                        onDismiss()
                    }, enabled = !needsCust) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Save Bill", "Save Bill")) }
                }
            }
        }
    }
}
