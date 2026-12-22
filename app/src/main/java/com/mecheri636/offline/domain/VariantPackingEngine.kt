package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.MasterProductEntity
import com.mecheri636.offline.data.db.SellerProductVariantEntity
import com.mecheri636.offline.qr.VariantMatrixQrCodec

data class VariantPackingLine(
    val productId: Int,
    val variantCode: Int,
    val nameEn: String,
    val nameTa: String,
    val snapshotLabel: String,
    val brandName: String,
    val packSpecLabel: String,
    val subType: VariantSubType,
    val isNonEdible: Boolean,
    val qtyMilli: Long,
    val requestedQtyMilli: Long,
    val availableStockMilli: Long,
    val stockTracked: Boolean,
    val liveUnitPricePaise: Long,
    val lineTotalPaise: Long,
    val lineCogsPaise: Long,
    val lockMode: VariantBillingLock,
    val status: LineStatus
)

data class VariantPackingSummary(
    val isWrongShop: Boolean,
    val buyerAlias: String,
    val lines: List<VariantPackingLine>,
    val activeBillPaise: Long,
    val totalCogsPaise: Long,
    val unavailableCount: Int,
    val clampedCount: Int,
    val hasNonEdibleItems: Boolean,
    val buyerMobile: String = "",
    val buyerArea: String = ""
)

/**
 * Pure-JVM Seller Counter Packing Engine for B2 Unlimited-Variant Carts:
 * - Resolves exact (productId, variantCode) rows (1..65535 per product).
 * - Enforces Whole-Pack Guard on sealed packs, sachets, multipacks, and bales.
 * - Preserves LOCK_RUPEE exact billing for loose items without drift.
 * - Never marks untracked (stockTracked == false) variants Sold Out.
 * - Stamps [V:code] into snapshotLabel so Room commitSaleAtomically deducts exact variant stock ONCE.
 */
object VariantPackingEngine {

    fun buildVariantPackingChecklist(
        myShopId: String,
        cart: VariantMatrixQrCodec.BuyerCartB2Payload,
        masterMap: Map<Int, MasterProductEntity>,
        sellerVariantsByKey: Map<Pair<Int, Int>, SellerProductVariantEntity>,
        reservedByProductVariant: Map<Pair<Int, Int>, Long> = emptyMap()
    ): VariantPackingSummary {
        if (cart.shopId != myShopId) {
            return VariantPackingSummary(
                isWrongShop = true,
                buyerAlias = cart.buyerAlias,
                lines = emptyList(),
                activeBillPaise = 0L,
                totalCogsPaise = 0L,
                unavailableCount = 0,
                clampedCount = 0,
                hasNonEdibleItems = false,
                buyerMobile = cart.buyerMobile,
                buyerArea = cart.buyerArea
            )
        }

        // Merge duplicate (productId, variantCode) entries cleanly
        val merged = LinkedHashMap<Pair<Int, Int>, VariantMatrixQrCodec.CartLineB2>()
        for (ln in cart.items) {
            if (ln.productId <= 0 || !ProductVariantEngine.isValidVariantCode(ln.variantCode) || ln.qtyMilli <= 0L) continue
            val key = ln.productId to ln.variantCode
            val prev = merged[key]
            if (prev == null) {
                merged[key] = ln
            } else {
                val bothRupee = prev.lockMode == VariantBillingLock.LOCK_RUPEE && ln.lockMode == VariantBillingLock.LOCK_RUPEE
                merged[key] = prev.copy(
                    qtyMilli = prev.qtyMilli + ln.qtyMilli,
                    lockMode = if (bothRupee) VariantBillingLock.LOCK_RUPEE else VariantBillingLock.LOCK_QTY,
                    targetRupeesPaise = if (bothRupee) (prev.targetRupeesPaise + ln.targetRupeesPaise) else 0L
                )
            }
        }

        val resolved = merged.entries.mapNotNull { (key, cl) ->
            val master = masterMap[key.first] ?: return@mapNotNull null
            val vEntity = sellerVariantsByKey[key]
            if (vEntity == null) {
                return@mapNotNull VariantPackingLine(
                    productId = master.productId,
                    variantCode = key.second,
                    nameEn = master.nameEn,
                    nameTa = master.nameTa,
                    snapshotLabel = "${master.nameEn}${VariantMigrationAndStockHelper.formatSnapshotVariantTag(key.second)}",
                    brandName = "",
                    packSpecLabel = "",
                    subType = VariantSubType.STANDARD,
                    isNonEdible = false,
                    qtyMilli = 0L,
                    requestedQtyMilli = cl.qtyMilli,
                    availableStockMilli = 0L,
                    stockTracked = true,
                    liveUnitPricePaise = 0L,
                    lineTotalPaise = 0L,
                    lineCogsPaise = 0L,
                    lockMode = VariantBillingLock.LOCK_QTY,
                    status = LineStatus.SOLD_OUT_OR_HIDDEN
                )
            }

            val spec = VariantMigrationAndStockHelper.toSpec(vEntity)
            val packLabel = vEntity.displayLabel.ifBlank { ProductVariantEngine.formatPackSpecLabel(spec) }
            val reqSanitized = ProductVariantEngine.sanitizeQtyMilli(cl.qtyMilli, spec.packMode)
            val reserved = reservedByProductVariant[key] ?: 0L
            val availCap = if (!spec.stockTracked) {
                reqSanitized
            } else {
                (spec.stockQtyMilli - reserved).coerceAtLeast(0L)
            }

            val clampedQty = when {
                !spec.isAvailable -> 0L
                !spec.stockTracked -> reqSanitized
                availCap <= 0L -> 0L
                reqSanitized > availCap -> {
                    if (spec.packMode.isPackagedFixed) (availCap / 1000L) * 1000L else availCap
                }
                else -> reqSanitized
            }

            val status = when {
                !spec.isAvailable || clampedQty <= 0L -> LineStatus.SOLD_OUT_OR_HIDDEN
                clampedQty < reqSanitized -> LineStatus.PARTIAL_CLAMPED
                else -> LineStatus.OK
            }

            val effLock = if (status == LineStatus.OK && cl.lockMode == VariantBillingLock.LOCK_RUPEE && cl.targetRupeesPaise > 0L) {
                VariantBillingLock.LOCK_RUPEE
            } else {
                VariantBillingLock.LOCK_QTY
            }

            val bill = if (status == LineStatus.SOLD_OUT_OR_HIDDEN) {
                VariantLineBill(spec.variantCode, 0L, 0L, 0L, VariantBillingLock.LOCK_QTY, false)
            } else {
                ProductVariantEngine.computeLineBill(spec, clampedQty, effLock, cl.targetRupeesPaise)
            }

            val cogsBill = if (status == LineStatus.SOLD_OUT_OR_HIDDEN || spec.costPricePaise <= 0L) {
                0L
            } else {
                ProductVariantEngine.computeLineBill(spec.copy(sellingPricePaise = spec.costPricePaise), bill.sanitizedQtyMilli).lineTotalPaise
            }

            val brandPart = if (spec.brandName.isNotBlank()) " ${spec.brandName}" else ""
            val vTag = VariantMigrationAndStockHelper.formatSnapshotVariantTag(spec.variantCode)
            val snap = "${master.nameEn}$brandPart ($packLabel)$vTag"

            VariantPackingLine(
                productId = master.productId,
                variantCode = spec.variantCode,
                nameEn = "${master.nameEn}$brandPart • $packLabel",
                nameTa = "${master.nameTa}$brandPart • $packLabel",
                snapshotLabel = snap,
                brandName = spec.brandName,
                packSpecLabel = packLabel,
                subType = spec.subType,
                isNonEdible = !spec.subType.isEdible,
                qtyMilli = bill.sanitizedQtyMilli,
                requestedQtyMilli = reqSanitized,
                availableStockMilli = availCap,
                stockTracked = spec.stockTracked,
                liveUnitPricePaise = bill.unitPricePaise,
                lineTotalPaise = bill.lineTotalPaise,
                lineCogsPaise = cogsBill,
                lockMode = bill.lockMode,
                status = status
            )
        }

        return VariantPackingSummary(
            isWrongShop = false,
            buyerAlias = cart.buyerAlias,
            lines = resolved,
            activeBillPaise = resolved.sumOf { it.lineTotalPaise },
            totalCogsPaise = resolved.sumOf { it.lineCogsPaise },
            unavailableCount = resolved.count { it.status == LineStatus.SOLD_OUT_OR_HIDDEN },
            clampedCount = resolved.count { it.status == LineStatus.PARTIAL_CLAMPED },
            hasNonEdibleItems = resolved.any { it.isNonEdible && it.status != LineStatus.SOLD_OUT_OR_HIDDEN },
            buyerMobile = cart.buyerMobile,
            buyerArea = cart.buyerArea
        )
    }
}
