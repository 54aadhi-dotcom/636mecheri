package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec

/**
 * Pure-JVM Inverted Phonetic Index built for 10,000+ future products and dynamic seller-typed brand/slot labels.
 * - Narrows 10,000+ products down to top candidate IDs in a few milliseconds without linear scans.
 * - Automatically indexes custom labels saved inside V2 varietyTag slots (zero AI retraining needed).
 */
class PhoneticInvertedIndex private constructor(
    private val exactTokenToIds: Map<String, IntArray>,
    private val prefix3ToIds: Map<String, IntArray>,
    private val prefix2ToIds: Map<String, IntArray>,
    val indexedProductCount: Int
) {
    fun findCandidateIds(queryPhrase: String, maxCandidates: Int = 64): Set<Int> {
        val skel = TamilPhoneticNormalizer.toSkeleton(queryPhrase)
        if (skel.isBlank()) return emptySet()
        val tokens = skel.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptySet()

        val scoreById = HashMap<Int, Int>(128)

        fun addWeight(ids: IntArray?, weight: Int) {
            if (ids == null) return
            for (pid in ids) {
                scoreById[pid] = (scoreById[pid] ?: 0) + weight
            }
        }

        for (tok in tokens) {
            addWeight(exactTokenToIds[tok], 6)
            if (tok.length >= 3) {
                addWeight(prefix3ToIds[tok.substring(0, 3)], 3)
            }
            if (tok.length >= 2) {
                addWeight(prefix2ToIds[tok.substring(0, 2)], 1)
            }
        }

        val compact = skel.replace(" ", "")
        if (tokens.size > 1 && compact.length >= 3) {
            addWeight(exactTokenToIds[compact], 8)
            addWeight(prefix3ToIds[compact.substring(0, 3)], 3)
        }

        if (scoreById.size <= maxCandidates) return scoreById.keys
        return scoreById.entries
            .sortedByDescending { it.value }
            .take(maxCandidates)
            .mapTo(LinkedHashSet(maxCandidates)) { it.key }
    }

    companion object {
        fun build(
            catalog: List<CatalogDisplayItem>,
            corpusEntries: List<SttProductEntry> = emptyList()
        ): PhoneticInvertedIndex {
            val corpusById = corpusEntries.associateBy { it.productId }
            val exactMap = HashMap<String, MutableList<Int>>(catalog.size * 2)
            val pre3Map = HashMap<String, MutableList<Int>>(catalog.size)
            val pre2Map = HashMap<String, MutableList<Int>>(256)

            fun indexTokensFor(pid: Int, tokens: Set<String>) {
                for (tok in tokens) {
                    if (tok.isEmpty()) continue
                    exactMap.getOrPut(tok) { ArrayList(4) }.add(pid)
                    if (tok.length >= 3) {
                        pre3Map.getOrPut(tok.substring(0, 3)) { ArrayList(8) }.add(pid)
                    }
                    if (tok.length >= 2) {
                        pre2Map.getOrPut(tok.substring(0, 2)) { ArrayList(16) }.add(pid)
                    }
                }
            }

            fun collectSkelTokens(rawText: String, target: MutableSet<String>) {
                if (rawText.isBlank()) return
                val sk = TamilPhoneticNormalizer.toSkeleton(rawText)
                if (sk.isEmpty()) return
                sk.split(' ').forEach { t -> if (t.length >= 2) target.add(t) }
                val compact = sk.replace(" ", "")
                if (compact.length >= 3) target.add(compact)
            }

            for (prod in catalog) {
                val tokSet = HashSet<String>(16)
                collectSkelTokens(prod.nameEn, tokSet)
                collectSkelTokens(prod.nameTa, tokSet)
                if (prod.searchKeywords.isNotBlank()) {
                    prod.searchKeywords.split(',', ';', '/').forEach { collectSkelTokens(it, tokSet) }
                }

                // Index seller-typed custom brand/option labels stored in V2 varietyTag
                if (prod.varietyTag.isNotBlank()) {
                    val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
                    if (pt.variety.isNotBlank()) collectSkelTokens(pt.variety, tokSet)
                    pt.slots.values.forEach { slot ->
                        if (slot.label.isNotBlank()) collectSkelTokens(slot.label, tokSet)
                    }
                }

                // Index prebuilt 5-dialect corpus skeletons
                corpusById[prod.productId]?.let { entry ->
                    entry.skeletons.forEach { sk ->
                        sk.split(' ').forEach { t -> if (t.length >= 2) tokSet.add(t) }
                        val compact = sk.replace(" ", "")
                        if (compact.length >= 3) tokSet.add(compact)
                    }
                }

                indexTokensFor(prod.productId, tokSet)
            }

            fun freeze(src: Map<String, MutableList<Int>>): Map<String, IntArray> =
                src.mapValues { (_, list) -> list.distinct().toIntArray() }

            return PhoneticInvertedIndex(
                exactTokenToIds = freeze(exactMap),
                prefix3ToIds = freeze(pre3Map),
                prefix2ToIds = freeze(pre2Map),
                indexedProductCount = catalog.size
            )
        }
    }
}
