package com.mecheri636.offline.qr

import com.mecheri636.offline.domain.CanonicalMeasure
import com.mecheri636.offline.domain.ProductVariantEngine
import com.mecheri636.offline.domain.ProductVariantSpec
import com.mecheri636.offline.domain.VariantBillingLock
import com.mecheri636.offline.domain.VariantPackMode
import com.mecheri636.offline.domain.VariantSubType
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Unlimited Variant Matrix v3 Binary Optical Codec:
 * - S2:  Brand & Style Dictionary-compressed Shop Board QR (1..65535 variantCodes/product, category-split capable)
 * - S2D: 1-Second Daily Delta + Bitmask QR (10,000+ SKU availability bitset + changed rates in 1 static QR!)
 * - B2:  Unlimited-Variant Buyer Cart QR (carries exact variantCode + LOCK_RUPEE targetRupeesPaise)
 * - 100% backward compatible: existing S1:/B1:/C2 decoders remain completely untouched.
 */
object VariantMatrixQrCodec {
    const val PREFIX_S2 = "S2:"
    const val PREFIX_S2D = "S2D:"
    const val PREFIX_B2 = "B2:"

    private const val MAGIC_S2 = 0x52
    private const val MAGIC_S2D = 0x5D
    private const val MAGIC_B2 = 0xB2
    private const val FORMAT_VER_V2 = 2
    private const val MAX_DECOMPRESSED_BYTES = 262_144
    private const val MAX_VARIANTS_PER_BOARD = 50_000

    data class ShopBoardS2Payload(
        val catalogVersion: Int,
        val shopId: String,
        val shopName: String,
        val epochMinutes: Long,
        val variants: List<ProductVariantSpec>,
        val boardValidUntil: Long = 0L,
        val upiVpa: String = "",
        val shopMobile: String = "",
        val shopArea: String = "",
        val langCode: String = "en",
        val categoryScope: String = ""
    )

    data class DailyDeltaOverride(
        val productId: Int,
        val variantCode: Int,
        val isAvailable: Boolean = true,
        val stockTracked: Boolean = false,
        val newSellingPricePaise: Long? = null,
        val newStockQtyMilli: Long? = null
    )

    data class ShopDailyDeltaS2DPayload(
        val shopId: String,
        val baseCatalogVersion: Int,
        val newCatalogVersion: Int,
        val epochMinutes: Long,
        val availabilityBits: BooleanArray,
        val overrides: List<DailyDeltaOverride>
    )

    data class CartLineB2(
        val productId: Int,
        val variantCode: Int,
        val qtyMilli: Long,
        val lockMode: VariantBillingLock = VariantBillingLock.LOCK_QTY,
        val targetRupeesPaise: Long = 0L
    )

    data class BuyerCartB2Payload(
        val shopId: String,
        val buyerAlias: String,
        val epochMinutes: Long,
        val items: List<CartLineB2>,
        val cartNonce: String = "",
        val buyerMobile: String = "",
        val buyerArea: String = "",
        val langCode: String = "en"
    )

    // ==================== S2: SHOP BOARD (BRAND DICTIONARY) ====================

    fun encodeShopS2(board: ShopBoardS2Payload): List<String> =
        frameBinary("S2", encodeShopS2Raw(board))

    fun encodeShopS2Fountain(
        board: ShopBoardS2Payload,
        blockSizeBytes: Int = 260,
        extraRepairRatio: Double = 0.75,
        explicitDropletCount: Int? = null
    ): List<String> {
        val packet = compressAndSign(encodeShopS2Raw(board))
        return LtFountainQrCodec.encodeDroplets(packet, blockSizeBytes, extraRepairRatio, explicitDropletCount)
    }

    fun decodeShopS2FromFountainPacket(packet: ByteArray): ShopBoardS2Payload {
        val raw = verifyAndDecompress("S2", packet)
        return parseShopS2Raw(raw)
    }

    fun decodeShopS2(qrText: String): ShopBoardS2Payload {
        val raw = unframeAndVerify("S2", qrText)
        return parseShopS2Raw(raw)
    }

    /**
     * Peak-hour Category-Split Poster generator:
     * Splits a large multi-category catalog into clean per-aisle static S2 QRs.
     */
    fun encodeCategorySplitBoardsS2(
        board: ShopBoardS2Payload,
        productCategoryMap: Map<Int, String>
    ): Map<String, List<String>> {
        val grouped = board.variants.groupBy { v ->
            productCategoryMap[v.productId]?.trim()?.ifBlank { "OTHER" } ?: "OTHER"
        }
        val out = LinkedHashMap<String, List<String>>(grouped.size)
        for ((cat, list) in grouped.entries.sortedBy { it.key }) {
            out[cat] = encodeShopS2(board.copy(variants = list, categoryScope = cat))
        }
        return out
    }

    private fun encodeShopS2Raw(board: ShopBoardS2Payload): ByteArray {
        val out = ByteArrayOutputStream(512)
        out.write(MAGIC_S2)
        out.write(FORMAT_VER_V2)
        writeVarInt(out, board.catalogVersion.coerceAtLeast(0).toLong())
        writeStr(out, QrFirewall.sanitizeText(board.shopId, 24))
        writeStr(out, QrFirewall.sanitizeText(board.shopName, 28))
        out.write(BinaryQrCodec.packMobile5Bytes(board.shopMobile))
        writeStr(out, QrFirewall.sanitizeText(board.shopArea, 24))
        writeStr(out, QrFirewall.sanitizeText(board.upiVpa, 48))
        writeStr(out, QrFirewall.sanitizeText(board.langCode.ifBlank { "en" }, 6))
        writeStr(out, QrFirewall.sanitizeText(board.categoryScope, 20))
        writeVarInt(out, board.epochMinutes.coerceAtLeast(0L))
        writeVarInt(out, board.boardValidUntil.coerceAtLeast(0L))

        val cleanVariants = board.variants
            .filter { it.productId > 0 && ProductVariantEngine.isValidVariantCode(it.variantCode) }
            .distinctBy { it.productId to it.variantCode }
            .sortedWith(compareBy<ProductVariantSpec>({ it.productId }, { it.variantCode }))

        // Build frequency-sorted Brand & Style Dictionary Table (stored once per QR!)
        val freq = HashMap<String, Int>()
        for (v in cleanVariants) {
            val b = QrFirewall.sanitizeText(v.brandName, 28)
            val s = QrFirewall.sanitizeText(v.variantStyle, 28)
            if (b.isNotEmpty()) freq[b] = (freq[b] ?: 0) + 1
            if (s.isNotEmpty()) freq[s] = (freq[s] ?: 0) + 1
        }
        val dictList = freq.entries
            .sortedWith { a, b -> val c = b.value.compareTo(a.value); if (c != 0) c else a.key.compareTo(b.key) }
            .map { it.key }
        val dictIdx = HashMap<String, Int>(dictList.size * 2)
        dictList.forEachIndexed { idx, str -> dictIdx[str] = idx + 1 }

        writeVarInt(out, dictList.size.toLong())
        for (entry in dictList) {
            writeStr(out, entry)
        }

        writeVarInt(out, cleanVariants.size.toLong())
        var prevPid = 0
        var prevVCode = 0
        for (v in cleanVariants) {
            val pidDelta = v.productId - prevPid
            val vCodeDelta = if (pidDelta == 0) (v.variantCode - prevVCode) else v.variantCode
            prevPid = v.productId
            prevVCode = v.variantCode

            writeVarInt(out, pidDelta.toLong())
            writeVarInt(out, vCodeDelta.toLong())

            val bKey = QrFirewall.sanitizeText(v.brandName, 28)
            val sKey = QrFirewall.sanitizeText(v.variantStyle, 28)
            writeVarInt(out, (dictIdx[bKey] ?: 0).toLong())
            writeVarInt(out, (dictIdx[sKey] ?: 0).toLong())

            val typeAndMode = ((v.subType.code and 0x07) shl 5) or
                ((v.packMode.code and 0x0F) shl 1) or
                (if (v.isAvailable) 1 else 0)
            out.write(typeAndMode)

            val hasPackCount = v.packCount > 1
            val hasStockQty = v.stockQtyMilli > 0L
            val hasCustomSort = v.sortOrder != v.variantCode
            var flags = 0
            if (hasPackCount) flags = flags or 0x01
            if (v.stockTracked) flags = flags or 0x02
            if (hasStockQty) flags = flags or 0x04
            if (hasCustomSort) flags = flags or 0x08
            out.write(((v.measure.code and 0x03) shl 6) or flags)

            writeQuantized10g(out, v.unitNetMilli.coerceAtLeast(1L))
            if (hasPackCount) writeVarInt(out, v.packCount.coerceAtLeast(1).toLong())
            writeQuantized50p(out, v.sellingPricePaise.coerceAtLeast(0L))
            if (hasStockQty) writeQuantized10g(out, v.stockQtyMilli.coerceAtLeast(0L))
            if (hasCustomSort) writeVarInt(out, v.sortOrder.coerceAtLeast(0).toLong())
        }
        return out.toByteArray()
    }

    private fun parseShopS2Raw(raw: ByteArray): ShopBoardS2Payload {
        val r = ByteReader(raw)
        require(r.readU8() == MAGIC_S2 && r.readU8() == FORMAT_VER_V2) { "Invalid S2 binary header" }
        val ver = r.readVarInt().toInt()
        val shopId = r.readStr(96)
        val shopName = r.readStr(160)
        val mobile = BinaryQrCodec.unpackMobile5Bytes(r.readBytes(5))
        val area = r.readStr(128)
        val upi = r.readStr(128)
        val lang = r.readStr(16).ifBlank { "en" }
        val catScope = r.readStr(48)
        val epoch = r.readVarInt()
        val validUntil = r.readVarInt()

        val dictCount = r.readVarInt().toInt()
        require(dictCount in 0..8192) { "Invalid S2 dictionary count" }
        val dict = ArrayList<String>(dictCount)
        repeat(dictCount) { dict.add(r.readStr(96)) }

        val count = r.readVarInt().toInt()
        require(count in 0..MAX_VARIANTS_PER_BOARD) { "Invalid S2 variant count" }
        val variants = ArrayList<ProductVariantSpec>(count)
        var pid = 0
        var vCode = 0
        repeat(count) {
            val pidDelta = r.readVarInt().toInt()
            pid += pidDelta
            val vDelta = r.readVarInt().toInt()
            vCode = if (pidDelta == 0) (vCode + vDelta) else vDelta

            val bIdx = r.readVarInt().toInt()
            val sIdx = r.readVarInt().toInt()
            val brand = if (bIdx in 1..dict.size) dict[bIdx - 1] else ""
            val style = if (sIdx in 1..dict.size) dict[sIdx - 1] else ""

            val tm = r.readU8()
            val subType = VariantSubType.fromCode((tm ushr 5) and 0x07)
            val packMode = VariantPackMode.fromCode((tm ushr 1) and 0x0F)
            val isAvail = (tm and 0x01) != 0

            val mf = r.readU8()
            val measure = CanonicalMeasure.fromCode((mf ushr 6) and 0x03)
            val hasPackCount = (mf and 0x01) != 0
            val stockTracked = (mf and 0x02) != 0
            val hasStockQty = (mf and 0x04) != 0
            val hasCustomSort = (mf and 0x08) != 0

            val unitNetMilli = r.readQuantized10g().coerceAtLeast(1L)
            val packCount = if (hasPackCount) r.readVarInt().toInt().coerceAtLeast(1) else 1
            val pricePaise = r.readQuantized50p().coerceAtLeast(0L)
            val stockQtyMilli = if (hasStockQty) r.readQuantized10g().coerceAtLeast(0L) else 0L
            val sortOrder = if (hasCustomSort) r.readVarInt().toInt() else vCode

            if (pid > 0 && ProductVariantEngine.isValidVariantCode(vCode)) {
                variants.add(
                    ProductVariantSpec(
                        variantCode = vCode,
                        productId = pid,
                        subType = subType,
                        brandName = brand,
                        variantStyle = style,
                        packMode = packMode,
                        measure = measure,
                        unitNetMilli = unitNetMilli,
                        packCount = packCount,
                        sellingPricePaise = pricePaise,
                        costPricePaise = 0L,
                        stockTracked = stockTracked,
                        stockQtyMilli = stockQtyMilli,
                        isAvailable = isAvail,
                        sortOrder = sortOrder
                    )
                )
            }
        }
        return ShopBoardS2Payload(ver, shopId, shopName, epoch, variants, validUntil, upi, mobile, area, lang, catScope)
    }

    // ==================== S2D: 1-SECOND DAILY DELTA BITMASK ====================

    fun encodeDailyDeltaS2D(delta: ShopDailyDeltaS2DPayload): List<String> {
        val out = ByteArrayOutputStream(256)
        out.write(MAGIC_S2D)
        out.write(FORMAT_VER_V2)
        writeStr(out, QrFirewall.sanitizeText(delta.shopId, 24))
        writeVarInt(out, delta.baseCatalogVersion.coerceAtLeast(0).toLong())
        writeVarInt(out, delta.newCatalogVersion.coerceAtLeast(0).toLong())
        writeVarInt(out, delta.epochMinutes.coerceAtLeast(0L))

        val totalBits = delta.availabilityBits.size.coerceAtMost(MAX_VARIANTS_PER_BOARD)
        writeVarInt(out, totalBits.toLong())
        val byteLen = (totalBits + 7) / 8
        val bitBytes = ByteArray(byteLen)
        for (i in 0 until totalBits) {
            if (delta.availabilityBits[i]) {
                bitBytes[i ushr 3] = (bitBytes[i ushr 3].toInt() or (1 shl (i and 7))).toByte()
            }
        }
        out.write(bitBytes)

        val sorted = delta.overrides
            .filter { it.productId > 0 && ProductVariantEngine.isValidVariantCode(it.variantCode) }
            .distinctBy { it.productId to it.variantCode }
            .sortedWith(compareBy<DailyDeltaOverride>({ it.productId }, { it.variantCode }))
        writeVarInt(out, sorted.size.toLong())
        var prevPid = 0
        var prevVCode = 0
        for (ov in sorted) {
            val pidDelta = ov.productId - prevPid
            val vDelta = if (pidDelta == 0) (ov.variantCode - prevVCode) else ov.variantCode
            prevPid = ov.productId
            prevVCode = ov.variantCode

            writeVarInt(out, pidDelta.toLong())
            writeVarInt(out, vDelta.toLong())

            var f = 0
            if (ov.newSellingPricePaise != null) f = f or 0x01
            if (ov.newStockQtyMilli != null) f = f or 0x02
            if (ov.isAvailable) f = f or 0x04
            if (ov.stockTracked) f = f or 0x08
            out.write(f)
            if (ov.newSellingPricePaise != null) writeQuantized50p(out, ov.newSellingPricePaise.coerceAtLeast(0L))
            if (ov.newStockQtyMilli != null) writeQuantized10g(out, ov.newStockQtyMilli.coerceAtLeast(0L))
        }
        return frameBinary("S2D", out.toByteArray())
    }

    fun decodeDailyDeltaS2D(qrText: String): ShopDailyDeltaS2DPayload {
        val r = ByteReader(unframeAndVerify("S2D", qrText))
        require(r.readU8() == MAGIC_S2D && r.readU8() == FORMAT_VER_V2) { "Invalid S2D binary header" }
        val shopId = r.readStr(96)
        val baseVer = r.readVarInt().toInt()
        val newVer = r.readVarInt().toInt()
        val epoch = r.readVarInt()

        val totalBits = r.readVarInt().toInt()
        require(totalBits in 0..MAX_VARIANTS_PER_BOARD) { "Invalid S2D bitmask length" }
        val bitBytes = r.readBytes((totalBits + 7) / 8)
        val bits = BooleanArray(totalBits) { i ->
            ((bitBytes[i ushr 3].toInt() ushr (i and 7)) and 1) != 0
        }

        val ovCount = r.readVarInt().toInt()
        require(ovCount in 0..MAX_VARIANTS_PER_BOARD) { "Invalid S2D override count" }
        val overrides = ArrayList<DailyDeltaOverride>(ovCount)
        var pid = 0
        var vCode = 0
        repeat(ovCount) {
            val pidDelta = r.readVarInt().toInt()
            pid += pidDelta
            val vDelta = r.readVarInt().toInt()
            vCode = if (pidDelta == 0) (vCode + vDelta) else vDelta
            val f = r.readU8()
            val price = if ((f and 0x01) != 0) r.readQuantized50p() else null
            val stock = if ((f and 0x02) != 0) r.readQuantized10g() else null
            overrides.add(
                DailyDeltaOverride(
                    productId = pid,
                    variantCode = vCode,
                    isAvailable = (f and 0x04) != 0,
                    stockTracked = (f and 0x08) != 0,
                    newSellingPricePaise = price,
                    newStockQtyMilli = stock
                )
            )
        }
        return ShopDailyDeltaS2DPayload(shopId, baseVer, newVer, epoch, bits, overrides)
    }

    fun applyDailyDelta(
        baseVariants: List<ProductVariantSpec>,
        delta: ShopDailyDeltaS2DPayload
    ): List<ProductVariantSpec> {
        val sortedBase = baseVariants.sortedWith(compareBy<ProductVariantSpec>({ it.productId }, { it.variantCode }))
        val ovMap = delta.overrides.associateBy { it.productId to it.variantCode }
        return sortedBase.mapIndexed { idx, v ->
            val bitAvail = if (idx < delta.availabilityBits.size) delta.availabilityBits[idx] else v.isAvailable
            val ov = ovMap[v.productId to v.variantCode]
            if (ov != null) {
                v.copy(
                    isAvailable = ov.isAvailable && bitAvail,
                    stockTracked = ov.stockTracked,
                    sellingPricePaise = ov.newSellingPricePaise ?: v.sellingPricePaise,
                    stockQtyMilli = ov.newStockQtyMilli ?: v.stockQtyMilli
                )
            } else {
                v.copy(isAvailable = bitAvail)
            }
        }
    }

    // ==================== B2: UNLIMITED-VARIANT BUYER CART ====================

    fun encodeCartB2(cart: BuyerCartB2Payload, includeIdentity: Boolean = true): List<String> {
        val out = ByteArrayOutputStream(160)
        out.write(MAGIC_B2)
        out.write(FORMAT_VER_V2)
        val nonce = cart.cartNonce.ifBlank { "${cart.epochMinutes}_${cart.items.size}" }
        val flags = (if (includeIdentity) 1 else 0) or (if (nonce.isNotBlank()) 2 else 0)
        out.write(flags)
        writeStr(out, QrFirewall.sanitizeText(cart.shopId, 24))
        writeStr(out, if (includeIdentity) QrFirewall.sanitizeText(cart.buyerAlias, 16) else "")
        out.write(if (includeIdentity) BinaryQrCodec.packMobile5Bytes(cart.buyerMobile) else ByteArray(5))
        writeStr(out, if (includeIdentity) QrFirewall.sanitizeText(cart.buyerArea, 24) else "")
        writeStr(out, QrFirewall.sanitizeText(cart.langCode.ifBlank { "en" }, 6))
        writeVarInt(out, cart.epochMinutes.coerceAtLeast(0L))
        if ((flags and 2) != 0) writeStr(out, QrFirewall.sanitizeText(nonce, 24))

        val sorted = cart.items
            .filter { it.productId > 0 && ProductVariantEngine.isValidVariantCode(it.variantCode) && it.qtyMilli > 0L }
            .sortedWith(compareBy<CartLineB2>({ it.productId }, { it.variantCode }))
        writeVarInt(out, sorted.size.toLong())
        var prevPid = 0
        var prevVCode = 0
        for (ln in sorted) {
            val pidDelta = ln.productId - prevPid
            val vDelta = if (pidDelta == 0) (ln.variantCode - prevVCode) else ln.variantCode
            prevPid = ln.productId
            prevVCode = ln.variantCode

            writeVarInt(out, pidDelta.toLong())
            writeVarInt(out, vDelta.toLong())
            val isLockRs = ln.lockMode == VariantBillingLock.LOCK_RUPEE && ln.targetRupeesPaise > 0L
            out.write(if (isLockRs) 1 else 0)
            writeQuantized10g(out, ln.qtyMilli)
            if (isLockRs) writeQuantized50p(out, ln.targetRupeesPaise)
        }
        return frameBinary("B2", out.toByteArray())
    }

    fun decodeCartB2(qrText: String): BuyerCartB2Payload {
        val r = ByteReader(unframeAndVerify("B2", qrText))
        require(r.readU8() == MAGIC_B2 && r.readU8() == FORMAT_VER_V2) { "Invalid B2 binary header" }
        val flags = r.readU8()
        val shopId = r.readStr(96)
        val alias = r.readStr(96)
        val mobile = BinaryQrCodec.unpackMobile5Bytes(r.readBytes(5))
        val area = r.readStr(128)
        val lang = r.readStr(16).ifBlank { "en" }
        val epoch = r.readVarInt()
        val nonce = if ((flags and 2) != 0) r.readStr(32) else "${shopId}_$epoch"

        val count = r.readVarInt().toInt()
        require(count in 0..2000) { "Invalid B2 item count" }
        val items = ArrayList<CartLineB2>(count)
        var pid = 0
        var vCode = 0
        repeat(count) {
            val pidDelta = r.readVarInt().toInt()
            pid += pidDelta
            val vDelta = r.readVarInt().toInt()
            vCode = if (pidDelta == 0) (vCode + vDelta) else vDelta
            val lf = r.readU8()
            val qty = r.readQuantized10g()
            val isLockRs = (lf and 0x01) != 0
            val targetP = if (isLockRs) r.readQuantized50p() else 0L
            require(pid > 0 && ProductVariantEngine.isValidVariantCode(vCode) && qty > 0L) {
                "Invalid B2 cart line bounds"
            }
            items.add(
                CartLineB2(
                    productId = pid,
                    variantCode = vCode,
                    qtyMilli = qty,
                    lockMode = if (isLockRs) VariantBillingLock.LOCK_RUPEE else VariantBillingLock.LOCK_QTY,
                    targetRupeesPaise = targetP
                )
            )
        }
        return BuyerCartB2Payload(shopId, alias, epoch, items, nonce, mobile, area, lang)
    }

    // ==================== BINARY FRAMING & ZLIB HELPERS ====================

    private fun compressAndSign(rawBinary: ByteArray): ByteArray {
        val compressed = compressWithDict(rawBinary)
        val crc = crc16Int(compressed)
        val packet = ByteArray(2 + compressed.size)
        packet[0] = ((crc ushr 8) and 0xFF).toByte()
        packet[1] = (crc and 0xFF).toByte()
        System.arraycopy(compressed, 0, packet, 2, compressed.size)
        return packet
    }

    private fun frameBinary(prefix: String, rawBinary: ByteArray): List<String> {
        val packet = compressAndSign(rawBinary)
        val full = "$prefix:${QrCodec.encodeBase45(packet)}"
        if (full.length <= BinaryQrCodec.MAX_SINGLE_QR_CHARS) return listOf(full)
        val sid = "%04X".format(crc16Int(full.toByteArray(Charsets.UTF_8)))
        val chunks = full.chunked(BinaryQrCodec.MAX_SINGLE_QR_CHARS)
        return chunks.mapIndexed { idx, chunk -> "F${idx + 1}/${chunks.size}/$sid:$chunk" }
    }

    private fun unframeAndVerify(prefix: String, qrText: String): ByteArray {
        require(qrText.startsWith("$prefix:")) { "Expected $prefix: binary QR prefix" }
        val packet = QrCodec.decodeBase45(qrText.removePrefix("$prefix:"))
        return verifyAndDecompress(prefix, packet)
    }

    private fun verifyAndDecompress(prefix: String, packet: ByteArray): ByteArray {
        require(packet.size >= 3) { "Truncated $prefix binary QR packet" }
        val expectedCrc = ((packet[0].toInt() and 0xFF) shl 8) or (packet[1].toInt() and 0xFF)
        val compressed = packet.copyOfRange(2, packet.size)
        require(crc16Int(compressed) == expectedCrc) { "Corrupted $prefix binary QR checksum" }
        return decompressWithDict(compressed)
    }

    private fun crc16Int(bytes: ByteArray): Int {
        val crc = CRC32()
        crc.update(bytes)
        return (crc.value and 0xFFFFL).toInt()
    }

    private fun compressWithDict(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        return try {
            deflater.setDictionary(BinaryQrCodec.ZLIB_DICT)
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size)
            val buf = ByteArray(512)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) out.write(buf, 0, n)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun decompressWithDict(input: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(input)
        val out = ByteArrayOutputStream(minOf(input.size * 2, MAX_DECOMPRESSED_BYTES))
        val buf = ByteArray(512)
        var total = 0
        var dictApplied = false
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsDictionary()) {
                        require(!dictApplied) { "Unsupported zlib dictionary" }
                        inflater.setDictionary(BinaryQrCodec.ZLIB_DICT)
                        dictApplied = true
                        continue
                    }
                    if (inflater.needsInput()) break
                }
                total += count
                require(total <= MAX_DECOMPRESSED_BYTES) { "Binary QR exceeds 256 KB safe cap" }
                out.write(buf, 0, count)
            }
        } finally {
            inflater.end()
        }
        return out.toByteArray()
    }

    private fun writeVarInt(out: ByteArrayOutputStream, value: Long) {
        var v = value.coerceAtLeast(0L)
        while (v >= 0x80L) {
            out.write(((v and 0x7FL) or 0x80L).toInt())
            v = v ushr 7
        }
        out.write(v.toInt())
    }

    private fun writeQuantized10g(out: ByteArrayOutputStream, qtyMilli: Long) {
        val q = qtyMilli.coerceAtLeast(0L)
        if (q % 10L == 0L) writeVarInt(out, (q / 10L) shl 1)
        else writeVarInt(out, (q shl 1) or 1L)
    }

    private fun writeQuantized50p(out: ByteArrayOutputStream, paise: Long) {
        val p = paise.coerceAtLeast(0L)
        if (p % 50L == 0L) writeVarInt(out, (p / 50L) shl 1)
        else writeVarInt(out, (p shl 1) or 1L)
    }

    private fun writeStr(out: ByteArrayOutputStream, s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        writeVarInt(out, b.size.toLong())
        out.write(b)
    }

    private class ByteReader(private val data: ByteArray) {
        private var pos = 0

        fun readU8(): Int {
            require(pos < data.size) { "Unexpected EOF in V2 binary QR" }
            return data[pos++].toInt() and 0xFF
        }

        fun readBytes(n: Int): ByteArray {
            require(n >= 0 && pos + n <= data.size) { "Unexpected EOF reading $n bytes" }
            val slice = data.copyOfRange(pos, pos + n)
            pos += n
            return slice
        }

        fun readVarInt(): Long {
            var result = 0L
            var shift = 0
            while (shift < 64) {
                val b = readU8().toLong()
                result = result or ((b and 0x7FL) shl shift)
                if ((b and 0x80L) == 0L) return result
                shift += 7
            }
            throw IllegalArgumentException("VarInt overflow in V2 binary QR")
        }

        fun readQuantized10g(): Long {
            val v = readVarInt()
            return if ((v and 1L) == 0L) (v ushr 1) * 10L else (v ushr 1)
        }

        fun readQuantized50p(): Long {
            val v = readVarInt()
            return if ((v and 1L) == 0L) (v ushr 1) * 50L else (v ushr 1)
        }

        fun readStr(maxBytes: Int): String {
            val len = readVarInt().toInt()
            require(len in 0..maxBytes) { "V2 binary QR string length out of bounds" }
            return if (len == 0) "" else String(readBytes(len), Charsets.UTF_8)
        }
    }
}
