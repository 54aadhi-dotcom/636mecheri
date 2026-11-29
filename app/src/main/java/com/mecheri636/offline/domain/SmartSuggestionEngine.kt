package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.*
import com.mecheri636.offline.ui.screens.SavedShoppingTemplate

object SmartSuggestionEngine {
    val DAY_1_STAPLE_IDS = listOf(1, 3, 4, 77, 79, 61, 5, 2, 66, 68, 71, 7)
    private val stapleRank = DAY_1_STAPLE_IDS.withIndex().associate { it.value to it.index }
    private val dupRx = Regex("([a-z])\\1+")
    private val sepRx = Regex("[\\s\\-_.,/()]+")

    fun normalizeTanglish(raw: String): String {
        val s = raw.trim().lowercase().replace("aiy", "ay").replace("eiy", "ey").replace("zh", "l").replace("th", "t").replace("dh", "d")
        return sepRx.replace(dupRx.replace(s, "$1"), "")
    }

    fun matchesQuery(item: CatalogDisplayItem, rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isEmpty()) return true
        if (item.nameEn.contains(q, true) || item.nameTa.contains(q, true) || item.searchKeywords.contains(q, true) || item.varietyTag.contains(q, true) || item.productId.toString() == q) return true
        val nq = normalizeTanglish(q)
        return nq.length >= 2 && normalizeTanglish("${item.nameEn} ${item.nameTa} ${item.searchKeywords} ${item.varietyTag}").contains(nq)
    }

    fun buildBuyerScores(shopId: String, catalog: List<CatalogDisplayItem>, receipts: List<BuyerReceiptEntity>, templates: List<SavedShoppingTemplate>): Map<Int, Int> {
        val allowed = catalog.mapTo(HashSet()) { it.productId }
        val scores = HashMap<Int, Int>()
        templates.forEach { t -> t.items.forEach { (pid, _) -> if (pid in allowed) scores[pid] = (scores[pid] ?: 0) + 5 } }
        receipts.take(100).forEach { r ->
            val w = if (r.shopId == shopId) 3 else 1
            val taggedIds = extractReceiptProductIds(r.itemsSummary)
            if (taggedIds.isNotEmpty()) {
                taggedIds.forEach { pid -> if (pid in allowed) scores[pid] = (scores[pid] ?: 0) + w }
            } else {
                catalog.forEach { c ->
                    if (r.itemsSummary.contains(c.nameTa, true) || r.itemsSummary.contains(c.nameEn.substringBefore(" ("), true)) scores[c.productId] = (scores[c.productId] ?: 0) + w
                }
            }
        }
        return scores
    }

    fun formatReceiptSummary(lines: List<Pair<Int, Long>>, catalogMap: Map<Int, CatalogDisplayItem>): String {
        val ids = lines.map { it.first }.filter { it > 0 }.distinct()
        val readable = lines.take(4).joinToString(", ") { (pid, qty) ->
            val item = catalogMap[pid]
            val u = item?.unit ?: "kg"
            val qTxt = if (u == "kg") {
                when { qty < 1000L -> "${qty}g"; qty % 1000L == 0L -> "${qty / 1000L}kg"; else -> "${qty / 1000L}.${(qty % 1000L) / 100L}kg" }
            } else "${(qty / 1000L).coerceAtLeast(1L)}$u"
            "${item?.let { it.nameTa.ifBlank { it.nameEn } } ?: "#$pid"} $qTxt"
        } + if (lines.size > 4) " +${lines.size - 4}" else ""
        val base = readable.ifBlank { "${lines.size} items" }
        return if (ids.isNotEmpty()) "$base |ids:${ids.joinToString(",")}|" else base
    }

    fun extractReceiptProductIds(summary: String): Set<Int> {
        val start = summary.indexOf("|ids:")
        if (start < 0) return emptySet()
        val end = summary.indexOf('|', start + 5)
        if (end <= start + 5) return emptySet()
        return summary.substring(start + 5, end).split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    fun cleanReceiptDisplaySummary(summary: String): String = summary.substringBefore(" |ids:").trim()

    fun rankSuggestions(items: List<CatalogDisplayItem>, scores: Map<Int, Int>, rawQuery: String, limit: Int = 12, pinOrder: Boolean = false): List<CatalogDisplayItem> {
        val q = rawQuery.trim(); val nq = normalizeTanglish(q)
        val pool = if (q.isEmpty()) items else items.filter { matchesQuery(it, q) }
        return pool.sortedWith(
            compareByDescending<CatalogDisplayItem> {
                if (q.isNotEmpty() && (it.nameEn.startsWith(q, true) || it.nameTa.startsWith(q, true) || (nq.length >= 2 && normalizeTanglish(it.nameEn).startsWith(nq)))) 1 else 0
            }.thenByDescending { if (pinOrder && q.isEmpty()) 0 else (scores[it.productId] ?: 0) }.thenBy { stapleRank[it.productId] ?: Int.MAX_VALUE }.thenBy { it.productId }
        ).take(limit)
    }
}
