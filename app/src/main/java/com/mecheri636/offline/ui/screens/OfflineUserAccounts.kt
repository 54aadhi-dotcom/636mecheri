package com.mecheri636.offline.ui.screens

import android.content.Context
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

data class OfflineUserAccount(val loginId: String, val role: String, val passHash: String, val name: String, val mobile: String, val area: String, val extra: String)

class OfflineAccountStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("mecheri636_accounts", Context.MODE_PRIVATE)
    fun hashPass(raw: String): String = MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray()).joinToString("") { "%02x".format(it) }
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
}

@Composable
fun OfflineAccountManagerDialog(store: OfflineAccountStore, role: String, onApplyBuyer: (String, String, String, Double) -> Unit, onApplySeller: (String, String, String) -> Unit, onDismiss: () -> Unit) {
    var accounts by remember(role) { mutableStateOf(store.listAccounts(role)) }
    var activeId by remember(role) { mutableStateOf(store.activeId(role)) }
    val activeAcc = remember(accounts, activeId) { accounts.firstOrNull { it.loginId.equals(activeId, true) } }
    var mode by remember(activeAcc) { mutableStateOf(if (activeAcc != null) "EDIT" else "REGISTER") }
    var idStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.loginId ?: "" else "") }
    var pwStr by remember { mutableStateOf("") }; var newPwStr by remember { mutableStateOf("") }
    var nmStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.name ?: "" else "") }
    var mbStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.mobile ?: "" else "") }
    var arStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.area ?: "Mecheri" else "Mecheri") }
    var exStr by remember(mode, activeAcc) { mutableStateOf(if (mode == "EDIT") activeAcc?.extra ?: "" else "") }
    var err by remember { mutableStateOf("") }
    fun applyAcc(a: OfflineUserAccount) { if (role == "BUYER") onApplyBuyer(a.name.ifBlank { a.loginId }, a.mobile, a.area, a.extra.toDoubleOrNull() ?: 0.0) else onApplySeller(a.name.ifBlank { a.loginId }, a.area, a.extra) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (role == "BUYER") "Buyer Offline Login & Accounts" else "Seller Offline Login & Accounts", fontWeight = FontWeight.Bold, fontSize = 15.sp) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (accounts.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                accounts.forEach { a -> FilterChip(a.loginId == activeId && mode == "EDIT", { store.setActive(role, a.loginId); activeId = a.loginId; mode = "EDIT"; applyAcc(a); err = "" }, { Text("👤 ${a.loginId}") }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(mode == "LOGIN", { mode = "LOGIN"; err = "" }, { Text("Login") })
                FilterChip(mode == "REGISTER", { mode = "REGISTER"; err = "" }, { Text("+ New ID") })
                if (activeAcc != null) FilterChip(mode == "EDIT", { mode = "EDIT"; err = "" }, { Text("Edit Profile") })
            }
            OutlinedTextField(idStr, { idStr = it.replace("|", "") }, label = { Text("Login ID (e.g. karthik01)") }, enabled = mode != "EDIT", singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pwStr, { pwStr = it }, label = { Text(if (mode == "EDIT") "Current Password / PIN" else "Password / PIN") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (mode == "EDIT") OutlinedTextField(newPwStr, { newPwStr = it }, label = { Text("New Password / PIN (Optional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (mode != "LOGIN") {
                OutlinedTextField(nmStr, { nmStr = it.replace("|", "") }, label = { Text(if (role == "BUYER") "Full Name / Alias" else "Shop / Staff Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(mbStr, { mbStr = it.filter(Char::isDigit).take(10) }, label = { Text("Mobile (10-digit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(arStr, { arStr = it.replace("|", "") }, label = { Text("Area / Landmark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(exStr, { exStr = it.replace("|", "") }, label = { Text(if (role == "BUYER") "Monthly Budget ₹ (Optional)" else "Shop UPI ID (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (activeAcc != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton({ store.setActive(role, ""); activeId = ""; mode = "LOGIN"; idStr = ""; pwStr = ""; onDismiss() }) { Text("Log Out") }; if (mode == "EDIT") TextButton({ store.delete(role, activeAcc.loginId); accounts = store.listAccounts(role); activeId = store.activeId(role); mode = "REGISTER" }) { Text("Delete Account", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
            if (false && mode == "EDIT" && activeAcc != null) TextButton({ store.delete(role, activeAcc.loginId); accounts = store.listAccounts(role); activeId = store.activeId(role); mode = "REGISTER" }) { Text("Delete This Account", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
    }, dismissButton = { TextButton(onDismiss) { Text("Close") } }, confirmButton = {
        Button({
            val cleanId = idStr.trim(); if (cleanId.isEmpty() || pwStr.isEmpty()) { err = "Enter Login ID and Password"; return@Button }
            if (mode == "LOGIN") {
                val found = accounts.firstOrNull { it.loginId.equals(cleanId, true) && it.passHash == store.hashPass(pwStr) }
                if (found == null) { err = "Invalid ID or Password"; return@Button }
                store.setActive(role, found.loginId); applyAcc(found); onDismiss()
            } else if (mode == "REGISTER") {
                if (accounts.any { it.loginId.equals(cleanId, true) }) { err = "Login ID already exists"; return@Button }
                val acc = OfflineUserAccount(cleanId, role, store.hashPass(pwStr), nmStr.trim(), mbStr.trim(), arStr.trim(), exStr.trim())
                store.upsert(acc); applyAcc(acc); onDismiss()
            } else if (activeAcc != null) {
                if (activeAcc.passHash != store.hashPass(pwStr)) { err = "Current password incorrect"; return@Button }
                val finalHash = if (newPwStr.isNotBlank()) store.hashPass(newPwStr) else activeAcc.passHash
                val acc = OfflineUserAccount(activeAcc.loginId, role, finalHash, nmStr.trim(), mbStr.trim(), arStr.trim(), exStr.trim())
                store.upsert(acc); applyAcc(acc); onDismiss()
            }
        }) { Text(if (mode == "LOGIN") "Login" else if (mode == "REGISTER") "Create & Save" else "Save Changes") }
    })
}
