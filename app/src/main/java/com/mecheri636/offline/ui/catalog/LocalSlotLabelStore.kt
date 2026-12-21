package com.mecheri636.offline.ui.catalog

import android.content.Context

/**
 * 100% Brand-Free Local Label Memory:
 * - Ships ZERO third-party brand names in the APK.
 * - Remembers custom slot labels a shopkeeper personally types or speaks per category
 *   on their own device so reusing them across pack sizes takes 1 tap.
 */
object LocalSlotLabelStore {
    private const val PREFS = "mecheri636_local_slot_labels"
    private const val MAX_PER_CAT = 12

    fun normalizeLabel(raw: String): String = raw
        .trim()
        .replace("|", " ")
        .replace(":", " ")
        .replace("=", " ")
        .replace(",", " ")
        .replace(";", " ")
        .replace("~", " ")
        .replace("^", " ")
        .filter { it >= ' ' && it != '\u007F' }
        .take(18)

    fun mergeRecentLabels(existing: List<String>, newLabel: String, maxCount: Int = MAX_PER_CAT): List<String> {
        val clean = normalizeLabel(newLabel)
        if (clean.isEmpty()) return existing.take(maxCount)
        val out = ArrayList<String>(maxCount)
        out.add(clean)
        for (item in existing) {
            val c = normalizeLabel(item)
            if (c.isNotEmpty() && !c.equals(clean, ignoreCase = true) && out.size < maxCount) {
                out.add(c)
            }
        }
        return out
    }

    fun getRecentForCategory(ctx: Context, categoryCode: String): List<String> {
        val key = "cat_${categoryCode.trim().uppercase().ifBlank { "ALL" }}"
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PER_CAT)
    }

    fun rememberForCategory(ctx: Context, categoryCode: String, label: String) {
        val clean = normalizeLabel(label)
        if (clean.isEmpty()) return
        val key = "cat_${categoryCode.trim().uppercase().ifBlank { "ALL" }}"
        val merged = mergeRecentLabels(getRecentForCategory(ctx, categoryCode), clean)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(key, merged.joinToString("\n"))
            .apply()
    }
}
