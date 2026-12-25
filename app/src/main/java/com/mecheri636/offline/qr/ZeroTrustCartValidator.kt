package com.mecheri636.offline.qr

import kotlin.math.roundToLong

/**
 * Zero-Trust Counter Validator & 5-Tier Safe Substitution Engine (Phase 6A):
 * - Seller's live Room DB is ALWAYS the sole source of price truth (never trusts Buyer QR).
 * - Intercepts wrong-shop QR #2 scans and protects foreign custom 10001+ IDs.
 * - Rejects duplicate cartNonce within 10 minutes.
 * - Computes exact weigh-grams for Rupee-Target items (e.g. ₹20 Cardamom at ₹3,600/kg -> 6g).
 * - Enforces HARD_BLOCK safety firewalls on substitutions (non-edible pooja, hazards,
 *   infant formula stages, front-load detergents, and veg/non-veg isolation).
 */
object ZeroTrustCartValidator {

    const val SAFE_NONE = 0
    const val SAFE_NON_EDIBLE_POOJA = 1
    const val SAFE_HAZARD_CHEM = 2
    const val SAFE_INFANT_STAGE = 3
    const val SAFE_FRONT_LOAD = 4
    const val SAFE_PRIVACY = 5

    const val DIET_NA = 0
    const val DIET_VEG = 1
    const val DIET_EGG = 2
    const val DIET_NONVEG = 3

    const val DUPLICATE_NONCE_WINDOW_MS = 10L * 60L * 1000L // 10 minutes
    const val MAX_QTY_MILLI = 100_000_000L                  // 100,000 kg/L/pc hard safety cap

    data class SellerLiveSku(
        val productId: Int,
        val slotIndex: Int = 0,
        val nameEn: String,
        val nameTa: String,
        val brandName: String = "",
        val unit: String = "kg",
        val packSizeGramsOrMl: Int = 0, // e.g., 50 for "50g", 100 for "100g", 0 for loose kg/L
        val livePricePaise: Long,
        val inStock: Boolean = true,
        val groupId: Int = 0,
        val safetyClass: Int = SAFE_NONE,
        val dietDot: Int = DIET_NA
    )

    data class PriceDiffAlert(
        val productId: Int,
        val slotIndex: Int,
        val expectedPaise: Long,
        val livePaise: Long
    )

    data class SubstitutionOption(
        val tier: Int,                  // 1..5
        val sku: SellerLiveSku,
        val suggestedPackCount: Int,    // e.g., 2 for 2x50g replacing 100g
        val estimatedTotalPaise: Long,
        val reason: String
    )

    data class ValidatedCartLine(
        val productId: Int,
        val slotIndex: Int,
        val sku: SellerLiveSku?,
        val billableQtyMilli: Long,
        val weighGramsHint: Long,       // > 0 for RUPEE_TARGET (e.g., 6g for ₹20 Cardamom)
        val lineTotalPaise: Long,
        val isRupeeTarget: Boolean,
        val isAvailable: Boolean,
        val lineFlags: Int,
        val modifierByte: Int,
        val substitutes: List<SubstitutionOption> = emptyList()
    )

    enum class ValidationStatus {
        OK,
        PRICE_CHANGED,
        WRONG_SHOP,
        DUPLICATE_NONCE,
        INVALID_PAYLOAD
    }

    data class ValidationReport(
        val status: ValidationStatus,
        val message: String,
        val validatedLines: List<ValidatedCartLine> = emptyList(),
        val blockedForeignCustomIds: List<Int> = emptyList(),
        val rematchableBuiltInIds: List<Int> = emptyList(),
        val priceDiffs: List<PriceDiffAlert> = emptyList(),
        val grandTotalPaise: Long = 0L
    )

    class CartNonceGuard(private val windowMs: Long = DUPLICATE_NONCE_WINDOW_MS) {
        private val seen = LinkedHashMap<String, Long>()

        fun isDuplicateAndRecord(nonce: String, nowMs: Long): Boolean {
            if (nonce.isBlank()) return false
            val iter = seen.entries.iterator()
            while (iter.hasNext()) {
                if (nowMs - iter.next().value > windowMs) iter.remove()
            }
            val prev = seen[nonce]
            if (prev != null && (nowMs - prev) <= windowMs) return true
            seen[nonce] = nowMs
            return false
        }

        fun clear() = seen.clear()
    }

    fun validateAndPriceCart(
        cart: BinaryQrCodecV3.CartPayloadV3,
        sellerShopId: String,
        sellerCatalog: List<SellerLiveSku>,
        nonceGuard: CartNonceGuard? = null,
        buyerSnapshotPricesPaise: Map<Pair<Int, Int>, Long> = emptyMap(),
        nowMs: Long = System.currentTimeMillis()
    ): ValidationReport {
        if (cart.shopId.isBlank() || cart.items.isEmpty()) {
            return ValidationReport(ValidationStatus.INVALID_PAYLOAD, "Empty or malformed cart QR")
        }

        // 1. Wrong-Shop Guard: block foreign custom 10001+ IDs; list built-in 1..9999 items for safe re-match
        if (cart.shopId != sellerShopId) {
            val foreignCustoms = cart.items.map { it.productId }.filter { it >= 10001 }.distinct()
            val builtIns = cart.items.map { it.productId }.filter { it in 1..9999 }.distinct()
            return ValidationReport(
                status = ValidationStatus.WRONG_SHOP,
                message = "Cart belongs to another shop (${cart.shopId}); blocked ${foreignCustoms.size} custom items",
                blockedForeignCustomIds = foreignCustoms,
                rematchableBuiltInIds = builtIns
            )
        }

        // 2. Duplicate 10-minute cartNonce guard
        if (nonceGuard != null && nonceGuard.isDuplicateAndRecord(cart.cartNonce, nowMs)) {
            return ValidationReport(
                status = ValidationStatus.DUPLICATE_NONCE,
                message = "Duplicate cart scan blocked within 10 minutes (${cart.cartNonce})"
            )
        }

        val byKey = sellerCatalog.associateBy { it.productId to it.slotIndex }
        val byProductFirst = sellerCatalog.groupBy { it.productId }

        val lines = ArrayList<ValidatedCartLine>(cart.items.size)
        val diffs = ArrayList<PriceDiffAlert>()
        var grandTotal = 0L

        for (raw in cart.items) {
            val isRupee = (raw.lineFlags and BinaryQrCodecV3.FLAG_RUPEE_TARGET) != 0
            if (raw.productId <= 0 || raw.slotIndex !in 0..9) {
                return ValidationReport(ValidationStatus.INVALID_PAYLOAD, "Out-of-bounds productId or slotIndex")
            }
            if (!isRupee && (raw.qtyMilli <= 0L || raw.qtyMilli > MAX_QTY_MILLI)) {
                return ValidationReport(ValidationStatus.INVALID_PAYLOAD, "Invalid quantity bounds for item ${raw.productId}")
            }
            if (isRupee && (raw.targetPaise <= 0L || raw.targetPaise > 10_000_000L)) {
                return ValidationReport(ValidationStatus.INVALID_PAYLOAD, "Invalid rupee target for item ${raw.productId}")
            }

            val exactSku = byKey[raw.productId to raw.slotIndex]
                ?: byProductFirst[raw.productId]?.firstOrNull()

            if (exactSku == null || !exactSku.inStock || exactSku.livePricePaise <= 0L) {
                val subs = if (exactSku != null) {
                    findSafeSubstitutes(exactSku, raw.qtyMilli.coerceAtLeast(1000L), sellerCatalog)
                } else {
                    emptyList()
                }
                lines.add(
                    ValidatedCartLine(
                        productId = raw.productId,
                        slotIndex = raw.slotIndex,
                        sku = exactSku,
                        billableQtyMilli = raw.qtyMilli,
                        weighGramsHint = 0L,
                        lineTotalPaise = 0L,
                        isRupeeTarget = isRupee,
                        isAvailable = false,
                        lineFlags = raw.lineFlags,
                        modifierByte = raw.modifierByte,
                        substitutes = subs
                    )
                )
                continue
            }

            // Always compute line total strictly from Seller's livePricePaise
            val expectedPrice = buyerSnapshotPricesPaise[raw.productId to raw.slotIndex]
            if (expectedPrice != null && expectedPrice > 0L && expectedPrice != exactSku.livePricePaise) {
                diffs.add(PriceDiffAlert(raw.productId, raw.slotIndex, expectedPrice, exactSku.livePricePaise))
            }

            val isSealedPack = exactSku.packSizeGramsOrMl > 0 ||
                com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.isFixedPackUnit(exactSku.unit)
            val (lineTotal, weighGrams, billQty) = if (isRupee) {
                if (isSealedPack) {
                    val packs = (raw.targetPaise / exactSku.livePricePaise).coerceAtLeast(0L)
                    val packQty = packs * 1000L
                    Triple(packs * exactSku.livePricePaise, 0L, packQty)
                } else {
                    val grams = computeRupeeTargetWeighGrams(raw.targetPaise, exactSku.livePricePaise)
                    Triple(raw.targetPaise, grams, grams)
                }
            } else {
                val cleanQty = if (isSealedPack) {
                    com.mecheri636.offline.ui.catalog.TamilNaduUnitEngine.sanitizeQtyMilliForUnit(raw.qtyMilli, exactSku.unit)
                } else raw.qtyMilli
                val total = com.mecheri636.offline.domain.UniversalConverterEngine.qtyMilliToRupeesPaise(cleanQty, exactSku.livePricePaise)
                Triple(total, 0L, cleanQty)
            }

            grandTotal += lineTotal
            lines.add(
                ValidatedCartLine(
                    productId = raw.productId,
                    slotIndex = raw.slotIndex,
                    sku = exactSku,
                    billableQtyMilli = billQty,
                    weighGramsHint = weighGrams,
                    lineTotalPaise = lineTotal,
                    isRupeeTarget = isRupee,
                    isAvailable = true,
                    lineFlags = raw.lineFlags,
                    modifierByte = raw.modifierByte
                )
            )
        }

        val finalStatus = if (diffs.isNotEmpty()) ValidationStatus.PRICE_CHANGED else ValidationStatus.OK
        val msg = if (diffs.isNotEmpty()) "${diffs.size} item rate(s) updated to Seller's live price" else "Verified against Seller live DB"
        return ValidationReport(
            status = finalStatus,
            message = msg,
            validatedLines = lines,
            priceDiffs = diffs,
            grandTotalPaise = grandTotal
        )
    }

    /**
     * Exact gram weigh hint for Rupee-Target orders (e.g., ₹20 = 2000p at ₹3600/kg = 360000p -> 6g).
     */
    fun computeRupeeTargetWeighGrams(targetPaise: Long, pricePerKgPaise: Long): Long {
        if (targetPaise <= 0L || pricePerKgPaise <= 0L) return 0L
        return com.mecheri636.offline.domain.UniversalConverterEngine.rupeesToQtyMilli(targetPaise, pricePerKgPaise)
    }

    /**
     * 5-Tier Safe Substitution Engine with strict HARD_BLOCK safety firewalls.
     */
    fun findSafeSubstitutes(
        requested: SellerLiveSku,
        requestedQtyMilli: Long,
        catalog: List<SellerLiveSku>,
        maxOptions: Int = 3
    ): List<SubstitutionOption> {
        // HARD_BLOCK: Never auto-substitute sensitive, hazardous, infant, pooja, or front-load items
        if (requested.safetyClass != SAFE_NONE) return emptyList()
        if (requested.groupId <= 0) return emptyList()

        val candidates = catalog.filter { cand ->
            cand.inStock &&
                cand.livePricePaise > 0L &&
                !(cand.productId == requested.productId && cand.slotIndex == requested.slotIndex) &&
                cand.groupId == requested.groupId &&
                cand.safetyClass == SAFE_NONE &&
                isDietSwapAllowed(requested.dietDot, cand.dietDot)
        }
        if (candidates.isEmpty()) return emptyList()

        val ranked = ArrayList<SubstitutionOption>()
        val reqPack = requested.packSizeGramsOrMl
        val reqCount = (requestedQtyMilli / 1000L).coerceAtLeast(1L).toInt()

        for (c in candidates) {
            val sameProduct = c.productId == requested.productId
            val sameBrand = requested.brandName.isNotBlank() &&
                c.brandName.equals(requested.brandName, ignoreCase = true)
            val isLoose = c.unit == "kg" || c.unit == "L"

            when {
                // Tier 1: Exact same product & pack size, alternate stocked A/B/C/D slot
                sameProduct && c.packSizeGramsOrMl == reqPack -> {
                    ranked.add(
                        SubstitutionOption(
                            tier = 1,
                            sku = c,
                            suggestedPackCount = reqCount,
                            estimatedTotalPaise = c.livePricePaise * reqCount,
                            reason = "Same size alternate slot"
                        )
                    )
                }
                // Tier 2: Pack split (e.g., 2 x 50g replacing 100g)
                reqPack > 0 && c.packSizeGramsOrMl in 1 until reqPack && (reqPack % c.packSizeGramsOrMl == 0) -> {
                    val splitPacks = (reqPack / c.packSizeGramsOrMl) * reqCount
                    if (splitPacks <= 6) {
                        ranked.add(
                            SubstitutionOption(
                                tier = 2,
                                sku = c,
                                suggestedPackCount = splitPacks,
                                estimatedTotalPaise = c.livePricePaise * splitPacks,
                                reason = "${splitPacks}×${c.unit} pack split"
                            )
                        )
                    }
                }
                // Tier 3: Same pack size, alternate stocked brand in same groupId
                reqPack > 0 && c.packSizeGramsOrMl == reqPack && !sameBrand -> {
                    ranked.add(
                        SubstitutionOption(
                            tier = 3,
                            sku = c,
                            suggestedPackCount = reqCount,
                            estimatedTotalPaise = c.livePricePaise * reqCount,
                            reason = "Same size alternate brand"
                        )
                    )
                }
                // Tier 4: Loose weighed equivalent in same groupId
                isLoose -> {
                    val estGrams = if (reqPack > 0) reqPack.toLong() * reqCount else requestedQtyMilli
                    val estPaise = com.mecheri636.offline.domain.UniversalConverterEngine.qtyMilliToRupeesPaise(estGrams, c.livePricePaise)
                    ranked.add(
                        SubstitutionOption(
                            tier = 4,
                            sku = c,
                            suggestedPackCount = 1,
                            estimatedTotalPaise = estPaise,
                            reason = "Loose weighed option"
                        )
                    )
                }
                // Tier 5: Nearest alternate pack size in same groupId
                else -> {
                    ranked.add(
                        SubstitutionOption(
                            tier = 5,
                            sku = c,
                            suggestedPackCount = 1,
                            estimatedTotalPaise = c.livePricePaise,
                            reason = "Alternate pack size (${c.unit})"
                        )
                    )
                }
            }
        }

        return ranked
            .sortedWith(compareBy<SubstitutionOption> { it.tier }.thenBy { it.estimatedTotalPaise })
            .take(maxOptions)
    }

    private fun isDietSwapAllowed(requestedDiet: Int, candidateDiet: Int): Boolean {
        if (requestedDiet == DIET_VEG) return candidateDiet == DIET_VEG
        if (requestedDiet == DIET_EGG) return candidateDiet == DIET_EGG || candidateDiet == DIET_VEG
        return requestedDiet == candidateDiet
    }
}
