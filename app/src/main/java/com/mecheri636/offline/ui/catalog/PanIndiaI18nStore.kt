package com.mecheri636.offline.ui.catalog

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * Commit G2A + G2C + G3 + G3B: O(1) per-language gzipped/AAPT2-plain catalog AND UI string store.
 * Reads assets/i18n/items_<lang>.tsv(.gz) and assets/i18n/ui_<lang>.tsv(.gz) on Dispatchers.IO.
 * Keeps ONLY 1 active language in RAM (< 180 KB) and frees the previous language immediately on switch.
 * Tamil ("ta") uses built-in Room nameTa for items and loads ui_ta.tsv(.gz) for newly wrapped UI keys.
 */
object PanIndiaI18nStore {
    private const val ASSET_PREFIX = "i18n/items_"
    private const val UI_ASSET_PREFIX = "i18n/ui_"
    private const val ASSET_SUFFIX = ".tsv.gz"

    @Volatile private var activeLangCode: String = ""
    @Volatile private var activeBaseCode: String = ""
    @Volatile private var activeItems: Map<Int, String> = emptyMap()
    @Volatile private var activeUi: Map<String, String> = emptyMap()

    val revisionFlow: MutableStateFlow<Int> = MutableStateFlow(0)

    fun activeLang(): String = activeLangCode

    fun loadedCount(): Int = activeItems.size

    fun loadedUiCount(): Int = activeUi.size

    @Composable
    fun currentRevision(): Int = revisionFlow.collectAsState().value

    fun clear() {
        activeLangCode = ""
        activeBaseCode = ""
        activeItems = emptyMap()
        activeUi = emptyMap()
        revisionFlow.value = revisionFlow.value + 1
    }

    fun loadActiveLanguage(ctx: Context, langCode: String): Boolean {
        val clean = langCode.trim().lowercase().ifBlank { "ta" }
        val base = PanIndiaStrings.resolveBaseLang(clean)
        if (clean == "en") {
            val changed = activeItems.isNotEmpty() || activeUi.isNotEmpty() || activeLangCode != clean
            activeLangCode = clean
            activeBaseCode = base
            activeItems = emptyMap()
            activeUi = emptyMap()
            if (changed) revisionFlow.value = revisionFlow.value + 1
            return changed
        }
        if (clean == "ta") {
            if (activeLangCode == "ta" && activeItems.isEmpty() && activeUi.isNotEmpty()) return false
            val loadedUi = loadUiAssetForCandidates(ctx, listOf("ta"))
            val changed = activeItems.isNotEmpty() || activeLangCode != "ta" || loadedUi != null
            activeLangCode = "ta"
            activeBaseCode = "ta"
            activeItems = emptyMap()
            activeUi = loadedUi ?: emptyMap()
            if (changed) revisionFlow.value = revisionFlow.value + 1
            return changed
        }
        if (activeLangCode == clean && activeItems.isNotEmpty() && activeUi.isNotEmpty()) return false

        val candidates = if (clean != base) listOf(clean, base) else listOf(clean)

        var loadedItems: Map<Int, String>? = null
        var loadedItemsBase: String = base
        for (cand in candidates) {
            val paths = listOf("$ASSET_PREFIX$cand.tsv", "$ASSET_PREFIX$cand$ASSET_SUFFIX")
            for (assetPath in paths) {
                val parsed = runCatching {
                    ctx.assets.open(assetPath).use { raw ->
                        parseTsv(readAutoStreamText(raw))
                    }
                }.getOrNull()
                if (parsed != null && parsed.isNotEmpty()) {
                    loadedItems = parsed
                    loadedItemsBase = cand
                    break
                }
            }
            if (loadedItems != null) break
        }

        val loadedUi = loadUiAssetForCandidates(ctx, candidates)
        val hadAny = activeItems.isNotEmpty() || activeUi.isNotEmpty()
        activeLangCode = clean
        activeBaseCode = if (loadedItems != null) loadedItemsBase else base
        activeItems = loadedItems ?: emptyMap()
        activeUi = loadedUi ?: emptyMap()
        val changed = hadAny || activeItems.isNotEmpty() || activeUi.isNotEmpty()
        if (changed) revisionFlow.value = revisionFlow.value + 1
        return changed
    }

    private fun loadUiAssetForCandidates(ctx: Context, candidates: List<String>): Map<String, String>? {
        for (cand in candidates) {
            val paths = listOf("$UI_ASSET_PREFIX$cand.tsv", "$UI_ASSET_PREFIX$cand$ASSET_SUFFIX")
            for (assetPath in paths) {
                val parsed = runCatching {
                    ctx.assets.open(assetPath).use { raw ->
                        parseStringTsv(readAutoStreamText(raw))
                    }
                }.getOrNull()
                if (parsed != null && parsed.isNotEmpty()) {
                    return parsed
                }
            }
        }
        return null
    }

    /**
     * Read-only preview loader for multi-language legal sheets.
     * Reads ui_<lang>.tsv(.gz) without overwriting active catalog/UI language RAM state.
     */
    fun readUiMapForPreview(ctx: Context, langCode: String): Map<String, String> {
        val clean = langCode.trim().lowercase()
        if (clean.isBlank() || clean == "en") return emptyMap()
        val base = PanIndiaStrings.resolveBaseLang(clean)
        val candidates = if (clean != base) listOf(clean, base) else listOf(clean)
        return loadUiAssetForCandidates(ctx, candidates) ?: emptyMap()
    }

    fun readAutoStreamText(raw: InputStream): String {
        val bis = BufferedInputStream(raw)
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
        revisionFlow.value = revisionFlow.value + 1
        return parsed.size
    }

    fun loadUiFromAutoStream(langCode: String, stream: InputStream): Int {
        return loadUiFromText(langCode, readAutoStreamText(stream))
    }

    fun loadUiFromText(langCode: String, tsvText: String): Int {
        val clean = langCode.trim().lowercase().ifBlank { "hi" }
        val parsed = parseStringTsv(tsvText)
        activeLangCode = clean
        activeBaseCode = PanIndiaStrings.resolveBaseLang(clean)
        activeUi = parsed
        revisionFlow.value = revisionFlow.value + 1
        return parsed.size
    }

    private fun parseTsv(tsvText: String): Map<Int, String> {
        val out = HashMap<Int, String>(2048)
        val tab = 9.toChar()
        tsvText.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val tabIdx = line.indexOf(tab)
            if (tabIdx <= 0) return@forEach
            val id = line.substring(0, tabIdx).trim().toIntOrNull() ?: return@forEach
            val name = line.substring(tabIdx + 1).trim()
            if (name.isNotEmpty()) out[id] = name
        }
        return out
    }

    private fun parseStringTsv(tsvText: String): Map<String, String> {
        val out = HashMap<String, String>(1024)
        val tab = 9.toChar()
        tsvText.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val tabIdx = line.indexOf(tab)
            if (tabIdx <= 0) return@forEach
            val key = line.substring(0, tabIdx).trim()
            val value = line.substring(tabIdx + 1).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) out[key] = value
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

    fun uiOrNull(langCode: String?, keyEn: String): String? {
        val ui = activeUi
        if (ui.isEmpty()) return null
        val clean = langCode?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty() || clean == "en") return null
        val base = PanIndiaStrings.resolveBaseLang(clean)
        if (clean == activeLangCode || clean == activeBaseCode || base == activeBaseCode) {
            return ui[keyEn]
        }
        return null
    }

    @Composable
    fun uiOrNullComposable(langCode: String?, keyEn: String): String? {
        val rev = revisionFlow.collectAsState().value
        if (rev < 0) return null
        return uiOrNull(langCode, keyEn)
    }
}
