package com.mecheri636.offline.qr

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * 4-Stage Binary Optical Pipeline (P14):
 * 1) Bit-packed binary fields (5-byte 40-bit mobile, sorted Delta-VarInt IDs,
 *    10g weight ticks, Rs 0.50 price ticks, 1-byte Grade+Stock+Flags)
 * 2) Pre-shared static Zlib dictionary (<= 2 KB)
 * 3) 2-byte CRC-16 prefix + RFC 9285 Base45 (100% QR Alphanumeric mode)
 * 4) Hard single-frame ceiling (<= 640 Base45 chars ~ 426B <= QR v14),
 *    auto-escalating to F1/N multi-frame only for ultra-large catalogs.
 */
object BinaryQrCodec {
    const val MAX_SINGLE_QR_CHARS = 640
    private const val MAX_DECOMPRESSED_BYTES = 65_536
    private const val MAGIC_B1 = 0xB1
    private const val MAGIC_S1 = 0x51
    private const val MAGIC_R1 = 0xA1
    private const val FORMAT_VER = 1

    // Static pre-shared Zlib dictionary (<= 2 KB) — NEVER alter byte order once released.
    internal val ZLIB_DICT: ByteArray = (
        "636mecheri|Mecheri|Salem|Mettur|Omalur|Jalakandapuram|Tharamangalam|Nangavalli|" +
        "Bus Stand|Market|Main Road|Bazaar|Cross|Nagar|Colony|Panchayat|Temple|Bridge|" +
        "@oksbi|@okaxis|@okhdfcbank|@okicici|@ybl|@ibl|@axl|@paytm|@upi|@sbi|@hdfcbank|" +
        "SHP|ORD|B636|CASH|UPI|UDHAAR|SPLIT|EXACT|ROUNDING|BARGAIN|PRODUCE|GROCERY|KIRANA|" +
        "Fresh|Veg|Vegetables|Fruits|Greens|Shop|Store|Traders|Mart|Super|Organic|Farm|" +
        "Tomato|Onion|Potato|Carrot|Beans|Brinjal|Okra|Chilli|Ginger|Garlic|Coriander|Curry|" +
        "Banana|Mango|Apple|Orange|Coconut|Lemon|Rice|Dal|Oil|Sugar|Salt|Atta|Masala|Tea|" +
        "மேச்சேரி|சேலம்|மேட்டூர்|ஓமலூர்|கடை|காய்கறி|பழம்|கீரை|மளிகை|அரிசி|பருப்பு|எண்ணெய்|" +
        "தக்காளி|வெங்காயம்|உருளை|கேரட்|பீன்ஸ்|கத்திரிக்காய்|வெண்டை|மிளகாய்|இஞ்சி|பூண்டு|" +
        "வாழை|மாம்பழம்|தேங்காய்|எலுமிச்சை|கொத்தமல்லி|கறிவேப்பிலை|பால்|தயிர்|சர்க்கரை|உப்பு|" +
        "en|ta|hi|kn|te|ml|mr|gu|bn|pa|or|A|B|C|00|000|50|100|250|500|1000"
    ).toByteArray(Charsets.UTF_8)

    private val PAY_MODES = listOf("CASH", "UPI", "UDHAAR", "SPLIT")
    private val VAR_REASONS = listOf("EXACT", "ROUNDING", "BARGAIN", "UDHAAR_PART")

    fun normalizeMobile10(raw: String): String {
        val d = raw.filter { it.isDigit() }
        return when {
            d.length == 10 -> d
            d.length == 12 && d.startsWith("91") -> d.substring(2)
            d.length == 11 && d.startsWith("0") -> d.substring(1)
            else -> ""
        }
    }

    fun packMobile5Bytes(raw: String): ByteArray {
        val norm = normalizeMobile10(raw)
        val v = if (norm.length == 10) norm.toLongOrNull() ?: 0L else 0L
        return byteArrayOf(
            ((v ushr 32) and 0xFFL).toByte(),
            ((v ushr 24) and 0xFFL).toByte(),
            ((v ushr 16) and 0xFFL).toByte(),
            ((v ushr 8) and 0xFFL).toByte(),
            (v and 0xFFL).toByte()
        )
    }

    fun unpackMobile5Bytes(bytes: ByteArray, offset: Int = 0): String {
        require(offset + 5 <= bytes.size) { "Truncated mobile bytes" }
        var v = 0L
        for (i in 0 until 5) {
            v = (v shl 8) or (bytes[offset + i].toLong() and 0xFFL)
        }
        if (v == 0L) return ""
        require(v <= 9_999_999_999L) { "Invalid 10-digit mobile value" }
        return "%010d".format(v)
    }

    fun encodeBuyerB1(cart: QrCodec.BuyerCartPayload, includeIdentity: Boolean = true): List<String> {
        val out = ByteArrayOutputStream(128)
        out.write(MAGIC_B1); out.write(FORMAT_VER)
        val nonce = cart.cartNonce.ifBlank { "${cart.epochMinutes}_${cart.items.size}" }
        val flags = (if (includeIdentity) 1 else 0) or (if (nonce.isNotBlank()) 2 else 0) or 4
        out.write(flags)
        writeStr(out, QrFirewall.sanitizeText(cart.shopId, 24))
        writeStr(out, if (includeIdentity) QrFirewall.sanitizeText(cart.buyerAlias, 16) else "")
        out.write(if (includeIdentity) packMobile5Bytes(cart.buyerMobile) else ByteArray(5))
        writeStr(out, if (includeIdentity) QrFirewall.sanitizeText(cart.buyerArea, 24) else "")
        writeStr(out, QrFirewall.sanitizeText(cart.langCode.ifBlank { "en" }, 6))
        writeVarInt(out, cart.epochMinutes.coerceAtLeast(0L))
        if ((flags and 2) != 0) writeStr(out, QrFirewall.sanitizeText(nonce, 24))
        val sorted = cart.items.filter { it.productId > 0 && it.qtyMilli > 0L }.sortedBy { it.productId }
        writeVarInt(out, sorted.size.toLong())
        var prevPid = 0
        for (item in sorted) {
            writeVarInt(out, (item.productId - prevPid).toLong())
            prevPid = item.productId
            writeQuantized10g(out, item.qtyMilli)
            out.write(com.mecheri636.offline.ui.catalog.EmojiVisualCodec.slotIndexOf(item.grade).coerceIn(0, 9))
        }
        return frameBinary("B1", out.toByteArray())
    }

    fun decodeBuyerB1(qrText: String): QrCodec.BuyerCartPayload {
        val r = ByteReader(unframeAndVerify("B1", qrText))
        require(r.readU8() == MAGIC_B1 && r.readU8() == FORMAT_VER) { "Invalid B1 binary header" }
        val flags = r.readU8()
        val shopId = r.readStr(96)
        val alias = r.readStr(96)
        val mobile = unpackMobile5Bytes(r.readBytes(5))
        val area = r.readStr(128)
        val lang = r.readStr(16).ifBlank { "en" }
        val epoch = r.readVarInt()
        val nonce = if ((flags and 2) != 0) r.readStr(32) else "${shopId}_$epoch"
        val count = r.readVarInt().toInt()
        require(count in 0..2000) { "Invalid B1 item count" }
        val items = ArrayList<QrCodec.CartLine>(count)
        var pid = 0
        repeat(count) {
            pid += r.readVarInt().toInt()
            val qty = r.readQuantized10g()
            require(pid > 0 && qty > 0L) { "Invalid B1 cart line bounds" }
            val g = if ((flags and 4) != 0) com.mecheri636.offline.ui.catalog.EmojiVisualCodec.SLOT_KEYS.getOrElse(r.readU8()) { "A" } else "A"
            items.add(QrCodec.CartLine(pid, qty, g))
        }
        return QrCodec.BuyerCartPayload(shopId, alias, epoch, items, nonce, mobile, area, lang)
    }

    fun encodeSellerS1(board: QrCodec.SellerBoardPayload): List<String> {
        val out = ByteArrayOutputStream(256)
        out.write(MAGIC_S1); out.write(FORMAT_VER)
        writeVarInt(out, board.catalogVersion.coerceAtLeast(0).toLong())
        writeStr(out, QrFirewall.sanitizeText(board.shopId, 24))
        writeStr(out, QrFirewall.sanitizeText(board.shopName, 28))
        out.write(packMobile5Bytes(board.shopMobile))
        writeStr(out, QrFirewall.sanitizeText(board.shopArea, 24))
        writeStr(out, QrFirewall.sanitizeText(board.upiVpa, 48))
        writeStr(out, QrFirewall.sanitizeText(board.langCode.ifBlank { "en" }, 6))
        writeVarInt(out, board.epochMinutes.coerceAtLeast(0L))
        writeVarInt(out, board.boardValidUntil.coerceAtLeast(0L))
        val sorted = board.items.filter { it.productId > 0 && it.pricePaise >= 0L }.sortedBy { it.productId }
        writeVarInt(out, sorted.size.toLong())
        var prevPid = 0
        for (q in sorted) {
            writeVarInt(out, (q.productId - prevPid).toLong())
            prevPid = q.productId
            writeQuantized50p(out, q.pricePaise)
            val gradeBits = when (q.qualityGrade.uppercase().take(1)) {
                "A" -> 0; "B" -> 1; "C" -> 2; else -> 3
            }
            val stockBits = q.stockStatus.coerceIn(0, 3)
            val cleanTag = q.varietyTag.replace("~", " ").replace(";", " ").replace(",", " ").replace("\n", " ").replace("\r", " ").filter { it >= ' ' && it != '\u007F' }.trim().take(640)
            var f = 0
            if (q.stockQtyMilli > 0L) f = f or 1
            if (q.bulkMinQtyMilli > 0L || q.bulkPricePaise > 0L) f = f or 2
            if (q.minOrderMilli != 100L || q.stepQtyMilli != 100L) f = f or 4
            if (cleanTag.isNotBlank()) f = f or 8
            out.write((gradeBits shl 6) or (stockBits shl 4) or f)
            if ((f and 1) != 0) writeQuantized10g(out, q.stockQtyMilli)
            if ((f and 2) != 0) {
                writeQuantized10g(out, q.bulkMinQtyMilli.coerceAtLeast(0L))
                writeQuantized50p(out, q.bulkPricePaise.coerceAtLeast(0L))
            }
            if ((f and 4) != 0) {
                writeQuantized10g(out, q.minOrderMilli.coerceAtLeast(0L))
                writeQuantized10g(out, q.stepQtyMilli.coerceAtLeast(0L))
            }
            if ((f and 8) != 0) writeStr(out, cleanTag)
        }
        return frameBinary("S1", out.toByteArray())
    }

    fun decodeSellerS1(qrText: String): QrCodec.SellerBoardPayload {
        val r = ByteReader(unframeAndVerify("S1", qrText))
        require(r.readU8() == MAGIC_S1 && r.readU8() == FORMAT_VER) { "Invalid S1 binary header" }
        val ver = r.readVarInt().toInt()
        val shopId = r.readStr(96)
        val shopName = r.readStr(160)
        val mobile = unpackMobile5Bytes(r.readBytes(5))
        val area = r.readStr(128)
        val upi = r.readStr(128)
        val lang = r.readStr(16).ifBlank { "en" }
        val epoch = r.readVarInt()
        val validUntil = r.readVarInt()
        val count = r.readVarInt().toInt()
        require(count in 0..2000) { "Invalid S1 item count" }
        val items = ArrayList<QrCodec.SellerItemQuote>(count)
        var pid = 0
        repeat(count) {
            pid += r.readVarInt().toInt()
            val price = r.readQuantized50p()
            val meta = r.readU8()
            val grade = when ((meta ushr 6) and 0x03) { 0 -> "A"; 1 -> "B"; 2 -> "C"; else -> "D" }
            val stockStatus = (meta ushr 4) and 0x03
            val f = meta and 0x0F
            val stockQty = if ((f and 1) != 0) r.readQuantized10g() else 0L
            val bulkMin = if ((f and 2) != 0) r.readQuantized10g() else 0L
            val bulkPrice = if ((f and 2) != 0) r.readQuantized50p() else 0L
            val minOrd = if ((f and 4) != 0) r.readQuantized10g() else 100L
            val stepQty = if ((f and 4) != 0) r.readQuantized10g() else 100L
            val tag = if ((f and 8) != 0) r.readStr(512) else ""
            if (pid > 0) {
                items.add(QrCodec.SellerItemQuote(pid, price, grade, stockStatus, stockQty, bulkMin, bulkPrice, minOrd, stepQty, tag))
            }
        }
        return QrCodec.SellerBoardPayload(ver, shopId, shopName, epoch, items, validUntil, upi, mobile, area, lang)
    }

    fun encodeReceiptR1(receipt: QrCodec.ReceiptPayload): List<String> {
        val out = ByteArrayOutputStream(160)
        out.write(MAGIC_R1); out.write(FORMAT_VER)
        writeStr(out, QrFirewall.sanitizeText(receipt.shopId, 24))
        writeStr(out, QrFirewall.sanitizeText(receipt.shopName, 28))
        writeStr(out, QrFirewall.sanitizeText(receipt.receiptCode, 24))
        writeVarInt(out, receipt.epochMinutes.coerceAtLeast(0L))
        val pmIdx = PAY_MODES.indexOf(receipt.paymentMode.uppercase())
        out.write(if (pmIdx >= 0) pmIdx else 4)
        if (pmIdx < 0) writeStr(out, QrFirewall.sanitizeText(receipt.paymentMode, 16))
        val vrIdx = VAR_REASONS.indexOf(receipt.varianceReason.uppercase())
        out.write(if (vrIdx >= 0) vrIdx else 4)
        if (vrIdx < 0) writeStr(out, QrFirewall.sanitizeText(receipt.varianceReason, 24))
        writeQuantized50p(out, receipt.totalPaise.coerceAtLeast(0L))
        writeQuantized50p(out, receipt.originalTotalPaise.coerceAtLeast(0L))
        writeQuantized50p(out, receipt.paidPaise.coerceAtLeast(0L))
        writeSignedVarInt(out, receipt.udhaarBalancePaise)
        writeStr(out, QrFirewall.sanitizeText(receipt.receiptHash, 16))
        val sorted = receipt.lines.filter { it.productId > 0 }.sortedBy { it.productId }
        writeVarInt(out, sorted.size.toLong())
        var prevPid = 0
        for (l in sorted) {
            writeVarInt(out, (l.productId - prevPid).toLong())
            prevPid = l.productId
            writeQuantized10g(out, l.qtyMilli.coerceAtLeast(0L))
            writeQuantized50p(out, l.unitPricePaise.coerceAtLeast(0L))
        }
        return frameBinary("R1", out.toByteArray())
    }

    fun decodeReceiptR1(qrText: String): QrCodec.ReceiptPayload {
        val r = ByteReader(unframeAndVerify("R1", qrText))
        require(r.readU8() == MAGIC_R1 && r.readU8() == FORMAT_VER) { "Invalid R1 binary header" }
        val shopId = r.readStr(96)
        val shopName = r.readStr(160)
        val code = r.readStr(64)
        val epoch = r.readVarInt()
        val pmIdx = r.readU8()
        val payMode = PAY_MODES.getOrNull(pmIdx) ?: r.readStr(32)
        val vrIdx = r.readU8()
        val varReason = VAR_REASONS.getOrNull(vrIdx) ?: r.readStr(32)
        val total = r.readQuantized50p()
        val orig = r.readQuantized50p()
        val paid = r.readQuantized50p()
        val udhaar = r.readSignedVarInt()
        val hash = r.readStr(24)
        val count = r.readVarInt().toInt()
        require(count in 0..2000) { "Invalid R1 line count" }
        val lines = ArrayList<QrCodec.ReceiptLine>(count)
        var pid = 0
        repeat(count) {
            pid += r.readVarInt().toInt()
            val qty = r.readQuantized10g()
            val pr = r.readQuantized50p()
            require(pid > 0) { "Invalid R1 line product ID" }
            lines.add(QrCodec.ReceiptLine(pid, qty, pr))
        }
        return QrCodec.ReceiptPayload(shopId, code, epoch, total, lines, orig, paid, varReason, payMode, shopName, udhaar, hash)
    }

    private fun frameBinary(prefix: String, rawBinary: ByteArray): List<String> {
        val compressed = compressWithDict(rawBinary)
        val crc = crc16Int(compressed)
        val packet = ByteArray(2 + compressed.size)
        packet[0] = ((crc ushr 8) and 0xFF).toByte()
        packet[1] = (crc and 0xFF).toByte()
        System.arraycopy(compressed, 0, packet, 2, compressed.size)
        val full = "$prefix:${QrCodec.encodeBase45(packet)}"
        if (full.length <= MAX_SINGLE_QR_CHARS) return listOf(full)
        val sid = "%04X".format(crc16Int(full.toByteArray(Charsets.UTF_8)))
        val chunks = full.chunked(MAX_SINGLE_QR_CHARS)
        return chunks.mapIndexed { idx, chunk -> "F${idx + 1}/${chunks.size}/$sid:$chunk" }
    }

    private fun unframeAndVerify(prefix: String, qrText: String): ByteArray {
        require(qrText.startsWith("$prefix:")) { "Expected $prefix: binary QR prefix" }
        val packet = QrCodec.decodeBase45(qrText.removePrefix("$prefix:"))
        require(packet.size >= 3) { "Truncated binary QR packet" }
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
            deflater.setDictionary(ZLIB_DICT)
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

    internal fun decompressWithDict(input: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(input)
        val out = ByteArrayOutputStream(minOf(input.size * 2, MAX_DECOMPRESSED_BYTES))
        val buf = ByteArray(256)
        var total = 0
        var dictApplied = false
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsDictionary()) {
                        require(!dictApplied) { "Unsupported zlib dictionary" }
                        inflater.setDictionary(ZLIB_DICT)
                        dictApplied = true
                        continue
                    }
                    if (inflater.needsInput()) break
                }
                total += count
                require(total <= MAX_DECOMPRESSED_BYTES) { "Binary QR exceeds 64 KB safe cap" }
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

    private fun writeSignedVarInt(out: ByteArrayOutputStream, value: Long) {
        val zz = (value shl 1) xor (value shr 63)
        var v = zz
        while (v.ushr(7) != 0L) {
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
            require(pos < data.size) { "Unexpected EOF in binary QR" }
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
            throw IllegalArgumentException("VarInt overflow in binary QR")
        }

        fun readSignedVarInt(): Long {
            val z = readVarInt()
            return (z ushr 1) xor -(z and 1L)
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
            require(len in 0..maxBytes) { "Binary QR string length out of bounds" }
            return if (len == 0) "" else String(readBytes(len), Charsets.UTF_8)
        }
    }
}
