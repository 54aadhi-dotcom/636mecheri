package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec

data class SyncedTierStockResult(
    val varietyTag: String,
    val stockQtyMilli: Long,
    val stockStatus: Int,
    val qualityGrade: String
)

/**
 * Pure-JVM 10-slot (A..J) stock deduction & void-restoration helper.
 * - Never marks untracked items (stockQtyMilli == 0 & !hasTrackedTierStock) as Sold Out.
 * - In V2 multi-brand/multi-pack slots, deducts strictly from the sold slot key when specified.
 * - Preserves legacy D->C->B->A cascade when preferredTierKey is null (e.g. unattributed waste).
 * - Sums all active slots A..J cleanly without truncating E..J.
 */
object TierStockSyncHelper {
    private val VALID_TIERS: Set<String> = EmojiVisualCodec.SLOT_KEYS.toSet()
    private val LEGACY_CASCADE_ORDER: List<String> = listOf("D", "C", "B", "A")

    fun applyDelta(
        si: SellerShopItemEntity,
        preferredTierKey: String?,
        signedDeltaMilli: Long
    ): SyncedTierStockResult {
        val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
        if (!pt.hasTrackedTierStock) {
            if (si.stockQtyMilli <= 0L) {
                return SyncedTierStockResult(
                    varietyTag = si.varietyTag,
                    stockQtyMilli = 0L,
                    stockStatus = if (si.stockStatus == 0) 0 else 1,
                    qualityGrade = si.qualityGrade.ifBlank { "A" }
                )
            }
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

        val explicitKey = preferredTierKey?.trim()?.uppercase()?.takeIf { it in VALID_TIERS }
        var nextPt = pt

        if (signedDeltaMilli > 0L) {
            val targetKey = explicitKey ?: EmojiVisualCodec.firstAvailKey(pt)
            nextPt = EmojiVisualCodec.addTierStock(nextPt, targetKey, signedDeltaMilli)
        } else if (signedDeltaMilli < 0L) {
            val deductQty = -signedDeltaMilli
            if (nextPt.isV2 && explicitKey != null) {
                nextPt = EmojiVisualCodec.deductTierStock(nextPt, explicitKey, deductQty)
            } else {
                var rem = deductQty
                val cascade = if (nextPt.isV2) {
                    EmojiVisualCodec.activeSlotKeys(nextPt).reversed()
                } else {
                    LEGACY_CASCADE_ORDER
                }
                val order = buildList {
                    if (explicitKey != null) add(explicitKey)
                    cascade.forEach { k -> if (k !in this) add(k) }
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
        }

        val activeKeys = EmojiVisualCodec.activeSlotKeys(nextPt)
        var liveTot = 0L
        for (k in activeKeys) {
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
            varietyTag = EmojiVisualCodec.encodeParsed(nextPt).take(640),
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
        val fallback = EmojiVisualCodec.extractTierKeyFromSnapshot(snapshot).uppercase()
        return if (fallback in VALID_TIERS) fallback else "A"
    }
}
