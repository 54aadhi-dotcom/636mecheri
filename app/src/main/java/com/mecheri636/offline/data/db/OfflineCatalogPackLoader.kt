package com.mecheri636.offline.data.db

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class LoadedCatalogPack(
    val packVersion: Int,
    val products: List<MasterProductEntity>,
    val translations: Map<Int, Map<String, String>>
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
            bis.mark(4)
            val b0 = bis.read()
            val b1 = bis.read()
            bis.reset()
            val stream = if (b0 == 0x1F && b1 == 0x8B) GZIPInputStream(bis) else bis
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        }
        PackLoadResult(pack = parseJson(rawText))
    } catch (e: Throwable) {
        PackLoadResult(error = "${e.javaClass.simpleName}: ${e.message}")
    }

    fun parseJson(rawText: String): LoadedCatalogPack {
        val root = JSONObject(rawText)
        val packVer = root.optInt("packVersion", 1)
        val catsObj = root.optJSONObject("categories") ?: JSONObject()
        val itemsArr = root.optJSONArray("items")
        val products = ArrayList<MasterProductEntity>(itemsArr?.length() ?: 0)
        val translations = HashMap<Int, Map<String, String>>(itemsArr?.length() ?: 0)

        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val row = itemsArr.optJSONArray(i) ?: continue
                val id = row.optInt(0, -1)
                if (id !in 1..9999) continue
                val catCode = row.optString(1, "").trim()
                val nameEn = row.optString(2, "").trim()
                val nameTa = row.optString(3, "").trim().ifBlank { nameEn }
                if (catCode.isBlank() || nameEn.isBlank()) continue
                val unit = row.optString(4, "pk").trim().ifBlank { "pk" }
                val perish = row.optInt(5, 0) == 1
                val kw = row.optString(6, "").trim()

                val catPair = catsObj.optJSONArray(catCode)
                val catEn = catPair?.optString(0, catCode)?.ifBlank { catCode } ?: catCode
                val catTa = catPair?.optString(1, catEn)?.ifBlank { catEn } ?: catEn
                val m = CatalogMetadataV3.metaFor(id, unit)

                products.add(
                    MasterProductEntity(
                        productId = id,
                        categoryCode = catCode,
                        categoryEn = catEn,
                        categoryTa = catTa,
                        nameEn = nameEn,
                        nameTa = nameTa,
                        defaultUnit = unit,
                        iconResName = "ic_shop_${catCode.lowercase()}",
                        catalogVersion = MasterCatalogSeeder.CURRENT_CATALOG_VERSION,
                        shapeCode = m.shapeCode,
                        colorCode = m.colorCode,
                        sizeRank = m.sizeRank,
                        weightRank = m.weightRank,
                        searchKeywords = kw.ifBlank { m.searchKeywords },
                        isPerishable = perish,
                        defBundleMilli = m.defBundleMilli,
                        unitStepMode = m.unitStepMode,
                        isArchived = false
                    )
                )

                val langMap = HashMap<String, String>(4)
                EXTRA_LANGS.forEachIndexed { idx, code ->
                    val v = row.optString(7 + idx, "").trim()
                    if (v.isNotEmpty()) langMap[code] = v
                }
                if (langMap.isNotEmpty()) translations[id] = langMap
            }
        }
        return LoadedCatalogPack(packVer, products, translations)
    }
}
