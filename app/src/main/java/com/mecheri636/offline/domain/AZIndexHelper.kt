package com.mecheri636.offline.domain

import java.util.Locale

object AZIndexHelper {
    private val ORDER = (('A'..'Z').map { it.toString() } + "#")

    fun bucketLetterOf(primary: String, fallbackEn: String = ""): String {
        fun firstAscii(s: String): String? {
            val ch = s.trim().firstOrNull { it.isLetterOrDigit() } ?: return null
            return if (ch in 'A'..'Z' || ch in 'a'..'z') ch.uppercaseChar().toString() else null
        }
        return firstAscii(primary) ?: firstAscii(fallbackEn) ?: "#"
    }

    fun <T> letterCounts(
        items: List<T>,
        primaryOf: (T) -> String,
        fallbackEnOf: (T) -> String = { "" }
    ): LinkedHashMap<String, Int> {
        val raw = HashMap<String, Int>()
        items.forEach { item ->
            val key = bucketLetterOf(primaryOf(item), fallbackEnOf(item))
            raw[key] = (raw[key] ?: 0) + 1
        }
        val out = LinkedHashMap<String, Int>()
        ORDER.forEach { k -> raw[k]?.let { out[k] = it } }
        return out
    }

    fun <T> filterAndSortAZ(
        items: List<T>,
        selectedLetter: String?,
        query: String,
        primaryOf: (T) -> String,
        fallbackEnOf: (T) -> String = { "" },
        extraSearchOf: (T) -> String = { "" }
    ): List<T> {
        val q = query.trim().lowercase(Locale.US)
        return items.filter { item ->
            val p = primaryOf(item)
            val f = fallbackEnOf(item)
            val letterOk = selectedLetter.isNullOrBlank() || bucketLetterOf(p, f) == selectedLetter
            val queryOk = q.isEmpty() ||
                p.lowercase(Locale.US).contains(q) ||
                f.lowercase(Locale.US).contains(q) ||
                extraSearchOf(item).lowercase(Locale.US).contains(q)
            letterOk && queryOk
        }.sortedBy { item ->
            val p = primaryOf(item).trim()
            val f = fallbackEnOf(item).trim()
            (if (f.isNotEmpty()) f else p).lowercase(Locale.US)
        }
    }
}
