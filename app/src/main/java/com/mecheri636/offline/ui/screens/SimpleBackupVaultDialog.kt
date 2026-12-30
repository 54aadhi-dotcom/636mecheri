package com.mecheri636.offline.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mecheri636.offline.BackupVault
import com.mecheri636.offline.data.db.AppDatabase
import com.mecheri636.offline.ui.catalog.PanIndiaStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SimpleBackupVaultDialog(
    onDismiss: () -> Unit,
    onStatus: (String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var vaultPass by remember { mutableStateOf("") }
    var vaultBusy by remember { mutableStateOf(false) }
    var vaultMsg by remember { mutableStateOf("") }
    var needsRestart by remember { mutableStateOf(false) }

    val expLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == Activity.RESULT_OK && uri != null) {
            val pwChars = vaultPass.toCharArray()
            vaultBusy = true
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    runCatching {
                        AppDatabase.getInstance(ctx).openHelper.writableDatabase
                            .query("PRAGMA wal_checkpoint(TRUNCATE)").close()
                    }
                    BackupVault.exportDbToSafUri(ctx, AppDatabase.DB_NAME, uri, pwChars)
                }
                vaultBusy = false
                r.fold(
                    onSuccess = { bytes ->
                        vaultPass = ""
                        val msg = "Backup saved ($bytes B, DB v5 + settings)"
                        vaultMsg = msg
                        onStatus(msg)
                    },
                    onFailure = { err ->
                        vaultMsg = "Export failed: ${err.message}"
                    }
                )
            }
        }
    }

    val impLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val pwChars = vaultPass.toCharArray()
            vaultBusy = true
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    BackupVault.importDbFromSafUri(ctx, AppDatabase.DB_NAME, uri, pwChars, beforeSwap = { AppDatabase.checkpointAndClose() })
                }
                vaultBusy = false
                r.fold(
                    onSuccess = { bytes ->
                        vaultPass = ""
                        vaultMsg = "Verified & restored ($bytes B). Tap Restart App."
                        needsRestart = true
                    },
                    onFailure = { err ->
                        vaultMsg = "Restore failed: ${err.message}"
                    }
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!vaultBusy && !needsRestart) onDismiss() },
        title = {
            Text(
                "🔐 " + PanIndiaStrings.biText("Offline Backup (.m636)", "ஆஃப்லைன் Backup (.m636)"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    PanIndiaStrings.biText(
                        "Save or restore all shop rates, brands & sizes offline (AES-256 encrypted).",
                        "அனைத்து கடை விலைகள், பிராண்ட் & எடைகளை ஆஃப்லைனில் பாதுகாப்பாகச் சேமிக்க / மீட்க."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                if (!needsRestart) {
                    OutlinedTextField(
                        value = vaultPass,
                        onValueChange = { vaultPass = it },
                        label = {
                            Text(PanIndiaStrings.biText("Password (min 4 chars)", "கடவுச்சொல் (குறைந்தது 4 எழுத்து)"))
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !vaultBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val intent = OfflineExportEngine.createLocalOnlySaveIntent(
                                    "application/octet-stream",
                                    "636mecheri-backup.m636"
                                )
                                expLauncher.launch(intent)
                            },
                            enabled = !vaultBusy && vaultPass.length >= 4,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(PanIndiaStrings.biText("Export", "சேமி"))
                        }
                        OutlinedButton(
                            onClick = { impLauncher.launch(arrayOf("*/*")) },
                            enabled = !vaultBusy && vaultPass.length >= 4,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(PanIndiaStrings.biText("Restore", "மீட்டெடு"))
                        }
                    }
                }
                if (vaultBusy) {
                    Text(
                        PanIndiaStrings.biText("Working... please wait", "செயல்படுகிறது... காத்திருக்கவும்"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (vaultMsg.isNotBlank()) {
                    val isErr = vaultMsg.contains("failed", ignoreCase = true)
                    Text(
                        vaultMsg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            if (needsRestart) {
                Button(onClick = {
                    val launchIntent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    if (launchIntent != null) ctx.startActivity(launchIntent)
                    (ctx as? Activity)?.finishAffinity()
                }) {
                    Text(PanIndiaStrings.biText("Restart App", "மறுதொடக்கம் செய்"))
                }
            } else {
                TextButton(onClick = onDismiss, enabled = !vaultBusy) {
                    Text(PanIndiaStrings.biText("Close", "மூடு"))
                }
            }
        }
    )
}
