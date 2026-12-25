package com.mecheri636.offline.ui.catalog

import android.content.Context
import com.mecheri636.offline.data.db.BuyerCartItemEntity
import com.mecheri636.offline.data.db.CatalogDisplayItem
import com.mecheri636.offline.domain.SellerOperationsEngine
import com.mecheri636.offline.qr.QrCodec
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.asStateFlow

data class BuyerTierLine(val tierKey: String, val qtyMilli: Long)

data class BuyerCartBridge(
    val shopId: String = BuyerMultiTierCartStore.HOME_SHOP_KEY,
    val isHomeList: Boolean = true,
    val onApplyMultiTier: ((productId: Int, tierMap: Map<String, Long>, basePricePaise: Long) -> Unit)? = null
)

val LocalBuyerCartBridge = staticCompositionLocalOf { BuyerCartBridge() }

object BuyerMultiTierCartStore {
    private const val PREFS = "mecheri636_multi_tier_cart"
    const val HOME_SHOP_KEY = "__HOME__"
    private val ORDER = EmojiVisualCodec.SLOT_KEYS
    fun normShop(shopId: String): String = if (shopId.isBlank() || shopId == "HOME_LIST" || shopId == HOME_SHOP_KEY) HOME_SHOP_KEY else shopId
    fun isHomeShop(shopId: String): Boolean = normShop(shopId) == HOME_SHOP_KEY

    fun capTierQty(prod: CatalogDisplayItem?, tierKey: String, desiredMilli: Long, isHomeList: Boolean): Long {
        val safeReq = desiredMilli.coerceAtLeast(0L)
        if (isHomeList || prod == null || safeReq <= 0L) return safeReq
        if (!prod.isEnabledInShop || prod.stockStatus == 0) return 0L
        val pt = EmojiVisualCodec.decode(prod.varietyTag, prod.stockQtyMilli)
        if (!EmojiVisualCodec.isTierAvail(pt, tierKey)) return 0L
        val slotUnit = EmojiVisualCodec.slotUnitFor(pt, tierKey, prod.unit)
        val slotStepMode = if (slotUnit == prod.unit) prod.unitStepMode else ""
        val cleanReq = TamilNaduUnitEngine.sanitizeQtyMilliForUnit(safeReq, slotUnit, prod.categoryCode, slotStepMode)
        val tracked = pt.hasTrackedTierStock || prod.stockQtyMilli > 0L
        if (!tracked) return cleanReq
        val tierStk = EmojiVisualCodec.tierStockMilli(pt, tierKey, prod.stockQtyMilli).coerceAtLeast(0L)
        val capped = cleanReq.coerceAtMost(tierStk)
        return if (!TamilNaduUnitEngine.isFractionalUnit(slotUnit)) (capped / 1000L) * 1000L else capped
    }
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
            val slotUnit = pt.slots[k]?.packUnit.orEmpty()
            val cleanQ = if (slotUnit.isNotBlank()) TamilNaduUnitEngine.sanitizeQtyMilliForUnit(q, slotUnit) else q
            val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(basePricePaise, pt, k, cleanQ, bulkMinQtyMilli, bulkPricePaise)
            SellerOperationsEngine.computeLinePaise(cleanQ, uP)
        }
    }

    fun rupeesToTierMilliQty(
        targetPaise: Long,
        basePricePaise: Long,
        pt: EmojiVisualCodec.ParsedTiers,
        tierKey: String,
        bulkMinQtyMilli: Long,
        bulkPricePaise: Long,
        defaultUnit: String = "kg"
    ): Long {
        if (targetPaise <= 0L) return 0L
        val singleP = EmojiVisualCodec.slotBasePricePaise(basePricePaise, pt, tierKey)
        if (singleP <= 0L) return 0L
        val slotUnit = EmojiVisualCodec.slotUnitFor(pt, tierKey, defaultUnit)
        if (!TamilNaduUnitEngine.isFractionalUnit(slotUnit)) {
            val packs1 = (targetPaise / singleP).coerceAtLeast(0L)
            if (packs1 <= 0L) return 0L
            val q1 = packs1 * 1000L
            val (effP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(basePricePaise, pt, tierKey, q1, bulkMinQtyMilli, bulkPricePaise)
            val finalPacks = if (effP in 1L until singleP) (targetPaise / effP).coerceAtLeast(packs1) else packs1
            return finalPacks * 1000L
        }
        val q1 = com.mecheri636.offline.domain.UniversalConverterEngine.rupeesToQtyMilli(targetPaise, singleP)
        val (effP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(basePricePaise, pt, tierKey, q1, bulkMinQtyMilli, bulkPricePaise)
        return if (effP in 1L until singleP) com.mecheri636.offline.domain.UniversalConverterEngine.rupeesToQtyMilli(targetPaise, effP) else q1
    }

    fun getExistingTotal(ctx: Context, shopId: String, productId: Int): Long {
        val ns = normShop(shopId)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = p.getString("${ns}_$productId", null)
            ?: if (ns == HOME_SHOP_KEY) p.getString("HOME_LIST_$productId", null) else null
        return parseTierMap(raw).values.sum()
    }

    fun getTierMap(ctx: Context, shopId: String, productId: Int, fallbackQtyMilli: Long): LinkedHashMap<String, Long> {
        if (fallbackQtyMilli <= 0L) return LinkedHashMap()
        val ns = normShop(shopId)
        if (ns == HOME_SHOP_KEY) return linkedMapOf("A" to fallbackQtyMilli)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val exactRaw = p.getString("${ns}_$productId", null)
            ?: if (ns == HOME_SHOP_KEY) p.getString("HOME_LIST_$productId", null) else null
        val parsed = parseTierMap(exactRaw)
        if (parsed.isNotEmpty()) return parsed
        val gp = ctx.getSharedPreferences("mecheri636_grades", Context.MODE_PRIVATE)
        val g = gp.getString("${ns}_$productId", null)
            ?: gp.getString("SHOP_$productId", null)
            ?: gp.getString("${HOME_SHOP_KEY}_$productId", null)
            ?: gp.getString("HOME_LIST_$productId", "A")
            ?: "A"
        val cleanG = if (g in ORDER) g else "A"
        return linkedMapOf(cleanG to fallbackQtyMilli)
    }

    fun saveTierMap(ctx: Context, shopId: String, productId: Int, map: Map<String, Long>): Long {
        val ns = normShop(shopId)
        val clean = LinkedHashMap<String, Long>()
        if (ns == HOME_SHOP_KEY) {
            val tot = map.values.filter { it > 0L }.sum()
            if (tot > 0L) clean["A"] = tot
        } else {
            ORDER.forEach { k -> val q = (map[k] ?: 0L).coerceAtLeast(0L); if (q > 0L) clean[k] = q }
        }
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val gp = ctx.getSharedPreferences("mecheri636_grades", Context.MODE_PRIVATE)
        if (clean.isEmpty()) {
            p.edit().remove("${ns}_$productId").apply()
            gp.edit().remove("${ns}_$productId").apply()
            bump()
            return 0L
        }
        val enc = serializeTierMap(clean)
        val firstK = clean.keys.first()
        val ed = p.edit().putString("${ns}_$productId", enc)
        if (ns == HOME_SHOP_KEY) ed.remove("HOME_LIST_$productId")
        ed.apply()
        gp.edit().putString("${ns}_$productId", firstK).apply()
        bump()
        return clean.values.sum()
    }

    fun migrateShopTiers(
        ctx: Context,
        fromShopId: String,
        toShopId: String,
        productIds: List<Int>,
        unitMapByProduct: Map<Int, Pair<String, String>> = emptyMap()
    ) {
        val src = normShop(fromShopId); val dst = normShop(toShopId)
        if (src == dst || productIds.isEmpty()) return
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = p.edit()
        productIds.forEach { pid ->
            val raw = p.getString("${src}_$pid", null)
                ?: if (src == HOME_SHOP_KEY) p.getString("HOME_LIST_$pid", null) else null
            if (!raw.isNullOrBlank()) {
                val unitPair = unitMapByProduct[pid]
                val finalRaw = if (unitPair != null && !unitPair.first.equals(unitPair.second, ignoreCase = true)) {
                    val converted = LinkedHashMap<String, Long>()
                    parseTierMap(raw).forEach { (k, q) ->
                        val cq = TamilNaduUnitEngine.convertQtyAcrossUnits(q, unitPair.first, unitPair.second)
                        if (cq > 0L) converted[k] = cq
                    }
                    serializeTierMap(converted)
                } else raw
                if (finalRaw.isNotBlank()) ed.putString("${dst}_$pid", finalRaw)
                ed.remove("${src}_$pid")
                if (src == HOME_SHOP_KEY) ed.remove("HOME_LIST_$pid")
            }
        }
        ed.apply(); bump()
    }

    fun snapshotShopTiers(ctx: Context, shopId: String): Map<Int, String> {
        val ns = normShop(shopId)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val out = LinkedHashMap<Int, String>()
        val prefix = "${ns}_"
        p.all.forEach { (k, v) ->
            if (k.startsWith(prefix) && v is String && v.isNotBlank()) {
                k.removePrefix(prefix).toIntOrNull()?.let { pid -> out[pid] = v }
            }
        }
        return out
    }

    fun restoreShopTiers(ctx: Context, shopId: String, snapshot: Map<Int, String>) {
        val ns = normShop(shopId)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = p.edit()
        val prefix = "${ns}_"
        p.all.keys.filter { it.startsWith(prefix) }.forEach { ed.remove(it) }
        snapshot.forEach { (pid, raw) -> ed.putString("${ns}_$pid", raw) }
        ed.apply(); bump()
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

    fun moveTierTo(
        ctx: Context,
        shopId: String,
        productId: Int,
        fromKey: String,
        toKey: String,
        fallbackQtyMilli: Long = 0L,
        fromUnit: String = "",
        toUnit: String = ""
    ): Long {
        if (fromKey == toKey) return fallbackQtyMilli
        val cur = getTierMap(ctx, shopId, productId, fallbackQtyMilli)
        val moved = cur.remove(fromKey) ?: return cur.values.sum()
        val adjMoved = if (fromUnit.isNotBlank() && toUnit.isNotBlank()) {
            TamilNaduUnitEngine.convertQtyAcrossUnits(moved, fromUnit, toUnit)
        } else moved
        cur[toKey] = (cur[toKey] ?: 0L) + adjMoved
        return saveTierMap(ctx, shopId, productId, cur)
    }

    fun clearProduct(ctx: Context, shopId: String, productId: Int) {
        val ns = normShop(shopId)
        val ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("${ns}_$productId")
        val ged = ctx.getSharedPreferences("mecheri636_grades", Context.MODE_PRIVATE).edit().remove("${ns}_$productId")
        if (ns == HOME_SHOP_KEY) { ed.remove("HOME_LIST_$productId"); ged.remove("HOME_LIST_$productId") }
        ed.apply(); ged.apply(); bump()
    }

    fun clearShop(ctx: Context, shopId: String) {
        val ns = normShop(shopId)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = p.edit()
        p.all.keys.filter { it.startsWith("${ns}_") || (ns == HOME_SHOP_KEY && it.startsWith("HOME_LIST_")) }.forEach { ed.remove(it) }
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
            val sUnit = EmojiVisualCodec.slotUnitFor(pt, ln.tierKey, prod.unit)
            val sMode = if (sUnit == prod.unit) prod.unitStepMode else ""
            val cleanQ = TamilNaduUnitEngine.sanitizeQtyMilliForUnit(ln.qtyMilli, sUnit, prod.categoryCode, sMode)
            !av || (tracked && ln.qtyMilli > tStk) || (cleanQ != ln.qtyMilli)
        }
    }

    fun autoFixItem(ctx: Context, ci: BuyerCartItemEntity, prod: CatalogDisplayItem?): Pair<Long, Long>? {
        val pt = EmojiVisualCodec.decode(prod?.varietyTag.orEmpty(), prod?.stockQtyMilli ?: 0L)
        if (prod == null || !prod.isEnabledInShop || prod.stockStatus == 0 || !EmojiVisualCodec.anyTierAvail(pt)) return null
        val tracked = pt.hasTrackedTierStock || prod.stockQtyMilli > 0L
        val next = LinkedHashMap<String, Long>()
        resolveLines(ctx, ci).forEach { ln ->
            val srcUnit = EmojiVisualCodec.slotUnitFor(pt, ln.tierKey, prod.unit)
            val targetK = if (EmojiVisualCodec.isTierAvail(pt, ln.tierKey)) ln.tierKey else EmojiVisualCodec.firstAvailKey(pt)
            val dstUnit = EmojiVisualCodec.slotUnitFor(pt, targetK, prod.unit)
            val dstMode = if (dstUnit == prod.unit) prod.unitStepMode else ""
            val effSrcUnit = if (TamilNaduUnitEngine.isFixedPackUnit(srcUnit) && ln.qtyMilli in 1L..999L && TamilNaduUnitEngine.isFractionalUnit(prod.unit)) prod.unit else srcUnit
            val converted = TamilNaduUnitEngine.convertQtyAcrossUnits(ln.qtyMilli, effSrcUnit, dstUnit, prod.categoryCode, dstMode)
            val tStk = EmojiVisualCodec.tierStockMilli(pt, targetK, prod.stockQtyMilli)
            val merged = (next[targetK] ?: 0L) + converted
            val cappedRaw = if (tracked) minOf(merged, tStk) else merged
            val capped = if (!TamilNaduUnitEngine.isFractionalUnit(dstUnit)) (cappedRaw / 1000L) * 1000L else cappedRaw
            if (capped > 0L) next[targetK] = capped
        }
        val tot = saveTierMap(ctx, ci.shopId, ci.productId, next)
        if (tot <= 0L) return null
        val firstK = next.keys.first()
        val (uP, _) = EmojiVisualCodec.unitPriceWithBulkPaise(prod.pricePaise, pt, firstK, next[firstK] ?: tot, prod.bulkMinQtyMilli, prod.bulkPricePaise)
        return tot to uP
    }
}
