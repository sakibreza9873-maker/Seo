package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object MediaExportUtils {
    private const val TAG = "MediaExportUtils"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Saves a generated thumbnail cleanly to app-private filesDir/thumbnails/ with zero watermark.
     */
    suspend fun saveThumbnailPrivately(
        context: Context,
        bitmap: Bitmap,
        projectId: String,
        asJpg: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val ext = if (asJpg) "jpg" else "png"
        val file = File(dir, "thumb_${DeviceUtils.sanitizeId(projectId)}_${System.currentTimeMillis()}.$ext")
        FileOutputStream(file).use { out ->
            if (asJpg) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
            } else {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        file.absolutePath
    }

    fun loadBitmapFromPath(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap at $path", e)
            null
        }
    }

    /**
     * Zero-permission Gallery export via Android MediaStore (Play Policy compliant).
     */
    suspend fun exportThumbnailToGallery(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String,
        asJpg: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val mimeType = if (asJpg) "image/jpeg" else "image/png"
            val ext = if (asJpg) "jpg" else "png"
            val safeName = "MinesafAI_${DeviceUtils.sanitizeId(fileNamePrefix)}_${System.currentTimeMillis()}.$ext"

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Minesaf AI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry."))

            resolver.openOutputStream(uri)?.use { out ->
                val format = if (asJpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                val quality = if (asJpg) 96 else 100
                bitmap.compress(format, quality, out)
            } ?: return@withContext Result.failure(IllegalStateException("Could not open MediaStore stream."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(uri)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export thumbnail to gallery", e)
            Result.failure(e)
        }
    }

    fun shareThumbnailFile(context: Context, filePath: String, shareCaption: String) {
        try {
            val file = File(filePath)
            if (!file.exists()) return
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (filePath.endsWith(".jpg")) "image/jpeg" else "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, shareCaption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Minesaf AI Thumbnail"))
        } catch (e: Exception) {
            Log.e(TAG, "Share failed", e)
        }
    }

    fun shareBackupJsonFile(context: Context, jsonContent: String): Result<String> {
        return try {
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            val file = File(dir, "minesaf_ai_backup_${System.currentTimeMillis()}.json")
            file.writeText(jsonContent)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Minesaf AI Projects Backup")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Save or Send Minesaf AI Backup"))
            Result.success(file.name)
        } catch (e: Exception) {
            Log.e(TAG, "Backup export failed", e)
            Result.failure(e)
        }
    }

    /**
     * Saves an archival JSON snapshot into Downloads/Minesaf AI (Android 10+ MediaStore, zero-permission)
     * and opens the native share sheet for immediate export.
     */
    suspend fun exportJsonToDownloadsAndShare(
        context: Context,
        fileName: String,
        jsonContent: String,
        shareTitle: String = "Save or Share Minesaf AI Database Snapshot"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val safeFileName = if (fileName.endsWith(".json")) fileName else "$fileName.json"

            // 1. Save a copy to Downloads/Minesaf AI on Android 10+ (zero-permission MediaStore)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeFileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Minesaf AI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (downloadUri != null) {
                    resolver.openOutputStream(downloadUri)?.use { out ->
                        out.write(jsonContent.toByteArray(Charsets.UTF_8))
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(downloadUri, values, null, null)
                }
            }

            // 2. Also write private backup copy & invoke native share/save chooser
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            val file = File(dir, safeFileName)
            file.writeText(jsonContent, Charsets.UTF_8)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, safeFileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(intent, shareTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            Result.success(safeFileName)
        } catch (e: Exception) {
            Log.e(TAG, "Database snapshot export failed", e)
            Result.failure(e)
        }
    }

    fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * scale).toInt().coerceAtLeast(1),
                        (raw.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    raw
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode URI to Bitmap", e)
            null
        }
    }

    /**
     * Extracts available captions/transcript, title, creator, and description context from
     * YouTube, Shorts, Instagram Reels, or public social video links, with clean fallback
     * detection when a link is private, restricted, or has no transcript.
     */
    suspend fun extractVideoLinkContext(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Paste a valid YouTube, Shorts, or Instagram link first."))
        }
        val url = when {
            trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> return@withContext Result.failure(IllegalArgumentException("Enter a valid https:// video link (e.g., YouTube, Shorts, or Reels)."))
        }

        val parsedUri = runCatching { Uri.parse(url) }.getOrNull()
        val host = parsedUri?.host?.lowercase().orEmpty()
        if (host.isBlank() || host == "localhost" || host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.")) {
            return@withContext Result.failure(IllegalArgumentException("Enter a public https:// video link."))
        }

        try {
            val isYouTube = host.contains("youtube.com") || host.contains("youtu.be")
            var title = ""
            var author = ""
            var description = ""
            var transcript = ""

            // 1. YouTube / Shorts oEmbed metadata (fast, public, reliable)
            if (isYouTube) {
                val encoded = URLEncoder.encode(url, "UTF-8")
                val oembedReq = Request.Builder()
                    .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                    .header("User-Agent", "MinesafAI/2.2")
                    .build()
                runCatching {
                    httpClient.newCall(oembedReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            val json = JSONObject(body)
                            title = json.optString("title", "").trim()
                            author = json.optString("author_name", "").trim()
                        }
                    }
                }
            }

            // 2. Fetch watch / social page HTML for public captions/transcript and meta tags
            val pageTarget = if (isYouTube) {
                extractYouTubeVideoId(url)?.let { "https://www.youtube.com/watch?v=$it&hl=en" } ?: url
            } else {
                url
            }
            val pageReq = Request.Builder()
                .url(pageTarget)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            runCatching {
                httpClient.newCall(pageReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val html = resp.body?.string().orEmpty().take(320_000)

                        if (isYouTube) {
                            val captionUrl = extractYouTubeCaptionUrl(html)
                            if (!captionUrl.isNullOrBlank()) {
                                transcript = fetchYouTubeCaptionTranscript(captionUrl)
                            }
                            if (description.isBlank()) {
                                description = extractYouTubeShortDescription(html).orEmpty()
                            }
                        }

                        val ogTitle = extractMeta(html, "og:title") ?: extractTitleTag(html)
                        val ogDesc = extractMeta(html, "og:description")
                            ?: extractMeta(html, "twitter:description")
                            ?: extractMeta(html, "description")

                        if (title.isBlank() && !ogTitle.isNullOrBlank() && !isGenericLoginTitle(ogTitle)) {
                            title = ogTitle
                        }
                        if (description.isBlank() && !ogDesc.isNullOrBlank() && !isGenericLoginDescription(ogDesc)) {
                            description = ogDesc
                        }
                    }
                }
            }

            val sb = StringBuilder()
            if (title.isNotBlank()) sb.appendLine("Video Title: $title")
            if (author.isNotBlank()) sb.appendLine("Creator: $author")
            if (transcript.isNotBlank()) {
                sb.appendLine()
                sb.appendLine(transcript.take(6_000))
            } else if (description.isNotBlank()) {
                sb.appendLine("Summary: ${description.take(1_500)}")
            }

            val resultText = sb.toString().trim()
            if (resultText.length < 10) {
                Result.failure(
                    IllegalStateException(
                        "This video link is restricted, private, or has no available public script/transcript. Use Write / Paste Script or Upload Video to continue."
                    )
                )
            } else {
                Result.success(resultText)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Link extraction failed", e)
            Result.failure(
                IllegalStateException(
                    "Could not read script from this link (${e.localizedMessage ?: "network blocked"}). Use Write / Paste Script or Upload Video to continue."
                )
            )
        }
    }

    private fun extractYouTubeVideoId(url: String): String? {
        val patterns = listOf(
            Regex("""(?:youtube\.com/watch\?[^#\s]*v=|youtu\.be/|youtube\.com/shorts/|youtube\.com/embed/|youtube\.com/live/)([a-zA-Z0-9_-]{11})""")
        )
        return patterns.firstNotNullOfOrNull { it.find(url)?.groupValues?.getOrNull(1) }
    }

    private fun extractYouTubeCaptionUrl(html: String): String? {
        val trackMatch = Regex(""""captionTracks"\s*:\s*\[\s*\{[^]]*?"baseUrl"\s*:\s*"([^"]+)"""").find(html)
            ?: return null
        return trackMatch.groupValues.getOrNull(1)
            ?.replace("\\u0026", "&")
            ?.replace("\\/", "/")
            ?.takeIf { it.startsWith("https://") }
    }

    private fun fetchYouTubeCaptionTranscript(captionUrl: String): String {
        return try {
            val req = Request.Builder()
                .url(captionUrl)
                .header("User-Agent", "MinesafAI/2.2")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ""
                val xml = resp.body?.string().orEmpty().take(180_000)
                val segments = Regex("""<text[^>]*>(.*?)</text>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .findAll(xml)
                    .map { decodeHtmlEntities(it.groupValues[1]).replace(Regex("""<[^>]+>"""), " ").trim() }
                    .filter { it.isNotBlank() }
                    .toList()
                segments.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractYouTubeShortDescription(html: String): String? {
        val match = Regex(""""shortDescription"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(html) ?: return null
        val raw = match.groupValues.getOrNull(1).orEmpty()
        return raw
            .replace("\\n", "\n")
            .replace("\\\"", "\"")
            .replace("\\u0026", "&")
            .replace("\\/", "/")
            .trim()
            .takeIf { it.length >= 12 }
    }

    private fun isGenericLoginTitle(value: String): Boolean {
        val lower = value.trim().lowercase()
        return lower == "instagram" ||
            lower.startsWith("login") ||
            lower.startsWith("log in") ||
            lower.startsWith("sign in") ||
            lower == "tiktok" ||
            lower == "tiktok - make your day" ||
            lower == "youtube" ||
            lower == "facebook"
    }

    private fun isGenericLoginDescription(value: String): Boolean {
        val lower = value.trim().lowercase()
        return lower.contains("create an account or log in") ||
            lower.contains("sign in to view") ||
            lower.contains("welcome back to instagram")
    }

    private fun decodeHtmlEntities(raw: String): String {
        return raw
            .replace("&amp;#39;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("\n", " ")
    }

    private fun extractMeta(html: String, nameOrProperty: String): String? {
        val pattern = Regex(
            """<meta[^>]+(?:name|property)=["']$nameOrProperty["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val reversePattern = Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]+(?:name|property)=["']$nameOrProperty["']""",
            RegexOption.IGNORE_CASE
        )
        val raw = pattern.find(html)?.groupValues?.getOrNull(1)
            ?: reversePattern.find(html)?.groupValues?.getOrNull(1)
        return raw?.let { decodeHtmlEntities(it).trim() }
    }

    private fun extractTitleTag(html: String): String? {
        val match = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it).trim() }
    }
}
