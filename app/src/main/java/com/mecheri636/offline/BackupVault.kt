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
    private const val VER: Byte = 1; private const val K256: Byte = 1; private const val K1: Byte = 2
    private const val SL = 16; private const val IL = 12; private const val HL = 34
    private const val MAX_B = 64 * 1024 * 1024; const val CURRENT_DB_VERSION = 3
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
    fun exportDbToSafUri(ctx: Context, dbName: String, uri: Uri, pw: CharArray): Result<Long> = runCatching {
        try {
            val f = ctx.getDatabasePath(dbName); require(f.exists() && f.length() > 0L) { "DB missing" }
            val hdr = ByteArray(16); f.inputStream().use { require(it.read(hdr) == 16 && isSql(hdr)) { "Bad DB" } }
            val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Open failed")
            f.inputStream().use { i -> out.use { o -> encryptStream(i, o, pw) } }
        } finally { pw.fill('\u0000') }
    }
    fun importDbFromSafUri(ctx: Context, dbName: String, uri: Uri, pw: CharArray, maxVer: Int = CURRENT_DB_VERSION): Result<Long> = runCatching {
        val f = ctx.getDatabasePath(dbName); f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "$dbName.restore.tmp")
        try {
            val inp = ctx.contentResolver.openInputStream(uri) ?: error("Read failed")
            val w = inp.use { i -> tmp.outputStream().use { o -> decryptStream(i, o, pw).also { o.fd.sync() } } }
            val h = ByteArray(64); tmp.inputStream().use { require(w >= 100L && it.read(h) == 64 && isSql(h)) { "Not SQLite" } }
            val v = readSqliteUserVersion(h); require(v in 1..maxVer) { "Schema v$v > v$maxVer" }
            verifyIntegrity(tmp)
            File(f.parentFile, "$dbName-wal").delete(); File(f.parentFile, "$dbName-shm").delete()
            if (f.exists()) f.delete(); check(tmp.renameTo(f)) { "Swap failed" }; w
        } catch (t: Throwable) { tmp.delete(); throw t } finally { pw.fill('\u0000') }
    }
    private fun deriveKey(pw: CharArray, s: ByteArray, kdf: Byte): ByteArray {
        val a = if (kdf == K256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val sp = PBEKeySpec(pw, s, 100_000, 256)
        return try { SecretKeyFactory.getInstance(a).generateSecret(sp).encoded } finally { sp.clearPassword() }
    }
    fun readSqliteUserVersion(b: ByteArray): Int = ByteBuffer.wrap(b, 60, 4).order(ByteOrder.BIG_ENDIAN).int
    private fun verifyIntegrity(tmp: File) {
        val db = SQLiteDatabase.openDatabase(tmp.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try { db.rawQuery("PRAGMA integrity_check", null).use { c -> require(c.moveToFirst() && c.getString(0).equals("ok", true)) { "Integrity failed" } } } finally { db.close() }
    }
    private fun isSql(b: ByteArray): Boolean = b.size >= SQL_M.size && SQL_M.indices.all { b[it] == SQL_M[it] }
}
