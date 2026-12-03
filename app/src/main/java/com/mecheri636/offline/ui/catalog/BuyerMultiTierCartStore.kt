package com.mecheri636.offline.ui.catalog

import android.content.Context
import com.mecheri636.offline.data.db.BuyerCartItemEntity
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.qr.QrCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BuyerTierLine(val tierKey: String, val qtyMilli: Long)

object BuyerMultiTierCartStore {
    private const val PREFS = "mecheri636_multi_tier_cart"
    private val ORDER = listOf("A", "B", "C", "D")
    private val _version = MutableStateFlow(0)
    val version = _version.asStateFlow()
    private fun bump() { _version.value = _version.value + 1 }

    fun parseTierMap(raw: String?): LinkedHashMap<String, Long> {
        val out = LinkedHashMap<String, Long>()
        if (raw.isNullOrBlank()) return out
        raw.split("|").forEach { tok ->
            val sp = tok.split(":")
            if (sp.size == 2) {
                val k = sp[0].trim().uppercase()
                val q = sp[1].trim().toLongOrNull() ?: 0L
                if (k in ORDER && q > 0L) out[k] = q
            }
        }
        return out
    }

    fun serializeTierMap(map: Map<String, Long>): String =
        ORDER.mapNotNull { k -> (map[k] ?: 0L).takeIf { it > 0L }?.let { "$k:$it" } }.joinToString("|")

    fun computeMultiTierTotalPaise(
        basePricePaise: Long,
        pt: EmojiVisualCodec.ParsedTiers,
        tierMap: Map<String, Long>,
        bulkMinQtyMilli: Long,
        bulkPricePaise: Long
    ): Long = ORDER.sumOf { k ->
        val q = (tierMap[k] ?: 0L).coerceAtLeast(0L)
        if (q <= 0L) 0L else {
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(basePricePaise, pt, k, q, bulkMinQtyMilli, bulkPricePaise)
            SellerOperationsEngine.computeLinePaise(q, uP)
        }
    }

    fun rupeesToTierMilliQty(
        targetPaise: Long,
        basePricePaise: Long,
        pt: EmojiVisualCodec.ParsedTiers,
        tierKey: String,
        bulkMinQtyMilli: Long,
        bulkPricePaise: Long
    ): Long {
        if (targetPaise <= 0L || basePricePaise <= 0L) return 0L
        val singleP = (basePricePaise * (100L - EmojiVisualCodec.tierDiscPct(pt, tierKey))) / 100L
        if (singleP <= 0L) return 0L
        val q1 = SellerOperationsEngine.rupeesToMilliQty(targetPaise, singleP)
        val (effP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(basePricePaise, pt, tierKey, q1, bulkMinQtyMilli, bulkPricePaise)
        return if (effP in 1L until singleP) SellerOperationsEngine.rupeesToMilliQty(targetPaise, effP) else q1
    }

    fun getTierMap(ctx: Context, shopId: String, productId: Int, fallbackQtyMilli: Long): LinkedHashMap<String, Long> {
        if (fallbackQtyMilli <= 0L) return LinkedHashMap()
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val exactRaw = p.getString("${shopId}_$productId", null)
        val parsed = parseTierMap(exactRaw)
        if (parsed.isNotEmpty()) return parsed
        if (shopId != "HOME_LIST") {
            val homeParsed = parseTierMap(p.getString("HOME_LIST_$productId", null))
            if (homeParsed.isNotEmpty()) return homeParsed
        }
        val gp = ctx.getSharedPreferences("mecheri636_grades", Context.MODE_PRIVATE)
        val g = gp.getString("${shopId}_$productId", null)
            ?: gp.getString("SHOP_$productId", null)
            ?: gp.getString("HOME_LIST_$productId", "A")
            ?: "A"
        val cleanG = if (g in ORDER) g else "A"
        return linkedMapOf(cleanG to fallbackQtyMilli)
    }

    fun saveTierMap(ctx: Context, shopId: String, productId: Int, map: Map<String, Long>): Long {
        val clean = LinkedHashMap<String, Long>()
        ORDER.forEach { k -> val q = (map[k] ?: 0L).coerceAtLeast(0L); if (q > 0L) clean[k] = q }
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val gp = ctx.getSharedPreferences("mecheri636_grades", Context.MODE_PRIVATE)
        if (clean.isEmpty()) {
            p.edit().remove("${shopId}_$productId").apply()
            gp.edit().remove("${shopId}_$productId").apply()
            bump()
            return 0L
        }
        val enc = serializeTierMap(clean)
        val firstK = clean.keys.first()
        val ed = p.edit().putString("${shopId}_$productId", enc)
        if (shopId != "HOME_LIST") ed.remove("HOME_LIST_$productId")
        ed.apply()
        gp.edit().putString("${shopId}_$productId", firstK).apply()
        bump()
        return clean.values.sum()
    }

    fun setTierQty(ctx: Context, shopId: String, productId: Int, tierKey: String, newQtyMilli: Long, fallbackQtyMilli: Long = 0L): Long {
        val cur = getTierMap(ctx, shopId, productId, fallbackQtyMilli)
        if (newQtyMilli <= 0L) cur.remove(tierKey) else cur[tierKey] = newQtyMilli
        return saveTierMap(ctx, shopId, productId, cur)
    }

    fun addTierQty(ctx: Context, shopId: String, productId: Int, tierKey: String, addMilli: Long, fallbackQtyMilli: Long = 0L): Long {
        val cur = getTierMap(ctx, shopId, productId, fallbackQtyMilli)
        val nxt = ((cur[tierKey] ?: 0L) + addMilli).coerceAtLeast(0L)
        if (nxt <= 0L) cur.remove(tierKey) else cur[tierKey] = nxt
        return saveTierMap(ctx, shopId, productId, cur)
    }

    fun moveTierTo(ctx: Context, shopId: String, productId: Int, fromKey: String, toKey: String, fallbackQtyMilli: Long = 0L): Long {
        if (fromKey == toKey) return fallbackQtyMilli
        val cur = getTierMap(ctx, shopId, productId, fallbackQtyMilli)
        val moved = cur.remove(fromKey) ?: return cur.values.sum()
        cur[toKey] = (cur[toKey] ?: 0L) + moved
        return saveTierMap(ctx, shopId, productId, cur)
    }

    fun clearProduct(ctx: Context, shopId: String, productId: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("${shopId}_$productId").remove("HOME_LIST_$productId").apply()
        ctx.getSharedPreferences("mecheri636_grades", Context.MODE_PRIVATE).edit().remove("${shopId}_$productId").remove("HOME_LIST_$productId").apply()
        bump()
    }

    fun clearShop(ctx: Context, shopId: String) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = p.edit()
        p.all.keys.filter { it.startsWith("${shopId}_") || (shopId != "HOME_LIST" && it.startsWith("HOME_LIST_")) }.forEach { ed.remove(it) }
        ed.apply()
        bump()
    }

    fun resolveLines(ctx: Context, ci: BuyerCartItemEntity): List<BuyerTierLine> {
        val m = getTierMap(ctx, ci.shopId, ci.productId, ci.qtyMilli)
        return ORDER.mapNotNull { k -> m[k]?.takeIf { it > 0L }?.let { BuyerTierLine(k, it) } }
    }

    fun toQrCartLines(ctx: Context, shopId: String, ci: BuyerCartItemEntity): List<QrCodec.CartLine> {
        val m = getTierMap(ctx, shopId, ci.productId, ci.qtyMilli)
        return ORDER.mapNotNull { k -> m[k]?.takeIf { it > 0L }?.let { QrCodec.CartLine(ci.productId, it, k) } }
    }

    fun computeItemTotalPaise(ctx: Context, ci: BuyerCartItemEntity, prod: CatalogDisplayItem?): Long {
        if (prod != null && !prod.isEnabledInShop) return 0L
        val baseP = if (prod != null && prod.pricePaise > 0L) prod.pricePaise else ci.snapshotPricePaise
        val pt = EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L)
        return computeMultiTierTotalPaise(baseP, pt, getTierMap(ctx, ci.shopId, ci.productId, ci.qtyMilli), prod?.bulkMinQtyMilli ?: 0L, prod?.bulkPricePaise ?: 0L)
    }

    fun hasMismatch(ctx: Context, ci: BuyerCartItemEntity, prod: CatalogDisplayItem?): Boolean {
        val pt = EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L)
        if (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt)) return true
        val tracked = pt.hasTrackedTierStock || prod.stockQtyMilli > 0L
        return resolveLines(ctx, ci).any { ln ->
            val av = EmojiVisualCodec.isTierAvail(pt, ln.tierKey)
            val tStk = EmojiVisualCodec.tierStockMilli(pt, ln.tierKey, prod.stockQtyMilli)
            !av || (tracked && tStk > 0L && ln.qtyMilli > tStk)
        }
    }

    fun autoFixItem(ctx: Context, ci: BuyerCartItemEntity, prod: CatalogDisplayItem?): Pair<Long, Long>? {
        val pt = EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L)
        if (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt)) return null
        val tracked = pt.hasTrackedTierStock || prod.stockQtyMilli > 0L
        val next = LinkedHashMap<String, Long>()
        resolveLines(ctx, ci).forEach { ln ->
            val targetK = if (EmojiVisualCodec.isTierAvail(pt, ln.tierKey)) ln.tierKey else EmojiVisualCodec.firstAvailKey(pt)
            val tStk = EmojiVisualCodec.tierStockMilli(pt, targetK, prod.stockQtyMilli)
            val merged = (next[targetK] ?: 0L) + ln.qtyMilli
            val capped = if (tracked && tStk > 0L) minOf(merged, tStk) else merged
            if (capped > 0L) next[targetK] = capped
        }
        val tot = saveTierMap(ctx, ci.shopId, ci.productId, next)
        if (tot <= 0L) return null
        val firstK = next.keys.first()
        val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, firstK, next[firstK] ?: tot, prod.bulkMinQtyMilli, prod.bulkPricePaise)
        return tot to uP
    }
}
