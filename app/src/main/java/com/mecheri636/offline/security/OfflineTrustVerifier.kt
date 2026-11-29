package com.mecheri636.offline.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.net.InetSocketAddress
import android.system.*
import java.net.*
import java.security.MessageDigest

data class OfflineAuditReport(
    val declaredPermissions: List<String>,
    val forbiddenPermissionsFound: List<String>,
    val isManifestZeroNetwork: Boolean,
    val kernelSocketBlocked: Boolean,
    val kernelSocketProofMessage: String,
    val apkSha256: String
)

object OfflineTrustVerifier {

    private val FORBIDDEN_PERMISSIONS = setOf(
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.ACCESS_WIFI_STATE",
        "android.permission.CHANGE_WIFI_STATE",
        "android.permission.CHANGE_NETWORK_STATE",
        "android.permission.NEARBY_WIFI_DEVICES",
        "android.permission.BLUETOOTH",
        "android.permission.BLUETOOTH_ADMIN",
        "android.permission.BLUETOOTH_SCAN",
        "android.permission.BLUETOOTH_CONNECT",
        "android.permission.BLUETOOTH_ADVERTISE",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.READ_PHONE_STATE",
        "android.permission.NFC",
        "com.google.android.gms.permission.AD_ID"
    )

    suspend fun runLiveAudit(context: Context): OfflineAuditReport = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }

        val declared = pkgInfo.requestedPermissions?.toList().orEmpty()
        val forbiddenFound = declared.filter { it in FORBIDDEN_PERMISSIONS }
        val (blocked, proofMsg) = testKernelSocketBlock()
        val sha256 = computeApkSha256(context.applicationInfo.sourceDir)

        OfflineAuditReport(
            declaredPermissions = declared,
            forbiddenPermissionsFound = forbiddenFound,
            isManifestZeroNetwork = forbiddenFound.isEmpty(),
            kernelSocketBlocked = blocked,
            kernelSocketProofMessage = proofMsg,
            apkSha256 = sha256
        )
    }

    private fun denied(t: Throwable): Boolean {
        var c: Throwable? = t
        while (c != null) {
            if (c is SecurityException) return true
            if (c is ErrnoException && (c.errno == OsConstants.EACCES || c.errno == OsConstants.EPERM)) return true
            val m = c.message.orEmpty()
            if (m.contains("EACCES", true) || m.contains("EPERM", true) || m.contains("denied", true)) return true
            c = c.cause
        }; return false
    }
    private fun testKernelSocketBlock(): Pair<Boolean, String> {
        val tcp = try { Socket().use { it.connect(InetSocketAddress("192.0.2.1", 80), 400) }; false } catch (_: SocketTimeoutException) { false } catch (e: Throwable) { denied(e) }
        val udp = try { DatagramSocket().use { it.soTimeout = 400; it.send(DatagramPacket(byteArrayOf(0), 1, InetAddress.getByName("192.0.2.1"), 80)) }; false } catch (_: SocketTimeoutException) { false } catch (e: Throwable) { denied(e) }
        return (tcp && udp) to if (tcp && udp) "PASS: TCP & UDP blocked by kernel (EACCES) on 192.0.2.1:80" else "FAIL: TCP=$tcp UDP=$udp"
    }
    private fun computeApkSha256(apkPath: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(File(apkPath)).use { fis ->
                val buf = ByteArray(8192)
                var read: Int
                while (fis.read(buf).also { read = it } > 0) {
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "Unavailable"
        }
    }
}
