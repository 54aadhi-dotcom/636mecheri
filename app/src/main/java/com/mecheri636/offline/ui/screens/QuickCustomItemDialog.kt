package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.catalog.PanIndiaStrings

@Composable
fun QuickCustomItemDialog(
    onSave: (nameEn: String, nameTa: String, unit: String, priceRs: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var nameEn by remember { mutableStateOf("") }
    var nameTa by remember { mutableStateOf("") }
    var priceStr by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("pk") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                PanIndiaStrings.biText("Add Custom Item", "புதிய பொருள் சேர்"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(PanIndiaStrings.biText("Item Name (English)", "பொருள் பெயர் (English)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameTa,
                    onValueChange = { nameTa = it },
                    label = { Text(PanIndiaStrings.biText("Tamil Name (Optional)", "தமிழ் பெயர் (விருப்பம்)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(PanIndiaStrings.biText("Sell Price (₹)", "விற்பனை விலை (₹)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    PanIndiaStrings.biText("Unit:", "அலகு:"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("kg" to "kg", "pk" to "Pack", "pc" to "Piece").forEach { (code, lbl) ->
                        FilterChip(
                            selected = unit == code,
                            onClick = { unit = code },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(PanIndiaStrings.biText("Cancel", "ரத்து"))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val en = nameEn.trim().ifBlank { nameTa.trim() }
                    val ta = nameTa.trim().ifBlank { en }
                    val pr = priceStr.toDoubleOrNull() ?: 0.0
                    if (en.isNotBlank()) onSave(en, ta, unit, pr)
                },
                enabled = nameEn.isNotBlank() || nameTa.isNotBlank()
            ) {
                Text(PanIndiaStrings.biText("Save Item", "சேமி"))
            }
        }
    )
}
