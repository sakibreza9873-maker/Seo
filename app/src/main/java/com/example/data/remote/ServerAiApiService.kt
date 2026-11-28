package com.example.data.remote

import android.util.Base64
import com.example.data.ai.SeoBundleResponse
import com.example.data.model.EditTarget
import com.example.data.model.PlatformPreset
import com.example.data.model.ScriptAnalysisResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Authenticated HTTPS client for Minesaf AI's optional auxiliary server endpoints
 * (translation, link extraction, video-to-script extraction).
 * Primary Title/Description/Hashtags/Keywords generation runs 100% locally via LocalMetadataGenerator.
 */
class ServerAiApiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun translateAssets(
        backendBaseUrl: String,
        firebaseIdToken: String,
        titles: List<String>,
        description: String,
        hashtags: List<String>,
        keywords: List<String>,
        targetLanguage: String
    ): Result<SeoBundleResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("titles", JSONArray(titles))
            put("description", description)
            put("hashtags", JSONArray(hashtags))
            put("keywords", JSONArray(keywords))
            put("targetLanguage", targetLanguage)
        }
        postJson(backendBaseUrl, "/api/ai/translate", firebaseIdToken, body).mapCatching { json ->
            SeoBundleResponse(
                titles = json.optStringList("titles").ifEmpty { titles },
                description = json.optString("description", description),
                hashtags = json.optStringList("hashtags").ifEmpty { hashtags },
                keywords = json.optStringList("keywords").ifEmpty { keywords },
                qualityScore = 95,
                syncBadgeNote = json.optString("syncBadgeNote", "Adapted to $targetLanguage.")
            )
        }
    }

    suspend fun extractLinkToScript(
        backendBaseUrl: String,
        firebaseIdToken: String,
        url: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("url", url) }
        postJson(backendBaseUrl, "/api/extract/link", firebaseIdToken, body).mapCatching { json ->
            extractScriptField(json)
                ?: throw IllegalStateException("No transcript or script could be extracted from this video link.")
        }
    }

    suspend fun extractLinkFromCustomEndpoint(
        endpointUrl: String,
        firebaseIdToken: String?,
        url: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val target = endpointUrl.trim()
        if (!target.startsWith("https://")) {
            return@withContext Result.failure(IllegalStateException("Extraction endpoint must use https://"))
        }
        try {
            val payload = JSONObject().apply {
                put("url", url)
                put("mode", "link_to_script")
            }
            val reqBuilder = Request.Builder()
                .url(target)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
            if (!firebaseIdToken.isNullOrBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $firebaseIdToken")
            }
            client.newCall(reqBuilder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful) {
                    val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Extraction endpoint returned HTTP ${response.code}."
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                val extracted = if (json != null) {
                    extractScriptField(json)
                } else {
                    raw.trim().takeIf { it.length >= 10 && !it.startsWith("<") }
                }
                if (extracted.isNullOrBlank()) {
                    Result.failure(IllegalStateException("No transcript or script was returned for this link."))
                } else {
                    Result.success(extracted)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractScriptField(json: JSONObject): String? {
        val candidates = listOf("script", "transcript", "captions", "text", "content")
        for (key in candidates) {
            val value = json.optString(key, "").trim()
            if (value.isNotBlank()) return value
        }
        return null
    }

    suspend fun extractVideoToScript(
        backendBaseUrl: String,
        firebaseIdToken: String,
        videoBytes: ByteArray,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val encoded = Base64.encodeToString(videoBytes, Base64.NO_WRAP)
        val body = JSONObject().apply {
            put("videoBase64", encoded)
            put("mimeType", mimeType)
        }
        postJson(backendBaseUrl, "/api/extract/video", firebaseIdToken, body).mapCatching { json ->
            val script = json.optString("script", "").trim()
            if (script.isBlank()) throw IllegalStateException("No spoken words detected by extraction API.")
            script
        }
    }

    private fun postJson(
        backendBaseUrl: String,
        path: String,
        firebaseIdToken: String,
        payload: JSONObject
    ): Result<JSONObject> {
        val base = backendBaseUrl.trim().trimEnd('/')
        if (!base.startsWith("https://")) {
            return Result.failure(IllegalStateException("Server API URL must start with https://"))
        }
        return try {
            val request = Request.Builder()
                .url("$base$path")
                .addHeader("Authorization", "Bearer $firebaseIdToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || json == null) {
                    val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Server request failed (HTTP ${response.code})."
                    return Result.failure(IllegalStateException(errMsg))
                }
                Result.success(json)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length())
            .mapNotNull { arr.optString(it)?.trim()?.takeIf { s -> s.isNotBlank() } }
    }
}
