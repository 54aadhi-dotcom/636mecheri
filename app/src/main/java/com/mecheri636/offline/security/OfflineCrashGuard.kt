package com.mecheri636.offline.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 100% offline local crash log recorder (0% network, 0% tracking).
 * Captures the most recent uncaught exception into app-private filesDir/last_crash.txt
 * so crashes can be copied in 1 tap from Admin -> D (Crash Diagnostics) and analyzed cleanly.
 */
object OfflineCrashGuard {
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val MAX_LOG_CHARS = 24000
    private val installed = AtomicBoolean(false)

    fun install(appContext: Context) {
        if (!installed.compareAndSet(false, true)) return
        val ctx = appContext.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrashReport(ctx, thread, throwable)
            } catch (_: Throwable) {
                // Never mask the original crash
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrashReport(ctx: Context, thread: Thread, throwable: Throwable) {
        val pInfo = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val verName = pInfo?.versionName ?: "unknown"
        val verCode = pInfo?.let { PackageInfoCompat.getLongVersionCode(it) } ?: -1L
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'IST'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val trace = sw.toString()

        val sb = StringBuilder()
        sb.appendLine("=== 636mecheri Offline Crash Log ===")
        sb.appendLine("Time: ${fmt.format(Date())}")
        sb.appendLine("App: $verName (code=$verCode)")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("Thread: ${thread.name}")
        sb.appendLine("Error: ${throwable.javaClass.name}: ${throwable.message.orEmpty()}")
        sb.appendLine("--- Stack Trace ---")
        sb.append(trace)

        val content = sb.toString().take(MAX_LOG_CHARS)
        val outFile = File(ctx.filesDir, CRASH_FILE_NAME)
        outFile.writeText(content, Charsets.UTF_8)
    }

    fun readLastCrash(context: Context): String? {
        return runCatching {
            val f = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (f.exists() && f.length() > 0L) f.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val f = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (f.exists()) f.delete()
        }
    }

    fun copyLastCrashToClipboard(context: Context): Boolean {
        val text = readLastCrash(context) ?: return false
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText("636mecheri Crash Log", text))
            true
        }.getOrDefault(false)
    }
}
