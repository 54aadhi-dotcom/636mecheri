package com.mecheri636.offline.ui.catalog

import android.content.Context
import androidx.compose.runtime.Composable
import java.io.InputStream

object PanIndiaProduceNames {
    private val LANG_COLS = listOf("hi", "te", "kn", "ml", "mr", "gu", "bn", "or", "pa", "ur")
    @Volatile private var table: Map<Int, Map<String, String>> = emptyMap()

    fun init(ctx: Context) {
        if (table.isNotEmpty()) return
        runCatching { ctx.assets.open("produce_i18n.tsv").use { loadFromInputStream(it) } }
    }

    fun loadFromInputStream(stream: InputStream) {
        loadFromText(stream.bufferedReader(Charsets.UTF_8).readText())
    }

    fun loadFromText(tsv: String) {
        val out = HashMap<Int, Map<String, String>>(170)
        tsv.lineSequence().forEach { line ->
            if (line.isBlank() || line.startsWith("id\t")) return@forEach
            val cols = line.split("\t")
            val id = cols.firstOrNull()?.trim()?.toIntOrNull() ?: return@forEach
            val m = HashMap<String, String>(LANG_COLS.size)
            LANG_COLS.forEachIndexed { idx, code ->
                val v = cols.getOrNull(idx + 1)?.trim().orEmpty()
                if (v.isNotEmpty()) m[code] = v
            }
            out[id] = m
        }
        if (out.isNotEmpty()) table = out
    }

    private fun resolveCol(code: String): String = when (code.lowercase()) {
        "mai", "doi", "ne", "sa", "brx", "sat" -> "hi"
        "kok" -> "mr"
        "as", "mni" -> "bn"
        "ks", "sd" -> "ur"
        else -> code.lowercase()
    }

    fun mergeTranslations(extra: Map<Int, Map<String, String>>) {
        if (extra.isEmpty()) return
        val merged = HashMap<Int, Map<String, String>>(table.size + extra.size)
        merged.putAll(table)
        extra.forEach { (id, langs) ->
            val cur = merged[id]
            merged[id] = if (cur == null) langs else cur + langs
        }
        table = merged
    }

    fun nameForCode(code: String?, productId: Int, nameEn: String, nameTa: String): String {
        val c = code?.lowercase() ?: "ta"
        if (c == "ta") return nameTa.ifBlank { nameEn }
        if (c == "en") return nameEn.ifBlank { nameTa }
        val col = resolveCol(c)
        val hit = table[productId]?.get(col)
        return if (!hit.isNullOrBlank()) hit else nameEn.ifBlank { nameTa }
    }

    @Composable
    fun displayName(productId: Int, nameEn: String, nameTa: String): String =
        nameForCode(LocalIndiaLang.current.code, productId, nameEn, nameTa)
}
