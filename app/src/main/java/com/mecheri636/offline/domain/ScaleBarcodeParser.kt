package com.mecheri636.offline.domain

import com.mecheri636.offline.data.db.CatalogDisplayItem

enum class ScaleBarcodeKind { SCALE_WEIGHT_EAN13, SCALE_PRICE_EAN13, GS1_WEIGHT, PACKAGED_SKU }

data class ParsedScaleBarcode(
    val kind: ScaleBarcodeKind,
    val rawCode: String,
    val productId: Int,
    val qtyMilli: Long,
    val targetPaise: Long? = null
)

object ScaleBarcodeParser {
    private val GS1_GTIN_WT_RX = Regex("""(?:\(01\)|01)(\d{14}).*?(?:\(310([0-3])\)|310([0-3]))(\d{6})""")

    fun isValidEan13Checksum(code: String): Boolean {
        if (code.length != 13 || !code.all { it in '0'..'9' }) return false
        var sum = 0
        for (i in 0 until 12) {
            val d = code[i] - '0'
            sum += if (i % 2 == 0) d else d * 3
        }
        val expected = (10 - (sum % 10)) % 10
        return expected == (code[12] - '0')
    }

    fun computeEan13CheckDigit(first12: String): Int {
        require(first12.length == 12 && first12.all { it in '0'..'9' }) { "Need 12 digits" }
        var sum = 0
        for (i in 0 until 12) {
            val d = first12[i] - '0'
            sum += if (i % 2 == 0) d else d * 3
        }
        return (10 - (sum % 10)) % 10
    }

    fun looksLikeProductBarcode(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.length == 13 && clean.all { it in '0'..'9' }) return true
        if (clean.length in 8..14 && clean.all { it in '0'..'9' }) return true
        if (GS1_GTIN_WT_RX.containsMatchIn(clean)) return true
        return false
    }

    fun parse(raw: String, catalog: List<CatalogDisplayItem>): ParsedScaleBarcode? {
        val clean = raw.trim()
        if (clean.isBlank()) return null
        val catMap = catalog.associateBy { it.productId }

        // 1. GS1-128 / DataBar with (01) GTIN + (310x) net weight
        GS1_GTIN_WT_RX.find(clean)?.let { m ->
            val gtin = m.groupValues[1]
            val dec = (m.groupValues[2].ifEmpty { m.groupValues[3] }).toIntOrNull() ?: 3
            val rawVal = m.groupValues[4].toLongOrNull() ?: 0L
            val grams = when (dec) {
                3 -> rawVal
                2 -> rawVal * 10L
                1 -> rawVal * 100L
                0 -> rawVal * 1000L
                else -> rawVal
            }
            val plu = gtin.takeLast(6).dropLast(1).toIntOrNull() ?: 0
            val matched = catMap[plu] ?: catalog.firstOrNull { it.searchKeywords.contains(gtin) }
            if (matched != null && grams > 0L) {
                return ParsedScaleBarcode(ScaleBarcodeKind.GS1_WEIGHT, clean, matched.productId, grams, null)
            }
        }

        // 2. Standard Indian Weighing-Scale EAN-13: [PP][IIIII][VVVVV][C]
        if (clean.length == 13 && clean.all { it in '0'..'9' }) {
            if (!isValidEan13Checksum(clean)) return null
            val prefix = clean.substring(0, 2).toIntOrNull() ?: return null
            val plu = clean.substring(2, 7).toIntOrNull() ?: 0
            val value5 = clean.substring(7, 12).toLongOrNull() ?: 0L
            val isWeightPrefix = prefix == 2 || prefix in 20..24
            val isPricePrefix = prefix in 25..29
            if ((isWeightPrefix || isPricePrefix) && plu > 0 && value5 > 0L) {
                val prod = catMap[plu] ?: return null
                return if (isWeightPrefix) {
                    ParsedScaleBarcode(ScaleBarcodeKind.SCALE_WEIGHT_EAN13, clean, prod.productId, value5, null)
                } else {
                    val qtyM = if (prod.pricePaise > 0L) SellerOperationsEngine.rupeesToMilliQty(value5, prod.pricePaise).coerceAtLeast(1L) else 1000L
                    ParsedScaleBarcode(ScaleBarcodeKind.SCALE_PRICE_EAN13, clean, prod.productId, qtyM, value5)
                }
            }
            // Packaged EAN-13 (e.g. 890...) matched via searchKeywords or trailing PLU
            val pkg = catalog.firstOrNull { it.searchKeywords.contains(clean) }
            if (pkg != null) {
                val qty = pkg.defBundleMilli.takeIf { it > 0L } ?: 1000L
                return ParsedScaleBarcode(ScaleBarcodeKind.PACKAGED_SKU, clean, pkg.productId, qty, null)
            }
        }

        // 3. EAN-8 / UPC / Custom numeric barcode tagged in searchKeywords
        val kwMatch = catalog.firstOrNull { it.searchKeywords.contains(clean) }
        if (kwMatch != null) {
            val qty = kwMatch.defBundleMilli.takeIf { it > 0L } ?: 1000L
            return ParsedScaleBarcode(ScaleBarcodeKind.PACKAGED_SKU, clean, kwMatch.productId, qty, null)
        }
        return null
    }
}
