package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.domain.ShopFloorPowerMath
import com.mecheri636.offline.ui.catalog.CatalogFilterEngine

@Composable
internal fun ChangeReturnToolCard() {
    var bill by remember { mutableStateOf("") }
    var recv by remember { mutableStateOf("") }
    val bP = com.mecheri636.offline.domain.AccountingMath.safeRsToPaise(
        com.mecheri636.offline.domain.AccountingMath.safeParseDecimal(bill) ?: 0.0
    )
    val rP = com.mecheri636.offline.domain.AccountingMath.safeRsToPaise(
        com.mecheri636.offline.domain.AccountingMath.safeParseDecimal(recv) ?: 0.0
    )
    val res = remember(bP, rP) { ShopFloorPowerMath.evaluateChange(bP, rP) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    bill,
                    { bill = it },
                    label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Bill ₹", "Bill ₹")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    recv,
                    { recv = it },
                    label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Given ₹", "Given ₹")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            if (bP > 0L && rP > 0L) {
                when (res.state) {
                    com.mecheri636.offline.domain.ChangeCalcState.SHORTFALL -> {
                        Text(
                            ShopFloorPowerMath.formatChangeResult(res),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 14.sp
                        )
                        Text(
                            com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText(
                                "Customer gave less than bill total.",
                                "Customer gave less than bill total."
                            ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    com.mecheri636.offline.domain.ChangeCalcState.EXACT -> {
                        Text(
                            com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Return: ₹0.00", "Return: ₹0.00"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            ShopFloorPowerMath.formatChangeResult(res),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    com.mecheri636.offline.domain.ChangeCalcState.CHANGE_DUE -> {
                        Text(
                            "Return: ${CatalogFilterEngine.formatRs(res.deltaPaise)}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.sp
                        )
                        Text(ShopFloorPowerMath.formatChangeResult(res), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
