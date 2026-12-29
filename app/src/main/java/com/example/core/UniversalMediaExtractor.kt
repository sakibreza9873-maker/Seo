package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

enum class MediaPlatform(val label: String) {
    YOUTUBE("YouTube"),
    YOUTUBE_SHORTS("YouTube Shorts"),
    INSTAGRAM("Instagram Reel"),
    FACEBOOK("Facebook"),
    SNAPCHAT("Snapchat"),
    OTHER_VIDEO("Video Link"),
    LOCAL_FILE("Phone Upload"),
    UNKNOWN("Paste any video link")
}

data class UniversalExtractionResult(
    val platform: MediaPlatform,
    val detectedLanguage: String,
    val engineLabel: String,
    val fullTranscript: String,
    val cleanScript: String,
    val timestampedLines: List<TranscriptLine>
)

sealed interface ExtractionProgressUpdate {
    data class Detecting(val label: String) : ExtractionProgressUpdate
    data class RunningEngine(val detail: String) : ExtractionProgressUpdate
    data class Transcribing(val detail: String) : ExtractionProgressUpdate
    data object Formatting : ExtractionProgressUpdate
}

/**
 * 100% In-App Universal Multi-Platform Video-to-Script Engine.
 * Supports YouTube, YouTube Shorts, Instagram Reels/Posts, Facebook Reels/Watch,
 * Snapchat Spotlight/Stories, any public video link, and local phone video/audio uploads.
 *
 * Zero external Python servers and zero hardcoded API keys.
 * Uses Innertube ANDROID/IOS APIs, hidden in-app WebView sniffer, Android MediaExtractor,
 * and Firebase AI Logic (Gemini multimodal audio transcription).
 */
object UniversalMediaExtractor {

    private const val TAG = "UniversalMediaExtractor"
    private const val JSON_MEDIA_TYPE = "application/json; charset=utf-8"
    private const val MOBILE_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 28_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor(PrivacyShieldInterceptor())
            .build()
    }

    private fun createAudioModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAudioModel by lazy {
        createAudioModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAudioModel by lazy {
        createAudioModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    /**
     * Universal URL & platform detector — never blocks Instagram, Facebook, Snapchat, or other public links.
     */
    fun detectPlatform(rawUrl: String): MediaPlatform {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return MediaPlatform.UNKNOWN
        val normalized = if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) {
            "https://$clean"
        } else {
            clean
        }
        val parsed = runCatching { URI(normalized) }.getOrNull() ?: return MediaPlatform.UNKNOWN
        val host = parsed.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return MediaPlatform.UNKNOWN
        if (!host.contains('.')) return MediaPlatform.UNKNOWN
        val path = parsed.path?.lowercase(Locale.US).orEmpty()

        return when {
            host in setOf("youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "youtube-nocookie.com") -> {
                if (path.contains("/shorts/")) MediaPlatform.YOUTUBE_SHORTS else MediaPlatform.YOUTUBE
            }
            host in setOf("instagram.com", "m.instagram.com", "instagr.am") -> MediaPlatform.INSTAGRAM
            host in setOf("facebook.com", "m.facebook.com", "fb.watch", "web.facebook.com") -> MediaPlatform.FACEBOOK
            host in setOf("snapchat.com", "story.snapchat.com", "www.snapchat.com", "t.snapchat.com") -> MediaPlatform.SNAPCHAT
            else -> MediaPlatform.OTHER_VIDEO
        }
    }

    fun normalizeUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return ""
        return if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) {
            "https://$clean"
        } else {
            clean
        }
    }

    /**
     * Extracts exact 11-character YouTube videoId, stripping `?si=`, `&t=`, etc.
     */
    fun extractYouTubeVideoId(rawUrl: String): String? {
        val normalized = normalizeUrl(rawUrl)
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
        val path = uri.path.orEmpty()
        val idPattern = Regex("[A-Za-z0-9_-]{11}")

        if (host == "youtu.be") {
            return path.trim('/').substringBefore('/').takeIf { idPattern.matches(it) }
        }
        if (host.contains("youtube")) {
            val query = uri.rawQuery.orEmpty()
            query.split('&').forEach { part ->
                val kv = part.split('=', limit = 2)
                if (kv.size == 2 && kv[0] == "v") {
                    val candidate = kv[1].take(11)
                    if (idPattern.matches(candidate)) return candidate
                }
            }
            for (marker in listOf("/shorts/", "/embed/", "/live/", "/v/")) {
                val idx = path.indexOf(marker, ignoreCase = true)
                if (idx >= 0) {
                    val candidate = path.substring(idx + marker.length).substringBefore('/').substringBefore('?')
                    if (idPattern.matches(candidate)) return candidate
                }
            }
        }
        return null
    }

    suspend fun extractFromUrl(
        context: Context,
        rawUrl: String,
        preferredLanguage: String,
        onProgress: (ExtractionProgressUpdate) -> Unit
    ): Result<UniversalExtractionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = normalizeUrl(rawUrl)
            val platform = detectPlatform(cleanUrl)
            if (platform == MediaPlatform.UNKNOWN) {
                throw IllegalArgumentException("Please paste a valid YouTube, Instagram, Facebook, Snapchat, or public video link.")
            }

            onProgress(ExtractionProgressUpdate.Detecting("Detected: ${platform.label}"))

            TranscriptApiFailoverManager.fetchWithFailover(
                videoUrl = cleanUrl,
                preferredLanguage = preferredLanguage,
                platform = platform,
                onProgress = onProgress
            )?.let { relayed ->
                onProgress(ExtractionProgressUpdate.Formatting)
                return@runCatching relayed
            }

            if (platform == MediaPlatform.YOUTUBE || platform == MediaPlatform.YOUTUBE_SHORTS) {
                extractYouTubeWaterfall(context, cleanUrl, platform, preferredLanguage, onProgress)
            } else {
                extractSocialOrGenericWaterfall(context, cleanUrl, platform, preferredLanguage, onProgress)
            }
        }
    }

    suspend fun extractFromLocalFile(
        context: Context,
        uri: Uri,
        preferredLanguage: String,
        onProgress: (ExtractionProgressUpdate) -> Unit
    ): Result<UniversalExtractionResult> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(ExtractionProgressUpdate.Detecting("Detected: Phone Upload"))
            onProgress(ExtractionProgressUpdate.Transcribing("Extracting audio track on-device..."))

            val payload = InAppAudioHelper.prepareAudioFromLocalUri(context, uri)
            try {
                onProgress(ExtractionProgressUpdate.Transcribing("Transcribing spoken audio..."))
                val transcript = transcribeAudioWithGemini(
                    audioBytes = payload.file.readBytes(),
                    mimeType = payload.mimeType,
                    preferredLanguage = preferredLanguage
                )
                if (!UniversalCaptionParser.isValidSpokenTranscript(transcript)) {
                    throw IllegalStateException(
                        "No clear spoken dialogue was detected in this file. Try a clip with clearer voice audio."
                    )
                }
                onProgress(ExtractionProgressUpdate.Formatting)
                buildResult(
                    platform = MediaPlatform.LOCAL_FILE,
                    languageCode = inferDisplayLanguage(transcript, preferredLanguage),
                    engineLabel = "Extracted In-App",
                    rawTranscript = transcript,
                    lines = UniversalCaptionParser.splitIntoEstimatedLines(transcript)
                )
            } finally {
                payload.cleanup()
            }
        }
    }

    private suspend fun extractYouTubeWaterfall(
        context: Context,
        cleanUrl: String,
        platform: MediaPlatform,
        preferredLanguage: String,
        onProgress: (ExtractionProgressUpdate) -> Unit
    ): UniversalExtractionResult {
        val videoId = extractYouTubeVideoId(cleanUrl)
            ?: throw IllegalArgumentException("Could not find a valid 11-character YouTube video ID in this link.")

        // Engine 1: Innertube ANDROID client
        onProgress(ExtractionProgressUpdate.RunningEngine("Trying Engine 1 (Direct API)..."))
        val androidTracks = fetchInnertubeCaptions(videoId, useIosClient = false)
        fetchValidTrackResult(androidTracks, platform, cleanUrl, "Innertube API")?.let {
            onProgress(ExtractionProgressUpdate.Formatting)
            return it
        }

        // Engine 2: Innertube IOS client fallback
        onProgress(ExtractionProgressUpdate.RunningEngine("Trying Engine 2 (iOS Direct API)..."))
        val iosTracks = fetchInnertubeCaptions(videoId, useIosClient = true)
        fetchValidTrackResult(iosTracks, platform, cleanUrl, "Innertube iOS API")?.let {
            onProgress(ExtractionProgressUpdate.Formatting)
            return it
        }

        // Engine 3: Hidden In-App Headless WebView (m.youtube.com)
        onProgress(ExtractionProgressUpdate.RunningEngine("Trying Engine 3 (In-App Browser Sniffer)..."))
        val webResult = sniffYouTubeInWebView(context, videoId)
        fetchValidTrackResult(webResult.captionTracks, platform, cleanUrl, "In-App Browser")?.let {
            onProgress(ExtractionProgressUpdate.Formatting)
            return it
        }

        // Optional audio stream fallback if WebView sniffed a direct mp4/m4a stream (e.g. Shorts with no captions)
        val sniffedMedia = webResult.mediaUrls.firstOrNull()
        if (!sniffedMedia.isNullOrBlank()) {
            onProgress(ExtractionProgressUpdate.Transcribing("Transcribing spoken audio..."))
            val audioRes = downloadAndTranscribeWithGemini(
                context = context,
                mediaUrl = sniffedMedia,
                refererUrl = "https://m.youtube.com/watch?v=$videoId",
                platform = platform,
                sourceUrl = cleanUrl,
                preferredLanguage = preferredLanguage
            )
            if (audioRes != null) {
                onProgress(ExtractionProgressUpdate.Formatting)
                return audioRes
            }
        }

        throw IllegalStateException(
            "No spoken captions could be extracted from this YouTube link. Download the clip and tap 'Upload Video / Audio from Phone' below for direct in-app transcription."
        )
    }

    private suspend fun extractSocialOrGenericWaterfall(
        context: Context,
        cleanUrl: String,
        platform: MediaPlatform,
        preferredLanguage: String,
        onProgress: (ExtractionProgressUpdate) -> Unit
    ): UniversalExtractionResult {
        // Engine 1: Hidden In-App Headless WebView Sniffer (Subtitles + Direct Media Stream)
        onProgress(ExtractionProgressUpdate.RunningEngine("Trying Engine 1 (In-App Browser Sniffer)..."))
        val sniffed = sniffSocialMediaInWebView(context, cleanUrl)

        // Check any sniffed .vtt / .srt / subtitle track URLs first
        for (subUrl in sniffed.subtitleUrls.take(5)) {
            val parsed = downloadAndParseCaption(subUrl, cleanUrl, "auto")
            if (parsed != null && UniversalCaptionParser.isValidSpokenTranscript(parsed.fullTranscript, cleanUrl)) {
                onProgress(ExtractionProgressUpdate.Formatting)
                return buildResult(
                    platform = platform,
                    languageCode = inferDisplayLanguage(parsed.fullTranscript, preferredLanguage),
                    engineLabel = "Extracted In-App",
                    rawTranscript = parsed.fullTranscript,
                    lines = parsed.timestampedLines
                )
            }
        }

        // Engine 2: In-App Audio Download (20 MB cap) + Gemini Multimodal Audio Transcription
        for (mediaUrl in sniffed.mediaUrls.take(4)) {
            onProgress(ExtractionProgressUpdate.Transcribing("Transcribing spoken audio..."))
            val transcribed = downloadAndTranscribeWithGemini(
                context = context,
                mediaUrl = mediaUrl,
                refererUrl = cleanUrl,
                platform = platform,
                sourceUrl = cleanUrl,
                preferredLanguage = preferredLanguage
            )
            if (transcribed != null) {
                onProgress(ExtractionProgressUpdate.Formatting)
                return transcribed
            }
        }

        // Engine 3 hint: Private / login-walled fallback via one-tap gallery upload
        throw IllegalStateException(
            "This ${platform.label} appears private, login-walled, or protected. Save it to your phone and tap 'Upload Video / Audio from Phone' below to transcribe it word-for-word."
        )
    }

    private fun fetchInnertubeCaptions(videoId: String, useIosClient: Boolean): List<CaptionTrackCandidate> {
        return runCatching {
            val clientObj = if (useIosClient) {
                JSONObject()
                    .put("hl", "en")
                    .put("gl", "IN")
                    .put("clientName", "IOS")
                    .put("clientVersion", "19.09.3")
                    .put("deviceModel", "iPhone14,3")
            } else {
                JSONObject()
                    .put("hl", "en")
                    .put("gl", "IN")
                    .put("clientName", "ANDROID")
                    .put("clientVersion", "19.09.37")
                    .put("androidSdkVersion", 30)
            }
            val bodyJson = JSONObject()
                .put("context", JSONObject().put("client", clientObj))
                .put("videoId", videoId)
                .toString()

            val ua = if (useIosClient) {
                "com.google.ios.youtube/19.09.3 (iPhone14,3; U; CPU iOS 15_6 like Mac OS X)"
            } else {
                "com.google.android.youtube/19.09.37 (Linux; U; Android 11) gzip"
            }

            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .header("Content-Type", JSON_MEDIA_TYPE)
                .header("User-Agent", ua)
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
                .build()

            val raw = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string().orEmpty()
            }
            if (raw.isBlank()) return@runCatching emptyList()

            val root = JSONObject(raw)
            val tracksArr = root
                .optJSONObject("captions")
                ?.optJSONObject("playerCaptionsTracklistRenderer")
                ?.optJSONArray("captionTracks")
            UniversalCaptionParser.parseTracksFromJsonArray(tracksArr)
        }.getOrDefault(emptyList())
    }

    private fun fetchValidTrackResult(
        tracks: List<CaptionTrackCandidate>,
        platform: MediaPlatform,
        sourceUrl: String,
        engineLabel: String
    ): UniversalExtractionResult? {
        val chosen = UniversalCaptionParser.selectBestYouTubeTrack(tracks) ?: return null
        val json3Url = if (chosen.baseUrl.contains("fmt=")) {
            chosen.baseUrl
        } else {
            val sep = if (chosen.baseUrl.contains("?")) "&" else "?"
            "${chosen.baseUrl}${sep}fmt=json3"
        }

        val parsed = downloadAndParseCaption(json3Url, sourceUrl, chosen.languageCode)
            ?: downloadAndParseCaption(chosen.baseUrl, sourceUrl, chosen.languageCode)
            ?: return null

        if (!UniversalCaptionParser.isValidSpokenTranscript(parsed.fullTranscript, sourceUrl)) {
            return null
        }

        return buildResult(
            platform = platform,
            languageCode = formatLangBadge(chosen.languageCode, parsed.fullTranscript),
            engineLabel = "$engineLabel • Extracted In-App",
            rawTranscript = parsed.fullTranscript,
            lines = parsed.timestampedLines
        )
    }

    private fun downloadAndParseCaption(
        captionUrl: String,
        sourceUrl: String,
        langCode: String
    ): ParsedCaptionResult? {
        return runCatching {
            val req = Request.Builder()
                .url(captionUrl)
                .header("User-Agent", MOBILE_CHROME_UA)
                .header("Referer", sourceUrl)
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string().orEmpty()
            }
            UniversalCaptionParser.parseAny(body, langCode)
        }.getOrNull()
    }

    private suspend fun downloadAndTranscribeWithGemini(
        context: Context,
        mediaUrl: String,
        refererUrl: String,
        platform: MediaPlatform,
        sourceUrl: String,
        preferredLanguage: String
    ): UniversalExtractionResult? {
        val payload = InAppAudioHelper.downloadMediaToCache(context, httpClient, mediaUrl, refererUrl) ?: return null
        return try {
            val transcript = transcribeAudioWithGemini(
                audioBytes = payload.file.readBytes(),
                mimeType = payload.mimeType,
                preferredLanguage = preferredLanguage
            )
            if (!UniversalCaptionParser.isValidSpokenTranscript(transcript, sourceUrl)) {
                null
            } else {
                buildResult(
                    platform = platform,
                    languageCode = inferDisplayLanguage(transcript, preferredLanguage),
                    engineLabel = "Extracted In-App",
                    rawTranscript = transcript,
                    lines = UniversalCaptionParser.splitIntoEstimatedLines(transcript)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini audio transcription failed: ${e.message}")
            null
        } finally {
            payload.cleanup()
        }
    }

    /**
     * Transcribes spoken dialogue word-for-word via Firebase AI Logic (zero hardcoded API keys).
     * Uses split-timeout failover from `gemini-4-hydrogen` (LOW) to `gemini-3.5-flash-lite` (MINIMAL)
     * strictly for transient errors (timeouts, 429 quota, 503/504 overload).
     */
    private suspend fun transcribeAudioWithGemini(
        audioBytes: ByteArray,
        mimeType: String,
        preferredLanguage: String
    ): String {
        val langHint = if (preferredLanguage.isBlank() || preferredLanguage.equals("Auto-Detect", true)) {
            "in the exact language spoken (Hindi, Hinglish, or English)"
        } else {
            "in the exact language spoken (preferred hint: $preferredLanguage)"
        }
        val promptText = buildString {
            appendLine("Transcribe ONLY the actual spoken words/dialogue from this audio/video word-for-word $langHint.")
            appendLine("Strict rules:")
            appendLine("- Do NOT output the video title, description, hashtags, URL, or summaries.")
            appendLine("- Do NOT invent, guess, or fabricate words that are not spoken.")
            appendLine("- Preserve natural sentence punctuation and speaker flow.")
            appendLine("- If there is only music/silence with no clear speech, return an empty string.")
        }

        val input = content {
            inlineData(audioBytes, mimeType)
            text(promptText)
        }

        val text = runWithAiFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                chunk.text?.let { sb.append(it) }
            }
            sb.toString()
        }
        return UniversalCaptionParser.normalizeWhitespace(text)
    }

    private suspend fun <T> runWithAiFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryAudioModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini audio model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini audio model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackAudioModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private data class SniffResult(
        val captionTracks: List<CaptionTrackCandidate> = emptyList(),
        val subtitleUrls: List<String> = emptyList(),
        val mediaUrls: List<String> = emptyList()
    )

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffYouTubeInWebView(context: Context, videoId: String): SniffResult {
        val url = "https://m.youtube.com/watch?v=$videoId&hl=en"
        val foundMedia = Collections.synchronizedSet(linkedSetOf<String>())
        var extractedTracks: List<CaptionTrackCandidate> = emptyList()

        return try {
            withTimeout(12_000L) {
                var webView: WebView? = null
                try {
                    withContext(Dispatchers.Main) {
                        webView = createHeadlessWebView(context).apply {
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val reqUrl = request?.url?.toString().orEmpty()
                                    if (looksLikeMediaUrl(reqUrl)) foundMedia.add(reqUrl)
                                    return super.shouldInterceptRequest(view, request)
                                }
                            }
                            loadUrl(url)
                        }
                    }

                    val js = "(function(){try{var p=window.ytInitialPlayerResponse;var c=p&&p.captions&&p.captions.playerCaptionsTracklistRenderer&&p.captions.playerCaptionsTracklistRenderer.captionTracks;return c?JSON.stringify(c):'';}catch(e){return '';}})();"
                    repeat(6) {
                        delay(1_500L)
                        val raw = evaluateJs(webView, js)
                        if (raw.startsWith("[")) {
                            extractedTracks = UniversalCaptionParser.parseTracksFromJsonArray(JSONArray(raw))
                            if (extractedTracks.isNotEmpty()) return@withTimeout SniffResult(
                                captionTracks = extractedTracks,
                                mediaUrls = foundMedia.toList()
                            )
                        }
                    }
                    SniffResult(captionTracks = extractedTracks, mediaUrls = foundMedia.toList())
                } finally {
                    withContext(Dispatchers.Main) {
                        destroyWebViewSafely(webView)
                    }
                }
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                SniffResult(captionTracks = extractedTracks, mediaUrls = foundMedia.toList())
            } else {
                throw e
            }
        } catch (t: Throwable) {
            Log.w(TAG, "YouTube WebView sniff error: ${t.message}")
            SniffResult(captionTracks = extractedTracks, mediaUrls = foundMedia.toList())
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffSocialMediaInWebView(context: Context, targetUrl: String): SniffResult {
        val subtitleUrls = Collections.synchronizedSet(linkedSetOf<String>())
        val mediaUrls = Collections.synchronizedSet(linkedSetOf<String>())

        return try {
            withTimeout(15_000L) {
                var webView: WebView? = null
                try {
                    withContext(Dispatchers.Main) {
                        webView = createHeadlessWebView(context).apply {
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val reqUrl = request?.url?.toString().orEmpty()
                                    if (looksLikeSubtitleUrl(reqUrl)) subtitleUrls.add(reqUrl)
                                    else if (looksLikeMediaUrl(reqUrl)) mediaUrls.add(reqUrl)
                                    return super.shouldInterceptRequest(view, request)
                                }
                            }
                            loadUrl(targetUrl)
                        }
                    }

                    val js = """
                        (function(){
                          var m=[];var s=[];
                          try{
                            document.querySelectorAll('video,video source').forEach(function(el){
                              var u=el.currentSrc||el.src||'';
                              if(u&&u.indexOf('http')===0) m.push(u);
                            });
                            document.querySelectorAll('track').forEach(function(el){
                              var u=el.src||'';
                              if(u&&u.indexOf('http')===0) s.push(u);
                            });
                            document.querySelectorAll('meta[property="og:video"],meta[property="og:video:secure_url"]').forEach(function(el){
                              var u=el.getAttribute('content')||'';
                              if(u&&u.indexOf('http')===0) m.push(u);
                            });
                          }catch(e){}
                          return JSON.stringify({m:m,s:s});
                        })();
                    """.trimIndent()

                    repeat(7) {
                        delay(1_800L)
                        val raw = evaluateJs(webView, js)
                        if (raw.startsWith("{")) {
                            runCatching {
                                val obj = JSONObject(raw)
                                val mArr = obj.optJSONArray("m")
                                if (mArr != null) {
                                    for (i in 0 until mArr.length()) {
                                        val u = mArr.optString(i)
                                        if (u.startsWith("http")) mediaUrls.add(u)
                                    }
                                }
                                val sArr = obj.optJSONArray("s")
                                if (sArr != null) {
                                    for (i in 0 until sArr.length()) {
                                        val u = sArr.optString(i)
                                        if (u.startsWith("http")) subtitleUrls.add(u)
                                    }
                                }
                            }
                        }
                        if (subtitleUrls.isNotEmpty() || mediaUrls.isNotEmpty()) {
                            return@withTimeout SniffResult(
                                subtitleUrls = subtitleUrls.toList(),
                                mediaUrls = mediaUrls.toList()
                            )
                        }
                    }

                    SniffResult(subtitleUrls = subtitleUrls.toList(), mediaUrls = mediaUrls.toList())
                } finally {
                    withContext(Dispatchers.Main) {
                        destroyWebViewSafely(webView)
                    }
                }
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                SniffResult(subtitleUrls = subtitleUrls.toList(), mediaUrls = mediaUrls.toList())
            } else {
                throw e
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Social WebView sniff error: ${t.message}")
            SniffResult(subtitleUrls = subtitleUrls.toList(), mediaUrls = mediaUrls.toList())
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createHeadlessWebView(context: Context): WebView {
        return WebView(context.applicationContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.loadsImagesAutomatically = false
            settings.blockNetworkImage = true
            settings.userAgentString = MOBILE_CHROME_UA
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.allowFileAccess = false
            settings.allowContentAccess = false
        }
    }

    private suspend fun evaluateJs(webView: WebView?, script: String): String {
        val wv = webView ?: return ""
        return withContext(Dispatchers.Main) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                wv.evaluateJavascript(script) { value ->
                    val decoded = if (value == null || value == "null") {
                        ""
                    } else {
                        runCatching { JSONArray("[$value]").optString(0) }.getOrDefault(value.trim('"'))
                    }
                    if (cont.isActive) cont.resumeWith(Result.success(decoded))
                }
            }
        }
    }

    private fun destroyWebViewSafely(webView: WebView?) {
        if (webView == null) return
        runCatching {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.removeAllViews()
            webView.destroy()
        }
    }

    private fun looksLikeSubtitleUrl(rawUrl: String): Boolean {
        val l = rawUrl.lowercase(Locale.US)
        if (!l.startsWith("http")) return false
        return l.contains(".vtt") || l.contains(".srt") ||
            (l.contains("caption") && !l.contains(".js") && !l.contains(".css")) ||
            (l.contains("subtitle") && !l.contains(".js") && !l.contains(".css"))
    }

    private fun looksLikeMediaUrl(rawUrl: String): Boolean {
        val l = rawUrl.lowercase(Locale.US)
        if (!l.startsWith("http") || l.startsWith("blob:")) return false
        return (l.contains(".mp4") || l.contains(".m4a") || l.contains("mime=audio") || l.contains("mime%3daudio")) &&
            !l.contains(".m3u8") && !l.contains(".mpd")
    }

    private fun buildResult(
        platform: MediaPlatform,
        languageCode: String,
        engineLabel: String,
        rawTranscript: String,
        lines: List<TranscriptLine>
    ): UniversalExtractionResult {
        val cleanScript = UniversalCaptionParser.formatCleanScript(rawTranscript)
        return UniversalExtractionResult(
            platform = platform,
            detectedLanguage = languageCode,
            engineLabel = engineLabel,
            fullTranscript = rawTranscript,
            cleanScript = cleanScript.ifBlank { rawTranscript },
            timestampedLines = lines.ifEmpty { UniversalCaptionParser.splitIntoEstimatedLines(rawTranscript) }
        )
    }

    private fun formatLangBadge(code: String, text: String): String {
        val l = code.trim().lowercase(Locale.US)
        return when {
            l.startsWith("hi") -> "Hindi"
            l.startsWith("en") -> "English"
            l.startsWith("ur") -> "Urdu"
            l.startsWith("bn") -> "Bengali"
            l.startsWith("ta") -> "Tamil"
            l.startsWith("te") -> "Telugu"
            l.startsWith("mr") -> "Marathi"
            l.startsWith("pa") -> "Punjabi"
            else -> inferDisplayLanguage(text, "Auto")
        }
    }

    private fun inferDisplayLanguage(text: String, hint: String): String {
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        if (hasDevanagari) return "Hindi"
        val cleanHint = hint.trim()
        if (cleanHint.equals("Hinglish", true)) return "Hinglish"
        val lower = text.lowercase(Locale.US)
        val hinglishHits = listOf("hai", "mein", "aur", "kya", "nahi", "kaise", "aap", "karo", "bahut", "bhai", "log")
            .count { Regex("\\b$it\\b").containsMatchIn(lower) }
        return if (hinglishHits >= 2) "Hinglish" else "English"
    }
}
