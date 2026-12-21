package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.BuyerShopVariantEntity
import com.mecheri636.offline.data.db.SellerProductVariantEntity
import com.mecheri636.offline.data.db.SellerShopItemEntity
import com.mecheri636.offline.ui.catalog.EmojiVisualCodec
import com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine

data class VariantParentRollup(
    val minLivePricePaise: Long,
    val totalTrackedStockMilli: Long,
    val stockStatus: Int
)

data class VariantBaleEntityBreakResult(
    val updatedBale: SellerProductVariantEntity,
    val updatedSinglePack: SellerProductVariantEntity,
    val balesBroken: Int,
    val singlePacksAdded: Int
)

/**
 * Pure-JVM bridge between Room SQLite v5 variant entities and ProductVariantEngine.
 * - Migrates legacy varietyTag (plain, V1 A..D, V2 A..J) into relational rows with zero data loss.
 * - Extracts explicit variantCode (1..65535) or [V:123] snapshot marker; returns 0 for legacy items.
 * - Performs single-pass atomic stock deduction/restore without ever marking untracked items Sold Out.
 */
object VariantMigrationAndStockHelper {
    private val SNAPSHOT_VARIANT_REGEX = Regex("\\[V:(\\d{1,5})\\]")

    fun extractVariantCode(snapshot: String, explicitVariantCode: Int = 0): Int {
        if (ProductVariantEngine.isValidVariantCode(explicitVariantCode)) return explicitVariantCode
        val m = SNAPSHOT_VARIANT_REGEX.find(snapshot) ?: return 0
        val parsed = m.groupValues[1].toIntOrNull() ?: return 0
        return if (ProductVariantEngine.isValidVariantCode(parsed)) parsed else 0
    }

    fun formatSnapshotVariantTag(variantCode: Int): String =
        if (ProductVariantEngine.isValidVariantCode(variantCode)) " [V:$variantCode]" else ""

    fun toSpec(e: SellerProductVariantEntity): ProductVariantSpec = ProductVariantSpec(
        variantCode = e.variantCode,
        productId = e.productId,
        subType = VariantSubType.fromCode(e.subTypeCode),
        brandName = e.brandName,
        variantStyle = e.variantStyle,
        packMode = VariantPackMode.fromCode(e.packModeCode),
        measure = CanonicalMeasure.fromCode(e.measureCode),
        unitNetMilli = e.unitNetMilli,
        packCount = e.packCount,
        sellingPricePaise = e.sellingPricePaise,
        costPricePaise = e.costPricePaise,
        stockTracked = e.stockTracked,
        stockQtyMilli = e.stockQtyMilli,
        isAvailable = e.isAvailable,
        sortOrder = e.sortOrder
    )

    fun toSpec(e: BuyerShopVariantEntity): ProductVariantSpec = ProductVariantSpec(
        variantCode = e.variantCode,
        productId = e.productId,
        subType = VariantSubType.fromCode(e.subTypeCode),
        brandName = e.brandName,
        variantStyle = e.variantStyle,
        packMode = VariantPackMode.fromCode(e.packModeCode),
        measure = CanonicalMeasure.fromCode(e.measureCode),
        unitNetMilli = e.unitNetMilli,
        packCount = e.packCount,
        sellingPricePaise = e.sellingPricePaise,
        costPricePaise = 0L,
        stockTracked = e.stockTracked,
        stockQtyMilli = e.stockQtyMilli,
        isAvailable = e.isAvailable,
        sortOrder = e.sortOrder
    )

    fun toSellerEntity(
        spec: ProductVariantSpec,
        updatedAt: Long,
        existingVariantId: Long = 0L,
        customDisplayLabel: String = ""
    ): SellerProductVariantEntity {
        val label = customDisplayLabel.trim().ifBlank { ProductVariantEngine.formatPackSpecLabel(spec) }
        return SellerProductVariantEntity(
            variantId = existingVariantId,
            productId = spec.productId,
            variantCode = spec.variantCode.coerceIn(ProductVariantEngine.MIN_VARIANT_CODE, ProductVariantEngine.MAX_VARIANT_CODE),
            subTypeCode = spec.subType.code,
            brandName = spec.brandName.trim(),
            variantStyle = spec.variantStyle.trim(),
            packModeCode = spec.packMode.code,
            measureCode = spec.measure.code,
            unitNetMilli = spec.unitNetMilli.coerceAtLeast(1L),
            packCount = spec.packCount.coerceAtLeast(1),
            displayLabel = label,
            sellingPricePaise = spec.sellingPricePaise.coerceAtLeast(0L),
            costPricePaise = spec.costPricePaise.coerceAtLeast(0L),
            stockTracked = spec.stockTracked,
            stockQtyMilli = spec.stockQtyMilli.coerceAtLeast(0L),
            isAvailable = spec.isAvailable,
            sortOrder = spec.sortOrder,
            updatedAt = updatedAt
        )
    }

    fun toBuyerEntity(
        shopId: String,
        spec: ProductVariantSpec,
        updatedAt: Long,
        customDisplayLabel: String = ""
    ): BuyerShopVariantEntity {
        val label = customDisplayLabel.trim().ifBlank { ProductVariantEngine.formatPackSpecLabel(spec) }
        return BuyerShopVariantEntity(
            shopId = shopId,
            productId = spec.productId,
            variantCode = spec.variantCode.coerceIn(ProductVariantEngine.MIN_VARIANT_CODE, ProductVariantEngine.MAX_VARIANT_CODE),
            subTypeCode = spec.subType.code,
            brandName = spec.brandName.trim(),
            variantStyle = spec.variantStyle.trim(),
            packModeCode = spec.packMode.code,
            measureCode = spec.measure.code,
            unitNetMilli = spec.unitNetMilli.coerceAtLeast(1L),
            packCount = spec.packCount.coerceAtLeast(1),
            displayLabel = label,
            sellingPricePaise = spec.sellingPricePaise.coerceAtLeast(0L),
            stockTracked = spec.stockTracked,
            stockQtyMilli = spec.stockQtyMilli.coerceAtLeast(0L),
            isAvailable = spec.isAvailable,
            sortOrder = spec.sortOrder,
            updatedAt = updatedAt
        )
    }

    fun inferPackModeAndMeasure(unitRaw: String): Triple<VariantPackMode, CanonicalMeasure, Long> {
        val u = unitRaw.trim()
        return when {
            u == "kg" -> Triple(VariantPackMode.LOOSE_WEIGHT, CanonicalMeasure.WEIGHT, 1000L)
            u == "L" -> Triple(VariantPackMode.LOOSE_LIQUID, CanonicalMeasure.VOLUME, 1000L)
            TamilNaduUnitEngine.isWeightPackUnit(u) -> Triple(
                VariantPackMode.SINGLE_PACK,
                CanonicalMeasure.WEIGHT,
                TamilNaduUnitEngine.packUnitToMilli(u).coerceAtLeast(1L)
            )
            TamilNaduUnitEngine.isVolumePackUnit(u) -> Triple(
                VariantPackMode.SINGLE_PACK,
                CanonicalMeasure.VOLUME,
                TamilNaduUnitEngine.packUnitToMilli(u).coerceAtLeast(1L)
            )
            else -> Triple(VariantPackMode.COUNT_WHOLE, CanonicalMeasure.COUNT, 1000L)
        }
    }

    /**
     * Lossless one-time conversion from legacy SellerShopItemEntity (plain, V1 A..D, or V2 A..J)
     * into relational SellerProductVariantEntity rows.
     */
    fun migrateLegacyItemToVariants(
        si: SellerShopItemEntity,
        defaultUnit: String,
        now: Long,
        subType: VariantSubType = VariantSubType.STANDARD
    ): List<SellerProductVariantEntity> {
        val pt = EmojiVisualCodec.decode(si.varietyTag, si.stockQtyMilli)
        if (!pt.isV2) {
            val hasExtraLegacyTiers = pt.b.isAvail || pt.b.pct > 0 || pt.b.stockMilli > 0L ||
                pt.c.isAvail || pt.c.pct > 0 || pt.c.stockMilli > 0L ||
                pt.d.isAvail || pt.d.pct > 0 || pt.d.stockMilli > 0L

            if (!hasExtraLegacyTiers) {
                val (mode, measure, netMilli) = inferPackModeAndMeasure(defaultUnit)
                val tracked = pt.hasTrackedTierStock || si.stockQtyMilli > 0L
                val avail = si.stockStatus > 0 && (!tracked || si.stockQtyMilli > 0L)
                val spec = ProductVariantSpec(
                    variantCode = 1,
                    productId = si.productId,
                    subType = subType,
                    brandName = pt.variety.trim(),
                    variantStyle = "",
                    packMode = mode,
                    measure = measure,
                    unitNetMilli = netMilli,
                    packCount = 1,
                    sellingPricePaise = si.pricePaise.coerceAtLeast(0L),
                    costPricePaise = si.costPricePaise.coerceAtLeast(0L),
                    stockTracked = tracked,
                    stockQtyMilli = if (tracked) si.stockQtyMilli.coerceAtLeast(0L) else 0L,
                    isAvailable = avail,
                    sortOrder = 1
                )
                return listOf(toSellerEntity(spec, now))
            }

            val keys = listOf("A", "B", "C", "D")
            val (mode, measure, netMilli) = inferPackModeAndMeasure(defaultUnit)
            val rows = ArrayList<SellerProductVariantEntity>(4)
            keys.forEachIndexed { idx, k ->
                val active = k == "A" ||
                    (k == "B" && (pt.b.isAvail || pt.b.pct > 0 || pt.b.stockMilli > 0L)) ||
                    (k == "C" && (pt.c.isAvail || pt.c.pct > 0 || pt.c.stockMilli > 0L)) ||
                    (k == "D" && (pt.d.isAvail || pt.d.pct > 0 || pt.d.stockMilli > 0L))
                if (!active) return@forEachIndexed
                val price = EmojiVisualCodec.slotBasePricePaise(si.pricePaise, pt, k)
                val stk = if (pt.hasTrackedTierStock) EmojiVisualCodec.tierStockMilli(pt, k, 0L) else if (k == "A") si.stockQtyMilli else 0L
                val tracked = pt.hasTrackedTierStock || stk > 0L
                val avail = EmojiVisualCodec.isTierAvail(pt, k) && si.stockStatus > 0
                val spec = ProductVariantSpec(
                    variantCode = idx + 1,
                    productId = si.productId,
                    subType = subType,
                    brandName = pt.variety.trim(),
                    variantStyle = "Grade $k",
                    packMode = mode,
                    measure = measure,
                    unitNetMilli = netMilli,
                    packCount = 1,
                    sellingPricePaise = price,
                    costPricePaise = si.costPricePaise.coerceAtLeast(0L),
                    stockTracked = tracked,
                    stockQtyMilli = if (tracked) stk.coerceAtLeast(0L) else 0L,
                    isAvailable = avail,
                    sortOrder = idx + 1
                )
                rows += toSellerEntity(spec, now)
            }
            return rows
        }

        val activeKeys = EmojiVisualCodec.activeSlotKeys(pt)
        return activeKeys.mapIndexed { idx, k ->
            val u = EmojiVisualCodec.slotUnitFor(pt, k, defaultUnit)
            val (mode, measure, netMilli) = inferPackModeAndMeasure(u)
            val price = EmojiVisualCodec.slotBasePricePaise(si.pricePaise, pt, k)
            val lbl = EmojiVisualCodec.slotLabelFor(pt, k).trim()
            val stk = if (pt.hasTrackedTierStock) EmojiVisualCodec.tierStockMilli(pt, k, 0L) else 0L
            val tracked = pt.hasTrackedTierStock || stk > 0L
            val avail = EmojiVisualCodec.isTierAvail(pt, k) && si.stockStatus > 0
            val spec = ProductVariantSpec(
                variantCode = idx + 1,
                productId = si.productId,
                subType = subType,
                brandName = lbl.ifBlank { pt.variety.trim() },
                variantStyle = if (lbl.isNotBlank() && pt.variety.isNotBlank() && !lbl.equals(pt.variety, true)) pt.variety.trim() else "",
                packMode = mode,
                measure = measure,
                unitNetMilli = netMilli,
                packCount = 1,
                sellingPricePaise = price,
                costPricePaise = si.costPricePaise.coerceAtLeast(0L),
                stockTracked = tracked,
                stockQtyMilli = if (tracked) stk.coerceAtLeast(0L) else 0L,
                isAvailable = avail,
                sortOrder = idx + 1
            )
            toSellerEntity(spec, now)
        }
    }

    fun applyVariantDelta(
        entity: SellerProductVariantEntity,
        signedDeltaMilli: Long,
        now: Long
    ): SellerProductVariantEntity {
        val nextSpec = ProductVariantEngine.applyStockDelta(toSpec(entity), signedDeltaMilli)
        return entity.copy(
            stockQtyMilli = nextSpec.stockQtyMilli,
            isAvailable = nextSpec.isAvailable,
            updatedAt = now
        )
    }

    fun breakBaleEntities(
        bale: SellerProductVariantEntity,
        singlePack: SellerProductVariantEntity,
        balesToBreak: Int,
        now: Long
    ): Result<VariantBaleEntityBreakResult> {
        val res = ProductVariantEngine.breakBaleToSinglePacks(toSpec(bale), toSpec(singlePack), balesToBreak)
        return res.map { br ->
            VariantBaleEntityBreakResult(
                updatedBale = bale.copy(
                    stockQtyMilli = br.updatedBale.stockQtyMilli,
                    isAvailable = br.updatedBale.isAvailable,
                    updatedAt = now
                ),
                updatedSinglePack = singlePack.copy(
                    stockTracked = br.updatedSinglePack.stockTracked,
                    stockQtyMilli = br.updatedSinglePack.stockQtyMilli,
                    isAvailable = br.updatedSinglePack.isAvailable,
                    updatedAt = now
                ),
                balesBroken = br.balesBroken,
                singlePacksAdded = br.singlePacksAdded
            )
        }
    }

    fun computeParentRollup(
        variants: List<SellerProductVariantEntity>,
        lowStockMilli: Long
    ): VariantParentRollup {
        if (variants.isEmpty()) {
            return VariantParentRollup(0L, 0L, 0)
        }
        val live = variants.filter { it.isAvailable }
        val minPrice = live.mapNotNull { it.sellingPricePaise.takeIf { p -> p > 0L } }.minOrNull()
            ?: variants.mapNotNull { it.sellingPricePaise.takeIf { p -> p > 0L } }.minOrNull()
            ?: 0L
        val trackedLive = live.filter { it.stockTracked }
        val hasUntrackedLive = live.any { !it.stockTracked }
        val trackedSum = trackedLive.sumOf { it.stockQtyMilli.coerceAtLeast(0L) }
        val status = when {
            live.isEmpty() -> 0
            !hasUntrackedLive && trackedLive.isNotEmpty() && trackedSum <= lowStockMilli -> 2
            else -> 1
        }
        return VariantParentRollup(
            minLivePricePaise = minPrice,
            totalTrackedStockMilli = trackedSum,
            stockStatus = status
        )
    }
}
