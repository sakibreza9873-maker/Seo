package com.example.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.coroutineContext

data class YouTubeFetchOutcome(
    val videoId: String,
    val title: String,
    val author: String,
    val transcriptOrContext: String,
    val sourceLabel: String
)

/**
 * Lightweight, cancellable YouTube link validator & metadata/caption fetcher.
 * Runs strictly on Dispatchers.IO with short timeouts so the UI never freezes.
 * Never fabricates transcripts — returns real public oEmbed info & captions when available.
 */
object YouTubeLinkFetcher {

    private val YT_ID_PATTERNS = listOf(
        Regex("""(?:youtube\.com/watch\?.*?[?&]v=|youtube\.com/watch\?v=)([a-zA-Z0-9_-]{11})"""),
        Regex("""youtu\.be/([a-zA-Z0-9_-]{11})"""),
        Regex("""youtube\.com/(?:shorts|live|embed)/([a-zA-Z0-9_-]{11})""")
    )

    fun extractVideoId(rawUrl: String): String? {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return null
        val normalized = if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            "https://$clean"
        } else {
            clean
        }
        for (regex in YT_ID_PATTERNS) {
            val match = regex.find(normalized)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) return match
        }
        return null
    }

    fun isValidYouTubeUrl(rawUrl: String): Boolean = extractVideoId(rawUrl) != null

    suspend fun fetchVideoContext(
        rawUrl: String,
        onStep: (step: Int, progress: Float, subtitle: String) -> Unit
    ): Result<YouTubeFetchOutcome> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Please paste a valid YouTube link (youtube.com or youtu.be).")
            )

        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
        try {
            onStep(1, 0.24f, "Verifying YouTube link...")
            coroutineContext.ensureActive()

            // Step 1: Fetch public oEmbed metadata (fast, official JSON endpoint)
            val encoded = URLEncoder.encode(canonicalUrl, "UTF-8")
            val oembedBody = httpGetText("https://www.youtube.com/oembed?url=$encoded&format=json", timeoutMs = 8000)
                ?: throw IllegalStateException("Could not reach YouTube. Check your connection and try again.")

            coroutineContext.ensureActive()
            val json = JSONObject(oembedBody)
            val title = json.optString("title").trim()
            val author = json.optString("author_name").trim()
            if (title.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Video details unavailable. It may be private or removed.")
                )
            }

            onStep(2, 0.56f, "Extracting captions & topic...")
            coroutineContext.ensureActive()

            // Step 2: Try public caption track XML best-effort (never fails overall if unavailable)
            val captions = runCatching { tryFetchPublicCaptions(videoId) }.getOrNull().orEmpty()
            coroutineContext.ensureActive()

            onStep(3, 0.92f, "Preparing script editor...")
            val finalScript = buildString {
                if (captions.isNotBlank()) {
                    appendLine(captions)
                } else {
                    appendLine(title)
                    if (author.isNotBlank()) {
                        appendLine("Channel: $author")
                    }
                    append("Video link: $canonicalUrl")
                }
            }.trim()

            Result.success(
                YouTubeFetchOutcome(
                    videoId = videoId,
                    title = title,
                    author = author,
                    transcriptOrContext = finalScript,
                    sourceLabel = if (captions.isNotBlank()) "YouTube Captions" else "YouTube Info"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not fetch video details. Paste your script directly below."
                )
            )
        }
    }

    private fun tryFetchPublicCaptions(videoId: String): String {
        val watchHtml = httpGetText("https://www.youtube.com/watch?v=$videoId", timeoutMs = 9000) ?: return ""
        val captionUrlMatch = Regex(""""baseUrl":"(https://www\.youtube\.com/api/timedtext[^"]+)"""")
            .find(watchHtml)?.groupValues?.getOrNull(1)
            ?: return ""
        val unescapedUrl = captionUrlMatch
            .replace("\\u0026", "&")
            .replace("\\/", "/")
        val xml = httpGetText(unescapedUrl, timeoutMs = 7000) ?: return ""
        val textSegments = Regex("""<text[^>]*>(.*?)</text>""", setOf(RegexOption.DOT_MATCHES_ALL))
            .findAll(xml)
            .map { match ->
                decodeBasicHtmlEntities(match.groupValues[1])
                    .replace(Regex("""\s+"""), " ")
                    .trim()
            }
            .filter { it.isNotBlank() }
            .toList()
        return textSegments.joinToString(" ").trim()
    }

    private fun httpGetText(urlString: String, timeoutMs: Int): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Accept-Language", "en-US,en;q=0.9,hi;q=0.8")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android) SKRIPZO/2.9")
            }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun decodeBasicHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&#x27;", "'")
    }
}
