package com.example.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Html
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

enum class MediaExtractorPlatform(val label: String) {
    YOUTUBE_VIDEO("YouTube Video"),
    YOUTUBE_SHORTS("YouTube Shorts"),
    INSTAGRAM_REEL("Instagram Reel"),
    LOCAL_FILE("Local File"),
    UNKNOWN("Paste YT / IG link")
}

data class MediaExtractorRemoteConfig(
    val baseUrl: String = "",
    val engineKey: String = ""
) {
    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://", ignoreCase = true) ||
            baseUrl.startsWith("http://", ignoreCase = true)
}

data class MediaExtractorSegment(
    val startSec: Double,
    val text: String
) {
    fun formattedTimestamp(): String {
        val total = startSec.toInt().coerceAtLeast(0)
        val m = total / 60
        val s = total % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }
}

data class MediaExtractorResult(
    val platform: MediaExtractorPlatform,
    val sourceLabel: String,
    val language: String,
    val rawTranscript: String,
    val cleanScript: String,
    val segments: List<MediaExtractorSegment>
)

sealed interface MediaExtractorStepUpdate {
    data object Detecting : MediaExtractorStepUpdate
    data class Extracting(val detail: String) : MediaExtractorStepUpdate
    data object Formatting : MediaExtractorStepUpdate
}

/**
 * Multi-layer open-source Media Extractor:
 * - Layer 1: Instant on-device YouTube public captionTracks fetch via OkHttp (₹0, no server).
 * - Layer 2: Self-hosted SKRIPZO Python engine (`POST /extract`, X-Engine-Key, 90s timeout).
 * - Layer 3: Local video/audio upload (`POST /extract-file` max 25MB, or on-device fallback).
 */
object MediaExtractorEngine {

    private const val TAG = "MediaExtractorEngine"
    const val MAX_UPLOAD_BYTES = 25L * 1024L * 1024L

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val OCTET_MEDIA = "application/octet-stream".toMediaType()

    private val captionClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val engineClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun observeRemoteConfig(context: Context): Flow<MediaExtractorRemoteConfig> = callbackFlow {
        if (!isFirebaseInitialized(context)) {
            trySend(MediaExtractorRemoteConfig())
            close()
            return@callbackFlow
        }
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val reg = db.collection("app_config").document("media_extractor")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Config listen error: ${error.message}")
                    trySend(MediaExtractorRemoteConfig())
                    return@addSnapshotListener
                }
                val payload = snap?.get("payload") as? Map<*, *>
                val rawUrl = (payload?.get("baseUrl") as? String)
                    .orEmpty()
                    .trim()
                    .trimEnd('/')
                val safeUrl = if (rawUrl.startsWith("https://", true) || rawUrl.startsWith("http://", true)) {
                    rawUrl
                } else ""
                val key = (payload?.get("engineKey") as? String).orEmpty().trim()
                trySend(MediaExtractorRemoteConfig(baseUrl = safeUrl, engineKey = key))
            }
        awaitClose { reg.remove() }
    }

    fun detectPlatform(rawUrl: String): MediaExtractorPlatform {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return MediaExtractorPlatform.UNKNOWN
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return MediaExtractorPlatform.UNKNOWN
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return MediaExtractorPlatform.UNKNOWN
        val host = parsed.host?.lowercase().orEmpty().removePrefix("www.")
        val path = parsed.path?.lowercase().orEmpty()
        return when {
            host in setOf("youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "youtube-nocookie.com") -> {
                if (path.contains("/shorts/")) MediaExtractorPlatform.YOUTUBE_SHORTS
                else MediaExtractorPlatform.YOUTUBE_VIDEO
            }
            host in setOf("instagram.com", "m.instagram.com", "instagr.am") -> {
                MediaExtractorPlatform.INSTAGRAM_REEL
            }
            else -> MediaExtractorPlatform.UNKNOWN
        }
    }

    fun extractYouTubeVideoId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val host = parsed.host?.lowercase().orEmpty().removePrefix("www.")
        val path = parsed.path.orEmpty()
        val idPattern = Pattern.compile("^[A-Za-z0-9_-]{11}$")
        if (host == "youtu.be") {
            val vid = path.trim('/').substringBefore('/').substringBefore('?')
            return if (idPattern.matcher(vid).matches()) vid else null
        }
        if (host.contains("youtube")) {
            val query = parsed.rawQuery.orEmpty()
            query.split("&").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0 && pair.substring(0, idx) == "v") {
                    val vid = pair.substring(idx + 1).take(11)
                    if (idPattern.matcher(vid).matches()) return vid
                }
            }
            for (prefix in listOf("/shorts/", "/embed/", "/live/", "/v/")) {
                val pIdx = path.indexOf(prefix)
                if (pIdx >= 0) {
                    val vid = path.substring(pIdx + prefix.length).substringBefore('/').substringBefore('?').take(11)
                    if (idPattern.matcher(vid).matches()) return vid
                }
            }
        }
        return null
    }

    suspend fun extractFromUrl(
        rawUrl: String,
        preferredLanguage: String,
        remoteConfig: MediaExtractorRemoteConfig,
        onStep: (MediaExtractorStepUpdate) -> Unit
    ): Result<MediaExtractorResult> = withContext(Dispatchers.IO) {
        runCatching {
            onStep(MediaExtractorStepUpdate.Detecting)
            val cleanUrl = rawUrl.trim()
            val platform = detectPlatform(cleanUrl)
            require(platform != MediaExtractorPlatform.UNKNOWN) {
                "Please paste a valid YouTube Video, YouTube Shorts, or Instagram Reel link."
            }

            // Layer 1: Instant on-device YouTube public captionTracks (₹0)
            if (platform == MediaExtractorPlatform.YOUTUBE_VIDEO || platform == MediaExtractorPlatform.YOUTUBE_SHORTS) {
                val videoId = extractYouTubeVideoId(cleanUrl)
                if (!videoId.isNullOrBlank()) {
                    onStep(MediaExtractorStepUpdate.Extracting("Checking instant YouTube captions..."))
                    val onDeviceRes = tryOnDeviceYouTubeCaptions(videoId, platform, preferredLanguage)
                    if (onDeviceRes != null) {
                        onStep(MediaExtractorStepUpdate.Formatting)
                        return@runCatching onDeviceRes
                    }
                }
            }

            // Layer 2: Self-hosted SKRIPZO Python Engine fallback
            if (!remoteConfig.isConfigured) {
                val hint = if (platform == MediaExtractorPlatform.INSTAGRAM_REEL) {
                    "Instagram Reels need the self-hosted SKRIPZO Extractor Engine configured in Admin Panel, or upload the downloaded Reel file below."
                } else {
                    "No instant captions found for this YouTube video. Configure the self-hosted SKRIPZO Extractor Engine in Admin Panel or upload the video/audio file below."
                }
                throw IllegalStateException(hint)
            }

            onStep(
                MediaExtractorStepUpdate.Extracting(
                    if (platform == MediaExtractorPlatform.INSTAGRAM_REEL) {
                        "Extracting audio & transcribing Reel..."
                    } else {
                        "Running self-hosted Whisper transcription..."
                    }
                )
            )
            val remoteRes = extractViaSelfHostedEngine(
                rawUrl = cleanUrl,
                preferredLanguage = preferredLanguage,
                fallbackPlatform = platform,
                remoteConfig = remoteConfig
            )
            onStep(MediaExtractorStepUpdate.Formatting)
            remoteRes
        }
    }

    suspend fun extractFromLocalFile(
        context: Context,
        uri: Uri,
        preferredLanguage: String,
        remoteConfig: MediaExtractorRemoteConfig,
        onStep: (MediaExtractorStepUpdate) -> Unit
    ): Result<MediaExtractorResult> = withContext(Dispatchers.IO) {
        runCatching {
            onStep(MediaExtractorStepUpdate.Detecting)
            val displayName = resolveDisplayName(context, uri).ifBlank { "media_upload.mp4" }
            val fileSize = resolveFileSize(context, uri)
            if (fileSize > MAX_UPLOAD_BYTES && remoteConfig.isConfigured) {
                throw IllegalArgumentException("Selected file exceeds 25 MB for server upload. Please choose a shorter clip.")
            }

            if (remoteConfig.isConfigured) {
                onStep(MediaExtractorStepUpdate.Extracting("Uploading & transcribing with Whisper..."))
                val tempFile = copyUriToTempFile(context, uri, displayName)
                try {
                    val res = extractFileViaSelfHostedEngine(
                        file = tempFile,
                        displayName = displayName,
                        preferredLanguage = preferredLanguage,
                        remoteConfig = remoteConfig
                    )
                    onStep(MediaExtractorStepUpdate.Formatting)
                    return@runCatching res
                } finally {
                    runCatching { tempFile.delete() }
                }
            }

            // Graceful zero-server fallback using existing on-device extractor
            onStep(MediaExtractorStepUpdate.Extracting("Extracting embedded subtitles on-device..."))
            val localRes = OnDeviceVideoTranscriber.extractScriptOnDevice(
                context = context,
                videoUri = uri,
                inputLanguage = preferredLanguage.ifBlank { "Auto-Detect" },
                onProgress = {},
                onStage = { stage -> onStep(MediaExtractorStepUpdate.Extracting(stage)) }
            )
            val transcript = localRes.getOrNull().orEmpty().trim()
            if (transcript.isBlank()) {
                throw IllegalStateException(
                    "No embedded speech track found on-device. Connect the self-hosted SKRIPZO Extractor Engine in Admin Panel for full Whisper transcription."
                )
            }
            onStep(MediaExtractorStepUpdate.Formatting)
            MediaExtractorResult(
                platform = MediaExtractorPlatform.LOCAL_FILE,
                sourceLabel = "On-Device Extractor",
                language = preferredLanguage.ifBlank { "auto" },
                rawTranscript = transcript,
                cleanScript = formatCleanScript(transcript, emptyList()),
                segments = splitIntoSyntheticSegments(transcript)
            )
        }
    }

    private fun tryOnDeviceYouTubeCaptions(
        videoId: String,
        platform: MediaExtractorPlatform,
        preferredLanguage: String
    ): MediaExtractorResult? {
        return runCatching {
            val watchUrl = "https://www.youtube.com/watch?v=$videoId&hl=en"
            val req = Request.Builder()
                .url(watchUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept-Language", "en-US,en;q=0.9,hi;q=0.8")
                .build()

            val html = captionClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string().orEmpty()
            }
            if (html.isBlank() || !html.contains("\"captionTracks\"")) return@runCatching null

            val marker = "\"captionTracks\":"
            val startIdx = html.indexOf(marker)
            if (startIdx < 0) return@runCatching null
            val arrayStart = html.indexOf('[', startIdx + marker.length)
            if (arrayStart < 0) return@runCatching null

            var depth = 0
            var arrayEnd = -1
            for (i in arrayStart until html.length) {
                when (html[i]) {
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) {
                            arrayEnd = i
                            break
                        }
                    }
                }
            }
            if (arrayEnd <= arrayStart) return@runCatching null

            val tracks = JSONArray(html.substring(arrayStart, arrayEnd + 1))
            if (tracks.length() == 0) return@runCatching null

            val pref = preferredLanguage.trim().lowercase().substringBefore('-')
            val priorities = buildList {
                if (pref.isNotBlank() && pref != "auto") add(pref)
                add("hi")
                add("en")
            }

            var bestUrl = ""
            var bestLang = "auto"
            var bestScore = -1
            for (i in 0 until tracks.length()) {
                val t = tracks.optJSONObject(i) ?: continue
                val baseUrl = t.optString("baseUrl").trim()
                if (baseUrl.isBlank()) continue
                val langCode = t.optString("languageCode").lowercase()
                val isAuto = t.optString("kind") == "asr"
                val langRank = priorities.indexOfFirst { langCode.startsWith(it) }.let {
                    if (it >= 0) (priorities.size - it) * 10 else 1
                }
                val score = langRank + if (!isAuto) 5 else 0
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = baseUrl
                    bestLang = langCode.ifBlank { "auto" }
                }
            }
            if (bestUrl.isBlank()) return@runCatching null

            val captionUrl = if (bestUrl.contains("fmt=")) bestUrl else "$bestUrl&fmt=json3"
            val capReq = Request.Builder().url(captionUrl).build()
            val bodyStr = captionClient.newCall(capReq).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string().orEmpty()
            }
            val segments = if (bodyStr.trimStart().startsWith("{")) {
                parseJson3Captions(bodyStr)
            } else {
                parseXmlCaptions(bodyStr)
            }
            if (segments.isEmpty()) return@runCatching null

            val raw = segments.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ").trim()
            if (raw.isBlank()) return@runCatching null

            MediaExtractorResult(
                platform = platform,
                sourceLabel = "Instant YouTube Captions",
                language = bestLang,
                rawTranscript = raw,
                cleanScript = formatCleanScript(raw, segments),
                segments = segments
            )
        }.onFailure {
            Log.d(TAG, "On-device caption fetch skipped: ${it.message}")
        }.getOrNull()
    }

    private fun parseJson3Captions(jsonStr: String): List<MediaExtractorSegment> {
        val out = mutableListOf<MediaExtractorSegment>()
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return emptyList()
        val events = root.optJSONArray("events") ?: return emptyList()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val segs = ev.optJSONArray("segs") ?: continue
            val startSec = ev.optLong("tStartMs", 0L) / 1000.0
            val sb = StringBuilder()
            for (j in 0 until segs.length()) {
                sb.append(segs.optJSONObject(j)?.optString("utf8").orEmpty())
            }
            val text = sb.toString().replace(Regex("\\s+"), " ").trim()
            if (text.isNotBlank()) out.add(MediaExtractorSegment(startSec, text))
        }
        return out
    }

    private fun parseXmlCaptions(xmlStr: String): List<MediaExtractorSegment> {
        val out = mutableListOf<MediaExtractorSegment>()
        val pattern = Pattern.compile("<text[^>]*start=\"([0-9.]+)\"[^>]*>(.*?)</text>", Pattern.DOTALL)
        val matcher = pattern.matcher(xmlStr)
        while (matcher.find()) {
            val start = matcher.group(1)?.toDoubleOrNull() ?: 0.0
            val rawHtml = matcher.group(2).orEmpty()
            val decoded = Html.fromHtml(rawHtml, Html.FROM_HTML_MODE_LEGACY).toString()
                .replace(Regex("\\s+"), " ")
                .trim()
            if (decoded.isNotBlank()) out.add(MediaExtractorSegment(start, decoded))
        }
        return out
    }

    private fun extractViaSelfHostedEngine(
        rawUrl: String,
        preferredLanguage: String,
        fallbackPlatform: MediaExtractorPlatform,
        remoteConfig: MediaExtractorRemoteConfig
    ): MediaExtractorResult {
        val payload = JSONObject()
            .put("url", rawUrl)
            .put("language", mapPreferredLangCode(preferredLanguage))
            .toString()

        val reqBuilder = Request.Builder()
            .url("${remoteConfig.baseUrl}/extract")
            .post(payload.toRequestBody(JSON_MEDIA))
        if (remoteConfig.engineKey.isNotBlank()) {
            reqBuilder.header("X-Engine-Key", remoteConfig.engineKey)
        }

        return executeEngineRequest(reqBuilder.build(), fallbackPlatform)
    }

    private fun extractFileViaSelfHostedEngine(
        file: File,
        displayName: String,
        preferredLanguage: String,
        remoteConfig: MediaExtractorRemoteConfig
    ): MediaExtractorResult {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("language", mapPreferredLangCode(preferredLanguage))
            .addFormDataPart("file", displayName, file.asRequestBody(OCTET_MEDIA))
            .build()

        val reqBuilder = Request.Builder()
            .url("${remoteConfig.baseUrl}/extract-file")
            .post(multipart)
        if (remoteConfig.engineKey.isNotBlank()) {
            reqBuilder.header("X-Engine-Key", remoteConfig.engineKey)
        }

        return executeEngineRequest(reqBuilder.build(), MediaExtractorPlatform.LOCAL_FILE)
    }

    private fun executeEngineRequest(
        request: Request,
        fallbackPlatform: MediaExtractorPlatform
    ): MediaExtractorResult {
        val responseBody = engineClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errDetail = runCatching { JSONObject(raw).optString("detail") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                val message = when (resp.code) {
                    401 -> "Unauthorized engine key. Ask Admin to verify X-Engine-Key in Admin Panel."
                    413 -> "File exceeds 25 MB limit. Please upload a shorter clip."
                    else -> errDetail ?: "Extractor server returned error ${resp.code}."
                }
                throw IllegalStateException(message)
            }
            raw
        }

        val json = JSONObject(responseBody)
        val transcript = json.optString("transcript").trim()
        if (transcript.isBlank()) {
            throw IllegalStateException("No speech text was returned for this media.")
        }

        val segArray = json.optJSONArray("segments")
        val segments = buildList {
            if (segArray != null) {
                for (i in 0 until segArray.length()) {
                    val item = segArray.optJSONObject(i) ?: continue
                    val txt = item.optString("text").trim()
                    if (txt.isNotBlank()) add(MediaExtractorSegment(item.optDouble("start", 0.0), txt))
                }
            }
        }.ifEmpty { splitIntoSyntheticSegments(transcript) }

        val source = json.optString("source").lowercase()
        val sourceLabel = if (source == "captions") "Self-Hosted Captions" else "SKRIPZO Whisper Engine"
        val platform = when (json.optString("platform").lowercase()) {
            "youtube" -> if (fallbackPlatform == MediaExtractorPlatform.YOUTUBE_SHORTS) MediaExtractorPlatform.YOUTUBE_SHORTS else MediaExtractorPlatform.YOUTUBE_VIDEO
            "instagram" -> MediaExtractorPlatform.INSTAGRAM_REEL
            "upload" -> MediaExtractorPlatform.LOCAL_FILE
            else -> fallbackPlatform
        }

        return MediaExtractorResult(
            platform = platform,
            sourceLabel = sourceLabel,
            language = json.optString("language", "auto").ifBlank { "auto" },
            rawTranscript = transcript,
            cleanScript = formatCleanScript(transcript, segments),
            segments = segments
        )
    }

    private fun mapPreferredLangCode(label: String): String {
        val clean = label.trim().lowercase()
        return when {
            clean.contains("hindi") && !clean.contains("hinglish") -> "hi"
            clean.contains("english") -> "en"
            else -> "auto"
        }
    }

    fun formatCleanScript(rawText: String, segments: List<MediaExtractorSegment>): String {
        val normalized = rawText.replace(Regex("\\s+"), " ").trim()
        if (normalized.isBlank()) return ""

        val sentences = normalized
            .split(Regex("(?<=[.?!।])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (sentences.size <= 3) {
            return buildString {
                appendLine("HOOK:")
                appendLine(normalized)
            }.trim()
        }

        val hook = sentences.take(2).joinToString(" ")
        val ctaStart = (sentences.size - 2).coerceAtLeast(2)
        val cta = sentences.subList(ctaStart, sentences.size).joinToString(" ")
        val bodySentences = sentences.subList(2, ctaStart)

        val bodyParagraphs = if (bodySentences.isEmpty()) {
            emptyList()
        } else {
            bodySentences.chunked(3).map { it.joinToString(" ") }
        }

        return buildString {
            appendLine("HOOK:")
            appendLine(hook)
            if (bodyParagraphs.isNotEmpty()) {
                appendLine()
                appendLine("BODY:")
                bodyParagraphs.forEachIndexed { idx, para ->
                    if (idx > 0) appendLine()
                    appendLine(para)
                }
            }
            if (cta.isNotBlank()) {
                appendLine()
                appendLine("CTA:")
                appendLine(cta)
            }
        }.trim()
    }

    private fun splitIntoSyntheticSegments(text: String): List<MediaExtractorSegment> {
        val sentences = text.split(Regex("(?<=[.?!।])\\s+")).map { it.trim() }.filter { it.isNotBlank() }
        var elapsed = 0.0
        return sentences.map { s ->
            val seg = MediaExtractorSegment(elapsed, s)
            val words = s.split(Regex("\\s+")).size.coerceAtLeast(1)
            elapsed += (words / 2.2)
            seg
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun resolveFileSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun copyUriToTempFile(context: Context, uri: Uri, displayName: String): File {
        val safeExt = displayName.substringAfterLast('.', "").lowercase().takeIf { it.matches(Regex("[a-z0-9]{2,5}")) } ?: "mp4"
        val temp = File.createTempFile("skripzo_media_", ".$safeExt", context.cacheDir)
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(temp).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_UPLOAD_BYTES) {
                        temp.delete()
                        throw IllegalArgumentException("Selected file exceeds 25 MB limit. Please upload a shorter clip.")
                    }
                    out.write(buf, 0, read)
                }
            }
        } ?: run {
            temp.delete()
            throw IllegalStateException("Could not open selected media file.")
        }
        return temp
    }
}
