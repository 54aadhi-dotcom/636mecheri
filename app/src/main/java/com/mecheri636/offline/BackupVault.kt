package com.mecheri636.offline

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import java.io.*
import java.nio.*
import java.security.SecureRandom
import javax.crypto.*
import javax.crypto.spec.*

object BackupVault {
    private val MAGIC = byteArrayOf(54, 51, 54, 86)
    private val SQL_M = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val BUNDLE_M = "M636B2\u0000\u0001".toByteArray(Charsets.US_ASCII)
    private const val VER: Byte = 1; private const val K256: Byte = 1; private const val K1: Byte = 2
    private const val SL = 16; private const val IL = 12; private const val HL = 34
    private const val MAX_B = 64 * 1024 * 1024; private const val MAX_PREFS_B = 4 * 1024 * 1024
    const val CURRENT_DB_VERSION = 5

    val BACKUP_PREF_STORES = listOf(
        "mecheri636_prefs",
        "mecheri636_accounts",
        "mecheri636_multi_tier_cart",
        "mecheri636_features",
        "mecheri636_survival",
        "mecheri636_scanner",
        "mecheri636_grades",
        "mecheri636_lang"
    )

    fun encryptStream(inp: InputStream, out: OutputStream, pw: CharArray): Long {
        require(pw.size >= 4) { "Min 4 chars" }
        val r = SecureRandom(); val s = ByteArray(SL).also(r::nextBytes); val iv = ByteArray(IL).also(r::nextBytes)
        val kdf = if (Build.VERSION.SDK_INT >= 26) K256 else K1
        val kb = deriveKey(pw, s, kdf); val b = ByteArray(8192)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kb, "AES"), GCMParameterSpec(128, iv))
            out.write(MAGIC); out.write(byteArrayOf(VER, kdf)); out.write(s); out.write(iv)
            var t = HL.toLong(); var rd = 0L
            while (true) {
                val n = inp.read(b); if (n == -1) break
                rd += n; require(rd <= MAX_B) { ">64MB" }
                c.update(b, 0, n)?.let { if (it.isNotEmpty()) { out.write(it); t += it.size } }
            }
            c.doFinal()?.let { if (it.isNotEmpty()) { out.write(it); t += it.size } }
            out.flush(); t
        } finally { kb.fill(0); b.fill(0) }
    }

    fun decryptStream(inp: InputStream, out: OutputStream, pw: CharArray): Long {
        val h = ByteArray(HL); var hr = 0
        while (hr < HL) { val r = inp.read(h, hr, HL - hr); require(r != -1) { "Truncated" }; hr += r }
        for (i in MAGIC.indices) require(h[i] == MAGIC[i]) { "Not .m636" }
        require(h[4] == VER) { "Bad ver" }
        val kb = deriveKey(pw, h.copyOfRange(6, 6 + SL), h[5]); val b = ByteArray(8192)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, SecretKeySpec(kb, "AES"), GCMParameterSpec(128, h.copyOfRange(6 + SL, HL)))
            var t = 0L; var rd = HL.toLong()
            while (true) {
                val n = inp.read(b); if (n == -1) break
                rd += n; require(rd <= MAX_B + 1024L) { ">64MB" }
                c.update(b, 0, n)?.let { if (it.isNotEmpty()) { out.write(it); t += it.size } }
            }
            c.doFinal()?.let { if (it.isNotEmpty()) { out.write(it); t += it.size } }
            out.flush(); t
        } finally { kb.fill(0); b.fill(0); h.fill(0) }
    }

    fun encryptBytes(plain: ByteArray, pw: CharArray): ByteArray =
        ByteArrayOutputStream().also { encryptStream(ByteArrayInputStream(plain), it, pw) }.toByteArray()

    fun decryptBytes(data: ByteArray, pw: CharArray): ByteArray =
        ByteArrayOutputStream().also { decryptStream(ByteArrayInputStream(data), it, pw) }.toByteArray()

    fun serializePrefStores(stores: Map<String, Map<String, Any?>>): ByteArray {
        val sb = StringBuilder()
        stores.forEach { (storeName, map) ->
            val snHex = toHex(storeName.toByteArray(Charsets.UTF_8))
            map.forEach { (k, v) ->
                if (v == null) return@forEach
                val kHex = toHex(k.toByteArray(Charsets.UTF_8))
                val (typeCode, rawVal) = when (v) {
                    is String -> "S" to v
                    is Boolean -> "B" to v.toString()
                    is Int -> "I" to v.toString()
                    is Long -> "L" to v.toString()
                    is Float -> "F" to v.toString()
                    is Set<*> -> "T" to v.filterIsInstance<String>().joinToString("\u001F")
                    else -> return@forEach
                }
                sb.append(snHex).append('|').append(typeCode).append('|').append(kHex).append('|')
                    .append(toHex(rawVal.toByteArray(Charsets.UTF_8))).append('\n')
            }
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun deserializePrefStores(bytes: ByteArray): Map<String, Map<String, Any>> {
        val out = LinkedHashMap<String, LinkedHashMap<String, Any>>()
        if (bytes.isEmpty()) return out
        String(bytes, Charsets.UTF_8).lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val p = line.split('|')
            if (p.size != 4) return@forEach
            val storeName = String(fromHex(p[0]), Charsets.UTF_8)
            val key = String(fromHex(p[2]), Charsets.UTF_8)
            val raw = String(fromHex(p[3]), Charsets.UTF_8)
            val value: Any = when (p[1]) {
                "S" -> raw
                "B" -> raw.toBooleanStrictOrNull() ?: return@forEach
                "I" -> raw.toIntOrNull() ?: return@forEach
                "L" -> raw.toLongOrNull() ?: return@forEach
                "F" -> raw.toFloatOrNull() ?: return@forEach
                "T" -> if (raw.isEmpty()) emptySet<String>() else raw.split("\u001F").toSet()
                else -> return@forEach
            }
            out.getOrPut(storeName) { LinkedHashMap() }[key] = value
        }
        return out
    }

    fun packVaultBundle(dbBytes: ByteArray, prefsBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(BUNDLE_M.size + 8 + dbBytes.size + prefsBytes.size)
        val dos = DataOutputStream(out)
        dos.write(BUNDLE_M)
        dos.writeInt(dbBytes.size)
        dos.write(dbBytes)
        dos.writeInt(prefsBytes.size)
        dos.write(prefsBytes)
        dos.flush()
        return out.toByteArray()
    }

    fun unpackVaultBundle(bundle: ByteArray): Pair<ByteArray, ByteArray>? {
        if (!isBundle(bundle) || bundle.size < BUNDLE_M.size + 8) return null
        val dis = DataInputStream(ByteArrayInputStream(bundle))
        dis.skipBytes(BUNDLE_M.size)
        val dbLen = dis.readInt()
        require(dbLen in 100..MAX_B) { "Bad bundle DB size" }
        val dbBytes = ByteArray(dbLen)
        dis.readFully(dbBytes)
        val prefLen = dis.readInt()
        require(prefLen in 0..MAX_PREFS_B) { "Bad bundle prefs size" }
        val prefBytes = ByteArray(prefLen)
        if (prefLen > 0) dis.readFully(prefBytes)
        return dbBytes to prefBytes
    }

    fun exportDbToSafUri(ctx: Context, dbName: String, uri: Uri, pw: CharArray): Result<Long> = runCatching {
        val tmpBundle = File(ctx.cacheDir, "$dbName.bundle.tmp")
        try {
            val f = ctx.getDatabasePath(dbName); require(f.exists() && f.length() > 0L) { "DB missing" }
            checkpointWalSafely(f)
            val hdr = ByteArray(16); f.inputStream().use { require(it.read(hdr) == 16 && isSql(hdr)) { "Bad DB" } }
            val dbLen = f.length(); require(dbLen in 100L..MAX_B.toLong()) { "Bad DB size" }
            val prefSnapshot = LinkedHashMap<String, Map<String, Any?>>()
            BACKUP_PREF_STORES.forEach { name ->
                val all = ctx.getSharedPreferences(name, Context.MODE_PRIVATE).all
                if (all.isNotEmpty()) prefSnapshot[name] = all
            }
            val prefBytes = serializePrefStores(prefSnapshot)
            DataOutputStream(BufferedOutputStream(tmpBundle.outputStream())).use { dos ->
                dos.write(BUNDLE_M)
                dos.writeInt(dbLen.toInt())
                f.inputStream().use { inp -> inp.copyTo(dos, 8192) }
                dos.writeInt(prefBytes.size)
                dos.write(prefBytes)
                dos.flush()
            }
            val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Open failed")
            tmpBundle.inputStream().use { i -> out.use { o -> encryptStream(i, o, pw) } }
        } finally {
            tmpBundle.delete()
            pw.fill('\u0000')
        }
    }

    fun importDbFromSafUri(ctx: Context, dbName: String, uri: Uri, pw: CharArray, maxVer: Int = CURRENT_DB_VERSION, beforeSwap: () -> Unit = {}): Result<Long> = runCatching {
        val f = ctx.getDatabasePath(dbName); f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "$dbName.restore.tmp")
        val tmpDb = File(f.parentFile, "$dbName.db.tmp")
        try {
            val inp = ctx.contentResolver.openInputStream(uri) ?: error("Read failed")
            val w = inp.use { i -> tmp.outputStream().use { o -> decryptStream(i, o, pw).also { o.fd.sync() } } }
            val probe = ByteArray(16)
            tmp.inputStream().use { require(w >= 100L && it.read(probe) == 16) { "Truncated backup" } }
            val dbCandidate: File
            var restoredPrefs: ByteArray? = null
            if (isBundle(probe)) {
                DataInputStream(BufferedInputStream(tmp.inputStream())).use { dis ->
                    dis.skipBytes(BUNDLE_M.size)
                    val dbLen = dis.readInt()
                    require(dbLen in 100..MAX_B) { "Bad bundle DB size" }
                    tmpDb.outputStream().use { dbOut ->
                        val buf = ByteArray(8192)
                        var rem = dbLen
                        while (rem > 0) {
                            val r = dis.read(buf, 0, minOf(buf.size, rem))
                            require(r > 0) { "Truncated bundle DB" }
                            dbOut.write(buf, 0, r)
                            rem -= r
                        }
                        dbOut.fd.sync()
                    }
                    val prefLen = dis.readInt()
                    require(prefLen in 0..MAX_PREFS_B) { "Bad bundle prefs size" }
                    val pb = ByteArray(prefLen)
                    if (prefLen > 0) dis.readFully(pb)
                    restoredPrefs = pb
                }
                dbCandidate = tmpDb
            } else {
                dbCandidate = tmp
            }
            val h = ByteArray(64)
            dbCandidate.inputStream().use { require(it.read(h) == 64 && isSql(h)) { "Not SQLite" } }
            val v = readSqliteUserVersion(h); require(v in 1..maxVer) { "Schema v$v > v$maxVer" }
            verifyIntegrity(dbCandidate)
            beforeSwap()
            File(f.parentFile, "$dbName-wal").delete(); File(f.parentFile, "$dbName-shm").delete()
            if (f.exists()) f.delete(); check(dbCandidate.renameTo(f)) { "Swap failed" }
            restoredPrefs?.let { pb -> applyRestoredPrefs(ctx, deserializePrefStores(pb)) }
            w
        } catch (t: Throwable) {
            tmpDb.delete(); tmp.delete(); throw t
        } finally {
            if (tmp.exists()) tmp.delete()
            if (tmpDb.exists()) tmpDb.delete()
            pw.fill('\u0000')
        }
    }

    private fun applyRestoredPrefs(ctx: Context, stores: Map<String, Map<String, Any>>) {
        stores.forEach { (storeName, map) ->
            if (storeName !in BACKUP_PREF_STORES) return@forEach
            val ed = ctx.getSharedPreferences(storeName, Context.MODE_PRIVATE).edit().clear()
            map.forEach { (k, v) ->
                when (v) {
                    is String -> ed.putString(k, v)
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Float -> ed.putFloat(k, v)
                    is Set<*> -> ed.putStringSet(k, v.filterIsInstance<String>().toSet())
                }
            }
            ed.commit()
        }
    }

    private fun deriveKey(pw: CharArray, s: ByteArray, kdf: Byte): ByteArray {
        val a = if (kdf == K256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val sp = PBEKeySpec(pw, s, 100_000, 256)
        return try { SecretKeyFactory.getInstance(a).generateSecret(sp).encoded } finally { sp.clearPassword() }
    }

    fun readSqliteUserVersion(b: ByteArray): Int = ByteBuffer.wrap(b, 60, 4).order(ByteOrder.BIG_ENDIAN).int

    private fun checkpointWalSafely(dbFile: File) {
        runCatching {
            val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            } finally {
                db.close()
            }
        }
    }

    private fun verifyIntegrity(tmp: File) {
        val db = SQLiteDatabase.openDatabase(tmp.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try { db.rawQuery("PRAGMA integrity_check", null).use { c -> require(c.moveToFirst() && c.getString(0).equals("ok", true)) { "Integrity failed" } } } finally { db.close() }
    }

    private fun isSql(b: ByteArray): Boolean = b.size >= SQL_M.size && SQL_M.indices.all { b[it] == SQL_M[it] }
    private fun isBundle(b: ByteArray): Boolean = b.size >= BUNDLE_M.size && BUNDLE_M.indices.all { b[it] == BUNDLE_M[it] }
    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
    private fun fromHex(hex: String): ByteArray {
        val len = hex.length / 2
        val out = ByteArray(len)
        for (i in 0 until len) out[i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        return out
    }
}
