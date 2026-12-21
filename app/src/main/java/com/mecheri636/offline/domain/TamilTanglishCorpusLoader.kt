package com.mecheri636.offline.domain

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class SttProductEntry(
    val productId: Int,
    val isNonEdible: Boolean,
    val primaryTa: String,
    val primaryEn: String,
    val aliases: List<String>,
    val skeletons: List<String>
)

/**
 * Loads the compact (< 100 KB gzipped) 834+ product Tamil & Tanglish 5-dialect STT corpus.
 * Works both on Android (AssetManager) and in Pure-JVM Gate 0 unit tests (File).
 */
object TamilTanglishCorpusLoader {
    const val ASSET_NAME = "tamil_tanglish_stt_v1.gz"

    @Volatile
    private var cached: List<SttProductEntry>? = null

    fun parseFromGzipStream(input: InputStream): List<SttProductEntry> {
        val out = ArrayList<SttProductEntry>(900)
        GZIPInputStream(input).use { gz ->
            BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { br ->
                var line = br.readLine()
                while (line != null) {
                    if (line.isNotBlank() && !line.startsWith("#")) {
                        val p = line.split("|")
                        if (p.size >= 6) {
                            val pid = p[0].toIntOrNull()
                            if (pid != null) {
                                val nonEd = p[1] == "1"
                                val ta = p[2]
                                val en = p[3]
                                val aliases = p[4].split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                val skels = p[5].split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                out.add(SttProductEntry(pid, nonEd, ta, en, aliases, skels))
                            }
                        }
                    }
                    line = br.readLine()
                }
            }
        }
        return out
    }

    fun loadFromFile(file: File): List<SttProductEntry> =
        FileInputStream(file).use { parseFromGzipStream(it) }

    fun loadFromAssets(ctx: Context): List<SttProductEntry> {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return@synchronized it }
            val loaded = runCatching {
                ctx.assets.open(ASSET_NAME).use { parseFromGzipStream(it) }
            }.getOrDefault(emptyList())
            if (loaded.isNotEmpty()) cached = loaded
            loaded
        }
    }
}
