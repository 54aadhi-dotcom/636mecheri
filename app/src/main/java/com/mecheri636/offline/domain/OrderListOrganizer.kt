package com.mecheri636.offline.domain

import java.text.Collator
import java.util.Locale

enum class OrderSortMode {
    CATEGORY,
    NAME,
    PRICE_DESC,
    PRICE_ASC,
    QTY_DESC
}

enum class BuyerCartFilter {
    ALL,
    NEEDS_FIX,
    ACTIVE,
    PAUSED
}

enum class SellerPackFilter {
    REMAINING,
    PACKED,
    ISSUES,
    ALL
}

data class OrderCategoryGroup<T>(
    val categoryCode: String,
    val categoryLabel: String,
    val items: List<T>,
    val totalPaise: Long,
    val secondaryCount: Int = 0
)

object OrderListOrganizer {

    private fun tamilBaseInitial(text: String): String? {
        val trimmed = text.trim()
        for (ch in trimmed) {
            val code = ch.code
            // Tamil independent vowels (அ..ஔ) and base consonants (க..ஹ)
            if (code in 0x0B85..0x0B94 || code in 0x0B95..0x0BB9) {
                return ch.toString()
            }
        }
        return null
    }

    fun firstGraphemeCluster(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        var i = 0
        while (i < trimmed.length) {
            val cp = trimmed.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (Character.isLetterOrDigit(cp)) {
                var end = i + charCount
                while (end < trimmed.length) {
                    val nextCp = trimmed.codePointAt(end)
                    val type = Character.getType(nextCp)
                    if (type == Character.NON_SPACING_MARK.toInt() ||
                        type == Character.COMBINING_SPACING_MARK.toInt() ||
                        type == Character.ENCLOSING_MARK.toInt()
                    ) {
                        end += Character.charCount(nextCp)
                    } else {
                        break
                    }
                }
                return trimmed.substring(i, end)
            }
            i += charCount
        }
        return ""
    }

    fun scriptBucketOf(localizedName: String, fallbackEn: String, langCode: String): String {
        val lc = langCode.lowercase(Locale.ROOT)
        if (lc == "ta") {
            tamilBaseInitial(localizedName)?.let { return it }
        }
        if (lc == "en") {
            val c = localizedName.trim().firstOrNull { it.isLetterOrDigit() }
                ?: fallbackEn.trim().firstOrNull { it.isLetterOrDigit() }
            return if (c != null && (c in 'A'..'Z' || c in 'a'..'z')) c.uppercaseChar().toString() else "#"
        }
        val g = firstGraphemeCluster(localizedName)
        if (g.isNotEmpty()) {
            val first = g[0]
            return if (first in 'a'..'z' || first in 'A'..'Z') first.uppercaseChar().toString() else g
        }
        val fb = firstGraphemeCluster(fallbackEn)
        if (fb.isNotEmpty()) {
            val first = fb[0]
            return if (first in 'a'..'z' || first in 'A'..'Z') first.uppercaseChar().toString() else fb
        }
        return "#"
    }

    private fun collatorFor(langCode: String): Collator =
        Collator.getInstance(Locale.forLanguageTag(langCode.ifBlank { "en" })).apply {
            strength = Collator.PRIMARY
        }

    fun <T> scriptBuckets(
        items: List<T>,
        langCode: String,
        localizedNameOf: (T) -> String,
        fallbackEnOf: (T) -> String
    ): LinkedHashMap<String, Int> {
        val counts = HashMap<String, Int>()
        items.forEach { item ->
            val key = scriptBucketOf(localizedNameOf(item), fallbackEnOf(item), langCode)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val col = collatorFor(langCode)
        val sortedKeys = counts.keys.sortedWith(Comparator { a, b ->
            when {
                a == "#" && b == "#" -> 0
                a == "#" -> 1
                b == "#" -> -1
                else -> col.compare(a, b)
            }
        })
        val out = LinkedHashMap<String, Int>()
        sortedKeys.forEach { k -> out[k] = counts[k] ?: 0 }
        return out
    }

    fun <T> filterAndSort(
        items: List<T>,
        langCode: String,
        query: String,
        selectedBucket: String?,
        selectedCategoryCode: String?,
        sortMode: OrderSortMode,
        localizedNameOf: (T) -> String,
        nameEnOf: (T) -> String,
        nameTaOf: (T) -> String,
        categoryCodeOf: (T) -> String,
        categoryLabelOf: (T) -> String,
        lineTotalPaiseOf: (T) -> Long,
        qtyMilliOf: (T) -> Long,
        keywordsOf: (T) -> String = { "" }
    ): List<T> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = items.filter { item ->
            val loc = localizedNameOf(item)
            val en = nameEnOf(item)
            val ta = nameTaOf(item)
            val catCode = categoryCodeOf(item)
            val catLbl = categoryLabelOf(item)
            val bucketOk = selectedBucket.isNullOrBlank() ||
                scriptBucketOf(loc, en, langCode) == selectedBucket
            val catOk = selectedCategoryCode.isNullOrBlank() || catCode == selectedCategoryCode
            val queryOk = q.isEmpty() ||
                loc.lowercase(Locale.ROOT).contains(q) ||
                en.lowercase(Locale.ROOT).contains(q) ||
                ta.lowercase(Locale.ROOT).contains(q) ||
                catLbl.lowercase(Locale.ROOT).contains(q) ||
                keywordsOf(item).lowercase(Locale.ROOT).contains(q)
            bucketOk && catOk && queryOk
        }

        val col = collatorFor(langCode)
        return when (sortMode) {
            OrderSortMode.CATEGORY -> filtered.sortedWith(Comparator { a, b ->
                val c = col.compare(categoryLabelOf(a), categoryLabelOf(b))
                if (c != 0) c else col.compare(localizedNameOf(a), localizedNameOf(b))
            })
            OrderSortMode.NAME -> filtered.sortedWith(Comparator { a, b ->
                col.compare(localizedNameOf(a), localizedNameOf(b))
            })
            OrderSortMode.PRICE_DESC -> filtered.sortedWith(Comparator { a, b ->
                val p = lineTotalPaiseOf(b).compareTo(lineTotalPaiseOf(a))
                if (p != 0) p else col.compare(localizedNameOf(a), localizedNameOf(b))
            })
            OrderSortMode.PRICE_ASC -> filtered.sortedWith(Comparator { a, b ->
                val p = lineTotalPaiseOf(a).compareTo(lineTotalPaiseOf(b))
                if (p != 0) p else col.compare(localizedNameOf(a), localizedNameOf(b))
            })
            OrderSortMode.QTY_DESC -> filtered.sortedWith(Comparator { a, b ->
                val qCmp = qtyMilliOf(b).compareTo(qtyMilliOf(a))
                if (qCmp != 0) qCmp else col.compare(localizedNameOf(a), localizedNameOf(b))
            })
        }
    }

    fun <T> groupByCategory(
        items: List<T>,
        langCode: String,
        categoryCodeOf: (T) -> String,
        categoryLabelOf: (T) -> String,
        lineTotalPaiseOf: (T) -> Long,
        secondaryCountPredicate: (T) -> Boolean = { true }
    ): List<OrderCategoryGroup<T>> {
        if (items.isEmpty()) return emptyList()
        val map = LinkedHashMap<String, MutableList<T>>()
        val labelMap = HashMap<String, String>()
        items.forEach { item ->
            val code = categoryCodeOf(item).ifBlank { "CUSTOM" }
            map.getOrPut(code) { ArrayList() }.add(item)
            if (!labelMap.containsKey(code)) {
                labelMap[code] = categoryLabelOf(item).ifBlank { code }
            }
        }
        val col = collatorFor(langCode)
        return map.entries.map { (code, list) ->
            OrderCategoryGroup(
                categoryCode = code,
                categoryLabel = labelMap[code] ?: code,
                items = list,
                totalPaise = list.sumOf(lineTotalPaiseOf),
                secondaryCount = list.count(secondaryCountPredicate)
            )
        }.sortedWith(Comparator { a, b -> col.compare(a.categoryLabel, b.categoryLabel) })
    }
}
