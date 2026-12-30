package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine

@Composable
fun QuickCustomItemDialog(
    onSave: (nameEn: String, nameTa: String, unit: String, priceRs: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var nameEn by remember { mutableStateOf("") }
    var nameTa by remember { mutableStateOf("") }
    var priceStr by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("kg") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                PanIndiaStrings.biText("Add Custom Item", "புதிய பொருள் சேர்"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    label = { Text(PanIndiaStrings.biText("Sell Price", "விற்பனை விலை") + " (₹ / " + com.mecheri636.offline.ui.catalog.PanIndiaUnitStrings.localizeUnit(unit, com.mecheri636.offline.ui.catalog.LocalIndiaLang.current.code) + ")") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    PanIndiaStrings.biText("Unit / Pack Size:", "அலகு / பாக்கெட் அளவு:"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TamilNaduUnitEngine.CUSTOM_UNIT_OPTIONS.forEach { (code, lbl) ->
                        FilterChip(
                            selected = unit == code,
                            onClick = { unit = code },
                            label = { Text(lbl, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
