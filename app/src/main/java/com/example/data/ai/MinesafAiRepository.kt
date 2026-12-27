package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.OnDeviceVideoTranscriber
import com.example.data.model.AiEngineConfig
import com.example.data.model.ApiProvidersConfig
import com.example.data.model.CommunityPollDraft
import com.example.data.model.EditTarget
import com.example.data.model.PlatformPreset
import com.example.data.model.ScriptAnalysisResult
import com.example.data.remote.ServerAiApiService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class SeoBundleResponse(
    val titles: List<String>,
    val pairedTitlesWithHashtag: List<String> = emptyList(),
    val titleScores: List<com.example.data.model.TitleScoreDetail> = emptyList(),
    val bestRecommendedTitleIndex: Int = 0,
    val description: String,
    val hashtags: List<String>,
    val keywords: List<String>,
    val keywordCategoryGroups: List<com.example.data.model.KeywordCategoryGroup> = emptyList(),
    val policyAlerts: List<com.example.data.model.PolicyViolationAlert> = emptyList(),
    val qualityScore: Int,
    val syncBadgeNote: String,
    val contextV1: com.example.data.model.CoreContextV1 = com.example.data.model.CoreContextV1(),
    val trendsUrl: String = "",
    val trendsWorldwideUrl: String = "",
    val estimateLabel: String = com.example.data.model.CoreEngineConstants.ESTIMATE_LABEL,
    val agencyPackAngles: List<com.example.data.model.AgencyAngleDraft> = emptyList(),
    val agencyPackBundle: com.example.data.model.AgencyPackBundle = com.example.data.model.AgencyPackBundle(),
    val agencyPackUnlocked: Boolean = false,
    val hookIqOpeningHooks: List<String> = emptyList(),
    val cutIqShortsBeats: List<String> = emptyList(),
    val communityPoll: CommunityPollDraft? = null,
    val scanIqResult: com.example.data.model.ScanIqVerificationResult? = null,
    val exportBundleJson: String = "",
    val fromTasteCache: Boolean = false,
    val chunkCount: Int = 1,
    val timestampsPreserved: Boolean = false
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
        includePoll: Boolean = true,
        brandContext: String = "",
        fileName: String? = null,
        headerLabels: List<String> = emptyList(),
        languageLocked: Boolean = true,
        regionalLockIN: Boolean = true,
        agencyPackUnlocked: Boolean = false,
        tasteCacheStore: com.example.data.local.TasteCacheStore? = null,
        bypassCache: Boolean = false,
        lastTriggerAtMillis: Long = 0L,
        @Suppress("UNUSED_PARAMETER") apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<SeoBundleResponse> = withContext(Dispatchers.Default) {
        CoreEngine.runPipeline(
            rawScript = script,
            platform = platform,
            inputLanguage = inputLanguage,
            outputLanguage = outputLanguage,
            engine = engine,
            includeTitle = includeTitle,
            includeDescription = includeDescription,
            includeHashtags = includeHashtags,
            hashtagCount = hashtagCount,
            includeKeywords = includeKeywords,
            includePoll = includePoll,
            brandContext = brandContext,
            fileName = fileName,
            headerLabels = headerLabels,
            languageLocked = languageLocked,
            regionalLockIN = regionalLockIN,
            agencyPackUnlocked = agencyPackUnlocked,
            tasteCacheStore = tasteCacheStore,
            bypassCache = bypassCache,
            lastTriggerAtMillis = lastTriggerAtMillis
        ).map { it.response }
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
        conversationHistory: List<Pair<String, String>> = emptyList(),
        apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<ChatRefinementResponse> = withContext(Dispatchers.Default) {
        // 1. Polite out-of-scope guardrail before any remote or local call
        LocalMetadataGenerator.checkOutOfScopeRefinement(instruction)?.let { polite ->
            return@withContext Result.success(polite)
        }

        // 2. Dynamic Model-Matched Routing: use the exact selected engine's Model Manager config
        if (apiProvidersConfig.useServerTextApi && apiProvidersConfig.hasValidHttpsBackend) {
            val token = fetchFirebaseIdToken()
            if (!token.isNullOrBlank()) {
                val moduleSlug = when (engine.id.trim().lowercase()) {
                    "msr_seo" -> "rankiq"
                    "msr_hook" -> "hookiq"
                    "msr_shorts" -> "cutiq"
                    "msr_verify" -> "scaniq"
                    else -> engine.id.trim().lowercase().ifBlank { "rankiq" }
                }
                val proxyUrl = apiProvidersConfig.backendBaseUrl.trim().trimEnd('/') + "/api/ai/model-proxy"
                val historyText = if (conversationHistory.isNotEmpty()) {
                    conversationHistory.takeLast(6).joinToString("\n") { (role, text) ->
                        "$role: ${text.take(280)}"
                    }
                } else ""
                val composedPrompt = buildString {
                    appendLine("Task: Refine ONLY the creator's ${target.label} in $outputLanguage.")
                    appendLine("Return concise, ready-to-use output with no markdown fluff. If out of scope (e.g., generating images/files), politely explain what you can help with instead.")
                    if (currentValue.isNotBlank()) {
                        appendLine("Current ${target.label}: ${currentValue.take(1200)}")
                    }
                    if (scriptContext.isNotBlank()) {
                        appendLine("Script Context: ${scriptContext.take(1200)}")
                    }
                    if (historyText.isNotBlank()) {
                        appendLine("Recent Conversation:\n$historyText")
                    }
                    appendLine("Creator Request: $instruction")
                }

                val remoteRes = serverApi.generateViaModelProxy(
                    proxyEndpointUrl = proxyUrl,
                    firebaseIdToken = token,
                    moduleId = moduleSlug,
                    userInput = composedPrompt,
                    language = outputLanguage
                )
                if (remoteRes.isSuccess) {
                    val replyText = remoteRes.getOrNull()?.text.orEmpty().trim()
                    if (replyText.isNotBlank()) {
                        val cleanedLines = replyText.lines()
                            .map { it.trim().removePrefix("- ").removePrefix("* ").replace(Regex("""^\d+[.)]\s*"""), "").trim() }
                            .filter { it.isNotBlank() }
                        val proposed = when (target) {
                            EditTarget.TITLE -> cleanedLines.take(5)
                            EditTarget.HASHTAGS -> Regex("""#[A-Za-z0-9_]+""").findAll(replyText).map { it.value }.distinct().toList().ifEmpty { cleanedLines.take(15) }
                            EditTarget.KEYWORDS -> replyText.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }.distinct().take(25)
                            EditTarget.DESCRIPTION, EditTarget.COMMENT, EditTarget.SCRIPT -> listOf(replyText)
                            EditTarget.POLL -> listOf(replyText)
                        }
                        val preview = when (target) {
                            EditTarget.TITLE -> proposed.take(3).mapIndexed { i, t -> "${i + 1}. $t" }.joinToString("\n")
                            EditTarget.HASHTAGS -> proposed.joinToString(" ")
                            EditTarget.KEYWORDS -> proposed.joinToString(", ")
                            else -> replyText
                        }
                        return@withContext Result.success(
                            ChatRefinementResponse(
                                reply = "Here is an updated ${target.label} from ${engine.displayName}. Tap Copy or Save / Apply below.",
                                previewHeadline = "Refined ${target.label}",
                                previewBody = preview,
                                proposedItems = proposed,
                                applyKind = "replace_target"
                            )
                        )
                    }
                }
            }
        }

        // 3. Seamless fallback to Built-in Local Logic when offline or no API key is configured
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
    ): Result<SeoBundleResponse> = withContext(Dispatchers.Default) {
        if (apiProvidersConfig.useServerTextApi && apiProvidersConfig.hasValidHttpsBackend) {
            val token = fetchFirebaseIdToken()
            if (!token.isNullOrBlank()) {
                val serverTrans = serverApi.translateAssets(
                    backendBaseUrl = apiProvidersConfig.backendBaseUrl,
                    firebaseIdToken = token,
                    titles = titles,
                    description = description,
                    hashtags = hashtags,
                    keywords = keywords,
                    targetLanguage = targetLanguage
                )
                if (serverTrans.isSuccess) return@withContext serverTrans
            }
        }
        try {
            val combinedSource = buildString {
                if (titles.isNotEmpty()) appendLine(titles.joinToString("\n"))
                if (description.isNotBlank()) appendLine(description)
                if (keywords.isNotEmpty()) appendLine(keywords.joinToString(", "))
            }.trim().ifBlank { "Creator Video Script" }

            LocalMetadataGenerator.generateSeoAssets(
                script = combinedSource,
                platform = PlatformPreset.YOUTUBE_LONG,
                inputLanguage = "Auto-Detect",
                outputLanguage = targetLanguage,
                engine = com.example.data.model.defaultAiEngines().first(),
                includeTitle = titles.isNotEmpty(),
                includeDescription = description.isNotBlank(),
                includeHashtags = hashtags.isNotEmpty(),
                hashtagCount = hashtags.size.coerceIn(5, 15),
                includeKeywords = keywords.isNotEmpty()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Translation failed."))
        }
    }

    /**
     * 100% On-Device Video-to-Script extraction (zero server, zero cloud API).
     */
    suspend fun extractSpokenScriptFromVideo(
        context: Context,
        videoUri: Uri,
        inputLanguage: String = "Auto-Detect",
        onProgress: (Float) -> Unit,
        onStage: (String) -> Unit = {}
    ): Result<String> {
        return OnDeviceVideoTranscriber.extractScriptOnDevice(
            context = context,
            videoUri = videoUri,
            inputLanguage = inputLanguage,
            onProgress = onProgress,
            onStage = onStage
        )
    }

    suspend fun analyzeScriptIntelligence(
        script: String,
        @Suppress("UNUSED_PARAMETER") apiProvidersConfig: ApiProvidersConfig = ApiProvidersConfig()
    ): Result<ScriptAnalysisResult> = withContext(Dispatchers.Default) {
        LocalMetadataGenerator.analyzeScriptLocally(script).map { base ->
            val fourStage = CoreEngine.fourStageAnalyzer(
                chunks = listOf(script),
                regionalLockIN = true
            )
            base.copy(
                problemStatement = fourStage.problem,
                benefitStatement = fourStage.benefit,
                feelingArc = fourStage.feelingArc,
                psychologyScores = fourStage.psychologyScores,
                estimateLabel = com.example.data.model.CoreEngineConstants.ESTIMATE_LABEL
            )
        }
    }
}
