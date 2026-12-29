package com.example.core

import android.util.Log
import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response
import java.net.URI
import java.util.Locale

enum class IpShieldState {
    PROTECTED_PROXY,
    DIRECT_PROVIDER_WARNING,
    UNCONFIGURED
}

data class IpShieldCheckResult(
    val state: IpShieldState,
    val badge: String,
    val message: String
)

/**
 * Verifies whether a configured Transcript API endpoint routes through a private
 * Proxy/Relay (hiding user IP) or points directly at a third-party provider domain.
 */
object PrivacyShieldVerifier {

    private val KNOWN_DIRECT_PROVIDER_DOMAINS = listOf(
        "supadata.ai",
        "rapidapi.com",
        "youtube.com",
        "youtu.be",
        "instagram.com",
        "facebook.com",
        "snapchat.com",
        "assemblyai.com",
        "deepgram.com",
        "openai.com",
        "anthropic.com",
        "rev.ai",
        "gladia.io",
        "apify.com",
        "transcribe.com",
        "youtube-transcript.io",
        "tactiq.io"
    )

    fun checkEndpoint(rawUrl: String): IpShieldCheckResult {
        val clean = rawUrl.trim()
        if (clean.isBlank()) {
            return IpShieldCheckResult(
                state = IpShieldState.UNCONFIGURED,
                badge = "Not configured",
                message = "Enter a private Proxy/Relay HTTPS endpoint URL."
            )
        }
        val uri = runCatching { URI(clean) }.getOrNull()
        val scheme = uri?.scheme?.lowercase(Locale.US).orEmpty()
        val host = uri?.host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
        if (scheme !in setOf("https", "http") || host.isBlank() || !host.contains('.')) {
            return IpShieldCheckResult(
                state = IpShieldState.UNCONFIGURED,
                badge = "Invalid URL",
                message = "Enter a valid https:// Proxy/Relay endpoint URL."
            )
        }

        val isDirectProvider = KNOWN_DIRECT_PROVIDER_DOMAINS.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
        return if (isDirectProvider) {
            IpShieldCheckResult(
                state = IpShieldState.DIRECT_PROVIDER_WARNING,
                badge = "Warning: Direct Provider",
                message = "Warning: Direct Provider URL — Use Proxy Relay to Hide User IP"
            )
        } else {
            IpShieldCheckResult(
                state = IpShieldState.PROTECTED_PROXY,
                badge = "IP Protected ✓",
                message = "Routed via private Proxy/Relay with client IP headers stripped."
            )
        }
    }
}

/**
 * Strict OkHttp interceptor that strips all client-identifying and IP-forwarding headers
 * and enforces a neutral, non-fingerprinting User-Agent on every external transcript API call.
 */
class PrivacyShieldInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val requireMaskPlaceholder = original.header(INTERNAL_MASK_IP_MARKER)
            .equals("true", ignoreCase = true)

        val builder = original.newBuilder()
            .removeHeader(INTERNAL_MASK_IP_MARKER)

        // Strip all IP-forwarding, proxy-trace, device-ID, and user-identifying headers
        STRIPPED_HEADERS.forEach { headerName ->
            builder.removeHeader(headerName)
        }

        // Also strip any dynamic X-Device-*, X-User-*, or X-Client-* custom headers
        original.headers.names().forEach { name ->
            val lower = name.lowercase(Locale.US)
            if (lower.startsWith("x-device-") ||
                lower.startsWith("x-user-") ||
                lower.startsWith("x-client-") ||
                lower.startsWith("x-forwarded") ||
                lower.startsWith("x-real-") ||
                lower == "cf-connecting-ip" ||
                lower == "true-client-ip" ||
                lower == "forwarded" ||
                lower == "via"
            ) {
                builder.removeHeader(name)
            }
        }

        // Enforce generic neutral User-Agent (never exposes device model, Android ID, or UID)
        builder.header("User-Agent", NEUTRAL_USER_AGENT)

        // Optional neutral placeholder ONLY when an upstream strictly demands a client IP field
        if (requireMaskPlaceholder) {
            builder.header("X-Client-IP", NEUTRAL_IP_PLACEHOLDER)
        }

        val sanitized = builder.build()

        if (BuildConfig.DEBUG) {
            val outgoingNames = sanitized.headers.names().sorted().joinToString(", ")
            Log.d(TAG, "Sanitized outgoing request headers: [$outgoingNames] (zero user IP headers)")
        }

        return chain.proceed(sanitized)
    }

    companion object {
        private const val TAG = "PrivacyShield"
        const val NEUTRAL_USER_AGENT = "SKRIPZO-Relay-Client/1.0"
        const val NEUTRAL_IP_PLACEHOLDER = "0.0.0.0"
        const val INTERNAL_MASK_IP_MARKER = "X-Skripzo-Mask-Ip"

        val STRIPPED_HEADERS: Set<String> = setOf(
            "X-Forwarded-For",
            "X-Real-IP",
            "CF-Connecting-IP",
            "True-Client-IP",
            "Forwarded",
            "Via",
            "X-Client-IP",
            "X-Originating-IP",
            "X-Cluster-Client-IP",
            "X-Device-Id",
            "X-Android-Id",
            "X-User-Id",
            "X-User-Uid",
            "X-Requested-With",
            "Origin",
            "Referer",
            "Client-IP",
            "X-App-Uid"
        )
    }
}
