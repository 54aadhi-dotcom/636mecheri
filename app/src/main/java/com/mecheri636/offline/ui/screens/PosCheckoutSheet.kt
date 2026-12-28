package com.mecheri636.offline.ui.screens
import com.mecheri636.offline.domain.SellerOperationsEngine

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.data.db.CustomerUdhaarEntity
import com.mecheri636.offline.data.db.PosDraftEntity
import com.mecheri636.offline.qr.QrBitmapGenerator
import com.mecheri636.offline.ui.catalog.*
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun PosCheckoutDialog(
    billPaise: Long,
    customers: List<CustomerUdhaarEntity>,
    buildUpiQr: (Long, String) -> String?,
    onAddUdhaarCustomer: (String, String, (Long) -> Unit) -> Unit,
    onConfirmCheckout: (payMode: String, cashPaise: Long, upiPaise: Long, customerId: Long, utrLast4: String) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf("CASH") }
    var cashStr by remember(billPaise) { mutableStateOf("") }
    var splitCashStr by remember(billPaise) { mutableStateOf("") }
    var splitUpiStr by remember(billPaise) { mutableStateOf("") }
    var splitCashPct by remember(billPaise) { mutableIntStateOf(0) }
    var splitLocked by remember { mutableStateOf(true) }
    var utrLast4 by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf(customers.firstOrNull()?.customerId ?: 0L) }
    var quickCustName by remember { mutableStateOf("") }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    var coinSubPaise by remember(billPaise) { mutableStateOf(0L) }
    val cashRecPaise = ((cashStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val rawChangePaise = if (mode == "CASH") (cashRecPaise - billPaise).coerceAtLeast(0L) else 0L
    val changePaise = (rawChangePaise - coinSubPaise).coerceAtLeast(0L)
    val upiAmtPaise = when (mode) {
        "UPI" -> billPaise
        "SPLIT" -> ((splitUpiStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
        else -> 0L
    }
    val splitCashPaise = ((splitCashStr.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val canConfirm = when (mode) {
        "UDHAAR" -> selectedCustomerId > 0L
        "SPLIT" -> (splitCashPaise + upiAmtPaise) > 0L
        else -> billPaise > 0L
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Checkout", "Checkout"), fontWeight = FontWeight.Bold)
                Text(CatalogFilterEngine.formatRs(billPaise), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "UPI", "UDHAAR", "SPLIT").forEach { m -> FilterChip(mode == m, { mode = m }, { Text(m) }) }
                }
                if (mode == "CASH") {
                    val billRs = (billPaise / 100.0)
                    val cashChips = remember(billPaise) { listOf(billRs, 50.0, 100.0, 200.0, 500.0).filter { it >= billRs }.distinct().take(4).map { SuggestChip("₹${PillSliderMath.formatCleanDecimal(it)}", PillSliderMath.formatCleanDecimal(it)) } }
                    SmartSuggestTextField(cashStr, { cashStr = it }, "Cash Received ₹", suggestions = cashChips, keyboardOptions = numKb)
                    Text("Give Change: ${CatalogFilterEngine.formatRs(changePaise)}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (rawChangePaise > 0L) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0L to "Coins", 200L to "+₹2 Item", 500L to "+₹5 Item", 1000L to "+₹10 Item").filter { it.first == 0L || it.first <= rawChangePaise }.forEach { (cp, lbl) -> FilterChip(coinSubPaise == cp, { coinSubPaise = cp }, { Text(lbl, fontSize = 11.sp) }) } }
                } else if (mode == "SPLIT") {
                    LinkedCashUpiSlider(billPaise, splitCashPct, splitLocked, { splitLocked = it }) { pct, cP, uP ->
                        splitCashPct = pct
                        splitCashStr = PillSliderMath.formatCleanDecimal(cP / 100.0)
                        splitUpiStr = PillSliderMath.formatCleanDecimal(uP / 100.0)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(splitCashStr, { splitCashStr = it; if (splitLocked) splitLocked = false }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cash ₹", "Cash ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(splitUpiStr, { splitUpiStr = it; if (splitLocked) splitLocked = false }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("UPI ₹", "UPI ₹")) }, keyboardOptions = numKb, singleLine = true, modifier = Modifier.weight(1f))
                    }
                } else if (mode == "UDHAAR") {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Select Udhaar Customer (Required):", "Select Udhaar Customer (Required):"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        customers.take(15).forEach { c -> FilterChip(selectedCustomerId == c.customerId, { selectedCustomerId = c.customerId }, { Text("${c.alias} (${CatalogFilterEngine.formatRs(c.balancePaise)})") }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(quickCustName, { quickCustName = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("New Name", "New Name")) }, singleLine = true, modifier = Modifier.weight(1f))
                        Button({ if (quickCustName.isNotBlank()) { onAddUdhaarCustomer(quickCustName.trim(), "") { newId -> selectedCustomerId = newId }; quickCustName = "" } }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+ Add", "+ Add")) }
                    }
                }
                if (mode == "UPI" || mode == "SPLIT") {
                    val upiUri = if (upiAmtPaise > 0L) buildUpiQr(upiAmtPaise, "636mecheri") else null
                    upiUri?.let { uri ->
                        com.mecheri636.offline.qr.AsyncQrImageBox(uri, "UPI QR", 150.dp, 400, 6.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    if (upiAmtPaise > 50_000L) OutlinedTextField(utrLast4, { if (it.length <= 4) utrLast4 = it.filter { ch -> ch.isLetterOrDigit() } }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("UPI > ₹500: Last 4 UTR", "UPI > ₹500: Last 4 UTR")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Cancel", "Cancel")) } },
        confirmButton = {
            Button({
                when (mode) {
                    "UPI" -> onConfirmCheckout("UPI", 0L, billPaise, 0L, utrLast4)
                    "UDHAAR" -> onConfirmCheckout("UDHAAR", 0L, 0L, selectedCustomerId, "")
                    "SPLIT" -> onConfirmCheckout("SPLIT", splitCashPaise, upiAmtPaise, 0L, utrLast4)
                    else -> onConfirmCheckout("CASH", (billPaise + coinSubPaise).coerceAtLeast(billPaise), 0L, 0L, if (coinSubPaise > 0L) "CoinSub+Rs${coinSubPaise / 100}" else "")
                }
            }, enabled = canConfirm) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Confirm", "Confirm")) }
        }
    )
}

@Composable
fun GiantBuyerBillFlipDialog(
    shopName: String,
    rows: List<PosDraftEntity>,
    nameLookup: (PosDraftEntity) -> String,
    totalPaise: Long,
    upiQrText: String?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(shopName, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(CatalogFilterEngine.formatRs(totalPaise), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(rows, key = { it.id }) { r ->
                        val lineP = r.overrideLineTotalPaise ?: SellerOperationsEngine.computeLinePaise(r.qtyMilli, r.unitPricePaise)
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween) {
                            Text(nameLookup(r), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(CatalogFilterEngine.formatRs(lineP), fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(thickness = 0.5.dp)
                    }
                }
                upiQrText?.let { uri ->
                    com.mecheri636.offline.qr.AsyncQrImageBox(uri, "Pay UPI", 160.dp, 420, 6.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Close", "மூடு")) } }
    )
}
