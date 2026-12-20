package com.mecheri636.offline.voice

import android.content.Context
import com.mecheri636.offline.data.db.OfflineCatalogPackLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class TtsRootEntry(
    val displayText: String,
    val spokenOverride: String
) {
    val spokenText: String get() = spokenOverride.ifBlank { displayText }
}

data class ActiveTtsDictionary(
    val langCode: String,
    val iso4: String,
    val sharedTokens: List<String>,
    val roots: List<TtsRootEntry>
) {
    fun token(index: Int, fallback: String = ""): String =
        sharedTokens.getOrNull(index)?.ifBlank { fallback } ?: fallback

    fun spokenForRoot(baseRootId: Int, fallbackName: String): String {
        if (baseRootId <= 0) return fallbackName
        return roots.getOrNull(baseRootId - 1)?.spokenText?.ifBlank { fallbackName } ?: fallbackName
    }
}

/**
 * Loads ONLY 1 active language chunk (~15-25 KB) from .mpak v3 TTS1 block into RAM.
 * Switching languages drops the previous chunk immediately to protect 3 GB RAM phones.
 */
object MpakTtsDictionaryLoader {

    private val CODE_TO_ISO4: Map<String, String> = mapOf(
        "en" to "enIN", "ta" to "taIN", "hi" to "hiIN", "te" to "teIN",
        "kn" to "knIN", "ml" to "mlIN", "bn" to "bnIN", "mr" to "mrIN",
        "gu" to "guIN", "pa" to "paIN", "ur" to "urIN", "ne" to "neIN",
        "or" to "orIN", "as" to "asIN", "kok" to "kokI", "mai" to "maiI",
        "doi" to "doiI", "brx" to "brxI", "sa" to "saIN", "sat" to "satI",
        "mni" to "mniI", "ks" to "ksIN", "sd" to "sdIN"
    )

    @Volatile
    private var cached: ActiveTtsDictionary? = null

    fun iso4For(langCode: String): String =
        CODE_TO_ISO4[langCode.trim().lowercase()] ?: "enIN"

    fun loadActive(context: Context, langCode: String): ActiveTtsDictionary? {
        val clean = langCode.trim().lowercase().ifBlank { "ta" }
        val cur = cached
        if (cur != null && cur.langCode == clean) return cur

        val iso4 = iso4For(clean)
        val rawChunk = OfflineCatalogPackLoader.loadBinaryLangChunk(context, "TTS1", iso4)
            ?: return null
        val parsed = parseChunk(rawChunk, clean, iso4)
        cached = parsed
        return parsed
    }

    fun clearCache() {
        cached = null
    }

    fun parseChunk(chunk: ByteArray, langCode: String, iso4: String = iso4For(langCode)): ActiveTtsDictionary {
        val bb = ByteBuffer.wrap(chunk).order(ByteOrder.BIG_ENDIAN)
        val tokenCount = if (bb.hasRemaining()) bb.get().toInt() and 0xFF else 0
        val tokens = ArrayList<String>(tokenCount)
        repeat(tokenCount) {
            if (!bb.hasRemaining()) return@repeat
            val len = bb.get().toInt() and 0xFF
            val bytes = ByteArray(len.coerceAtMost(bb.remaining()))
            bb.get(bytes)
            tokens.add(String(bytes, Charsets.UTF_8))
        }

        val rootCount = if (bb.remaining() >= 2) bb.short.toInt() and 0xFFFF else 0
        val roots = ArrayList<TtsRootEntry>(rootCount)
        repeat(rootCount) {
            if (bb.remaining() < 2) return@repeat
            val flags = bb.get().toInt() and 0xFF
            val dispLen = bb.get().toInt() and 0xFF
            val dispBytes = ByteArray(dispLen.coerceAtMost(bb.remaining()))
            bb.get(dispBytes)
            val disp = String(dispBytes, Charsets.UTF_8)

            var ovr = ""
            if ((flags and 1) != 0 && bb.hasRemaining()) {
                val ovrLen = bb.get().toInt() and 0xFF
                val ovrBytes = ByteArray(ovrLen.coerceAtMost(bb.remaining()))
                bb.get(ovrBytes)
                ovr = String(ovrBytes, Charsets.UTF_8)
            }
            roots.add(TtsRootEntry(disp, ovr))
        }
        return ActiveTtsDictionary(langCode, iso4, tokens, roots)
    }
}
