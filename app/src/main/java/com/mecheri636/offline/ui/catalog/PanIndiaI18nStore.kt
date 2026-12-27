package com.mecheri636.offline.ui.catalog

import android.content.Context
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * Commit G2A: O(1) per-language gzipped catalog name store.
 * Reads assets/i18n/items_<lang>.tsv.gz (or base-script fallback) on Dispatchers.IO.
 * Keeps ONLY 1 active language in RAM (< 120 KB) and frees the previous language immediately on switch.
 * Adding item #1,923..#10,000 or language #24..#50 requires only updating asset files — zero Kotlin changes.
 */
object PanIndiaI18nStore {
    private const val ASSET_PREFIX = "i18n/items_"
    private const val ASSET_SUFFIX = ".tsv.gz"

    @Volatile private var activeLangCode: String = ""
    @Volatile private var activeBaseCode: String = ""
    @Volatile private var activeItems: Map<Int, String> = emptyMap()

    fun activeLang(): String = activeLangCode

    fun loadedCount(): Int = activeItems.size

    fun clear() {
        activeLangCode = ""
        activeBaseCode = ""
        activeItems = emptyMap()
    }

    fun loadActiveLanguage(ctx: Context, langCode: String): Boolean {
        val clean = langCode.trim().lowercase().ifBlank { "ta" }
        val base = PanIndiaStrings.resolveBaseLang(clean)
        if (clean == "en" || clean == "ta") {
            val changed = activeItems.isNotEmpty() || activeLangCode != clean
            activeLangCode = clean
            activeBaseCode = base
            activeItems = emptyMap()
            return changed
        }
        if (activeLangCode == clean && activeItems.isNotEmpty()) return false

        val candidates = if (clean != base) listOf(clean, base) else listOf(clean)
        for (cand in candidates) {
            // Android AAPT2 automatically unzips assets/*.gz and strips ".gz" inside APKs!
            // Try plain ".tsv" first (standard APK path), then ".tsv.gz" fallback, with magic-byte auto-detect.
            val paths = listOf("$ASSET_PREFIX$cand.tsv", "$ASSET_PREFIX$cand$ASSET_SUFFIX")
            for (assetPath in paths) {
                val parsed = runCatching {
                    ctx.assets.open(assetPath).use { raw ->
                        parseTsv(readAutoStreamText(raw))
                    }
                }.getOrNull()
                if (parsed != null && parsed.isNotEmpty()) {
                    activeLangCode = clean
                    activeBaseCode = cand
                    activeItems = parsed
                    return true
                }
            }
        }
        val hadItems = activeItems.isNotEmpty()
        activeLangCode = clean
        activeBaseCode = base
        activeItems = emptyMap()
        return hadItems
    }

    fun readAutoStreamText(raw: InputStream): String {
        val bis = java.io.BufferedInputStream(raw)
        bis.mark(4)
        val b0 = bis.read()
        val b1 = bis.read()
        bis.reset()
        val effective: InputStream = if (b0 == 0x1F && b1 == 0x8B) GZIPInputStream(bis) else bis
        return effective.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun loadFromAutoStream(langCode: String, stream: InputStream): Int {
        return loadFromText(langCode, readAutoStreamText(stream))
    }

    fun loadFromGzipStream(langCode: String, gzipStream: InputStream): Int {
        return loadFromAutoStream(langCode, gzipStream)
    }

    fun loadFromText(langCode: String, tsvText: String): Int {
        val clean = langCode.trim().lowercase().ifBlank { "hi" }
        val parsed = parseTsv(tsvText)
        activeLangCode = clean
        activeBaseCode = PanIndiaStrings.resolveBaseLang(clean)
        activeItems = parsed
        return parsed.size
    }

    private fun parseTsv(tsvText: String): Map<Int, String> {
        val out = HashMap<Int, String>(2048)
        tsvText.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val tabIdx = line.indexOf(9.toChar())
            if (tabIdx <= 0) return@forEach
            val id = line.substring(0, tabIdx).trim().toIntOrNull() ?: return@forEach
            val name = line.substring(tabIdx + 1).trim()
            if (name.isNotEmpty()) out[id] = name
        }
        return out
    }

    fun nameOrNull(langCode: String?, productId: Int): String? {
        val items = activeItems
        if (items.isEmpty()) return null
        val clean = langCode?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty() || clean == "en" || clean == "ta") return null
        val base = PanIndiaStrings.resolveBaseLang(clean)
        if (clean == activeLangCode || clean == activeBaseCode || base == activeBaseCode) {
            return items[productId]
        }
        return null
    }
}
