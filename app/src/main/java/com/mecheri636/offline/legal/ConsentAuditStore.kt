package com.mecheri636.offline.legal

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable

const val CURRENT_LEGAL_POLICY_VERSION = "2026.12.v1"

enum class ConsentGateMode {
    EVERY_LAUNCH_ALL_CHECKBOXES,
    VERSIONED_PLUS_QUICK_CONFIRM
}

@Immutable
data class ConsentAuditReceipt(
    val policyVersion: String,
    val langCode: String,
    val acceptedEpochMs: Long,
    val verifiedCheckboxKeys: List<String>,
    val totalVerifiedSessions: Int
) {
    val isValidForCurrentPolicy: Boolean
        get() = policyVersion == CURRENT_LEGAL_POLICY_VERSION &&
            acceptedEpochMs > 0L &&
            verifiedCheckboxKeys.size == REQUIRED_CHECKBOX_KEYS.size &&
            REQUIRED_CHECKBOX_KEYS.all { it in verifiedCheckboxKeys }

    companion object {
        val REQUIRED_CHECKBOX_KEYS = listOf(
            "DATA_SHARING_ONLY",
            "ZERO_LIABILITY",
            "DIRECT_VERIFY",
            "REFERENCE_ONLY",
            "PRIVACY_LAWFUL_AGE"
        )
    }
}

class ConsentAuditStore(
    context: Context,
    val gateMode: ConsentGateMode = ConsentGateMode.EVERY_LAUNCH_ALL_CHECKBOXES
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var verifiedInCurrentProcess: Boolean = false

    fun requiresFullCheckboxGate(): Boolean {
        if (verifiedInCurrentProcess) return false
        return when (gateMode) {
            ConsentGateMode.EVERY_LAUNCH_ALL_CHECKBOXES -> true
            ConsentGateMode.VERSIONED_PLUS_QUICK_CONFIRM -> !getLastReceipt().isValidForCurrentPolicy
        }
    }

    fun requiresQuickSessionConfirm(): Boolean {
        if (verifiedInCurrentProcess) return false
        return gateMode == ConsentGateMode.VERSIONED_PLUS_QUICK_CONFIRM &&
            getLastReceipt().isValidForCurrentPolicy
    }

    fun recordVerifiedConsent(
        langCode: String,
        checkedKeys: Set<String>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ConsentAuditReceipt {
        require(ConsentAuditReceipt.REQUIRED_CHECKBOX_KEYS.all { it in checkedKeys }) {
            "All 5 mandatory consent checkboxes must be explicitly ticked before entering 636mecheri."
        }
        val nextCount = prefs.getInt(KEY_TOTAL_SESSIONS, 0) + 1
        val orderedKeys = ConsentAuditReceipt.REQUIRED_CHECKBOX_KEYS
        prefs.edit()
            .putString(KEY_POLICY_VERSION, CURRENT_LEGAL_POLICY_VERSION)
            .putString(KEY_LANG_CODE, langCode)
            .putLong(KEY_ACCEPTED_EPOCH_MS, nowEpochMs)
            .putString(KEY_VERIFIED_KEYS, orderedKeys.joinToString(","))
            .putInt(KEY_TOTAL_SESSIONS, nextCount)
            .apply()

        verifiedInCurrentProcess = true
        return ConsentAuditReceipt(
            policyVersion = CURRENT_LEGAL_POLICY_VERSION,
            langCode = langCode,
            acceptedEpochMs = nowEpochMs,
            verifiedCheckboxKeys = orderedKeys,
            totalVerifiedSessions = nextCount
        )
    }

    fun recordQuickSessionConfirm(
        langCode: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ConsentAuditReceipt {
        val prev = getLastReceipt()
        require(prev.isValidForCurrentPolicy) {
            "Full 5-checkbox verification required before quick session confirm."
        }
        return recordVerifiedConsent(langCode, prev.verifiedCheckboxKeys.toSet(), nowEpochMs)
    }

    fun getLastReceipt(): ConsentAuditReceipt {
        val ver = prefs.getString(KEY_POLICY_VERSION, "").orEmpty()
        val lang = prefs.getString(KEY_LANG_CODE, "ta").orEmpty()
        val ts = prefs.getLong(KEY_ACCEPTED_EPOCH_MS, 0L)
        val keys = prefs.getString(KEY_VERIFIED_KEYS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val count = prefs.getInt(KEY_TOTAL_SESSIONS, 0)
        return ConsentAuditReceipt(
            policyVersion = ver,
            langCode = lang,
            acceptedEpochMs = ts,
            verifiedCheckboxKeys = keys,
            totalVerifiedSessions = count
        )
    }

    fun requireReverificationNow() {
        verifiedInCurrentProcess = false
    }

    fun eraseAllLocalConsentRecords() {
        verifiedInCurrentProcess = false
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "m636_offline_legal_consent_v1"
        private const val KEY_POLICY_VERSION = "policy_version"
        private const val KEY_LANG_CODE = "lang_code"
        private const val KEY_ACCEPTED_EPOCH_MS = "accepted_epoch_ms"
        private const val KEY_VERIFIED_KEYS = "verified_keys_csv"
        private const val KEY_TOTAL_SESSIONS = "total_verified_sessions"
    }
}
