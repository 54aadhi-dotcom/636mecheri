package com.mecheri636.offline.data.db

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

data class MpakItemMeta(
    val groupId: Int = 0,
    val safetyClass: Int = 0,
    val coldChainClass: Int = 0,
    val dietDot: Int = 0,
    val baseRootId: Int = 0,
    val gstBits: Int = 0
)

data class LoadedCatalogPack(
    val packVersion: Int,
    val products: List<MasterProductEntity>,
    val translations: Map<Int, Map<String, String>>,
    val metadataById: Map<Int, MpakItemMeta> = emptyMap(),
    val archivedIds: List<Int> = emptyList()
)

data class PackLoadResult(
    val pack: LoadedCatalogPack? = null,
    val error: String? = null
)

object OfflineCatalogPackLoader {
    const val ASSET_NAME = "catalog_pack_v1.mpak"
    private val EXTRA_LANGS = listOf("hi", "te", "kn", "ml")

    fun loadFromAssets(context: Context): LoadedCatalogPack? = loadFromAssetsWithStatus(context).pack

    fun loadFromAssetsWithStatus(context: Context): PackLoadResult = try {
        val rawText = context.assets.open(ASSET_NAME).use { raw ->
            val bis = BufferedInputStream(raw)
            bis.mark(24)
            val head = ByteArray(4)
            val readN = bis.read(head)
            bis.reset()

            when {
                readN == 4 && head[0] == 'M'.code.toByte() && head[1] == 'P'.code.toByte() &&
                    head[2] == 'K'.code.toByte() && head[3] == '3'.code.toByte() -> {
                    val dis = DataInputStream(bis)
                    val magic = ByteArray(4)
                    dis.readFully(magic)
                    dis.readUnsignedShort() // container version (3)
                    dis.readUnsignedShort() // langCount (23)
                    val cat3Len = dis.readInt()
                    dis.readInt() // tts1Len
                    dis.readInt() // stt1Len
                    val cat3Bytes = ByteArray(cat3Len)
                    dis.readFully(cat3Bytes)
                    GZIPInputStream(ByteArrayInputStream(cat3Bytes)).use { gz ->
                        BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { it.readText() }
                    }
                }
                readN >= 2 && (head[0].toInt() and 0xFF) == 0x1F && (head[1].toInt() and 0xFF) == 0x8B -> {
                    GZIPInputStream(bis).use { gz ->
                        BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { it.readText() }
                    }
                }
                else -> {
                    BufferedReader(InputStreamReader(bis, Charsets.UTF_8)).use { it.readText() }
                }
            }
        }
        PackLoadResult(pack = parseJson(rawText))
    } catch (e: Throwable) {
        PackLoadResult(error = "${e.javaClass.simpleName}: ${e.message}")
    }

    /**
     * O(1) per-language loader for TTS1 or STT1 chunks inside MPK3.
     * Decompresses ONLY the 1 active language into RAM (~10-25 KB).
     */
    fun loadBinaryLangChunk(context: Context, blockTag: String, iso4: String): ByteArray? = runCatching {
        context.assets.open(ASSET_NAME).use { raw ->
            val dis = DataInputStream(BufferedInputStream(raw))
            val magic = ByteArray(4)
            dis.readFully(magic)
            if (String(magic, Charsets.US_ASCII) != "MPK3") return null
            dis.readUnsignedShort() // version
            dis.readUnsignedShort() // langCount
            val cat3Len = dis.readInt()
            val tts1Len = dis.readInt()
            val stt1Len = dis.readInt()

            skipFully(dis, cat3Len.toLong())
            val targetLen = when (blockTag) {
                "TTS1" -> tts1Len
                "STT1" -> {
                    skipFully(dis, tts1Len.toLong())
                    stt1Len
                }
                else -> return null
            }
            if (targetLen <= 8) return null
            val block = ByteArray(targetLen)
            dis.readFully(block)
            extractLangFromIndexedBlock(block, blockTag, iso4)
        }
    }.getOrNull()

    fun extractLangFromIndexedBlock(block: ByteArray, expectedTag: String, iso4: String): ByteArray? {
        if (block.size < 8) return null
        val tag = String(block, 0, 4, Charsets.US_ASCII)
        if (tag != expectedTag) return null
        val bb = ByteBuffer.wrap(block).order(ByteOrder.BIG_ENDIAN)
        bb.position(4)
        bb.get() // schema version
        val langCount = bb.get().toInt() and 0xFF
        bb.short // rootCount

        var fallbackOff = -1
        var fallbackLen = 0
        for (i in 0 until langCount) {
            val codeBytes = ByteArray(4)
            bb.get(codeBytes)
            val code = String(codeBytes, Charsets.US_ASCII)
            bb.get() // tierAndScriptByte
            bb.get() // fallbackIdx
            val off = bb.int
            val compLen = bb.short.toInt() and 0xFFFF
            if (code == "enIN") {
                fallbackOff = off
                fallbackLen = compLen
            }
            if (code.equals(iso4, ignoreCase = true) && off >= 0 && off + compLen <= block.size) {
                return GZIPInputStream(ByteArrayInputStream(block, off, compLen)).use { it.readBytes() }
            }
        }
        if (fallbackOff >= 0 && fallbackOff + fallbackLen <= block.size) {
            return GZIPInputStream(ByteArrayInputStream(block, fallbackOff, fallbackLen)).use { it.readBytes() }
        }
        return null
    }

    private fun skipFully(dis: DataInputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        while (remaining > 0L) {
            val skipped = dis.skip(remaining)
            if (skipped <= 0L) {
                if (dis.read() == -1) break
                remaining -= 1L
            } else {
                remaining -= skipped
            }
        }
    }

    fun parseJson(rawText: String): LoadedCatalogPack {
        val root = JSONObject(rawText)
        val packVer = root.optInt("packVersion", 1)
        val catsObj = root.optJSONObject("categories") ?: JSONObject()
        val itemsArr = root.optJSONArray("items")
        val products = ArrayList<MasterProductEntity>(itemsArr?.length() ?: 0)
        val translations = HashMap<Int, Map<String, String>>(itemsArr?.length() ?: 0)
        val metadata = HashMap<Int, MpakItemMeta>(itemsArr?.length() ?: 0)

        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val row = itemsArr.optJSONArray(i) ?: continue
                val id = row.optInt(0, -1)
                if (id !in 1..9999) continue
                val catCode = row.optString(1, "").trim()
                val nameEn = row.optString(2, "").trim()
                val nameTa = row.optString(3, "").trim().ifBlank { nameEn }
                if (catCode.isBlank() || nameEn.isBlank()) continue
                val rawUnit = row.optString(4, "pc").trim().ifBlank { "pc" }
                val unit = if (rawUnit.length == 2 && rawUnit[0] == 'p' && rawUnit[1] == 'k') "pc" else rawUnit
                val perish = row.optInt(5, 0) == 1
                val kw = row.optString(6, "").trim()
                val catPair = catsObj.optJSONArray(catCode)
                val catEn = catPair?.optString(0, catCode)?.ifBlank { catCode } ?: catCode
                val catTa = catPair?.optString(1, catEn)?.ifBlank { catEn } ?: catEn
                val m = CatalogMetadataV3.metaFor(id, unit, catCode)
                val iconKey = row.optString(11, "").trim().ifBlank { "ic_shop_085" }
                val grpId = if (row.length() >= 18) row.optInt(12, 0) else 0
                val safeCls = if (row.length() >= 18) row.optInt(13, 0) else 0
                val coldCls = if (row.length() >= 18) row.optInt(14, 0) else 0
                val diet = if (row.length() >= 18) row.optInt(15, 0) else 0
                val rootId = if (row.length() >= 18) row.optInt(16, 0) else 0
                val gst = if (row.length() >= 18) row.optInt(17, 0) else 0

                products.add(
                    MasterProductEntity(
                        productId = id,
                        categoryCode = catCode,
                        categoryEn = catEn,
                        categoryTa = catTa,
                        nameEn = nameEn,
                        nameTa = nameTa,
                        defaultUnit = unit,
                        iconResName = iconKey,
                        catalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
                        shapeCode = m.shapeCode,
                        colorCode = m.colorCode,
                        sizeRank = m.sizeRank,
                        weightRank = m.weightRank,
                        searchKeywords = kw.ifBlank { m.searchKeywords },
                        isPerishable = perish,
                        defBundleMilli = m.defBundleMilli,
                        unitStepMode = m.unitStepMode,
                        isArchived = false,
                        groupId = grpId,
                        safetyClass = safeCls,
                        coldChainClass = coldCls,
                        dietDot = diet,
                        baseRootId = rootId,
                        gstBits = gst
                    )
                )

                val langMap = HashMap<String, String>(4)
                EXTRA_LANGS.forEachIndexed { idx, code ->
                    val v = row.optString(7 + idx, "").trim()
                    if (v.isNotEmpty()) langMap[code] = v
                }
                if (langMap.isNotEmpty()) translations[id] = langMap

                if (row.length() >= 18) {
                    metadata[id] = MpakItemMeta(
                        groupId = row.optInt(12, 0),
                        safetyClass = row.optInt(13, 0),
                        coldChainClass = row.optInt(14, 0),
                        dietDot = row.optInt(15, 0),
                        baseRootId = row.optInt(16, 0),
                        gstBits = row.optInt(17, 0)
                    )
                }
            }
        }
        val archivedArr = root.optJSONArray("archivedIds")
        val archivedIds = ArrayList<Int>(archivedArr?.length() ?: 0)
        if (archivedArr != null) {
            for (i in 0 until archivedArr.length()) {
                val aid = archivedArr.optInt(i, -1)
                if (aid in 1..9999) archivedIds.add(aid)
            }
        }
        return LoadedCatalogPack(packVer, products, translations, metadata, archivedIds)
    }
}
