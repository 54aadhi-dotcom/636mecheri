package com.mecheri636.offline.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecheri636.offline.BackupVault
import com.mecheri636.offline.data.db.AppDatabase
import com.mecheri636.offline.security.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

@Composable
fun TrustVerifierScreen(
    report: OfflineAuditReport?,
    onReRunAudit: () -> Unit,
    lockManager: AppLockManager,
    onLockNow: () -> Unit,
    onFlagSecureChanged: (Boolean) -> Unit = {},
    lastBackupEpochMs: Long = 0L,
    onBackupExported: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var lockOn by remember { mutableStateOf(lockManager.isLockEnabled()) }
    var cfg by remember { mutableStateOf(lockManager.getConfig()) }
    var chosenType by remember { mutableStateOf(if (cfg.type == LockType.NONE) LockType.PIN else cfg.type) }
    var secret by remember { mutableStateOf("") }
    val hasBio = remember { lockManager.hasBiometricHardware() }
    var recCode by remember { mutableStateOf<String?>(null) }
    var lockMsg by remember { mutableStateOf<String?>(null) }
    var vaultPass by remember { mutableStateOf("") }
    var vaultMsg by remember { mutableStateOf<String?>(null) }
    var showRelaunchDialog by remember { mutableStateOf(false) }
    var vaultBusy by remember { mutableStateOf(false) }
    var openSec by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { vaultPass = "" } }

    val backupDue = lastBackupEpochMs == 0L || (System.currentTimeMillis() - lastBackupEpochMs) > SEVEN_DAYS_MS

    fun applySettings(
        scope: LockScope = cfg.scope, bio: Boolean = cfg.biometricEnabled,
        shuf: Boolean = cfg.shuffleKeypad, hideP: Boolean = cfg.hidePatternLine,
        fSec: Boolean = cfg.flagSecureEnabled, tMs: Long = cfg.timeoutMs,
        staff: Boolean = cfg.staffModeEnabled
    ) {
        lockManager.updateSettings(scope, bio, shuf, hideP, fSec, tMs, staff)
        cfg = lockManager.getConfig()
        onFlagSecureChanged(cfg.flagSecureEnabled)
    }

    val expL = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == Activity.RESULT_OK && uri != null) {
            val pwChars = vaultPass.toCharArray()
            vaultBusy = true
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    runCatching { AppDatabase.getInstance(ctx).openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").close() }
                    BackupVault.exportDbToSafUri(ctx, AppDatabase.DB_NAME, uri, pwChars)
                }
                vaultBusy = false
                vaultMsg = r.fold({ vaultPass = ""; onBackupExported(); "Backup saved locally ($it B, DB + settings)" }, { "Export failed: ${it.message}" })
            }
        }
    }
    val impL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val pwChars = vaultPass.toCharArray()
            vaultBusy = true
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    BackupVault.importDbFromSafUri(ctx, AppDatabase.DB_NAME, uri, pwChars, beforeSwap = { AppDatabase.checkpointAndClose() })
                }
                vaultBusy = false
                r.fold(
                    onSuccess = { vaultPass = ""; vaultMsg = "Verified & restored ($it B, DB + settings)"; showRelaunchDialog = true },
                    onFailure = { vaultMsg = "Restore failed: ${it.message}" }
                )
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("🛡️ 100% Offline Vault & Audit (A–Z)", "🛡️ 100% Offline Vault & Audit (A–Z)"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("0% Upload & 0% Download • Tap any A–Z folder below.", "0% Upload & 0% Download • Tap any A–Z folder below."), style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                    if (backupDue) Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("⚠ Reminder: Export an offline .m636 backup (7-day check).", "⚠ Reminder: Export an offline .m636 backup (7-day check)."), color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // A: AppLock & Staff Mode
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("A • AppLock & Staff Mode", "A • AppLock & Staff Mode"), if (lockOn) "ON" else "OFF", if (cfg.staffModeEnabled) "STAFF" else "", openSec == "A", { openSec = if (openSec == "A") null else "A" })
            if (openSec == "A") Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (lockOn) "Status: ON (${cfg.type.name} • ${cfg.scope.name}${if (cfg.staffModeEnabled) " • STAFF" else ""})" else "Status: OFF (Unlocked)", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(LockType.PIN, LockType.PATTERN, LockType.PASSPHRASE).forEach { t -> FilterChip(chosenType == t, { chosenType = t; secret = "" }, { Text(t.name) }) }
                    }
                    if (chosenType == LockType.PATTERN) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            PatternLockGrid(hideLine = cfg.hidePatternLine) { pat -> secret = pat; lockMsg = "Pattern captured (${pat.length} dots) — tap Save" }
                        }
                    } else {
                        OutlinedTextField(secret, { secret = it }, label = { Text("New ${chosenType.name} (min 4)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(cfg.scope == LockScope.FULL_APP, { applySettings(scope = LockScope.FULL_APP) }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Full App", "Full App")) })
                        FilterChip(cfg.scope == LockScope.PROFIT_AND_VAULT_ONLY, { applySettings(scope = LockScope.PROFIT_AND_VAULT_ONLY) }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Profit+Vault", "Profit+Vault")) })
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "0s", 30_000L to "30s", 120_000L to "2m", 300_000L to "5m").forEach { (ms, l) -> FilterChip(cfg.timeoutMs == ms, { applySettings(tMs = ms) }, { Text("Auto $l") }) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(cfg.staffModeEnabled, { applySettings(staff = it) }); Spacer(Modifier.width(8.dp)); Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Staff Mode (Lock Admin, Prices, Profit & Vault)", "Staff Mode (Lock Admin, Prices, Profit & Vault)"), fontSize = 12.sp) }
                    if (hasBio) Row(verticalAlignment = Alignment.CenterVertically) { Switch(cfg.biometricEnabled, { applySettings(bio = it) }); Spacer(Modifier.width(8.dp)); Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Fingerprint / கைரேகை", "Fingerprint / கைரேகை"), fontSize = 12.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(cfg.shuffleKeypad, { applySettings(shuf = it) }); Spacer(Modifier.width(8.dp)); Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Shuffle PIN Keypad", "Shuffle PIN Keypad"), fontSize = 12.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(cfg.hidePatternLine, { applySettings(hideP = it) }); Spacer(Modifier.width(8.dp)); Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Hide Pattern Line", "Hide Pattern Line"), fontSize = 12.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(cfg.flagSecureEnabled, { applySettings(fSec = it) }); Spacer(Modifier.width(8.dp)); Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Anti-Screenshot (FLAG_SECURE)", "Anti-Screenshot (FLAG_SECURE)"), fontSize = 12.sp) }
                    Button({
                        runCatching { lockManager.setupLock(chosenType, secret.toCharArray(), cfg.scope, cfg.biometricEnabled) }
                            .onSuccess { c -> lockOn = true; cfg = lockManager.getConfig(); recCode = c; secret = ""; lockMsg = "AppLock ON / பூட்டு இயக்கப்பட்டது" }
                            .onFailure { lockMsg = it.message }
                    }, Modifier.fillMaxWidth()) { Text(if (lockOn) "Update Lock / மாற்று" else "Enable AppLock / இயக்கு") }
                    if (lockOn) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onLockNow, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Lock Now", "Lock Now")) }
                        OutlinedButton({ lockManager.disableLock(); lockOn = false; cfg = lockManager.getConfig(); recCode = null; lockMsg = "Lock OFF" }, Modifier.weight(1f)) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Disable", "Disable")) }
                    }
                    recCode?.let { Text("Recovery Code: $it", fontWeight = FontWeight.Bold) }
                    lockMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        // B: BackupVault (.m636)
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("B • BackupVault (.m636)", "B • BackupVault (.m636)"), if (backupDue) "Due ⚠" else "Safe ✅", "DB+Prefs", openSec == "B", { openSec = if (openSec == "B") null else "B" })
            if (openSec == "B") Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(vaultPass, { vaultPass = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Passphrase (min 4)", "Passphrase (min 4)")) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ if (vaultPass.length < 4) vaultMsg = "Min 4 chars" else { lockManager.markExternalAppSwitch(); expL.launch(OfflineExportEngine.createLocalOnlySaveIntent("application/octet-stream", "636mecheri.m636")) } }, Modifier.weight(1f), enabled = !vaultBusy) { Text(if (vaultBusy) "..." else "Export .m636") }
                        OutlinedButton({ if (vaultPass.length < 4) vaultMsg = "Min 4 chars" else { lockManager.markExternalAppSwitch(); impL.launch(arrayOf("*/*")) } }, Modifier.weight(1f), enabled = !vaultBusy) { Text(if (vaultBusy) "..." else "Restore") }
                    }
                    vaultMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        // K: Kernel Socket & SHA-256 Proof
        item {
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("K • Kernel Socket & SHA-256", "K • Kernel Socket & SHA-256"), if (report != null) "Ready" else "...", "", openSec == "K", { openSec = if (openSec == "K") null else "K" })
            if (openSec == "K") Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (report == null) CircularProgressIndicator() else {
                        Text(report.kernelSocketProofMessage, style = MaterialTheme.typography.bodySmall)
                        Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("RFC 5737 self-test IP 192.0.2.1:80 (0 bytes leave device).", "RFC 5737 self-test IP 192.0.2.1:80 (0 bytes leave device)."), style = MaterialTheme.typography.labelSmall)
                        Text("SHA-256: ${report.apkSha256}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = onReRunAudit, modifier = Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Re-Run Audit", "மீண்டும் சோதி")) }
                    }
                }
            }
        }

        // M: Manifest 0% Network Audit
        item {
            val badge = when { report == null -> "..."; report.isManifestZeroNetwork -> "PASS ✅"; else -> "FAIL" }
            CompactSubfolderHeader(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("M • Manifest Permission Audit", "M • Manifest Permission Audit"), badge, "", openSec == "M", { openSec = if (openSec == "M") null else "M" })
            if (openSec == "M") Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (report == null) CircularProgressIndicator() else {
                        Text(if (report.isManifestZeroNetwork) "PASS ✅ Zero Network permissions!" else "FAIL: ${report.forbiddenPermissionsFound}", fontWeight = FontWeight.SemiBold)
                        Text("Declared (${report.declaredPermissions.size}): ${report.declaredPermissions.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = onReRunAudit, modifier = Modifier.fillMaxWidth()) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Re-Run Audit", "மீண்டும் சோதி")) }
                    }
                }
            }
        }
    }
    if (showRelaunchDialog) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Backup Restored", "பேக்கப் மீட்கப்பட்டது")) },
            text = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Database verified & replaced safely. Tap below to relaunch 636mecheri cleanly.", "Database verified & replaced safely. Tap below to relaunch 636mecheri cleanly.")) },
            confirmButton = {
                Button({
                    showRelaunchDialog = false
                    ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let { i ->
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK); ctx.startActivity(i)
                    }
                    (ctx as? Activity)?.finishAffinity()
                }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Relaunch App", "Relaunch App")) }
            }
        )
    }
}
