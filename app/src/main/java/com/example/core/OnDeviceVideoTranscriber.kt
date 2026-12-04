package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Hardware-derived safe on-device limits for Video-to-Script extraction so users
 * know upfront how many videos and what clip duration their phone handles smoothly.
 */
data class DeviceVideoCapacity(
    val tierLabel: String,
    val totalRamGb: Int,
    val cpuCores: Int,
    val freeStorageMb: Long,
    val maxDurationMinutes: Int,
    val maxDurationSeconds: Int,
    val maxFileSizeMb: Int,
    val safeBatchVideos: Int,
    val recommendedRangeLabel: String,
    val supportsDirectOnDeviceSpeech: Boolean
)

/**
 * 100% On-Device Video-to-Script extractor — zero external servers, zero cloud APIs.
 *
 * Pipeline:
 * 1. Streaming pre-flight metadata & capacity check (never loads raw video bytes into RAM).
 * 2. Instant embedded subtitle / closed-caption track extraction via [MediaExtractor] (API 24+).
 * 3. Streaming audio decode ([MediaExtractor] + [MediaCodec]) -> 16 kHz Mono 16-bit PCM chunks
 *    piped locally into Android's On-Device [SpeechRecognizer] via [RecognizerIntent.EXTRA_AUDIO_SOURCE]
 *    (Android 13+ / API 33+, offline-only).
 */
object OnDeviceVideoTranscriber {

    private const val TAG = "OnDeviceVideoSTT"
    private const val TARGET_SAMPLE_RATE = 16_000
    private const val CHUNK_SECONDS = 22
    private const val CHUNK_PCM_BYTES = TARGET_SAMPLE_RATE * 2 * CHUNK_SECONDS // 16kHz * 16-bit mono * 22s (~704 KB)
    private const val MAX_OUTPUT_CHARS = 5000

    fun assessDeviceCapacity(context: Context): DeviceVideoCapacity {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamBytes = memInfo.totalMem.coerceAtLeast(2L * 1024 * 1024 * 1024)
        val totalRamGb = (totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).roundToInt().coerceAtLeast(2)
        val isLowRam = am?.isLowRamDevice == true
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val freeStorageMb = runCatching {
            val stat = StatFs(context.cacheDir.path)
            stat.availableBytes / (1024L * 1024L)
        }.getOrDefault(1024L)

        val supportsDirectSpeech = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

        val (tierLabel, baseMinutes, baseSizeMb, baseBatch, recommended) = when {
            !isLowRam && totalRamGb >= 8 && cpuCores >= 8 ->
                TierSpec("High Capacity", 15, 250, 5, "1–10 min")
            !isLowRam && totalRamGb >= 4 && cpuCores >= 6 ->
                TierSpec("Balanced Capacity", 8, 120, 3, "30s–5 min")
            else ->
                TierSpec("Lite Capacity", 3, 50, 2, "15s–2 min")
        }

        // Tighten file size safely if local free storage is low (< 300 MB)
        val safeFileMb = if (freeStorageMb < 300L) min(baseSizeMb, 40) else baseSizeMb
        val safeMinutes = if (freeStorageMb < 300L) min(baseMinutes, 3) else baseMinutes

        return DeviceVideoCapacity(
            tierLabel = tierLabel,
            totalRamGb = totalRamGb,
            cpuCores = cpuCores,
            freeStorageMb = freeStorageMb,
            maxDurationMinutes = safeMinutes,
            maxDurationSeconds = safeMinutes * 60,
            maxFileSizeMb = safeFileMb,
            safeBatchVideos = baseBatch,
            recommendedRangeLabel = recommended,
            supportsDirectOnDeviceSpeech = supportsDirectSpeech
        )
    }

    private data class TierSpec(
        val label: String,
        val maxMinutes: Int,
        val maxMb: Int,
        val maxBatch: Int,
        val recommended: String
    )

    suspend fun extractScriptOnDevice(
        context: Context,
        videoUri: Uri,
        inputLanguage: String = "Auto-Detect",
        onProgress: (Float) -> Unit,
        onStage: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val capacity = assessDeviceCapacity(context)
            onStage("Checking video size & phone capacity...")
            onProgress(0.08f)

            val fileSizeBytes = queryFileSizeBytes(context, videoUri)
            val maxBytes = capacity.maxFileSizeMb.toLong() * 1024L * 1024L
            if (fileSizeBytes > maxBytes) {
                val actualMb = (fileSizeBytes / (1024.0 * 1024.0)).roundToInt()
                return@withContext Result.failure(
                    IllegalStateException(
                        "This video is ~${actualMb} MB, which exceeds your phone's safe on-device limit of ${capacity.maxFileSizeMb} MB (${capacity.tierLabel}). Please choose a smaller/shorter clip so the app stays smooth."
                    )
                )
            }

            val durationMs = queryDurationMillis(context, videoUri)
            val durationSec = (durationMs / 1000L).toInt()
            if (durationSec > capacity.maxDurationSeconds) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "This video is ${formatDuration(durationSec)}, which exceeds your phone's safe on-device limit of ${capacity.maxDurationMinutes} min (${capacity.tierLabel}). Trim or pick a shorter video for smooth on-device processing."
                    )
                )
            }

            // Stage 1: Instant embedded subtitle / caption track extraction (works on all Android versions)
            onStage("Scanning video for embedded captions...")
            onProgress(0.18f)
            val embeddedCaptions = extractEmbeddedSubtitles(context, videoUri)
            if (embeddedCaptions.length >= 15) {
                onStage("Captions extracted locally!")
                onProgress(1.0f)
                return@withContext Result.success(embeddedCaptions.take(MAX_OUTPUT_CHARS))
            }

            // Stage 2: Android 13+ (API 33+) 100% On-Device SpeechRecognizer via PCM pipe
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "No embedded captions were found in this clip. Direct 100% on-device speech-to-text from video files requires Android 13+ (this device runs Android ${Build.VERSION.RELEASE}). Paste or write your script below."
                    )
                )
            }

            if (!capacity.supportsDirectOnDeviceSpeech) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "On-device offline speech recognition is not enabled on this phone yet. Enable it in Android Settings → System → Languages → On-device recognition (100% offline), or paste your script below."
                    )
                )
            }

            onStage("Decoding video audio track locally (16 kHz)...")
            onProgress(0.28f)

            val languageTag = mapInputLanguageToLocaleTag(inputLanguage)
            val expectedChunks = ceil(durationSec.coerceAtLeast(CHUNK_SECONDS).toDouble() / CHUNK_SECONDS.toDouble())
                .toInt()
                .coerceIn(1, 45)

            val transcriptParts = mutableListOf<String>()
            var chunkIndex = 0
            var lastSpeechError: Int? = null

            val decodeResult = decodeAudioTo16kMonoChunks(
                context = context,
                videoUri = videoUri,
                maxDurationSec = capacity.maxDurationSeconds,
                onChunkReady = { pcmChunk ->
                    chunkIndex += 1
                    val progressFraction = 0.30f + (0.65f * (chunkIndex.toFloat() / expectedChunks.toFloat())).coerceAtMost(0.65f)
                    onStage("Transcribing locally on-device (Part $chunkIndex/$expectedChunks)...")
                    onProgress(progressFraction)

                    val chunkRes = transcribePcmChunkOnDeviceApi33(
                        context = context,
                        pcmBytes = pcmChunk,
                        languageTag = languageTag
                    )
                    if (!chunkRes.text.isNullOrBlank()) {
                        transcriptParts.add(chunkRes.text.trim())
                    } else if (chunkRes.errorCode != null) {
                        lastSpeechError = chunkRes.errorCode
                    }
                }
            )

            if (decodeResult.isFailure) {
                return@withContext Result.failure(
                    decodeResult.exceptionOrNull()
                        ?: IllegalStateException("Could not decode audio track from this video on-device.")
                )
            }

            onProgress(0.98f)
            val combined = stitchTranscriptChunks(transcriptParts)
            if (combined.isBlank()) {
                val hint = when (lastSpeechError) {
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "Offline speech language pack ($languageTag) isn't downloaded on this phone. Download it in Android Settings → System → Languages → On-device recognition, or switch Input Language."
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        "No clear spoken dialogue was recognized on-device in this clip (background music or low voice). Try a clearer clip or paste your talking points below."
                    else ->
                        "Could not detect clear speech on-device in this video. Check that offline speech pack is installed in Android Settings or type/paste your script below."
                }
                return@withContext Result.failure(IllegalStateException(hint))
            }

            onStage("On-device script ready!")
            onProgress(1.0f)
            Result.success(combined.take(MAX_OUTPUT_CHARS))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "On-device video transcription failed", e)
            Result.failure(
                IllegalStateException(
                    "On-device extraction stopped (${e.localizedMessage ?: "unsupported format"}). Try a standard MP4 clip within your phone's limit or paste your script below."
                )
            )
        }
    }

    private fun queryFileSizeBytes(context: Context, uri: Uri): Long {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val size = cursor.getLong(idx)
                        if (size > 0L) return size
                    }
                }
            }
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L).coerceAtLeast(0L)
    }

    private fun queryDurationMillis(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractEmbeddedSubtitles(context: Context, uri: Uri): String {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var subtitleTrack = -1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty().lowercase(Locale.US)
                if (
                    mime.startsWith("text/") ||
                    mime.contains("subrip") ||
                    mime.contains("ttml") ||
                    mime.contains("cea-608") ||
                    mime.contains("cea-708") ||
                    mime.contains("tx3g") ||
                    mime.contains("vtt")
                ) {
                    subtitleTrack = i
                    break
                }
            }
            if (subtitleTrack < 0) return ""

            extractor.selectTrack(subtitleTrack)
            val buffer = ByteBuffer.allocate(64 * 1024)
            val lines = LinkedHashSet<String>()
            var samples = 0
            while (samples < 1500) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size <= 0) break
                val bytes = ByteArray(size)
                buffer.get(bytes)
                val cleaned = cleanSubtitleSample(bytes)
                if (cleaned.isNotBlank()) {
                    lines.add(cleaned)
                }
                samples++
                if (!extractor.advance()) break
            }
            lines.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun cleanSubtitleSample(raw: ByteArray): String {
        // Handle MP4 3GPP timed-text (tx3g) 2-byte big-endian text length header if present
        val textBytes = if (raw.size > 2) {
            val len = ((raw[0].toInt() and 0xFF) shl 8) or (raw[1].toInt() and 0xFF)
            if (len in 1..(raw.size - 2)) raw.copyOfRange(2, 2 + len) else raw
        } else {
            raw
        }
        val decoded = String(textBytes, Charsets.UTF_8)
        return decoded
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\{\\\\[^}]+\\}"), " ")
            .replace(Regex("\\d{2}:\\d{2}:\\d{2}[.,]\\d{3}\\s*-->\\s*\\d{2}:\\d{2}:\\d{2}[.,]\\d{3}"), " ")
            .replace(Regex("[\\u0000-\\u001F]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private suspend fun decodeAudioTo16kMonoChunks(
        context: Context,
        videoUri: Uri,
        maxDurationSec: Int,
        onChunkReady: suspend (ByteArray) -> Unit
    ): Result<Unit> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, videoUri, null)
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
            if (audioTrackIndex < 0 || audioFormat == null) {
                return Result.failure(IllegalStateException("This video has no audio track to transcribe."))
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)
                ?: return Result.failure(IllegalStateException("Unsupported audio format in video."))
            var inputSampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var inputChannels = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val maxPtsUs = maxDurationSec.toLong() * 1_000_000L
            val chunkBuffer = ByteArrayOutputStream(CHUNK_PCM_BYTES)
            var sawInputEos = false
            var sawOutputEos = false

            while (!sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || (sampleTimeUs > maxPtsUs && maxPtsUs > 0L)) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            inputSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            inputChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val rawPcm = ByteArray(bufferInfo.size)
                            outBuf.get(rawPcm)
                            val resampled = convertTo16kMonoPcm16(rawPcm, inputSampleRate, inputChannels)
                            chunkBuffer.write(resampled)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                        if (chunkBuffer.size() >= CHUNK_PCM_BYTES) {
                            val bytes = chunkBuffer.toByteArray()
                            chunkBuffer.reset()
                            if (hasAudibleSpeechEnergy(bytes)) {
                                onChunkReady(bytes)
                            }
                        }
                    }
                }
            }

            if (chunkBuffer.size() >= TARGET_SAMPLE_RATE) { // at least ~0.5s of audio
                val remaining = chunkBuffer.toByteArray()
                chunkBuffer.reset()
                if (hasAudibleSpeechEnergy(remaining)) {
                    onChunkReady(remaining)
                }
            }

            return Result.success(Unit)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun convertTo16kMonoPcm16(
        rawPcm: ByteArray,
        sampleRate: Int,
        channels: Int
    ): ByteArray {
        val totalShorts = rawPcm.size / 2
        val frameCount = totalShorts / channels.coerceAtLeast(1)
        if (frameCount <= 0) return ByteArray(0)

        val shortBuf = ByteBuffer.wrap(rawPcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val mono = ShortArray(frameCount)
        if (channels == 1) {
            shortBuf.get(mono, 0, frameCount)
        } else {
            for (f in 0 until frameCount) {
                var sum = 0
                val base = f * channels
                for (c in 0 until channels) {
                    sum += shortBuf.get(base + c).toInt()
                }
                mono[f] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        val finalMono = if (sampleRate == TARGET_SAMPLE_RATE || sampleRate <= 0) {
            mono
        } else {
            val ratio = sampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
            val outLen = (frameCount / ratio).toInt().coerceAtLeast(1)
            val resampled = ShortArray(outLen)
            for (i in 0 until outLen) {
                val srcPos = i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, frameCount - 1)
                val idx1 = (idx0 + 1).coerceAtMost(frameCount - 1)
                val frac = srcPos - idx0
                val interpolated = mono[idx0] * (1.0 - frac) + mono[idx1] * frac
                resampled[i] = interpolated.roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
            resampled
        }

        val outBytes = ByteArray(finalMono.size * 2)
        ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(finalMono)
        return outBytes
    }

    private fun hasAudibleSpeechEnergy(pcmBytes: ByteArray): Boolean {
        if (pcmBytes.size < 64) return false
        val shortBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val step = 16
        var sumSq = 0.0
        var count = 0
        var i = 0
        while (i < shortBuf.limit()) {
            val s = shortBuf.get(i).toDouble()
            sumSq += s * s
            count++
            i += step
        }
        val rms = kotlin.math.sqrt(sumSq / count.coerceAtLeast(1))
        return rms > 120.0
    }

    private data class ChunkSpeechResult(
        val text: String? = null,
        val errorCode: Int? = null
    )

    private suspend fun transcribePcmChunkOnDeviceApi33(
        context: Context,
        pcmBytes: ByteArray,
        languageTag: String
    ): ChunkSpeechResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return ChunkSpeechResult(errorCode = SpeechRecognizer.ERROR_CLIENT)
        }
        val pipe = runCatching { ParcelFileDescriptor.createPipe() }.getOrNull()
            ?: return ChunkSpeechResult(errorCode = SpeechRecognizer.ERROR_AUDIO)
        val readEnd = pipe[0]
        val writeEnd = pipe[1]

        return withContext(Dispatchers.Main) {
            val writerJob = launch(Dispatchers.IO) {
                runCatching {
                    ParcelFileDescriptor.AutoCloseOutputStream(writeEnd).use { out ->
                        var offset = 0
                        val blockSize = 4096
                        while (offset < pcmBytes.size) {
                            val len = min(blockSize, pcmBytes.size - offset)
                            out.write(pcmBytes, offset, len)
                            offset += len
                        }
                        out.flush()
                    }
                }
            }

            var recognizer: SpeechRecognizer? = null
            try {
                recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readEnd)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, TARGET_SAMPLE_RATE)
                }

                val result = withTimeoutOrNull(35_000L) {
                    suspendCancellableCoroutine<ChunkSpeechResult> { cont ->
                        var bestPartial = ""
                        recognizer.setRecognitionListener(object : RecognitionListener {
                            override fun onReadyForSpeech(params: Bundle?) = Unit
                            override fun onBeginningOfSpeech() = Unit
                            override fun onRmsChanged(rmsdB: Float) = Unit
                            override fun onBufferReceived(buffer: ByteArray?) = Unit
                            override fun onEndOfSpeech() = Unit
                            override fun onEvent(eventType: Int, params: Bundle?) = Unit

                            override fun onPartialResults(partialResults: Bundle?) {
                                val partial = partialResults
                                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                    ?.firstOrNull()
                                    ?.trim()
                                    .orEmpty()
                                if (partial.length > bestPartial.length) {
                                    bestPartial = partial
                                }
                            }

                            override fun onResults(results: Bundle?) {
                                val finalText = results
                                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                    ?.firstOrNull()
                                    ?.trim()
                                    .orEmpty()
                                    .ifBlank { bestPartial }
                                if (cont.isActive) {
                                    cont.resume(ChunkSpeechResult(text = finalText))
                                }
                            }

                            override fun onError(error: Int) {
                                if (cont.isActive) {
                                    if (bestPartial.isNotBlank()) {
                                        cont.resume(ChunkSpeechResult(text = bestPartial))
                                    } else {
                                        cont.resume(ChunkSpeechResult(errorCode = error))
                                    }
                                }
                            }
                        })
                        recognizer.startListening(intent)
                        cont.invokeOnCancellation {
                            runCatching { recognizer.cancel() }
                        }
                    }
                } ?: ChunkSpeechResult(errorCode = SpeechRecognizer.ERROR_SPEECH_TIMEOUT)

                result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "On-device SpeechRecognizer chunk failed", e)
                ChunkSpeechResult(errorCode = SpeechRecognizer.ERROR_CLIENT)
            } finally {
                writerJob.cancel()
                runCatching { recognizer?.destroy() }
                runCatching { readEnd.close() }
                runCatching { writeEnd.close() }
            }
        }
    }

    private fun stitchTranscriptChunks(parts: List<String>): String {
        val cleaned = parts.map { it.trim() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return ""
        return cleaned.joinToString(". ") { part ->
            val trimmed = part.trimEnd('.', ',', ';', ' ')
            trimmed.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString() }
        }.replace(Regex("\\s+"), " ").trim()
    }

    private fun mapInputLanguageToLocaleTag(inputLanguage: String): String {
        return when (inputLanguage.trim().lowercase(Locale.US)) {
            "hindi" -> "hi-IN"
            "hinglish" -> "en-IN"
            "english" -> "en-US"
            "bengali" -> "bn-IN"
            "tamil" -> "ta-IN"
            "telugu" -> "te-IN"
            "marathi" -> "mr-IN"
            "urdu" -> "ur-PK"
            "spanish" -> "es-ES"
            "arabic" -> "ar-SA"
            "french" -> "fr-FR"
            "german" -> "de-DE"
            "portuguese" -> "pt-BR"
            "indonesian" -> "id-ID"
            "japanese" -> "ja-JP"
            "korean" -> "ko-KR"
            "turkish" -> "tr-TR"
            "russian" -> "ru-RU"
            "italian" -> "it-IT"
            "vietnamese" -> "vi-VN"
            else -> Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
        }
    }

    private fun formatDuration(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}
