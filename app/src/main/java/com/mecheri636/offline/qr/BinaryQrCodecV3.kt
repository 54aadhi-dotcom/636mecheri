package com.mecheri636.offline.qr

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Core 2-QR Protocol v3 (636mecheri):
 * - Shop QR #1 ("M636S3:"): Full Board, Daily Delta QR, or Aisle Wall QR with
 *   Per-Shop Label Dictionary (1..255), shop-scoped Custom 10001+ items, and
 *   backward-compatible 10-slot (0..9) + packUnit + signedBps extension (meta bit 0x04).
 * - Cart QR #2 ("M636C3:"): Zero-trust Buyer cart (productId + slot 0..9 + qty/rupeeTarget + flags/modifier),
 *   auto-splitting cleanly into Part 1/N, Part 2/N whenever cart exceeds 80 items.
 * - Transport: Zlib Deflater + 2-byte CRC-16 + RFC 9285 Base45 (100% QR Alphanumeric mode).
 */
object BinaryQrCodecV3 {

    const val PREFIX_SHOP_V3 = "M636S3:"
    const val PREFIX_CART_V3 = "M636C3:"

    const val MAX_ITEMS_PER_CART_QR = 80
    const val MAX_SINGLE_QR_CHARS = 640
    const val MAX_DECOMPRESSED_BYTES = 65_536
    const val MAX_BRANDS = 255
    const val MAX_SLOT_INDEX = 9 // 10 slots: 0=A .. 9=J

    private const val MAGIC_SHOP = 0x53
    private const val MAGIC_CART = 0x43
    private const val PROTO_VER = 3

    // Shop item extension bit (backward-compatible free bit in meta byte)
    private const val FLAG_SHOP_EXT = 0x04
    private const val EXT_HAS_PACK_UNIT = 0x10
    private const val EXT_HAS_SIGNED_BPS = 0x20

    // Cart service mode (2 bits in header)
    const val SERVICE_GROCERY = 0
    const val SERVICE_DINE_IN = 1
    const val SERVICE_PARCEL = 2
    const val SERVICE_OWN_VESSEL = 3

    // Per-line cart flags (bits 0..4 public; bit 5 internal extended slot 4..9)
    const val FLAG_RUPEE_TARGET = 0x01
    const val FLAG_ALLOW_SUB = 0x02
    const val FLAG_OWN_VESSEL = 0x04
    const val FLAG_DISCREET_WRAP = 0x08
    const val FLAG_HAS_MODIFIER = 0x10
    private const val FLAG_EXT_SLOT = 0x20

    // Common 1-byte Hotel / Butcher modifiers
    const val MOD_NONE = 0x00
    const val MOD_NO_SUGAR = 0x01
    const val MOD_LESS_SUGAR = 0x02
    const val MOD_NO_ICE = 0x04
    const val MOD_LESS_SPICY = 0x08
    const val MOD_NO_ONION_GARLIC = 0x10
    const val MOD_EXTRA_SALNA = 0x20
    const val MOD_SKINLESS_CUT = 0x40
    const val MOD_FRY_SLICES_OR_KEEP_HEAD = 0x80

    enum class BoardKindV3(val code: Int) {
        FULL(0),
        DAILY_DELTA(1),
        AISLE_WALL(2);

        companion object {
            fun fromCode(code: Int): BoardKindV3 = entries.firstOrNull { it.code == code } ?: FULL
        }
    }

    data class ShopCustomDefV3(
        val productId: Int,
        val nameEn: String,
        val nameTa: String,
        val unit: String,
        val categoryCode: String = "CUSTOM"
    )

    data class ShopItemV3(
        val productId: Int,
        val slotIndex: Int = 0,          // 0=A .. 9=J
        val pricePaise: Long,
        val brandIndex: Int = 0,         // 0=none, 1..255 index into brandDict (seller-defined labels)
        val inStock: Boolean = true,
        val qualityTag: String = "",
        val packUnit: String = "",       // optional per-slot pack unit (e.g. "100g", "1kg", "kg", "500ml")
        val signedBps: Long = 0L         // optional signed basis points vs base (-10000..+500000)
    )

    data class ShopBoardV3(
        val shopId: String,
        val shopName: String,
        val epochMinutes: Long,
        val boardKind: BoardKindV3 = BoardKindV3.FULL,
        val aisleCode: String = "",
        val langCode: String = "ta",
        val brandDict: List<String> = emptyList(),
        val customDefs: List<ShopCustomDefV3> = emptyList(),
        val items: List<ShopItemV3> = emptyList()
    )

    data class CartLineV3(
        val productId: Int,
        val slotIndex: Int = 0,          // 0=A .. 9=J
        val qtyMilli: Long = 0L,         // > 0 for normal qty; 0 allowed if FLAG_RUPEE_TARGET set
        val lineFlags: Int = 0,
        val targetPaise: Long = 0L,      // > 0 when FLAG_RUPEE_TARGET set
        val modifierByte: Int = 0        // written when FLAG_HAS_MODIFIER set
    )

    data class CartPayloadV3(
        val shopId: String,
        val cartNonce: String,
        val epochMinutes: Long,
        val serviceMode: Int = SERVICE_GROCERY,
        val buyerLang: String = "ta",
        val partIndex: Int = 1,
        val partTotal: Int = 1,
        val items: List<CartLineV3>
    )

    // ==================== SHOP QR #1 (M636S3:) ====================

    fun encodeShopV3(board: ShopBoardV3): List<String> {
        require(board.shopId.isNotBlank()) { "Shop ID cannot be blank" }
        val cleanBrands = board.brandDict.take(MAX_BRANDS).map { QrFirewall.sanitizeText(it, 28) }
        val out = ByteArrayOutputStream(256)
        out.write(MAGIC_SHOP)
        out.write(PROTO_VER)
        out.write(board.boardKind.code and 0x03)
        writeStr(out, QrFirewall.sanitizeText(board.shopId, 24))
        writeStr(out, QrFirewall.sanitizeText(board.shopName, 32))
        writeStr(out, QrFirewall.sanitizeText(board.aisleCode, 16))
        writeStr(out, QrFirewall.sanitizeText(board.langCode.ifBlank { "ta" }, 6))
        writeVarInt(out, board.epochMinutes.coerceAtLeast(0L))

        // Per-shop label dictionary (1..255)
        out.write(cleanBrands.size and 0xFF)
        for (b in cleanBrands) {
            writeStr(out, b)
        }

        // Shop-scoped Custom 10001+ definitions
        val validCustoms = board.customDefs.filter { it.productId >= 10001 }.sortedBy { it.productId }
        writeVarInt(out, validCustoms.size.toLong())
        var prevCid = 10000
        for (c in validCustoms) {
            writeVarInt(out, (c.productId - prevCid).toLong())
            prevCid = c.productId
            writeStr(out, QrFirewall.sanitizeText(c.nameEn, 36))
            writeStr(out, QrFirewall.sanitizeText(c.nameTa, 44))
            writeStr(out, QrFirewall.sanitizeText(c.unit.ifBlank { "pc" }, 8))
            writeStr(out, QrFirewall.sanitizeText(c.categoryCode.ifBlank { "CUSTOM" }, 16))
        }

        // Stocked quotes (delta-encoded by productId)
        val sortedItems = board.items
            .filter { it.productId > 0 && it.pricePaise >= 0L }
            .sortedWith(compareBy<ShopItemV3> { it.productId }.thenBy { it.slotIndex })
        writeVarInt(out, sortedItems.size.toLong())
        var prevPid = 0
        for (item in sortedItems) {
            writeVarInt(out, (item.productId - prevPid).toLong())
            prevPid = item.productId
            val safeSlot = item.slotIndex.coerceIn(0, MAX_SLOT_INDEX)
            val brand = item.brandIndex.coerceIn(0, cleanBrands.size)
            val cleanQ = QrFirewall.sanitizeText(item.qualityTag, 24)
            val cleanPack = QrFirewall.sanitizeText(item.packUnit, 12)
            val cleanBps = item.signedBps.coerceIn(-10_000L, 500_000L)
            val hasExt = safeSlot >= 4 || cleanPack.isNotBlank() || cleanBps != 0L
            val slot2Bits = if (safeSlot <= 3) safeSlot else 0
            var meta = slot2Bits shl 6
            if (item.inStock) meta = meta or 0x20
            if (brand > 0) meta = meta or 0x10
            if (cleanQ.isNotBlank()) meta = meta or 0x08
            if (hasExt) meta = meta or FLAG_SHOP_EXT
            out.write(meta)
            writeQuantized50p(out, item.pricePaise)
            if (brand > 0) out.write(brand and 0xFF)
            if (cleanQ.isNotBlank()) writeStr(out, cleanQ)
            if (hasExt) {
                var extFlags = safeSlot and 0x0F
                if (cleanPack.isNotBlank()) extFlags = extFlags or EXT_HAS_PACK_UNIT
                if (cleanBps != 0L) extFlags = extFlags or EXT_HAS_SIGNED_BPS
                out.write(extFlags)
                if (cleanPack.isNotBlank()) writeStr(out, cleanPack)
                if (cleanBps != 0L) writeZigZagVarInt(out, cleanBps)
            }
        }

        return frameV3(PREFIX_SHOP_V3, out.toByteArray())
    }

    fun decodeShopV3(qrText: String): ShopBoardV3 {
        val r = ByteReader(unframeAndVerify(PREFIX_SHOP_V3, qrText))
        require(r.readU8() == MAGIC_SHOP && r.readU8() == PROTO_VER) { "Invalid M636S3 header" }
        val boardKind = BoardKindV3.fromCode(r.readU8() and 0x03)
        val shopId = r.readStr(48)
        val shopName = r.readStr(96)
        val aisleCode = r.readStr(32)
        val langCode = r.readStr(16).ifBlank { "ta" }
        val epoch = r.readVarInt()

        val brandCount = r.readU8()
        val brandDict = ArrayList<String>(brandCount)
        repeat(brandCount) { brandDict.add(r.readStr(96)) }

        val customCount = r.readVarInt().toInt()
        require(customCount in 0..500) { "Invalid custom item count in M636S3" }
        val customDefs = ArrayList<ShopCustomDefV3>(customCount)
        var cid = 10000
        repeat(customCount) {
            cid += r.readVarInt().toInt()
            require(cid >= 10001) { "Invalid custom product ID in M636S3" }
            val nameEn = r.readStr(120)
            val nameTa = r.readStr(160)
            val unit = r.readStr(16).ifBlank { "pc" }
            val cat = r.readStr(32).ifBlank { "CUSTOM" }
            customDefs.add(ShopCustomDefV3(cid, nameEn, nameTa, unit, cat))
        }

        val itemCount = r.readVarInt().toInt()
        require(itemCount in 0..5000) { "Invalid item count in M636S3" }
        val items = ArrayList<ShopItemV3>(itemCount)
        var pid = 0
        repeat(itemCount) {
            pid += r.readVarInt().toInt()
            require(pid > 0) { "Invalid productId in M636S3" }
            val meta = r.readU8()
            var slot = (meta ushr 6) and 0x03
            val inStock = (meta and 0x20) != 0
            val hasBrand = (meta and 0x10) != 0
            val hasQual = (meta and 0x08) != 0
            val hasExt = (meta and FLAG_SHOP_EXT) != 0
            val pricePaise = r.readQuantized50p()
            val brandIdx = if (hasBrand) r.readU8() else 0
            require(brandIdx <= brandDict.size) { "Out-of-range brand index in M636S3" }
            val qual = if (hasQual) r.readStr(96) else ""
            var packUnit = ""
            var signedBps = 0L
            if (hasExt) {
                val extFlags = r.readU8()
                slot = extFlags and 0x0F
                require(slot in 0..MAX_SLOT_INDEX) { "Out-of-range slotIndex in M636S3" }
                if ((extFlags and EXT_HAS_PACK_UNIT) != 0) packUnit = r.readStr(24)
                if ((extFlags and EXT_HAS_SIGNED_BPS) != 0) signedBps = r.readZigZagVarInt()
            }
            items.add(ShopItemV3(pid, slot, pricePaise, brandIdx, inStock, qual, packUnit, signedBps))
        }

        return ShopBoardV3(
            shopId = shopId,
            shopName = shopName,
            epochMinutes = epoch,
            boardKind = boardKind,
            aisleCode = aisleCode,
            langCode = langCode,
            brandDict = brandDict,
            customDefs = customDefs,
            items = items
        )
    }

    // ==================== CART QR #2 (M636C3:) ====================

    /**
     * Encodes a Buyer cart into 1 or more clean M636C3: QR frames.
     * Automatically splits carts exceeding 80 items into Part 1/N, Part 2/N.
     */
    fun encodeCartV3(cart: CartPayloadV3): List<String> {
        require(cart.shopId.isNotBlank()) { "Cart shopId cannot be blank" }
        val validItems = cart.items.filter { line ->
            val isRupee = (line.lineFlags and FLAG_RUPEE_TARGET) != 0
            line.productId > 0 && line.slotIndex in 0..MAX_SLOT_INDEX &&
                if (isRupee) line.targetPaise > 0L else line.qtyMilli > 0L
        }
        val chunks = if (validItems.isEmpty()) listOf(emptyList()) else validItems.chunked(MAX_ITEMS_PER_CART_QR)
        val totalParts = chunks.size
        val nonce = cart.cartNonce.ifBlank { "${cart.shopId}_${cart.epochMinutes}_${validItems.size}" }
        val result = ArrayList<String>(totalParts)

        chunks.forEachIndexed { idx, partItems ->
            val partPayload = cart.copy(
                cartNonce = nonce,
                partIndex = idx + 1,
                partTotal = totalParts,
                items = partItems
            )
            result.addAll(encodeSingleCartPart(partPayload))
        }
        return result
    }

    private fun encodeSingleCartPart(cart: CartPayloadV3): List<String> {
        val out = ByteArrayOutputStream(160)
        out.write(MAGIC_CART)
        out.write(PROTO_VER)
        val hdrByte = ((cart.serviceMode and 0x03) shl 6) or (cart.partIndex.coerceIn(1, 7) shl 3) or cart.partTotal.coerceIn(1, 7)
        out.write(hdrByte)
        writeStr(out, QrFirewall.sanitizeText(cart.shopId, 24))
        writeStr(out, QrFirewall.sanitizeText(cart.cartNonce, 28))
        writeStr(out, QrFirewall.sanitizeText(cart.buyerLang.ifBlank { "ta" }, 6))
        writeVarInt(out, cart.epochMinutes.coerceAtLeast(0L))

        val sorted = cart.items.sortedWith(compareBy<CartLineV3> { it.productId }.thenBy { it.slotIndex })
        writeVarInt(out, sorted.size.toLong())
        var prevPid = 0
        for (line in sorted) {
            writeVarInt(out, (line.productId - prevPid).toLong())
            prevPid = line.productId
            val safeSlot = line.slotIndex.coerceIn(0, MAX_SLOT_INDEX)
            val hasMod = (line.lineFlags and FLAG_HAS_MODIFIER) != 0 || line.modifierByte != 0
            val hasExtSlot = safeSlot >= 4
            val cleanFlags = (line.lineFlags and 0x1F) or
                (if (hasMod) FLAG_HAS_MODIFIER else 0) or
                (if (hasExtSlot) FLAG_EXT_SLOT else 0)
            val slot2Bits = if (hasExtSlot) 0 else (safeSlot and 0x03)
            val packedFlags = (slot2Bits shl 6) or (cleanFlags and 0x3F)
            out.write(packedFlags)
            if ((cleanFlags and FLAG_RUPEE_TARGET) != 0) {
                writeQuantized50p(out, line.targetPaise)
            } else {
                writeQuantized10g(out, line.qtyMilli)
            }
            if (hasMod) {
                out.write(line.modifierByte and 0xFF)
            }
            if (hasExtSlot) {
                out.write(safeSlot and 0xFF)
            }
        }
        return frameV3(PREFIX_CART_V3, out.toByteArray())
    }

    fun decodeCartV3(qrText: String): CartPayloadV3 {
        val r = ByteReader(unframeAndVerify(PREFIX_CART_V3, qrText))
        require(r.readU8() == MAGIC_CART && r.readU8() == PROTO_VER) { "Invalid M636C3 header" }
        val hdrByte = r.readU8()
        val serviceMode = (hdrByte ushr 6) and 0x03
        val partIndex = ((hdrByte ushr 3) and 0x07).coerceAtLeast(1)
        val partTotal = (hdrByte and 0x07).coerceAtLeast(1)
        val shopId = r.readStr(48)
        val cartNonce = r.readStr(48)
        val buyerLang = r.readStr(16).ifBlank { "ta" }
        val epoch = r.readVarInt()

        val count = r.readVarInt().toInt()
        require(count in 0..200) { "Invalid item count in M636C3" }
        val items = ArrayList<CartLineV3>(count)
        var pid = 0
        repeat(count) {
            pid += r.readVarInt().toInt()
            require(pid > 0) { "Invalid productId in M636C3" }
            val packedFlags = r.readU8()
            var slotIndex = (packedFlags ushr 6) and 0x03
            val rawFlags = packedFlags and 0x3F
            val isRupee = (rawFlags and FLAG_RUPEE_TARGET) != 0
            val qtyMilli = if (isRupee) 0L else r.readQuantized10g()
            val targetPaise = if (isRupee) r.readQuantized50p() else 0L
            val modByte = if ((rawFlags and FLAG_HAS_MODIFIER) != 0) r.readU8() else 0
            if ((rawFlags and FLAG_EXT_SLOT) != 0) {
                slotIndex = r.readU8()
                require(slotIndex in 0..MAX_SLOT_INDEX) { "Out-of-range slotIndex in M636C3" }
            }
            val lineFlags = rawFlags and 0x1F
            if (isRupee) {
                require(targetPaise > 0L) { "Zero rupee target in M636C3" }
            } else {
                require(qtyMilli > 0L) { "Zero qty in M636C3" }
            }
            items.add(CartLineV3(pid, slotIndex, qtyMilli, lineFlags, targetPaise, modByte))
        }

        return CartPayloadV3(
            shopId = shopId,
            cartNonce = cartNonce,
            epochMinutes = epoch,
            serviceMode = serviceMode,
            buyerLang = buyerLang,
            partIndex = partIndex,
            partTotal = partTotal,
            items = items
        )
    }

    /**
     * Merges multi-part Cart QR #2 payloads (Part 1/N..N/N) after verifying identical shopId & cartNonce.
     */
    fun mergeCartParts(parts: List<CartPayloadV3>): CartPayloadV3 {
        require(parts.isNotEmpty()) { "No cart parts provided" }
        val first = parts.first()
        require(parts.all { it.shopId == first.shopId && it.cartNonce == first.cartNonce }) {
            "Mismatched shopId or cartNonce across cart parts"
        }
        val expectedTotal = first.partTotal
        val byIndex = parts.associateBy { it.partIndex }
        require(byIndex.size == expectedTotal && (1..expectedTotal).all { it in byIndex }) {
            "Incomplete cart parts: received ${byIndex.keys.sorted()} of $expectedTotal"
        }
        val mergedItems = ArrayList<CartLineV3>()
        for (i in 1..expectedTotal) {
            mergedItems.addAll(byIndex.getValue(i).items)
        }
        return first.copy(partIndex = 1, partTotal = 1, items = mergedItems)
    }

    // ==================== BINARY & CRC-16 + BASE45 HELPERS ====================

    private fun frameV3(prefix: String, rawBinary: ByteArray): List<String> {
        val compressed = zlibCompress(rawBinary)
        val crc = crc16Int(compressed)
        val packet = ByteArray(2 + compressed.size)
        packet[0] = ((crc ushr 8) and 0xFF).toByte()
        packet[1] = (crc and 0xFF).toByte()
        System.arraycopy(compressed, 0, packet, 2, compressed.size)
        val full = prefix + QrCodec.encodeBase45(packet)
        if (full.length <= MAX_SINGLE_QR_CHARS) return listOf(full)
        val sid = "%04X".format(crc16Int(full.toByteArray(Charsets.UTF_8)))
        val chunks = full.chunked(MAX_SINGLE_QR_CHARS)
        return chunks.mapIndexed { idx, chunk -> "F${idx + 1}/${chunks.size}/$sid:$chunk" }
    }

    private fun unframeAndVerify(prefix: String, qrText: String): ByteArray {
        require(qrText.startsWith(prefix)) { "Expected $prefix binary QR prefix" }
        val packet = QrCodec.decodeBase45(qrText.removePrefix(prefix))
        require(packet.size >= 3) { "Truncated v3 binary QR packet" }
        val expectedCrc = ((packet[0].toInt() and 0xFF) shl 8) or (packet[1].toInt() and 0xFF)
        val compressed = packet.copyOfRange(2, packet.size)
        require(crc16Int(compressed) == expectedCrc) { "Corrupted $prefix CRC-16 checksum" }
        return zlibDecompress(compressed)
    }

    private fun crc16Int(bytes: ByteArray): Int {
        val crc = CRC32()
        crc.update(bytes)
        return (crc.value and 0xFFFFL).toInt()
    }

    private fun zlibCompress(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        return try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size)
            val buf = ByteArray(256)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) out.write(buf, 0, n)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun zlibDecompress(input: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(input)
        val out = ByteArrayOutputStream(minOf(input.size * 2, MAX_DECOMPRESSED_BYTES))
        val buf = ByteArray(256)
        var total = 0
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0 && inflater.needsInput()) break
                total += count
                require(total <= MAX_DECOMPRESSED_BYTES) { "v3 QR exceeds 64 KB safe cap" }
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

    private fun writeZigZagVarInt(out: ByteArrayOutputStream, signedValue: Long) {
        val zz = (signedValue shl 1) xor (signedValue shr 63)
        writeVarInt(out, zz)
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
            require(pos < data.size) { "Unexpected EOF in v3 QR" }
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
            throw IllegalArgumentException("VarInt overflow in v3 QR")
        }

        fun readZigZagVarInt(): Long {
            val zz = readVarInt()
            return (zz ushr 1) xor -(zz and 1L)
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
            require(len in 0..maxBytes) { "v3 QR string length out of bounds: $len" }
            return if (len == 0) "" else String(readBytes(len), Charsets.UTF_8)
        }
    }
}
