package com.mecheri636.offline.voice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent

enum class VoicePluginStatus {
    COMPANION_READY,
    SYSTEM_OFFLINE_FALLBACK,
    NEEDS_COMPANION
}

/**
 * 100% Offline Intent Bridge between 636mecheri (~3.5 MB main app, ZERO mic/network permission)
 * and the optional 636mecheri Tamil Voice Companion APK (com.mecheri636.voice).
 */
object OfflineVoicePluginContract {
    const val COMPANION_PACKAGE = "com.mecheri636.voice"
    const val ACTION_RECOGNIZE = "com.mecheri636.voice.ACTION_RECOGNIZE"

    const val EXTRA_LANG = "extra_lang"
    const val EXTRA_PROMPT = "extra_prompt"
    const val EXTRA_TRANSCRIPT = "extra_transcript"
    const val EXTRA_ALTERNATIVES = "extra_alternatives"
    const val EXTRA_ENGINE_NAME = "extra_engine_name"

    fun buildCompanionIntent(langCode: String = "ta", prompt: String = ""): Intent =
        Intent(ACTION_RECOGNIZE).apply {
            setPackage(COMPANION_PACKAGE)
            putExtra(EXTRA_LANG, langCode.ifBlank { "ta" })
            if (prompt.isNotBlank()) putExtra(EXTRA_PROMPT, prompt)
        }

    fun buildSystemOfflineFallbackIntent(langCode: String = "ta", prompt: String = ""): Intent {
        val localeTag = when (langCode.trim().lowercase()) {
            "ta" -> "ta-IN"
            "hi" -> "hi-IN"
            "te" -> "te-IN"
            "kn" -> "kn-IN"
            "ml" -> "ml-IN"
            else -> "en-IN"
        }
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            if (prompt.isNotBlank()) putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        }
    }

    fun isCompanionInstalled(ctx: Context): Boolean = runCatching {
        ctx.packageManager.resolveActivity(buildCompanionIntent(), PackageManager.MATCH_DEFAULT_ONLY) != null
    }.getOrDefault(false)

    fun isSystemSpeechAvailable(ctx: Context): Boolean = runCatching {
        ctx.packageManager.resolveActivity(buildSystemOfflineFallbackIntent("en"), PackageManager.MATCH_DEFAULT_ONLY) != null
    }.getOrDefault(false)

    fun detectStatus(ctx: Context): VoicePluginStatus = when {
        isCompanionInstalled(ctx) -> VoicePluginStatus.COMPANION_READY
        isSystemSpeechAvailable(ctx) -> VoicePluginStatus.SYSTEM_OFFLINE_FALLBACK
        else -> VoicePluginStatus.NEEDS_COMPANION
    }

    fun buildBestAvailableIntent(ctx: Context, langCode: String = "ta", prompt: String = ""): Intent? =
        when (detectStatus(ctx)) {
            VoicePluginStatus.COMPANION_READY -> buildCompanionIntent(langCode, prompt)
            VoicePluginStatus.SYSTEM_OFFLINE_FALLBACK -> buildSystemOfflineFallbackIntent(langCode, prompt)
            VoicePluginStatus.NEEDS_COMPANION -> null
        }

    /**
     * Pure-JVM helper to deduplicate and prioritize transcripts returned by either the
     * Companion APK or Android RecognizerIntent.
     */
    fun normalizeTranscriptList(primary: String?, alternatives: List<String>?): List<String> {
        val out = LinkedHashSet<String>()
        primary?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        alternatives?.forEach { alt ->
            alt.trim().takeIf { it.isNotEmpty() }?.let { out.add(it) }
        }
        return out.toList()
    }

    fun extractTranscriptsFromResult(data: Intent?): List<String> {
        if (data == null) return emptyList()
        val companionPrimary = data.getStringExtra(EXTRA_TRANSCRIPT)
        val companionAlts = data.getStringArrayListExtra(EXTRA_ALTERNATIVES)
        val sysResults = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val combined = ArrayList<String>()
        if (companionAlts != null) combined.addAll(companionAlts)
        if (sysResults != null) combined.addAll(sysResults)
        return normalizeTranscriptList(companionPrimary, combined)
    }
}
