package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.MediaExportUtils
import com.example.data.model.AiEngineConfig
import com.example.data.model.ApiProvidersConfig
import com.example.data.model.EditTarget
import com.example.data.model.PlatformPreset
import com.example.data.model.ScriptAnalysisResult
import com.example.data.remote.ServerAiApiService
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class SeoBundleResponse(
    val titles: List<String>,
    val description: String,
    val hashtags: List<String>,
    val keywords: List<String>,
    val qualityScore: Int,
    val syncBadgeNote: String
)

data class ChatRefinementResponse(
    val reply: String,
    val previewHeadline: String,
    val previewBody: String,
    val proposedItems: List<String>,
    val applyKind: String = "replace_target"
)

class MinesafAiRepository(
    private val serverApi: ServerAiApiService = ServerAiApiService()
) {

    companion object {
        private const val TAG = "MinesafAiRepo"
        private const val AI_TIMEOUT_MS = 60_000L
        private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024
    }

    private suspend fun fetchFirebaseIdToken(): String? {
        return runCatching {
            Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
        }.getOrNull()
    }

    suspend fun generateSeoAssets(
        script: String,
        platform: PlatformPreset,
        inputLanguage: String,
        outputLanguage: String,
        engine: AiEngineConfig,
        includeTitle: Boolean,
        includeDescription: Boolean,
        includeHashtags: Boolean,
        hashtagCount: Int,
        includeKeywords: Boolean,
        brandContext: String = "",
        @Suppress("UNUSED_PARAMETER") apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<SeoBundleResponse> = withContext(Dispatchers.Default) {
        LocalMetadataGenerator.generateSeoAssets(
            script = script,
            platform = platform,
            inputLanguage = inputLanguage,
            outputLanguage = outputLanguage,
            engine = engine,
            includeTitle = includeTitle,
            includeDescription = includeDescription,
            includeHashtags = includeHashtags,
            hashtagCount = hashtagCount,
            includeKeywords = includeKeywords,
            brandContext = brandContext
        )
    }

    suspend fun editTextAssetWithChat(
        target: EditTarget,
        currentValue: String,
        scriptContext: String,
        instruction: String,
        outputLanguage: String,
        engine: AiEngineConfig,
        currentTitles: List<String> = emptyList(),
        currentDescription: String = "",
        currentHashtags: List<String> = emptyList(),
        currentKeywords: List<String> = emptyList(),
        @Suppress("UNUSED_PARAMETER") apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<ChatRefinementResponse> = withContext(Dispatchers.Default) {
        LocalMetadataGenerator.editTextAssetLocally(
            target = target,
            currentValue = currentValue,
            scriptContext = scriptContext,
            instruction = instruction,
            outputLanguage = outputLanguage,
            engine = engine,
            currentTitles = currentTitles,
            currentDescription = currentDescription,
            currentHashtags = currentHashtags,
            currentKeywords = currentKeywords
        )
    }

    suspend fun translateAssetInstant(
        titles: List<String>,
        description: String,
        hashtags: List<String>,
        keywords: List<String>,
        targetLanguage: String,
        apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<SeoBundleResponse> {
        if (apiProvidersConfig.useServerTextApi && apiProvidersConfig.hasValidHttpsBackend) {
            val token = fetchFirebaseIdToken()
            if (!token.isNullOrBlank()) {
                return serverApi.translateAssets(
                    backendBaseUrl = apiProvidersConfig.backendBaseUrl,
                    firebaseIdToken = token,
                    titles = titles,
                    description = description,
                    hashtags = hashtags,
                    keywords = keywords,
                    targetLanguage = targetLanguage
                )
            }
        }
        return try {
            val schema = Schema.obj(
                properties = mapOf(
                    "titles" to Schema.array(items = Schema.string()),
                    "description" to Schema.string(),
                    "hashtags" to Schema.array(items = Schema.string()),
                    "keywords" to Schema.array(items = Schema.string())
                )
            )
            val model by lazy {
                Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                    }
                )
            }
            val prompt = """
                Translate and culturally adapt these video SEO assets naturally into $targetLanguage while preserving search intent and character limits:
                Titles: ${titles.joinToString(" | ")}
                Description: $description
                Hashtags: ${hashtags.joinToString(" ")}
                Keywords: ${keywords.joinToString(", ")}
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) { model.generateContent(prompt) }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty translation response."))

            val newTitles = mutableListOf<String>()
            json.optJSONArray("titles")?.let { arr ->
                for (i in 0 until arr.length()) newTitles.add(arr.optString(i))
            }
            val newHashtags = mutableListOf<String>()
            json.optJSONArray("hashtags")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val h = arr.optString(i).trim()
                    if (h.isNotBlank()) newHashtags.add(if (h.startsWith("#")) h else "#$h")
                }
            }
            val newKeywords = mutableListOf<String>()
            json.optJSONArray("keywords")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i).trim()
                    if (k.isNotBlank()) newKeywords.add(k)
                }
            }

            Result.success(
                SeoBundleResponse(
                    titles = if (titles.isEmpty()) emptyList() else newTitles,
                    description = if (description.isBlank()) "" else json.optString("description"),
                    hashtags = if (hashtags.isEmpty()) emptyList() else newHashtags,
                    keywords = if (keywords.isEmpty()) emptyList() else newKeywords,
                    qualityScore = 95,
                    syncBadgeNote = "Adapted cleanly into $targetLanguage."
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Translation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Translation failed."))
        }
    }

    suspend fun extractLinkToScript(
        url: String,
        apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<String> {
        if (!apiProvidersConfig.pasteLinkEnabled) {
            return Result.failure(IllegalStateException(apiProvidersConfig.effectivePasteLinkLockMessage))
        }

        val normalizedUrl = url.trim().let { raw ->
            if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                raw
            } else if (raw.contains(".") && !raw.contains(" ")) {
                "https://$raw"
            } else {
                raw
            }
        }

        if (apiProvidersConfig.useServerExtractionApi && apiProvidersConfig.hasValidHttpsBackend) {
            val token = fetchFirebaseIdToken()
            if (!token.isNullOrBlank()) {
                val serverResult = serverApi.extractLinkToScript(
                    backendBaseUrl = apiProvidersConfig.backendBaseUrl,
                    firebaseIdToken = token,
                    url = normalizedUrl
                )
                if (serverResult.isSuccess) return serverResult
                val serverErr = serverResult.exceptionOrNull()?.localizedMessage.orEmpty()
                if (serverErr.contains("locked", ignoreCase = true) || serverErr.contains("disabled", ignoreCase = true)) {
                    return serverResult
                }
            }
        }

        if (apiProvidersConfig.hasCustomExtractionEndpoint) {
            val token = fetchFirebaseIdToken()
            val directResult = serverApi.extractLinkFromCustomEndpoint(
                endpointUrl = apiProvidersConfig.extractionEndpoint,
                firebaseIdToken = token,
                url = normalizedUrl
            )
            if (directResult.isSuccess) return directResult
        }

        return MediaExportUtils.extractVideoLinkContext(normalizedUrl)
    }

    suspend fun extractSpokenScriptFromVideo(
        context: Context,
        videoUri: Uri,
        onProgress: (Float) -> Unit,
        apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            onProgress(0.15f)
            val mimeType = context.contentResolver.getType(videoUri) ?: "video/mp4"
            val bytes = context.contentResolver.openInputStream(videoUri)?.use { input ->
                val raw = input.readBytes()
                if (raw.size > MAX_INLINE_MEDIA_BYTES) {
                    return@withContext Result.failure(
                        IllegalStateException("Clip exceeds 18 MB inline transcription limit. Please pick a shorter clip or paste your script.")
                    )
                }
                raw
            } ?: return@withContext Result.failure(IllegalStateException("Could not read selected video file."))

            onProgress(0.45f)
            if (apiProvidersConfig.useServerExtractionApi && apiProvidersConfig.hasValidHttpsBackend) {
                val token = fetchFirebaseIdToken()
                if (!token.isNullOrBlank()) {
                    onProgress(0.70f)
                    val serverRes = serverApi.extractVideoToScript(
                        backendBaseUrl = apiProvidersConfig.backendBaseUrl,
                        firebaseIdToken = token,
                        videoBytes = bytes,
                        mimeType = mimeType
                    )
                    onProgress(1.0f)
                    return@withContext serverRes
                }
            }
            val model by lazy {
                Firebase.ai.generativeModel("gemini-2.5-flash")
            }

            onProgress(0.65f)
            val response = withTimeout(AI_TIMEOUT_MS) {
                model.generateContent(
                    content {
                        inlineData(bytes, mimeType)
                        text("Transcribe all spoken dialogue from this video accurately in its original language. Return only the clean spoken script without timestamps or commentary.")
                    }
                )
            }
            onProgress(1.0f)
            val transcript = response.text?.trim().orEmpty()
            if (transcript.isBlank()) {
                Result.failure(IllegalStateException("No clear speech detected in the selected clip. You can type or paste your talking points below."))
            } else {
                Result.success(transcript.take(5000))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Video script extraction timed out. Try a shorter clip or paste your script manually."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video-to-script extraction failed", e)
            Result.failure(IllegalStateException("Couldn't auto-transcribe this clip (${e.localizedMessage ?: "offline/unsupported"}). Paste or write your script below to continue."))
        }
    }

    suspend fun analyzeScriptIntelligence(
        script: String,
        @Suppress("UNUSED_PARAMETER") apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<ScriptAnalysisResult> = withContext(Dispatchers.Default) {
        LocalMetadataGenerator.analyzeScriptLocally(script)
    }
}
