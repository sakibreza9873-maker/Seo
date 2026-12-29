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
 * Authenticated HTTPS client for SKRIPZO auxiliary server endpoints
 * (translation, video-to-script extraction).
 * Primary Title/Description/Hashtags/Keywords/Poll generation runs 100% locally via CoreEngine.
 */
class ServerAiApiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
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

    data class ModelProxyResult(
        val moduleId: String,
        val displayName: String,
        val text: String,
        val parsedJson: JSONObject? = null
    )

    /**
     * Routes AI requests through the configured HTTPS backend proxy.
     * The Android APK never stores or fetches Gemini API keys or raw system prompts.
     */
    suspend fun generateViaModelProxy(
        proxyEndpointUrl: String,
        firebaseIdToken: String,
        moduleId: String,
        userInput: String,
        language: String
    ): Result<ModelProxyResult> = withContext(Dispatchers.IO) {
        val cleanUrl = proxyEndpointUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalStateException("SKRIPZO AI cloud service is unavailable right now. Please try again shortly.")
            )
        }
        val body = JSONObject().apply {
            put("module_id", moduleId.trim().lowercase())
            put("user_input", userInput)
            put("language", language)
        }
        runCatching {
            val request = Request.Builder()
                .url(cleanUrl)
                .addHeader("Authorization", "Bearer $firebaseIdToken")
                .addHeader("Content-Type", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || json == null || json.optBoolean("ok", false).not()) {
                    // Clean white-label message — never exposes raw URLs, keys, or technical payloads
                    throw IllegalStateException("SKRIPZO AI is temporarily busy. Please try again in a moment.")
                }
                ModelProxyResult(
                    moduleId = json.optString("module_id", moduleId),
                    displayName = json.optString("display_name", "SKRIPZO AI"),
                    text = json.optString("text", ""),
                    parsedJson = json.optJSONObject("parsed")
                )
            }
        }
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
