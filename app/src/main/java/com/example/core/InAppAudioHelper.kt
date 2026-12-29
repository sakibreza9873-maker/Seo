package com.example.core

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale

data class PreparedAudioPayload(
    val file: File,
    val mimeType: String,
    val tempFilesToDelete: List<File>
) {
    fun cleanup() {
        tempFilesToDelete.forEach { f ->
            runCatching { if (f.exists()) f.delete() }
        }
    }
}

/**
 * Downloads remote media streams (capped at 20 MB) or copies local picker URIs to cacheDir,
 * and remuxes video containers to lightweight audio-only `.m4a` via Android MediaExtractor + MediaMuxer.
 */
object InAppAudioHelper {

    private const val TAG = "InAppAudioHelper"
    const val MAX_MEDIA_BYTES = 20L * 1024L * 1024L // 20 MB inline limit safety cap
    const val MAX_LOCAL_SOURCE_BYTES = 80L * 1024L * 1024L // Remux up to 80 MB local video to <20 MB audio

    fun downloadMediaToCache(
        context: Context,
        client: OkHttpClient,
        mediaUrl: String,
        refererUrl: String = ""
    ): PreparedAudioPayload? {
        val cleanUrl = mediaUrl.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }

        val extGuess = guessExtFromUrl(cleanUrl)
        val rawFile = File.createTempFile("skripzo_dl_", ".$extGuess", context.cacheDir)
        val toDelete = mutableListOf(rawFile)

        return try {
            val reqBuilder = Request.Builder()
                .url(cleanUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
            if (refererUrl.startsWith("http", ignoreCase = true)) {
                reqBuilder.header("Referer", refererUrl)
            }

            var contentType = ""
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    cleanupFiles(toDelete)
                    return null
                }
                val body = resp.body ?: run {
                    cleanupFiles(toDelete)
                    return null
                }
                contentType = resp.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase(Locale.US)
                if (contentType.contains("text/html") || contentType.contains("application/json")) {
                    cleanupFiles(toDelete)
                    return null
                }
                val declaredLen = body.contentLength()
                if (declaredLen > MAX_MEDIA_BYTES) {
                    Log.w(TAG, "Remote media stream exceeds 20 MB cap ($declaredLen bytes)")
                    cleanupFiles(toDelete)
                    return null
                }

                var total = 0L
                body.byteStream().use { input ->
                    FileOutputStream(rawFile).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_MEDIA_BYTES) {
                                Log.w(TAG, "Remote media download exceeded 20 MB while streaming")
                                cleanupFiles(toDelete)
                                return null
                            }
                            out.write(buf, 0, read)
                        }
                    }
                }
                if (total < 1024L) {
                    cleanupFiles(toDelete)
                    return null
                }
            }

            prepareAudioPayloadFromFile(context, rawFile, contentType, toDelete)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed downloading media stream: ${t.message}")
            cleanupFiles(toDelete)
            null
        }
    }

    fun prepareAudioFromLocalUri(context: Context, uri: Uri): PreparedAudioPayload {
        val displayName = resolveDisplayName(context, uri)
        val mimeHint = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
            .takeIf { it.matches(Regex("[a-z0-9]{2,5}")) }
            ?: when {
                mimeHint.contains("audio/mpeg") -> "mp3"
                mimeHint.contains("audio/mp4") || mimeHint.contains("m4a") -> "m4a"
                mimeHint.contains("wav") -> "wav"
                mimeHint.contains("ogg") -> "ogg"
                mimeHint.contains("webm") -> "webm"
                else -> "mp4"
            }

        val rawFile = File.createTempFile("skripzo_local_", ".$ext", context.cacheDir)
        val toDelete = mutableListOf(rawFile)

        try {
            var total = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(rawFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_LOCAL_SOURCE_BYTES) {
                            throw IllegalArgumentException(
                                "Selected file is too large (over 80 MB). Please trim or upload a shorter clip."
                            )
                        }
                        out.write(buf, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Could not open selected video or audio file.")

            if (total < 1024L) {
                throw IllegalArgumentException("Selected file is empty or unreadable.")
            }

            return prepareAudioPayloadFromFile(context, rawFile, mimeHint, toDelete)
                ?: throw IllegalStateException(
                    "Audio track exceeds 20 MB after extraction. Please select a shorter clip."
                )
        } catch (t: Throwable) {
            cleanupFiles(toDelete)
            throw t
        }
    }

    private fun prepareAudioPayloadFromFile(
        context: Context,
        rawFile: File,
        mimeHint: String,
        toDelete: MutableList<File>
    ): PreparedAudioPayload? {
        val isAudioMime = mimeHint.startsWith("audio/") ||
            rawFile.extension.lowercase(Locale.US) in setOf("mp3", "m4a", "wav", "aac", "ogg", "opus", "flac")

        // For video files or oversized files, remux audio-only track via MediaExtractor + MediaMuxer
        if (!isAudioMime || rawFile.length() > MAX_MEDIA_BYTES) {
            val extractedM4a = File.createTempFile("skripzo_audio_", ".m4a", context.cacheDir)
            toDelete.add(extractedM4a)
            val muxedOk = extractAudioTrackToM4a(rawFile, extractedM4a)
            if (muxedOk && extractedM4a.length() in 1024L..MAX_MEDIA_BYTES) {
                return PreparedAudioPayload(
                    file = extractedM4a,
                    mimeType = "audio/mp4",
                    tempFilesToDelete = toDelete
                )
            } else {
                runCatching { extractedM4a.delete() }
            }
        }

        if (rawFile.length() > MAX_MEDIA_BYTES) {
            return null
        }

        val resolvedMime = when {
            mimeHint.startsWith("audio/") -> mimeHint
            mimeHint.startsWith("video/") -> mimeHint
            else -> when (rawFile.extension.lowercase(Locale.US)) {
                "mp3" -> "audio/mpeg"
                "m4a", "aac" -> "audio/mp4"
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                "flac" -> "audio/flac"
                "webm" -> "video/webm"
                "mov" -> "video/quicktime"
                else -> "video/mp4"
            }
        }

        return PreparedAudioPayload(
            file = rawFile,
            mimeType = resolvedMime,
            tempFilesToDelete = toDelete
        )
    }

    /**
     * Zero-reencode audio track remuxer using Android's MediaExtractor + MediaMuxer.
     * Turns an MP4 video into a tiny `.m4a` audio file suitable for Gemini inline transcription.
     */
    private fun extractAudioTrackToM4a(inputFile: File, outputFile: File): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(inputFile.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return false

            extractor.selectTrack(audioTrackIndex)
            val maxBufSize = runCatching {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            }.getOrDefault(512 * 1024).coerceIn(64 * 1024, 2 * 1024 * 1024)

            val buffer = ByteBuffer.allocate(maxBufSize)
            val bufferInfo = MediaCodec.BufferInfo()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outTrackIndex = muxer.addTrack(audioFormat)
            muxer.start()

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            outputFile.exists() && outputFile.length() > 1024L
        } catch (t: Throwable) {
            Log.w(TAG, "Audio-only remux skipped (${t.message})")
            runCatching { outputFile.delete() }
            false
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun guessExtFromUrl(url: String): String {
        val lower = url.substringBefore('?').lowercase(Locale.US)
        return when {
            lower.endsWith(".m4a") -> "m4a"
            lower.endsWith(".mp3") -> "mp3"
            lower.endsWith(".aac") -> "aac"
            lower.endsWith(".webm") -> "webm"
            lower.endsWith(".ogg") -> "ogg"
            lower.endsWith(".wav") -> "wav"
            else -> "mp4"
        }
    }

    private fun cleanupFiles(files: List<File>) {
        files.forEach { f -> runCatching { if (f.exists()) f.delete() } }
    }
}
