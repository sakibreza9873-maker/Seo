package com.example.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import com.example.BuildConfig
import java.io.File
import java.security.MessageDigest

/**
 * Result of runtime integrity verification.
 * Any failure in a release build triggers a non-dismissible security lock screen.
 */
data class IntegrityCheckResult(
    val isValid: Boolean,
    val reasonCode: String = "OK",
    val message: String = ""
)

/**
 * Play Integrity API integration boundary.
 * Ready for production Google Play Console cloud project linking & server-side verdict decoding.
 */
interface PlayIntegrityVerifier {
    suspend fun verifyIntegrity(nonce: String): IntegrityCheckResult
}

class DefaultPlayIntegrityVerifier : PlayIntegrityVerifier {
    override suspend fun verifyIntegrity(nonce: String): IntegrityCheckResult {
        // Production hook: request integrity token via Play Integrity Standard/Classic API
        // and send to POST /api/integrity/verify-play-integrity for server-side verification.
        return IntegrityCheckResult(isValid = true, reasonCode = "PENDING_PLAY_STORE")
    }
}

/**
 * Multi-layer Anti-Tamper & Anti-Mod APK Guard.
 * Verifies package identity, release signing certificate SHA-256 hash, debuggable flag,
 * and common runtime hooking/tamper artifacts.
 */
object AppIntegrityGuard {
    const val EXPECTED_PACKAGE_NAME = BuildConfig.APPLICATION_ID

    /**
     * Dual certificate allowlist configured via `app/build.gradle.kts` BuildConfig fields:
     * - BuildConfig.UPLOAD_CERT_SHA256 (your upload keystore SHA-256, uppercase hex without colons)
     * - BuildConfig.PLAY_SIGNING_CERT_SHA256 (Google Play App Signing cert SHA-256, uppercase hex without colons)
     *
     * Leave empty during local preview / AI Studio development; populate both before Play Store launch.
     */
    private fun expectedCertAllowlist(): Set<String> = buildSet {
        listOf(
            BuildConfig.UPLOAD_CERT_SHA256,
            BuildConfig.PLAY_SIGNING_CERT_SHA256
        ).forEach { raw ->
            val normalized = raw.replace(":", "").trim().uppercase()
            if (normalized.length == 64) add(normalized)
        }
    }

    private const val LOCK_MESSAGE =
        "Modified or unauthorized app version detected. Please install the official SKRIPZO app from Google Play / minesaf.in."

    fun check(context: Context): IntegrityCheckResult {
        // Skip cleanly in debug builds so development & testing are never blocked
        if (BuildConfig.DEBUG) {
            return IntegrityCheckResult(isValid = true, reasonCode = "DEBUG_SKIP")
        }

        val pkgName = context.packageName.orEmpty()
        if (pkgName != EXPECTED_PACKAGE_NAME) {
            return IntegrityCheckResult(
                isValid = false,
                reasonCode = "PACKAGE_MISMATCH",
                message = LOCK_MESSAGE
            )
        }

        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            return IntegrityCheckResult(
                isValid = false,
                reasonCode = "DEBUGGABLE_RELEASE",
                message = LOCK_MESSAGE
            )
        }
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return IntegrityCheckResult(
                isValid = false,
                reasonCode = "DEBUGGER_ATTACHED",
                message = LOCK_MESSAGE
            )
        }
        if (hasCommonHookingArtifacts()) {
            return IntegrityCheckResult(
                isValid = false,
                reasonCode = "HOOK_DETECTED",
                message = LOCK_MESSAGE
            )
        }
        val allowlist = expectedCertAllowlist()
        if (allowlist.isNotEmpty()) {
            val actualHash = getSigningCertificateSha256(context)?.uppercase().orEmpty()
            if (actualHash !in allowlist) {
                return IntegrityCheckResult(
                    isValid = false,
                    reasonCode = "SIGNATURE_MISMATCH",
                    message = LOCK_MESSAGE
                )
            }
        }

        return IntegrityCheckResult(isValid = true, reasonCode = "OK")
    }

    fun getSigningCertificateSha256(context: Context): String? = runCatching {
        val pm = context.packageManager
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val sig = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners?.firstOrNull()
            } else {
                signingInfo?.signingCertificateHistory?.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        digest.joinToString("") { "%02X".format(it) }
    }.getOrNull()

    private fun hasCommonHookingArtifacts(): Boolean {
        val suspiciousPaths = listOf(
            "/data/local/tmp/frida-server",
            "/data/local/tmp/re.frida.server",
            "/system/lib/libxposed_art.so",
            "/system/lib64/libxposed_art.so"
        )
        if (suspiciousPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }) {
            return true
        }
        val mapsText = runCatching {
            File("/proc/self/maps").bufferedReader().use { br ->
                buildString {
                    var count = 0
                    while (count < 250) {
                        val line = br.readLine() ?: break
                        appendLine(line)
                        count++
                    }
                }
            }
        }.getOrDefault("")
        val lower = mapsText.lowercase()
        return lower.contains("frida-agent") || lower.contains("xposedbridge") || lower.contains("substrate")
    }
}
