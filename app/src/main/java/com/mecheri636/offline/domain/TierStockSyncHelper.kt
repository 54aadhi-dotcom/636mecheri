package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec

data class SyncedTierStockResult(
    val varietyTag: String,
    val stockQtyMilli: Long,
    val stockStatus: Int,
    val qualityGrade: String
)

object TierStockSyncHelper {
    private val VALID_TIERS = setOf("A", "B", "C", "D")
    private val CASCADE_ORDER = listOf("D", "C", "B", "A")

    fun applyDelta(
        si: SellerShopItemEntity,
        preferredTierKey: String?,
        signedDeltaMilli: Long
    ): SyncedTierStockResult {
        val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
        if (!pt.hasTrackedTierStock) {
            val nextQty = (si.stockQtyMilli + signedDeltaMilli).coerceAtLeast(0L)
            val nextStatus = when {
                nextQty <= 0L -> 0
                nextQty <= si.lowStockMilli -> 2
                else -> 1
            }
            return SyncedTierStockResult(
                varietyTag = si.varietyTag,
                stockQtyMilli = nextQty,
                stockStatus = nextStatus,
                qualityGrade = si.qualityGrade.ifBlank { "A" }
            )
        }
        var nextPt = pt
        if (signedDeltaMilli > 0L) {
            val targetKey = preferredTierKey?.takeIf { it in VALID_TIERS } ?: "A"
            nextPt = EmojiVisualCodec.addTierStock(nextPt, targetKey, signedDeltaMilli)
        } else if (signedDeltaMilli < 0L) {
            var rem = -signedDeltaMilli
            val order = buildList {
                if (preferredTierKey in VALID_TIERS) add(preferredTierKey!!)
                CASCADE_ORDER.forEach { k -> if (k !in this) add(k) }
            }
            for (k in order) {
                if (rem <= 0L) break
                val avail = EmojiVisualCodec.tierStockMilli(nextPt, k, 0L)
                if (avail > 0L) {
                    val take = minOf(avail, rem)
                    nextPt = EmojiVisualCodec.deductTierStock(nextPt, k, take)
                    rem -= take
                }
            }
        }
        var liveTot = 0L
        for (k in listOf("A", "B", "C", "D")) {
            if (EmojiVisualCodec.isTierAvail(nextPt, k)) {
                liveTot += EmojiVisualCodec.tierStockMilli(nextPt, k, 0L)
            }
        }
        val tot = liveTot.coerceAtLeast(0L)
        val st = when {
            tot <= 0L || !EmojiVisualCodec.anyTierAvail(nextPt) -> 0
            tot <= si.lowStockMilli -> 2
            else -> 1
        }
        return SyncedTierStockResult(
            varietyTag = EmojiVisualCodec.encodeParsed(nextPt).take(256),
            stockQtyMilli = tot,
            stockStatus = st,
            qualityGrade = EmojiVisualCodec.firstAvailKey(nextPt)
        )
    }

    fun extractTierKey(snapshot: String): String {
        val idx = snapshot.indexOf("[T:")
        if (idx >= 0 && idx + 3 < snapshot.length) {
            val ch = snapshot[idx + 3].uppercaseChar().toString()
            if (ch in VALID_TIERS) return ch
        }
        return EmojiVisualCodec.extractTierKeyFromSnapshot(snapshot)
    }
}
