package com.example.core

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.functions.functions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class TranscriptApiSlot(
    val endpointUrl: String = "",
    val apiKey: String = "",
    val enabled: Boolean = false
) {
    val isReady: Boolean
        get() = enabled && (
            endpointUrl.trim().startsWith("https://", ignoreCase = true) ||
                endpointUrl.trim().startsWith("http://", ignoreCase = true)
            )
}

data class DualTranscriptApiConfig(
    val primary: TranscriptApiSlot = TranscriptApiSlot(),
    val backup: TranscriptApiSlot = TranscriptApiSlot()
) {
    val hasAnyReadySlot: Boolean
        get() = primary.isReady || backup.isReady
}

/**
 * Dual Transcript API Manager backed by the server-side `fetchTranscript` Cloud Function
 * (`us-central1`). API keys and endpoints remain strictly in `admin_secrets/transcript_api`
 * on the server — zero transcript API secrets are ever read or stored on the client.
 */
object TranscriptApiFailoverManager {

    private const val TAG = "TranscriptApiFailover"
    private const val FUNCTIONS_REGION = "us-central1"

    private val _config = MutableStateFlow(DualTranscriptApiConfig())
    val config: StateFlow<DualTranscriptApiConfig> = _config.asStateFlow()

    val protectedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor(PrivacyShieldInterceptor())
            .build()
    }

    @Suppress("UNUSED_PARAMETER")
    fun startSync(context: Context) {
        // Transcript API credentials live exclusively in admin_secrets/transcript_api on the backend.
    }

    fun stopSync() {
        // No client Firestore listener needed.
    }

    /**
     * Fetches a spoken transcript via the `fetchTranscript` Cloud Function, which handles
     * silent API 1 -> API 2 failover server-side without exposing API keys to the client.
     */
    suspend fun fetchWithFailover(
        videoUrl: String,
        preferredLanguage: String,
        platform: MediaPlatform,
        onProgress: (ExtractionProgressUpdate) -> Unit
    ): UniversalExtractionResult? = withContext(Dispatchers.IO) {
        if (Firebase.auth.currentUser == null) return@withContext null

        onProgress(ExtractionProgressUpdate.RunningEngine("Checking Protected Transcript Relay..."))

        val callableResult = runCatching {
            val payload = hashMapOf(
                "videoUrl" to videoUrl,
                "preferredLanguage" to preferredLanguage
            )
            val res = Firebase.functions(FUNCTIONS_REGION)
                .getHttpsCallable("fetchTranscript")
                .call(payload)
                .await()
            @Suppress("UNCHECKED_CAST")
            res.getData() as? Map<String, Any?>
        }.onFailure { err ->
            Log.w(TAG, "fetchTranscript relay unavailable, using local waterfall: ${err.message}")
        }.getOrNull() ?: return@withContext null

        if (callableResult["ok"] != true) {
            return@withContext null
        }

        val rawBody = (callableResult["rawBody"] as? String).orEmpty()
        parseProviderResponse(rawBody, videoUrl, platform, preferredLanguage)
    }

    private fun parseProviderResponse(
        rawBody: String,
        sourceUrl: String,
        platform: MediaPlatform,
        preferredLanguage: String
    ): UniversalExtractionResult? {
        val trimmed = rawBody.trim()
        if (trimmed.isBlank()) return null

        val lines = mutableListOf<TranscriptLine>()
        var textCandidate = ""
        var detectedLang = ""

        if (trimmed.startsWith("{")) {
            val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
            detectedLang = obj.optString("lang").ifBlank { obj.optString("language") }

            val segArr = obj.optJSONArray("segments")
                ?: (obj.opt("content") as? JSONArray)
                ?: obj.optJSONObject("data")?.optJSONArray("segments")

            if (segArr != null) {
                for (i in 0 until segArr.length()) {
                    val item = segArr.optJSONObject(i) ?: continue
                    val segText = UniversalCaptionParser.cleanCaptionFragment(item.optString("text"))
                    if (segText.isNotBlank()) {
                        val start = when {
                            item.has("start") -> item.optDouble("start", 0.0)
                            item.has("offset") -> item.optDouble("offset", 0.0) / 1000.0
                            else -> 0.0
                        }
                        lines.add(TranscriptLine(start.coerceAtLeast(0.0), segText))
                    }
                }
            }

            textCandidate = listOf(
                obj.optString("transcript"),
                obj.optString("text"),
                obj.optString("script"),
                if (obj.opt("content") is String) obj.optString("content") else "",
                obj.optJSONObject("data")?.optString("transcript").orEmpty(),
                lines.joinToString(" ") { it.text }
            ).firstOrNull { it.isNotBlank() }.orEmpty()
        } else {
            val parsed = UniversalCaptionParser.parseAny(trimmed, preferredLanguage) ?: return null
            textCandidate = parsed.fullTranscript
            lines.addAll(parsed.timestampedLines)
        }

        val normalized = UniversalCaptionParser.normalizeWhitespace(textCandidate)
        if (!UniversalCaptionParser.isValidSpokenTranscript(normalized, sourceUrl)) {
            return null
        }

        val finalLines = lines.ifEmpty { UniversalCaptionParser.splitIntoEstimatedLines(normalized) }
        val langLabel = when {
            detectedLang.lowercase(Locale.US).startsWith("hi") -> "Hindi"
            detectedLang.lowercase(Locale.US).startsWith("en") -> "English"
            normalized.any { it in '\u0900'..'\u097F' } -> "Hindi"
            preferredLanguage.equals("Hinglish", true) -> "Hinglish"
            else -> "Auto"
        }

        return UniversalExtractionResult(
            platform = platform,
            detectedLanguage = langLabel,
            engineLabel = "Extracted via Relay",
            fullTranscript = normalized,
            cleanScript = UniversalCaptionParser.formatCleanScript(normalized).ifBlank { normalized },
            timestampedLines = finalLines
        )
    }
}
