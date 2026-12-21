package com.mecheri636.offline.domain

import android.content.Context

/**
 * 100% Offline Personal Pronunciation Memory:
 * - Whenever a speaker uses a unique personal or village pronunciation and taps the right
 *   product picture once, this store permanently maps [spoken phonetic skeleton -> productId]
 *   locally on their phone.
 * - Pure-JVM map functions enable full Gate 0 verification without Android Context.
 */
object LocalVoiceAliasStore {
    private const val PREFS = "mecheri636_voice_aliases"
    private const val KEY_MAP = "spoken_to_pid_v1"
    private const val MAX_ENTRIES = 250

    fun canonicalKey(spokenPhrase: String): String =
        TamilPhoneticNormalizer.toSkeleton(spokenPhrase).trim()

    fun parseSerialized(raw: String): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        raw.split('\n').forEach { line ->
            val trimmed = line.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0 && eq < trimmed.lastIndex) {
                val k = trimmed.substring(0, eq).trim()
                val pid = trimmed.substring(eq + 1).trim().toIntOrNull()
                if (k.isNotEmpty() && pid != null && pid > 0) {
                    out[k] = pid
                }
            }
        }
        return out
    }

    fun serialize(map: Map<String, Int>): String =
        map.entries.take(MAX_ENTRIES).joinToString("\n") { "${it.key}=${it.value}" }

    fun learnInMap(existing: Map<String, Int>, spokenPhrase: String, productId: Int): Map<String, Int> {
        val key = canonicalKey(spokenPhrase)
        if (key.isEmpty() || productId <= 0) return existing
        val next = LinkedHashMap<String, Int>(minOf(existing.size + 1, MAX_ENTRIES))
        // Put most recently learned entry first so eviction only drops oldest unused entries
        next[key] = productId
        for ((k, v) in existing) {
            if (k != key && next.size < MAX_ENTRIES) {
                next[k] = v
            }
        }
        return next
    }

    fun lookupInMap(map: Map<String, Int>, spokenPhrase: String): Int? {
        if (map.isEmpty()) return null
        val key = canonicalKey(spokenPhrase)
        if (key.isEmpty()) return null
        return map[key] ?: map[key.replace(" ", "")]
    }

    fun getAll(ctx: Context): Map<String, Int> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MAP, "").orEmpty()
        return parseSerialized(raw)
    }

    fun learn(ctx: Context, spokenPhrase: String, productId: Int) {
        val updated = learnInMap(getAll(ctx), spokenPhrase, productId)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MAP, serialize(updated))
            .apply()
    }

    fun lookup(ctx: Context, spokenPhrase: String): Int? = lookupInMap(getAll(ctx), spokenPhrase)

    fun clearAll(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_MAP).apply()
    }
}
