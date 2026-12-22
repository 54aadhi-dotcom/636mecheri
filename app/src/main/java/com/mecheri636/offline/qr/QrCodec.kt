package com.mecheri636.offline.qr

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

object QrCodec {
    private const val MAX_SINGLE_QR_CHARS = 640
    private const val MAX_DECOMPRESSED_BYTES = 65_536

    // RFC 9285 Base45 alphabet (100% valid QR 5.5-bit Alphanumeric mode)
    private const val B45_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ \$%*+-./:"

    // Retained ONLY for decoding legacy v1.0.3 Z1: QR codes (never used for encoding)
    private const val LEGACY_B85_ALPHABET =
        "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz!#$%&()*+-;<=>?@^_`{|}~"

    data class SellerBoardPayload(
        val catalogVersion: Int,
        val shopId: String,
        val shopName: String,
        val epochMinutes: Long,
        val items: List<SellerItemQuote>,
        val boardValidUntil: Long = 0L,
        val upiVpa: String = "",
        val shopMobile: String = "",
        val shopArea: String = "",
        val langCode: String = "en"
    )

    data class SellerItemQuote(
        val productId: Int,
        val pricePaise: Long,
        val qualityGrade: String,
        val stockStatus: Int,
        val stockQtyMilli: Long = 0L,
        val bulkMinQtyMilli: Long = 0L,
        val bulkPricePaise: Long = 0L,
        val minOrderMilli: Long = 100L,
        val stepQtyMilli: Long = 100L,
        val varietyTag: String = ""
    )

    data class BuyerCartPayload(
        val shopId: String,
        val buyerAlias: String,
        val epochMinutes: Long,
        val items: List<CartLine>,
        val cartNonce: String = "",
        val buyerMobile: String = "",
        val buyerArea: String = "",
        val langCode: String = "en"
    )

    data class CartLine(val productId: Int, val qtyMilli: Long, val grade: String = "A")

    data class ReceiptPayload(
        val shopId: String,
        val receiptCode: String,
        val epochMinutes: Long,
        val totalPaise: Long,
        val lines: List<ReceiptLine>,
        val originalTotalPaise: Long = totalPaise,
        val paidPaise: Long = totalPaise,
        val varianceReason: String = "EXACT",
        val paymentMode: String = "CASH",
        val shopName: String = "",
        val udhaarBalancePaise: Long = 0L,
        val receiptHash: String = ""
    )

    data class ReceiptLine(val productId: Int, val qtyMilli: Long, val unitPricePaise: Long)

    data class SosRelayChunk(
        val kind: String,
        val relaySessionId: String,
        val shopId: String,
        val shopName: String,
        val upiVpa: String,
        val epochMinutes: Long,
        val body: String
    )

    fun encodeSellerBoard(board: SellerBoardPayload): List<String> {
        val safeShop = QrFirewall.sanitizeText(board.shopName, 28)
        val safeUpi = QrFirewall.sanitizeText(board.upiVpa, 48)
        val itemPart = board.items.joinToString(",") { q ->
            val tag = if (q.varietyTag.startsWith("V2|")) {
                q.varietyTag.take(512).replace("|", "^").replace(":", "~").replace(",", ";")
            } else {
                QrFirewall.sanitizeText(q.varietyTag, 12).replace(":", "").replace(",", "")
            }
            "${q.productId}:${q.pricePaise}:${q.qualityGrade.take(1)}${q.stockStatus}:${q.stockQtyMilli}:${q.bulkMinQtyMilli}:${q.bulkPricePaise}:${q.minOrderMilli}:${q.stepQtyMilli}:$tag"
        }
        val raw = "S2|${board.catalogVersion}|${board.shopId}|$safeShop|${board.epochMinutes}|${board.boardValidUntil}|$safeUpi|$itemPart"
        return compressAndFrame(raw)
    }

    fun encodeSellerBoardBinary(board: SellerBoardPayload): List<String> = BinaryQrCodec.encodeSellerS1(board)

    fun decodeSellerBoard(assembledPayload: String): SellerBoardPayload {
        if (assembledPayload.startsWith("S1:")) return BinaryQrCodec.decodeSellerS1(assembledPayload)
        val unpacked = unpackIfCompressed(assembledPayload)
        val (body, expectedCrc) = verifyAndStripCrc(unpacked)
        require(crc16Hex(body) == expectedCrc) { "Corrupted Shop QR checksum" }
        val parts = body.split("|")
        return when {
            parts.size == 6 && parts[0] == "S1" -> {
                val ver = requireNotNull(parts[1].toIntOrNull()) { "Invalid Shop QR version" }
                val ep = requireNotNull(parts[4].toLongOrNull()) { "Invalid Shop QR time" }
                val items = if (parts[5].isBlank()) emptyList() else parts[5].split(",").mapNotNull { token ->
                    val seg = token.split(":")
                    val pid = seg.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    val pr = seg.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                    val gs = seg.getOrNull(2).orEmpty()
                    SellerItemQuote(pid, pr, gs.getOrNull(0)?.toString() ?: "A", gs.getOrNull(1)?.digitToIntOrNull() ?: 1)
                }
                SellerBoardPayload(ver, parts[2], parts[3], ep, items)
            }
            parts.size == 8 && parts[0] == "S2" -> {
                val ver = requireNotNull(parts[1].toIntOrNull()) { "Invalid Shop QR version" }
                val ep = requireNotNull(parts[4].toLongOrNull()) { "Invalid Shop QR time" }
                val items = if (parts[7].isBlank()) emptyList() else parts[7].split(",").mapNotNull { token ->
                    val seg = token.split(":")
                    val pid = seg.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    val pr = seg.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                    val gs = seg.getOrNull(2).orEmpty()
                    SellerItemQuote(
                        productId = pid, pricePaise = pr,
                        qualityGrade = gs.getOrNull(0)?.toString() ?: "A",
                        stockStatus = gs.getOrNull(1)?.digitToIntOrNull() ?: 1,
                        stockQtyMilli = seg.getOrNull(3)?.toLongOrNull() ?: 0L,
                        bulkMinQtyMilli = seg.getOrNull(4)?.toLongOrNull() ?: 0L,
                        bulkPricePaise = seg.getOrNull(5)?.toLongOrNull() ?: 0L,
                        minOrderMilli = seg.getOrNull(6)?.toLongOrNull() ?: 100L,
                        stepQtyMilli = seg.getOrNull(7)?.toLongOrNull() ?: 100L,
                        varietyTag = seg.getOrNull(8).orEmpty().let { rawT ->
                            if (rawT.startsWith("V2^")) rawT.replace("^", "|").replace("~", ":").replace(";", ",") else rawT
                        }
                    )
                }
                SellerBoardPayload(ver, parts[2], parts[3], ep, items, parts[5].toLongOrNull() ?: 0L, parts[6])
            }
            else -> throw IllegalArgumentException("Invalid Shop QR header")
        }
    }

    // Preserves plain C2 format so v1.0.3 sellers can always scan v2.0 buyer carts.
    fun encodeBuyerCart(cart: BuyerCartPayload): String {
        val safeAlias = QrFirewall.sanitizeText(cart.buyerAlias, 12)
        val nonce = cart.cartNonce.ifBlank { "${cart.epochMinutes}_${cart.items.size}" }
        val itemPart = cart.items.joinToString(",") { "${it.productId}:${it.qtyMilli}" }
        val raw = "C2|${cart.shopId}|$safeAlias|${cart.epochMinutes}|$nonce|$itemPart"
        return "$raw|${crc16Hex(raw)}"
    }

    // Optional Z2: Base45 encoder for very large buyer carts when needed.
    fun encodeBuyerCartCompressed(cart: BuyerCartPayload): List<String> {
        val safeAlias = QrFirewall.sanitizeText(cart.buyerAlias, 12)
        val nonce = cart.cartNonce.ifBlank { "${cart.epochMinutes}_${cart.items.size}" }
        val itemPart = cart.items.joinToString(",") { "${it.productId}:${it.qtyMilli}" }
        val raw = "C2|${cart.shopId}|$safeAlias|${cart.epochMinutes}|$nonce|$itemPart"
        return compressAndFrame(raw)
    }

    fun encodeBuyerCartAdaptive(cart: BuyerCartPayload, maxUtf8Bytes: Int = 380): List<String> {
        val plain = encodeBuyerCart(cart)
        return if (plain.toByteArray(Charsets.UTF_8).size <= maxUtf8Bytes) listOf(plain)
        else encodeBuyerCartCompressed(cart)
    }

    fun encodeBuyerCartBinary(cart: BuyerCartPayload, includeIdentity: Boolean = true): List<String> = BinaryQrCodec.encodeBuyerB1(cart, includeIdentity)

    fun decodeBuyerCart(qrText: String): BuyerCartPayload {
        if (qrText.startsWith("B1:")) return BinaryQrCodec.decodeBuyerB1(qrText)
        val unpacked = unpackIfCompressed(qrText)
        val (body, expectedCrc) = verifyAndStripCrc(unpacked)
        require(crc16Hex(body) == expectedCrc) { "Corrupted Cart QR checksum" }
        val parts = body.split("|")
        return when {
            parts.size == 5 && parts[0] == "C1" -> BuyerCartPayload(
                shopId = parts[1], buyerAlias = parts[2],
                epochMinutes = requireNotNull(parts[3].toLongOrNull()) { "Invalid Cart QR time" },
                items = parseCartLines(parts[4]), cartNonce = "${parts[1]}_${parts[3]}"
            )
            parts.size == 6 && parts[0] == "C2" -> BuyerCartPayload(
                shopId = parts[1], buyerAlias = parts[2],
                epochMinutes = requireNotNull(parts[3].toLongOrNull()) { "Invalid Cart QR time" },
                items = parseCartLines(parts[5]), cartNonce = parts[4]
            )
            else -> throw IllegalArgumentException("Invalid Cart QR header")
        }
    }

    fun encodeReceipt(receipt: ReceiptPayload): String {
        val linesPart = receipt.lines.joinToString(",") { "${it.productId}:${it.qtyMilli}:${it.unitPricePaise}" }
        val raw = "R2|${receipt.shopId}|${receipt.receiptCode}|${receipt.epochMinutes}|${receipt.totalPaise}|${receipt.originalTotalPaise}|${receipt.paidPaise}|${receipt.varianceReason}|${receipt.paymentMode}|$linesPart"
        return "$raw|${crc16Hex(raw)}"
    }

    fun encodeReceiptBinary(receipt: ReceiptPayload): List<String> = BinaryQrCodec.encodeReceiptR1(receipt)

    fun decodeReceipt(qrText: String): ReceiptPayload {
        if (qrText.startsWith("R1:")) return BinaryQrCodec.decodeReceiptR1(qrText)
        val unpacked = unpackIfCompressed(qrText)
        val (body, expectedCrc) = verifyAndStripCrc(unpacked)
        require(crc16Hex(body) == expectedCrc) { "Corrupted Receipt QR checksum" }
        val parts = body.split("|")
        return when {
            parts.size == 6 && parts[0] == "R1" -> ReceiptPayload(
                parts[1], parts[2],
                requireNotNull(parts[3].toLongOrNull()) { "Invalid Receipt QR time" },
                requireNotNull(parts[4].toLongOrNull()) { "Invalid Receipt QR total" },
                parseReceiptLines(parts[5])
            )
            parts.size == 10 && parts[0] == "R2" -> ReceiptPayload(
                shopId = parts[1], receiptCode = parts[2],
                epochMinutes = requireNotNull(parts[3].toLongOrNull()) { "Invalid Receipt QR time" },
                totalPaise = requireNotNull(parts[4].toLongOrNull()) { "Invalid Receipt QR total" },
                lines = parseReceiptLines(parts[9]),
                originalTotalPaise = requireNotNull(parts[5].toLongOrNull()) { "Invalid Receipt orig total" },
                paidPaise = requireNotNull(parts[6].toLongOrNull()) { "Invalid Receipt paid" },
                varianceReason = parts[7], paymentMode = parts[8]
            )
            else -> throw IllegalArgumentException("Invalid Receipt QR header")
        }
    }

    // Independent priority-chunked Battery-SOS relay frames (X1=Seller, B1=Buyer, X3=Return Sync).
    fun encodeSosChunk(chunk: SosRelayChunk): List<String> {
        val safeName = QrFirewall.sanitizeText(chunk.shopName, 24)
        val safeUpi = QrFirewall.sanitizeText(chunk.upiVpa, 48)
        val raw = "${chunk.kind}|${chunk.relaySessionId}|${chunk.shopId}|$safeName|$safeUpi|${chunk.epochMinutes}|${chunk.body}"
        return compressAndFrame(raw)
    }

    fun decodeSosChunk(qrText: String): SosRelayChunk {
        val unpacked = unpackIfCompressed(qrText)
        val (body, expectedCrc) = verifyAndStripCrc(unpacked)
        require(crc16Hex(body) == expectedCrc) { "Corrupted SOS QR checksum" }
        val parts = body.split("|", limit = 7)
        require(parts.size == 7 && parts[0] in setOf("X1", "B1", "X3")) { "Invalid SOS QR header" }
        val ep = requireNotNull(parts[5].toLongOrNull()) { "Invalid SOS QR time" }
        return SosRelayChunk(parts[0], parts[1], parts[2], parts[3], parts[4], ep, parts[6])
    }

    private fun parseCartLines(raw: String): List<CartLine> =
        if (raw.isBlank()) emptyList() else raw.split(",").map { token ->
            val seg = token.split(":")
            val pid = requireNotNull(seg.getOrNull(0)?.toIntOrNull()) { "Malformed cart item ID" }
            val qty = requireNotNull(seg.getOrNull(1)?.toLongOrNull()) { "Malformed cart qty" }
            require(pid > 0 && qty > 0L) { "Invalid cart line bounds" }
            CartLine(pid, qty)
        }

    private fun parseReceiptLines(raw: String): List<ReceiptLine> =
        if (raw.isBlank()) emptyList() else raw.split(",").map { token ->
            val seg = token.split(":")
            val pid = requireNotNull(seg.getOrNull(0)?.toIntOrNull()) { "Malformed receipt item ID" }
            val qty = requireNotNull(seg.getOrNull(1)?.toLongOrNull()) { "Malformed receipt qty" }
            val pr = requireNotNull(seg.getOrNull(2)?.toLongOrNull()) { "Malformed receipt price" }
            ReceiptLine(pid, qty, pr)
        }

    // Uses Z2: RFC 9285 Base45 + session-ID multi-frame header (100% QR Alphanumeric mode).
    private fun compressAndFrame(raw: String): List<String> {
        val signed = "$raw|${crc16Hex(raw)}"
        val compressed = "Z2:" + encodeBase45(zlibCompress(signed.toByteArray(Charsets.UTF_8)))
        if (compressed.length <= MAX_SINGLE_QR_CHARS) return listOf(compressed)
        val sessionId = crc16Hex(compressed)
        val chunks = compressed.chunked(MAX_SINGLE_QR_CHARS)
        return chunks.mapIndexed { idx, chunk -> "F${idx + 1}/${chunks.size}/$sessionId:$chunk" }
    }

    fun peekHeader(text: String): String = when {
        text.startsWith("M636S3:") -> "M636S3"
        text.startsWith("M636C3:") -> "M636C3"
        text.startsWith("S2D:") -> "S2D_BIN"
        text.startsWith("S2:") -> "S2_BIN"
        text.startsWith("B2:") -> "B2_BIN"
        text.startsWith("LTF:") -> "LTF_BIN"
        text.startsWith("B1:") -> "B1_BIN"
        text.startsWith("S1:") -> "S1_BIN"
        text.startsWith("R1:") -> "R1_BIN"
        else -> runCatching { unpackIfCompressed(text) }.getOrDefault(text).substringBefore("|")
    }

    private fun unpackIfCompressed(text: String): String = when {
        text.startsWith("Z2:") ->
            zlibDecompress(decodeBase45(text.removePrefix("Z2:"))).toString(Charsets.UTF_8)
        text.startsWith("Z1:") ->
            zlibDecompress(decodeLegacyBase85(text.removePrefix("Z1:"))).toString(Charsets.UTF_8)
        else -> text
    }

    private fun verifyAndStripCrc(text: String): Pair<String, String> {
        val lastBar = text.lastIndexOf('|')
        require(lastBar > 0) { "Missing CRC delimiter" }
        return text.substring(0, lastBar) to text.substring(lastBar + 1)
    }

    private fun crc16Hex(text: String): String {
        val crc = CRC32()
        crc.update(text.toByteArray(Charsets.UTF_8))
        return "%04X".format(crc.value and 0xFFFFL)
    }

    private fun zlibCompress(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        return try {
            deflater.setInput(input); deflater.finish()
            val out = ByteArrayOutputStream(input.size)
            val buf = ByteArray(256)
            while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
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
                if (count == 0) {
                    if (inflater.needsDictionary()) throw IllegalArgumentException("Unsupported zlib dictionary")
                    if (inflater.needsInput()) break
                }
                total += count
                require(total <= MAX_DECOMPRESSED_BYTES) { "QR payload exceeds safe decompressed limit" }
                out.write(buf, 0, count)
            }
        } finally {
            inflater.end()
        }
        return out.toByteArray()
    }

    fun encodeBase45(data: ByteArray): String {
        val sb = StringBuilder((data.size * 3) / 2 + 2)
        var i = 0
        while (i < data.size) {
            if (i + 1 < data.size) {
                val v = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
                val e = v / 2025
                val rem = v % 2025
                val d = rem / 45
                val c = rem % 45
                sb.append(B45_ALPHABET[c]).append(B45_ALPHABET[d]).append(B45_ALPHABET[e])
                i += 2
            } else {
                val v = data[i].toInt() and 0xFF
                val d = v / 45
                val c = v % 45
                sb.append(B45_ALPHABET[c]).append(B45_ALPHABET[d])
                i += 1
            }
        }
        return sb.toString()
    }

    fun decodeBase45(encoded: String): ByteArray {
        require(encoded.length % 3 != 1) { "Invalid Base45 length" }
        val out = ByteArrayOutputStream((encoded.length * 2) / 3 + 1)
        var i = 0
        while (i < encoded.length) {
            if (i + 2 < encoded.length) {
                val c = B45_ALPHABET.indexOf(encoded[i])
                val d = B45_ALPHABET.indexOf(encoded[i + 1])
                val e = B45_ALPHABET.indexOf(encoded[i + 2])
                require(c >= 0 && d >= 0 && e >= 0) { "Invalid Base45 char" }
                val v = c + d * 45 + e * 2025
                require(v <= 0xFFFF) { "Invalid Base45 3-char value" }
                out.write((v shr 8) and 0xFF)
                out.write(v and 0xFF)
                i += 3
            } else {
                val c = B45_ALPHABET.indexOf(encoded[i])
                val d = B45_ALPHABET.indexOf(encoded[i + 1])
                require(c >= 0 && d >= 0) { "Invalid Base45 char" }
                val v = c + d * 45
                require(v <= 0xFF) { "Invalid Base45 2-char value" }
                out.write(v and 0xFF)
                i += 2
            }
        }
        return out.toByteArray()
    }

    private fun decodeLegacyBase85(encoded: String): ByteArray {
        val out = ByteArrayOutputStream((encoded.length * 4) / 5)
        var i = 0
        while (i < encoded.length) {
            val rem = minOf(5, encoded.length - i)
            var value = 0L
            for (j in 0 until 5) {
                val idx = if (j < rem) LEGACY_B85_ALPHABET.indexOf(encoded[i + j]) else 84
                require(idx >= 0) { "Invalid legacy Base85 char" }
                value = value * 85L + idx.toLong()
            }
            val bytes = byteArrayOf(
                ((value shr 24) and 0xFF).toByte(),
                ((value shr 16) and 0xFF).toByte(),
                ((value shr 8) and 0xFF).toByte(),
                (value and 0xFF).toByte()
            )
            out.write(bytes, 0, if (rem < 5) rem - 1 else 4)
            i += 5
        }
        return out.toByteArray()
    }
}

class MultiFrameQrAssembler {
    private var expectedTotal = 0
    private var activeSessionId = ""
    private var lastFrameMs = 0L
    private val collected = mutableMapOf<Int, String>()

    sealed class Result {
        data class Progress(
            val received: Int,
            val total: Int,
            val receivedIndices: Set<Int> = emptySet(),
            val sessionId: String = ""
        ) : Result()

        data class Complete(val fullPayload: String) : Result()
    }

    fun feed(rawQr: String): Result {
        val now = System.currentTimeMillis()
        if (lastFrameMs > 0L && (now - lastFrameMs) > 60_000L) reset()
        lastFrameMs = now
        val match = Regex("^F(\\d{1,2})/(\\d{1,2})(?:/([0-9A-Za-z]{2,8}))?:(.*)$", RegexOption.DOT_MATCHES_ALL)
            .matchEntire(rawQr)
        if (match == null) {
            reset()
            return Result.Complete(rawQr)
        }
        val idx = match.groupValues[1].toIntOrNull() ?: return Result.Complete(rawQr)
        val total = match.groupValues[2].toIntOrNull() ?: return Result.Complete(rawQr)
        val sessionId = match.groupValues[3]
        if (total !in 1..20 || idx !in 1..total) {
            reset()
            return Result.Complete(rawQr)
        }
        if (total != expectedTotal || sessionId != activeSessionId) {
            collected.clear()
            expectedTotal = total
            activeSessionId = sessionId
        }
        collected[idx] = match.groupValues[4]
        return if (collected.size == expectedTotal) {
            val merged = (1..expectedTotal).joinToString("") { collected[it].orEmpty() }
            reset()
            Result.Complete(merged)
        } else {
            Result.Progress(collected.size, expectedTotal, collected.keys.toSet(), activeSessionId)
        }
    }

    fun reset() {
        expectedTotal = 0
        activeSessionId = ""
        lastFrameMs = 0L
        collected.clear()
    }
}
