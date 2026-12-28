package com.mecheri636.offline.ui.screens

import android.content.Context
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class OfflineUserAccount(val loginId: String, val role: String, val passHash: String, val name: String, val mobile: String, val area: String, val extra: String)

class OfflineAccountStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("mecheri636_accounts", Context.MODE_PRIVATE)
    private fun legacySha256(raw: String): String =
        MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray()).joinToString("") { "%02x".format(it) }
    private fun pbkdf2Hex(raw: String, salt: ByteArray): String {
        val algo = if (Build.VERSION.SDK_INT >= 26) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val spec = PBEKeySpec(raw.trim().toCharArray(), salt, 40_000, 256)
        return try { SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded.joinToString("") { "%02x".format(it) } } finally { spec.clearPassword() }
    }
    fun hashPass(raw: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val sHex = salt.joinToString("") { "%02x".format(it) }
        return "v2:$sHex:${pbkdf2Hex(raw, salt)}"
    }
    fun verifyPass(raw: String, stored: String): Boolean {
        if (stored.startsWith("v2:")) {
            val parts = stored.split(":")
            if (parts.size != 3) return false
            val salt = parts[1].chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
            if (salt.size != 16) return false
            return MessageDigest.isEqual(pbkdf2Hex(raw, salt).toByteArray(), parts[2].toByteArray())
        }
        return MessageDigest.isEqual(legacySha256(raw).toByteArray(), stored.toByteArray())
    }
    fun listAccounts(role: String): List<OfflineUserAccount> = (prefs.getString("accts_$role", "") ?: "").lines().filter { it.contains("|") }.mapNotNull { ln ->
        val p = ln.split("|"); if (p.size >= 7) OfflineUserAccount(p[0], p[1], p[2], p[3], p[4], p[5], p[6]) else null
    }
    fun activeId(role: String): String = prefs.getString("active_$role", "") ?: ""
    fun setActive(role: String, id: String) { prefs.edit().putString("active_$role", id).apply() }
    fun upsert(acc: OfflineUserAccount) {
        val list = listAccounts(acc.role).filterNot { it.loginId.equals(acc.loginId, true) } + acc
        prefs.edit().putString("accts_${acc.role}", list.joinToString("\n") { listOf(it.loginId, it.role, it.passHash, it.name, it.mobile, it.area, it.extra).joinToString("|") }).putString("active_${acc.role}", acc.loginId).apply()
    }
    fun delete(role: String, id: String) {
        val list = listAccounts(role).filterNot { it.loginId.equals(id, true) }
        prefs.edit().putString("accts_$role", list.joinToString("\n") { listOf(it.loginId, it.role, it.passHash, it.name, it.mobile, it.area, it.extra).joinToString("|") }).putString("active_$role", list.firstOrNull()?.loginId ?: "").apply()
    }

    companion object {
        fun normalizeMobile(raw: String): String = raw.filter(Char::isDigit).take(10)

        fun isValidIndianMobileOrBlank(raw: String): Boolean {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return true
            val digits = trimmed.filter(Char::isDigit)
            return digits.length == 10 && digits[0] in '6'..'9'
        }

        fun findMobileConflict(
            accounts: List<OfflineUserAccount>,
            rawMobile: String,
            excludeLoginId: String? = null
        ): OfflineUserAccount? {
            val norm = normalizeMobile(rawMobile)
            if (norm.length != 10) return null
            return accounts.firstOrNull { acc ->
                (excludeLoginId == null || !acc.loginId.equals(excludeLoginId, true)) &&
                    normalizeMobile(acc.mobile) == norm
            }
        }
    }
}

@Composable
fun OfflineAccountManagerDialog(
    store: OfflineAccountStore,
    role: String,
    onApplyBuyer: (String, String, String, Double) -> Unit,
    onApplySeller: (String, String, String) -> Unit,
    onApplySellerMobile: (String) -> Unit = {},
    titleOverride: String? = null,
    requireOwnerPinOnLogout: Boolean = false,
    onVerifyOwnerPin: ((String, String) -> Pair<Boolean, String>)? = null,
    onAuthSuccess: () -> Unit = {},
    onLoggedOut: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var accounts by remember(role) { mutableStateOf(store.listAccounts(role)) }
    var activeId by remember(role) { mutableStateOf(store.activeId(role)) }
    val activeAcc = remember(accounts, activeId) { accounts.firstOrNull { it.loginId.equals(activeId, true) } }
    var mode by remember(activeAcc) { mutableStateOf(if (activeAcc != null) "EDIT" else "REGISTER") }
    var idStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.loginId ?: "" else "") }
    var pwStr by remember { mutableStateOf("") }; var newPwStr by remember { mutableStateOf("") }
    var nmStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.name ?: "" else "") }
    var mbStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.mobile ?: "" else "") }
    var arStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.area ?: "" else "") }
    var exStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.extra ?: ("") else "") }
    var err by remember { mutableStateOf("") }
    var pendingLogoutAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun applyAcc(a: OfflineUserAccount) {
        if (role == "BUYER") onApplyBuyer(a.name.ifBlank { a.loginId }, a.mobile, a.area, a.extra.toDoubleOrNull() ?: 0.0)
        else { onApplySeller(a.name.ifBlank { a.loginId }, a.area, a.extra); onApplySellerMobile(a.mobile) }
    }
    fun performLogout() {
        store.setActive(role, ""); activeId = ""; mode = "LOGIN"; idStr = ""; pwStr = ""
        onLoggedOut(); onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                titleOverride ?: if (role == "BUYER") "Buyer Offline Login & Accounts" else "Seller Offline Login & Accounts",
                fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (accounts.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { a ->
                        val isCur = a.loginId.equals(activeId, true)
                        FilterChip(isCur && mode == "EDIT", {
                            if (isCur) { mode = "EDIT"; idStr = a.loginId; pwStr = ""; err = "" }
                            else { mode = "LOGIN"; idStr = a.loginId; pwStr = ""; err = "Enter password for ${a.loginId}" }
                        }, { Text("👤 ${a.loginId}${if (!isCur) " 🔒" else ""}") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(mode == "LOGIN", { mode = "LOGIN"; pwStr = ""; err = "" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Login", "Login")) })
                    FilterChip(mode == "REGISTER", { mode = "REGISTER"; idStr = ""; pwStr = ""; err = "" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("+ New ID", "+ New ID")) })
                    if (activeAcc != null) FilterChip(mode == "EDIT", { mode = "EDIT"; pwStr = ""; err = "" }, { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Edit Profile", "Edit Profile")) })
                }
                OutlinedTextField(idStr, { idStr = it.replace("|", "") }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Login ID (e.g. karthik01)", "Login ID (e.g. karthik01)")) }, enabled = mode != "EDIT", singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pwStr, { pwStr = it }, label = { Text(if (mode == "EDIT") "Current Password / PIN" else "Password / PIN") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (mode == "EDIT") OutlinedTextField(newPwStr, { newPwStr = it }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("New Password / PIN (Optional)", "New Password / PIN (Optional)")) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (mode != "LOGIN") {
                    OutlinedTextField(nmStr, { nmStr = it.replace("|", "") }, label = { Text(if (role == "BUYER") "Full Name / Alias" else "Shop / Staff Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(mbStr, { mbStr = it.filter(Char::isDigit).take(10); err = "" }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Unique 10-Digit Mobile (6-9...)", "Unique 10-Digit Mobile (6-9...)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(arStr, { arStr = it.replace("|", "") }, label = { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Area / Landmark", "Area / Landmark")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(exStr, { exStr = it.replace("|", "") }, label = { Text(if (role == "BUYER") "Monthly Budget ₹ (Optional)" else "Shop UPI ID (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (activeAcc != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        if (requireOwnerPinOnLogout && onVerifyOwnerPin != null) pendingLogoutAction = { performLogout() }
                        else performLogout()
                    }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Log Out", "Log Out")) }
                    if (mode == "EDIT") TextButton({
                        val doDel: () -> Unit = {
                            store.delete(role, activeAcc.loginId)
                            accounts = store.listAccounts(role)
                            activeId = store.activeId(role)
                            mode = "REGISTER"
                            if (activeId.isBlank()) onLoggedOut()
                        }
                        if (requireOwnerPinOnLogout && onVerifyOwnerPin != null) pendingLogoutAction = doDel
                        else doDel()
                    }) { Text(com.mecheri636.offline.ui.catalog.PanIndiaStrings.biText("Delete Account", "Delete Account"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Close") } },
        confirmButton = {
            Button({
                val cleanId = idStr.trim(); if (cleanId.isEmpty() || pwStr.isEmpty()) { err = "Enter Login ID and Password"; return@Button }
                if (mode == "LOGIN") {
                    val found = accounts.firstOrNull { it.loginId.equals(cleanId, true) && store.verifyPass(pwStr, it.passHash) }
                    if (found == null) { err = "Invalid ID or Password"; return@Button }
                    store.setActive(role, found.loginId); applyAcc(found); onAuthSuccess(); onDismiss()
                } else {
                    if (!OfflineAccountStore.isValidIndianMobileOrBlank(mbStr)) {
                        err = "Enter valid 10-digit Indian mobile (starts with 6-9) or leave blank"
                        return@Button
                    }
                    val exclude = if (mode == "EDIT") activeAcc?.loginId else null
                    val conflict = OfflineAccountStore.findMobileConflict(accounts, mbStr, exclude)
                    if (conflict != null) {
                        err = "Mobile ${OfflineAccountStore.normalizeMobile(mbStr)} already registered to ID '${conflict.loginId}'"
                        return@Button
                    }
                    val cleanMobile = OfflineAccountStore.normalizeMobile(mbStr)
                    if (mode == "REGISTER") {
                        if (accounts.any { it.loginId.equals(cleanId, true) }) { err = "Login ID already exists"; return@Button }
                        val acc = OfflineUserAccount(cleanId, role, store.hashPass(pwStr), nmStr.trim(), cleanMobile, arStr.trim(), exStr.trim())
                        store.upsert(acc); applyAcc(acc); onAuthSuccess(); onDismiss()
                    } else if (activeAcc != null) {
                        if (!store.verifyPass(pwStr, activeAcc.passHash)) { err = "Current password incorrect"; return@Button }
                        val finalHash = if (newPwStr.isNotBlank()) store.hashPass(newPwStr) else activeAcc.passHash
                        val acc = OfflineUserAccount(activeAcc.loginId, role, finalHash, nmStr.trim(), cleanMobile, arStr.trim(), exStr.trim())
                        store.upsert(acc); applyAcc(acc); onAuthSuccess(); onDismiss()
                    }
                }
            }) { Text(if (mode == "LOGIN") "Login" else if (mode == "REGISTER") "Create & Save" else "Save Changes") }
        }
    )

    pendingLogoutAction?.let { act ->
        if (onVerifyOwnerPin != null) {
            OwnerPinOverrideDialog(
                actionTitle = "Owner PIN required to log out or delete Seller Pro account.",
                onVerify = { pin -> onVerifyOwnerPin(pin, "ACCOUNT_LOGOUT") },
                onApproved = { pendingLogoutAction = null; act() },
                onDismiss = { pendingLogoutAction = null }
            )
        }
    }
}
