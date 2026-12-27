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
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

class SpeechPermissionRequiredException(
    message: String = "Microphone / speech recognition permission is needed by your device to transcribe this file."
) : IllegalStateException(message)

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
 * Streaming On-Device Audio & Video-to-Script extractor — supports files up to 1 GB (1024 MB)
 * with zero paid APIs, zero external API keys, and zero fabricated/placeholder transcripts.
 *
 * Pipeline:
 * 1. Streaming metadata & 1 GB file-size validation (never loads raw file bytes into RAM).
 * 2. Instant embedded subtitle / closed-caption / lyric extraction via [MediaExtractor] with real timestamps.
 * 3. Streaming audio decode ([MediaExtractor] + [MediaCodec], 8/16/24/32/Float PCM -> 16 kHz Mono PCM16)
 *    split at natural pauses into bounded chunks, paired with acoustic music/singing/speaker-turn cues.
 * 4. Chronological `[MM:SS]` / `[HH:MM:SS]` formatting with `[Music]` / `[Song]` and neutral
 *    `[Speaker 1]` / `[Speaker 2]` turn labels (never inventing real names).
 */
object OnDeviceVideoTranscriber {

    private const val TAG = "OnDeviceMediaSTT"
    const val MAX_SCRIPT_CHARS = 120_000
    const val MAX_MEDIA_FILE_SIZE_MB = 1024
    const val MAX_MEDIA_FILE_SIZE_BYTES = 1024L * 1024L * 1024L // 1 GB

    private const val TARGET_SAMPLE_RATE = MediaAcousticTranscriptFormatter.TARGET_SAMPLE_RATE
    private const val FRAME_BYTES_200MS = TARGET_SAMPLE_RATE * 2 / 5 // 200ms @ 16kHz Mono 16-bit = 6400 bytes
    private const val MIN_PAUSE_SPLIT_SECONDS = 2.4
    private const val MAX_SEGMENT_SECONDS = 10.0
    private const val PAUSE_SILENCE_RMS = 145.0
    private const val MIN_AUDIBLE_SEGMENT_RMS = 95.0
    private const val MUSIC_ENERGY_RMS = 250.0

    fun assessDeviceCapacity(context: Context): DeviceVideoCapacity {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamBytes = memInfo.totalMem.coerceAtLeast(2L * 1024 * 1024 * 1024)
        val totalRamGb = (totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).roundToInt().coerceAtLeast(2)
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val freeStorageMb = runCatching {
            val stat = StatFs(context.cacheDir.path)
            stat.availableBytes / (1024L * 1024L)
        }.getOrDefault(2048L)

        val supportsDirectSpeech = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && (
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false) ||
                runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
            )

        return DeviceVideoCapacity(
            tierLabel = "Streaming 1 GB Ready",
            totalRamGb = totalRamGb,
            cpuCores = cpuCores,
            freeStorageMb = freeStorageMb,
            maxDurationMinutes = 180,
            maxDurationSeconds = 180 * 60,
            maxFileSizeMb = MAX_MEDIA_FILE_SIZE_MB,
            safeBatchVideos = 10,
            recommendedRangeLabel = "Up to 1 GB",
            supportsDirectOnDeviceSpeech = supportsDirectSpeech
        )
    }

    suspend fun extractScriptOnDevice(
        context: Context,
        videoUri: Uri,
        inputLanguage: String = "Auto-Detect",
        onProgress: (Float) -> Unit,
        onStage: (String) -> Unit
    ): Result<String> {
        val meta = withContext(Dispatchers.IO) { inspectVideoFile(context, videoUri) }
        if (!meta.isValid) {
            return Result.failure(IllegalStateException(meta.validationMessage))
        }
        return extractMediaTranscriptInternal(
            context = context,
            mediaUri = videoUri,
            metadata = meta,
            isAudioSource = false,
            inputLanguage = inputLanguage,
            onProgress = onProgress,
            onStage = onStage
        ).map { it.transcript }
    }

    suspend fun extractScriptFromAudioOnDevice(
        context: Context,
        audioUri: Uri,
        metadata: AudioFileMetadata,
        inputLanguage: String = "Auto-Detect",
        @Suppress("UNUSED_PARAMETER") existingScriptText: String = "",
        onProgress: (Float) -> Unit,
        onStage: (String) -> Unit
    ): AudioExtractionOutcome {
        if (!metadata.isValid) {
            return AudioExtractionOutcome(
                transcript = "",
                usedFallbackEditor = false,
                statusNote = metadata.validationMessage,
                isSuccess = false
            )
        }
        val res = extractMediaTranscriptInternal(
            context = context,
            mediaUri = audioUri,
            metadata = metadata,
            isAudioSource = true,
            inputLanguage = inputLanguage,
            onProgress = onProgress,
            onStage = onStage
        )
        return res.fold(
            onSuccess = { it },
            onFailure = { err ->
                AudioExtractionOutcome(
                    transcript = "",
                    usedFallbackEditor = false,
                    statusNote = err.localizedMessage
                        ?: "Could not extract speech or captions from ${metadata.fileName}.",
                    isSuccess = false,
                    needsSpeechPermission = err is SpeechPermissionRequiredException
                )
            }
        )
    }

    private suspend fun extractMediaTranscriptInternal(
        context: Context,
        mediaUri: Uri,
        metadata: AudioFileMetadata,
        isAudioSource: Boolean,
        inputLanguage: String,
        onProgress: (Float) -> Unit,
        onStage: (String) -> Unit
    ): Result<AudioExtractionOutcome> = withContext(Dispatchers.IO) {
        try {
            val mediaKind = if (isAudioSource) "audio" else "video"
            onStage("Step 1/4: Checking ${metadata.fileName} (${metadata.sizeLabel}) & embedded captions...")
            onProgress(0.08f)

            if (metadata.sizeBytes > MAX_MEDIA_FILE_SIZE_BYTES) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "File size (${metadata.sizeLabel}) exceeds the 1 GB (1024 MB) limit. Please pick a file under 1 GB."
                    )
                )
            }

            // Open MediaExtractor ONCE and reuse for both subtitle inspection & audio decode
            var sharedExtractor: MediaExtractor? = null
            var sharedPfd: ParcelFileDescriptor? = null
            try {
                val pair = openExtractorWithUri(context, mediaUri)
                sharedExtractor = pair.first
                sharedPfd = pair.second
            } catch (e: Exception) {
                return@withContext Result.failure(
                    IllegalStateException("Could not open ${metadata.fileName}: ${e.localizedMessage ?: "unsupported file"}")
                )
            }

            try {
                // Stage 1: Embedded captions / lyrics / timed-text track (all Android versions)
                val embeddedCaptions = runCatching {
                    MediaAcousticTranscriptFormatter.parseEmbeddedSubtitleStream(
                        sharedExtractor,
                        metadata.durationSeconds
                    )
                }.getOrDefault("")
                if (embeddedCaptions.length >= 12) {
                    onStage("Step 4/4: Embedded captions extracted cleanly!")
                    onProgress(1.0f)
                    val wc = embeddedCaptions.split(Regex("\\s+")).count { it.isNotBlank() }
                    val lines = embeddedCaptions.lines().count { it.isNotBlank() }
                    return@withContext Result.success(
                        AudioExtractionOutcome(
                            transcript = embeddedCaptions.take(MAX_SCRIPT_CHARS),
                            usedFallbackEditor = false,
                            statusNote = "Extracted $wc words ($lines timestamped lines) from embedded captions in ${metadata.fileName}.",
                            isSuccess = true
                        )
                    )
                }

                // Stage 2: Check speech recognition pipeline support (API 33+ EXTRA_AUDIO_SOURCE)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "No embedded captions found in ${metadata.fileName}. Direct $mediaKind-file speech transcription requires Android 13+ (this device runs Android ${Build.VERSION.RELEASE}). Use Mic dictation or Write Script below."
                        )
                    )
                }

                val hasOnDeviceStt = runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
                val hasSystemStt = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
                if (!hasOnDeviceStt && !hasSystemStt) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Speech recognition service is unavailable on this device. Install Google Speech Services or use Write Script / Mic below."
                        )
                    )
                }

                onStage("Step 2/4: Fast-decoding audio stream (${metadata.sizeLabel})...")
                onProgress(0.14f)

                var activeLocaleTag = mapInputLanguageToLocaleTag(inputLanguage)
                val isAutoDetect = inputLanguage.trim().equals("Auto-Detect", ignoreCase = true)
                var didLocaleFallbackProbe = false
                var skipOnDeviceForRun = !hasOnDeviceStt
                var skipSystemForRun = !hasSystemStt

                val estDurationSec = metadata.durationSeconds.coerceAtLeast(10)
                val estSegments = ceil(estDurationSec.toDouble() / 8.0).toInt().coerceAtLeast(1)

                val extractedCues = mutableListOf<ExtractedMediaCue>()
                var segmentIndex = 0
                var audibleSegmentsCount = 0
                var spokenRecognizedCount = 0
                var noMatchCount = 0
                var fatalSpeechError: Int? = null
                var sawPermissionError = false
                var lastDecodeProgressEmit = 0f

                val decodeRes = decodeAudioSegmentsStreaming(
                    extractor = sharedExtractor,
                    totalDurationSec = metadata.durationSeconds,
                    onDecodeProgress = { frac ->
                        if (segmentIndex == 0 && frac - lastDecodeProgressEmit >= 0.08f) {
                            lastDecodeProgressEmit = frac
                            onProgress(0.14f + 0.12f * frac.coerceIn(0f, 1f))
                        }
                    },
                    onSegmentReady = { seg ->
                        segmentIndex += 1
                        audibleSegmentsCount += 1

                        val timeRatio = if (metadata.durationSeconds > 0) {
                            (seg.endSec / metadata.durationSeconds.toDouble()).toFloat().coerceIn(0f, 1f)
                        } else {
                            (segmentIndex.toFloat() / estSegments.toFloat()).coerceIn(0f, 1f)
                        }
                        val progressFraction = 0.24f + 0.68f * timeRatio
                        val tsLabel = MediaAcousticTranscriptFormatter.formatMediaTimestamp(
                            seg.startSec,
                            metadata.durationSeconds >= 3600
                        )
                        onStage("Step 3/4: Transcribing $tsLabel (Part $segmentIndex)...")
                        onProgress(progressFraction)

                        var speechRes = transcribeAudioPcmChunkApi33(
                            context = context,
                            pcmBytes = seg.pcm16MonoBytes,
                            languageTag = activeLocaleTag,
                            allowOnDevice = !skipOnDeviceForRun,
                            allowSystem = !skipSystemForRun,
                            onPermanentOnDeviceError = { skipOnDeviceForRun = true },
                            onPermanentSystemError = { skipSystemForRun = true }
                        )

                        // Smart Auto-Detect fallback probe on the first failing speech segment only
                        if (
                            isAutoDetect &&
                            !didLocaleFallbackProbe &&
                            spokenRecognizedCount == 0 &&
                            speechRes.text.isNullOrBlank() &&
                            speechRes.errorCode != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS &&
                            (!skipOnDeviceForRun || !skipSystemForRun)
                        ) {
                            didLocaleFallbackProbe = true
                            val altCandidates = listOf("en-IN", "hi-IN", "en-US")
                                .filter { !it.equals(activeLocaleTag, ignoreCase = true) }
                            for (candidate in altCandidates) {
                                val altRes = transcribeAudioPcmChunkApi33(
                                    context = context,
                                    pcmBytes = seg.pcm16MonoBytes,
                                    languageTag = candidate,
                                    allowOnDevice = !skipOnDeviceForRun,
                                    allowSystem = !skipSystemForRun,
                                    onPermanentOnDeviceError = { skipOnDeviceForRun = true },
                                    onPermanentSystemError = { skipSystemForRun = true }
                                )
                                if (!altRes.text.isNullOrBlank()) {
                                    activeLocaleTag = candidate
                                    speechRes = altRes
                                    break
                                }
                                if (skipOnDeviceForRun && skipSystemForRun) break
                            }
                        }

                        val recognized = speechRes.text?.trim().orEmpty()
                        val isMusicalAcoustics = seg.rms >= MUSIC_ENERGY_RMS && seg.sustainedHarmonicScore >= 0.44

                        if (recognized.isNotBlank()) {
                            spokenRecognizedCount += 1
                            extractedCues.add(
                                ExtractedMediaCue(
                                    startSec = seg.startSec,
                                    text = recognized,
                                    isMusicOnly = false,
                                    isSinging = isMusicalAcoustics && recognized.split(Regex("\\s+")).size >= 2,
                                    pitchProxyHz = seg.pitchProxyHz,
                                    zeroCrossingRate = seg.zeroCrossingRate
                                )
                            )
                        } else {
                            when (val err = speechRes.errorCode) {
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                    sawPermissionError = true
                                    fatalSpeechError = err
                                }
                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                    noMatchCount += 1
                                    if (isMusicalAcoustics) {
                                        extractedCues.add(
                                            ExtractedMediaCue(
                                                startSec = seg.startSec,
                                                text = "[Music]",
                                                isMusicOnly = true
                                            )
                                        )
                                    }
                                }
                                null -> {
                                    noMatchCount += 1
                                    if (isMusicalAcoustics) {
                                        extractedCues.add(
                                            ExtractedMediaCue(
                                                startSec = seg.startSec,
                                                text = "[Music]",
                                                isMusicOnly = true
                                            )
                                        )
                                    }
                                }
                                else -> {
                                    fatalSpeechError = err
                                }
                            }
                        }
                    }
                )

                if (decodeRes.isFailure) {
                    return@withContext Result.failure(
                        decodeRes.exceptionOrNull()
                            ?: IllegalStateException("Could not decode audio stream from ${metadata.fileName}. The file may be corrupted or in an unsupported codec.")
                    )
                }

                if (audibleSegmentsCount == 0) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "No audible sound track was found in ${metadata.fileName} (silent or corrupted audio). Try another file, or use Mic / Write Script."
                        )
                    )
                }

                if (sawPermissionError && spokenRecognizedCount == 0) {
                    return@withContext Result.failure(
                        SpeechPermissionRequiredException(
                            "Your device requires Microphone/Speech permission to run file speech transcription. Tap 'Allow Permission & Retry' or use Mic / Write Script."
                        )
                    )
                }

                onStage("Step 4/4: Formatting chronological [MM:SS] script & cues...")
                onProgress(0.96f)

                val musicOnlyCues = extractedCues.count { it.isMusicOnly }
                val formattedTranscript = MediaAcousticTranscriptFormatter.formatChronologicalMediaTranscript(
                    cues = extractedCues,
                    totalDurationSec = metadata.durationSeconds
                )

                if (formattedTranscript.isBlank()) {
                    val hint = when (fatalSpeechError) {
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Speech language pack ($activeLocaleTag) is unavailable on this device. Switch Input Language or download the offline language pack in Android Settings, then Retry."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech service network error while transcribing ${metadata.fileName}. Check connection or offline speech pack and tap Retry."
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No clear speech or music cues were detected in ${metadata.fileName}. Try another file or use Mic / Write Script."
                        else ->
                            "Could not recognize clear spoken audio from ${metadata.fileName}. Tap Retry, switch Input Language, or use Mic / Write Script."
                    }
                    return@withContext Result.failure(IllegalStateException(hint))
                }

                onProgress(1.0f)
                val wordCount = formattedTranscript.split(Regex("\\s+")).count { it.isNotBlank() }
                val lineCount = formattedTranscript.lines().count { it.isNotBlank() }
                val statusSummary = if (spokenRecognizedCount == 0 && musicOnlyCues > 0) {
                    "Detected $musicOnlyCues instrumental/music cues in ${metadata.fileName} (no clear spoken lyrics detected). Edit, add notes, or tap Mic."
                } else {
                    "Extracted $wordCount words across $lineCount timestamped lines from ${metadata.fileName} (${metadata.sizeLabel})."
                }

                Result.success(
                    AudioExtractionOutcome(
                        transcript = formattedTranscript,
                        usedFallbackEditor = false,
                        statusNote = statusSummary,
                        isSuccess = true
                    )
                )
            } finally {
                runCatching { sharedExtractor.release() }
                runCatching { sharedPfd?.close() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Streaming media transcription failed", e)
            Result.failure(
                IllegalStateException(
                    "Extraction failed (${e.localizedMessage ?: "unsupported or corrupted file"}). Check the file or tap Retry / Mic / Write Script."
                )
            )
        }
    }

    private fun openExtractorWithUri(context: Context, uri: Uri): Pair<MediaExtractor, ParcelFileDescriptor?> {
        val extractor = MediaExtractor()
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
        if (pfd != null) {
            val fdSet = runCatching { extractor.setDataSource(pfd.fileDescriptor) }.isSuccess
            if (fdSet) return extractor to pfd
            runCatching { pfd.close() }
        }
        extractor.setDataSource(context, uri, null)
        return extractor to null
    }

    private fun extractEmbeddedSubtitlesWithTimestamps(
        context: Context,
        uri: Uri,
        totalDurationSec: Int
    ): String {
        var extractor: MediaExtractor? = null
        var pfd: ParcelFileDescriptor? = null
        return try {
            val pair = openExtractorWithUri(context, uri)
            extractor = pair.first
            pfd = pair.second
            MediaAcousticTranscriptFormatter.parseEmbeddedSubtitleStream(extractor, totalDurationSec)
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { extractor?.release() }
            runCatching { pfd?.close() }
        }
    }

    /**
     * Streams decoded PCM frame-by-frame using the already-open [MediaExtractor].
     * Splits segments naturally at pauses (or 10s ceiling) for fast live progress and low RAM usage.
     */
    private suspend fun decodeAudioSegmentsStreaming(
        extractor: MediaExtractor,
        totalDurationSec: Int,
        onDecodeProgress: (Float) -> Unit,
        onSegmentReady: suspend (DecodedAudioSegment) -> Unit
    ): Result<Unit> {
        var codec: MediaCodec? = null
        try {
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
                return Result.failure(IllegalStateException("This file has no audio track to transcribe."))
            }

            extractor.selectTrack(audioTrackIndex)
            extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)
                ?: return Result.failure(IllegalStateException("Unsupported audio codec in this file."))

            var inputSampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
            } else {
                44_100
            }
            var inputChannels = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                1
            }
            var pcmEncoding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                audioFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
            ) {
                audioFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val frameAccum = ByteArrayOutputStream(FRAME_BYTES_200MS * 2)
            val segmentBuffer = ByteArrayOutputStream(TARGET_SAMPLE_RATE * 2 * 11)

            var totalDecodedSamples = 0L
            var segmentStartSec = 0.0
            var consecutiveQuietFrames = 0
            var sawInputEos = false
            var sawOutputEos = false
            var idleSpinCount = 0

            suspend fun emitBufferedSegmentIfAudible() {
                if (segmentBuffer.size() < TARGET_SAMPLE_RATE) { // < 0.5s
                    segmentBuffer.reset()
                    return
                }
                val bytes = segmentBuffer.toByteArray()
                segmentBuffer.reset()
                val segDurSec = (bytes.size / 2).toDouble() / TARGET_SAMPLE_RATE.toDouble()
                val segEndSec = segmentStartSec + segDurSec
                val analyzed = MediaAcousticTranscriptFormatter.analyzePcmSegmentAcoustics(
                    pcmBytes = bytes,
                    startSec = segmentStartSec,
                    endSec = segEndSec
                )
                if (analyzed.rms >= MIN_AUDIBLE_SEGMENT_RMS) {
                    onSegmentReady(analyzed)
                }
            }

            while (!sawOutputEos && idleSpinCount < 4000) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(2_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                // Drain all ready output buffers in a tight loop for faster throughput
                var drainedAny = false
                while (!sawOutputEos) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, if (drainedAny) 0L else 2_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            drainedAny = true
                            idleSpinCount = 0
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                inputSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                inputChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                            ) {
                                pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                        }
                        outIdx >= 0 -> {
                            drainedAny = true
                            idleSpinCount = 0
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val rawPcm = ByteArray(bufferInfo.size)
                                outBuf.get(rawPcm)
                                val resampled = MediaAcousticTranscriptFormatter.convertPcmTo16kMono16Bit(
                                    rawPcm = rawPcm,
                                    sampleRate = inputSampleRate,
                                    channels = inputChannels,
                                    pcmEncoding = pcmEncoding
                                )
                                if (resampled.isNotEmpty()) {
                                    frameAccum.write(resampled)
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }

                            if (frameAccum.size() >= FRAME_BYTES_200MS) {
                                val allBytes = frameAccum.toByteArray()
                                val remainderOffset = (allBytes.size / FRAME_BYTES_200MS) * FRAME_BYTES_200MS
                                frameAccum.reset()
                                if (remainderOffset < allBytes.size) {
                                    frameAccum.write(allBytes, remainderOffset, allBytes.size - remainderOffset)
                                }
                                var pos = 0
                                while (pos + FRAME_BYTES_200MS <= remainderOffset) {
                                    val frame = allBytes.copyOfRange(pos, pos + FRAME_BYTES_200MS)
                                    val frameRms = MediaAcousticTranscriptFormatter.computeFrameRms(frame)
                                    val frameStartSec = totalDecodedSamples.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                                    totalDecodedSamples += (FRAME_BYTES_200MS / 2)

                                    if (totalDurationSec > 0) {
                                        onDecodeProgress((frameStartSec / totalDurationSec.toDouble()).toFloat())
                                    }

                                    if (segmentBuffer.size() == 0) {
                                        if (frameRms < PAUSE_SILENCE_RMS * 0.7) {
                                            pos += FRAME_BYTES_200MS
                                            continue
                                        }
                                        segmentStartSec = frameStartSec
                                        consecutiveQuietFrames = 0
                                    }

                                    segmentBuffer.write(frame)
                                    val currentSegDurSec = (segmentBuffer.size() / 2).toDouble() / TARGET_SAMPLE_RATE.toDouble()
                                    if (frameRms < PAUSE_SILENCE_RMS) {
                                        consecutiveQuietFrames += 1
                                    } else {
                                        consecutiveQuietFrames = 0
                                    }

                                    val hitNaturalPause = currentSegDurSec >= MIN_PAUSE_SPLIT_SECONDS && consecutiveQuietFrames >= 2
                                    val hitMaxCap = currentSegDurSec >= MAX_SEGMENT_SECONDS
                                    if (hitNaturalPause || hitMaxCap) {
                                        emitBufferedSegmentIfAudible()
                                        consecutiveQuietFrames = 0
                                    }
                                    pos += FRAME_BYTES_200MS
                                }
                            }
                        }
                        else -> {
                            if (!drainedAny) idleSpinCount += 1
                            break
                        }
                    }
                }
            }

            if (frameAccum.size() > 0) {
                if (segmentBuffer.size() == 0) {
                    segmentStartSec = totalDecodedSamples.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                }
                segmentBuffer.write(frameAccum.toByteArray())
                frameAccum.reset()
            }
            emitBufferedSegmentIfAudible()

            return Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
        }
    }

    private data class ChunkSpeechResult(
        val text: String? = null,
        val errorCode: Int? = null
    )

    private fun isPermanentSttFailure(errorCode: Int?): Boolean {
        return errorCode == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
            errorCode == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            errorCode == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
            errorCode == SpeechRecognizer.ERROR_CLIENT
    }

    private suspend fun transcribeAudioPcmChunkApi33(
        context: Context,
        pcmBytes: ByteArray,
        languageTag: String,
        allowOnDevice: Boolean,
        allowSystem: Boolean,
        onPermanentOnDeviceError: () -> Unit,
        onPermanentSystemError: () -> Unit
    ): ChunkSpeechResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return ChunkSpeechResult(errorCode = SpeechRecognizer.ERROR_CLIENT)
        }
        var onDeviceError: Int? = null
        if (allowOnDevice) {
            val primary = runSpeechRecognizerPipe(
                context = context,
                pcmBytes = pcmBytes,
                languageTag = languageTag,
                useOnDeviceApi = true
            )
            if (!primary.text.isNullOrBlank()) return primary
            onDeviceError = primary.errorCode
            if (isPermanentSttFailure(onDeviceError)) {
                onPermanentOnDeviceError()
            }
            if (onDeviceError == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                return primary
            }
        }
        if (allowSystem && runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            val sysRes = runSpeechRecognizerPipe(
                context = context,
                pcmBytes = pcmBytes,
                languageTag = languageTag,
                useOnDeviceApi = false
            )
            if (!sysRes.text.isNullOrBlank()) return sysRes
            if (isPermanentSttFailure(sysRes.errorCode)) {
                onPermanentSystemError()
            }
            return ChunkSpeechResult(
                text = null,
                errorCode = sysRes.errorCode ?: onDeviceError
            )
        }
        return ChunkSpeechResult(errorCode = onDeviceError ?: SpeechRecognizer.ERROR_CLIENT)
    }

    private suspend fun runSpeechRecognizerPipe(
        context: Context,
        pcmBytes: ByteArray,
        languageTag: String,
        useOnDeviceApi: Boolean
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
                recognizer = if (useOnDeviceApi) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    if (useOnDeviceApi) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 700L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readEnd)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, TARGET_SAMPLE_RATE)
                }

                withTimeoutOrNull(14_000L) {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "SpeechRecognizer pipe failed (onDevice=$useOnDeviceApi)", e)
                ChunkSpeechResult(errorCode = SpeechRecognizer.ERROR_CLIENT)
            } finally {
                writerJob.cancel()
                runCatching { recognizer?.destroy() }
                runCatching { readEnd.close() }
                runCatching { writeEnd.close() }
            }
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
        val pfdSize = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        }.getOrDefault(0L)
        if (pfdSize > 0L) return pfdSize
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L).coerceAtLeast(0L)
    }

    private fun formatMediaSizeLabel(sizeBytes: Long): String {
        return when {
            sizeBytes >= 1024L * 1024L * 1024L ->
                String.format(Locale.US, "%.2f GB", sizeBytes / (1024.0 * 1024.0 * 1024.0))
            sizeBytes >= 1024L * 1024L ->
                String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
            sizeBytes >= 1024L ->
                String.format(Locale.US, "%d KB", (sizeBytes / 1024L).coerceAtLeast(1L))
            sizeBytes > 0L -> "$sizeBytes B"
            else -> "Ready"
        }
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
        val hours = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return when {
            hours > 0 -> "${hours}h ${mins}m ${secs}s"
            mins > 0 -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }

    fun resolveSpeechLocaleTag(inputLanguage: String): String =
        mapInputLanguageToLocaleTag(inputLanguage)

    private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
        "mp3", "wav", "m4a", "aac", "ogg", "oga", "opus", "flac", "amr", "3gp", "webm", "mp4", "wma"
    )

    private val SUPPORTED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi", "ts", "mts"
    )

    fun inspectAudioFile(context: Context, audioUri: Uri): AudioFileMetadata {
        var displayName = "audio_recording.mp3"
        var sizeBytes = 0L

        runCatching {
            context.contentResolver.query(
                audioUri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).ifBlank { displayName }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (sizeBytes <= 0L) {
            sizeBytes = queryFileSizeBytes(context, audioUri)
        }

        val mimeType = runCatching {
            context.contentResolver.getType(audioUri).orEmpty()
        }.getOrDefault("")

        val extFromName = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val extFromMime = when {
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "mp3"
            mimeType.contains("wav", ignoreCase = true) -> "wav"
            mimeType.contains("m4a", ignoreCase = true) || mimeType.contains("mp4", ignoreCase = true) -> "m4a"
            mimeType.contains("aac", ignoreCase = true) -> "aac"
            mimeType.contains("ogg", ignoreCase = true) || mimeType.contains("opus", ignoreCase = true) -> "ogg"
            mimeType.contains("flac", ignoreCase = true) -> "flac"
            mimeType.contains("amr", ignoreCase = true) -> "amr"
            mimeType.contains("webm", ignoreCase = true) -> "webm"
            else -> ""
        }
        val resolvedExt = extFromName.ifBlank { extFromMime }.ifBlank { "audio" }

        var durationMs = 0L
        var embeddedTitle = ""
        var embeddedArtist = ""
        val retriever = MediaMetadataRetriever()
        try {
            val pfd = runCatching { context.contentResolver.openFileDescriptor(audioUri, "r") }.getOrNull()
            if (pfd != null) {
                pfd.use { retriever.setDataSource(it.fileDescriptor) }
            } else {
                retriever.setDataSource(context, audioUri)
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            embeddedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            embeddedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
        val durationLabel = if (durationSec > 0) formatDuration(durationSec) else "Audio file"
        val sizeLabel = formatMediaSizeLabel(sizeBytes)

        val isAudioMimeOrExt = mimeType.startsWith("audio/", ignoreCase = true) ||
            mimeType.startsWith("video/mp4", ignoreCase = true) ||
            mimeType.contains("ogg", ignoreCase = true) ||
            mimeType.equals("application/octet-stream", ignoreCase = true) ||
            resolvedExt in SUPPORTED_AUDIO_EXTENSIONS

        val (isValid, validationMsg) = when {
            !isAudioMimeOrExt ->
                false to "Unsupported audio format (.$resolvedExt). Please pick MP3, WAV, M4A, AAC, OGG, FLAC, or OPUS."
            sizeBytes > MAX_MEDIA_FILE_SIZE_BYTES ->
                false to "Audio file ($sizeLabel) exceeds the 1 GB (1024 MB) limit. Please choose a file under 1 GB."
            else ->
                true to "${resolvedExt.uppercase(Locale.US)} • $durationLabel • $sizeLabel"
        }

        return AudioFileMetadata(
            uriString = audioUri.toString(),
            fileName = displayName,
            mimeType = mimeType.ifBlank { "audio/$resolvedExt" },
            extension = resolvedExt.uppercase(Locale.US),
            sizeBytes = sizeBytes,
            sizeLabel = sizeLabel,
            durationMillis = durationMs,
            durationSeconds = durationSec,
            durationLabel = durationLabel,
            embeddedTitle = embeddedTitle,
            embeddedArtist = embeddedArtist,
            isValid = isValid,
            validationMessage = validationMsg
        )
    }

    fun inspectVideoFile(context: Context, videoUri: Uri): AudioFileMetadata {
        var displayName = "video_clip.mp4"
        var sizeBytes = 0L

        runCatching {
            context.contentResolver.query(
                videoUri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).ifBlank { displayName }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (sizeBytes <= 0L) {
            sizeBytes = queryFileSizeBytes(context, videoUri)
        }

        val mimeType = runCatching {
            context.contentResolver.getType(videoUri).orEmpty()
        }.getOrDefault("")

        val extFromName = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val extFromMime = when {
            mimeType.contains("mp4", ignoreCase = true) -> "mp4"
            mimeType.contains("quicktime", ignoreCase = true) -> "mov"
            mimeType.contains("matroska", ignoreCase = true) -> "mkv"
            mimeType.contains("webm", ignoreCase = true) -> "webm"
            mimeType.contains("3gpp", ignoreCase = true) -> "3gp"
            else -> ""
        }
        val resolvedExt = extFromName.ifBlank { extFromMime }.ifBlank { "mp4" }

        var durationMs = 0L
        var embeddedTitle = ""
        val retriever = MediaMetadataRetriever()
        try {
            val pfd = runCatching { context.contentResolver.openFileDescriptor(videoUri, "r") }.getOrNull()
            if (pfd != null) {
                pfd.use { retriever.setDataSource(it.fileDescriptor) }
            } else {
                retriever.setDataSource(context, videoUri)
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            embeddedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
        val durationLabel = if (durationSec > 0) formatDuration(durationSec) else "Video file"
        val sizeLabel = formatMediaSizeLabel(sizeBytes)

        val isVideoMimeOrExt = mimeType.startsWith("video/", ignoreCase = true) ||
            mimeType.isBlank() ||
            resolvedExt in SUPPORTED_VIDEO_EXTENSIONS

        val (isValid, validationMsg) = when {
            !isVideoMimeOrExt ->
                false to "Unsupported video format (.$resolvedExt). Please pick MP4, MOV, MKV, WEBM, or 3GP."
            sizeBytes > MAX_MEDIA_FILE_SIZE_BYTES ->
                false to "Video ($sizeLabel) exceeds the 1 GB (1024 MB) limit. Please choose a file under 1 GB."
            else ->
                true to "${resolvedExt.uppercase(Locale.US)} • $durationLabel • $sizeLabel"
        }

        return AudioFileMetadata(
            uriString = videoUri.toString(),
            fileName = displayName,
            mimeType = mimeType.ifBlank { "video/$resolvedExt" },
            extension = resolvedExt.uppercase(Locale.US),
            sizeBytes = sizeBytes,
            sizeLabel = sizeLabel,
            durationMillis = durationMs,
            durationSeconds = durationSec,
            durationLabel = durationLabel,
            embeddedTitle = embeddedTitle,
            embeddedArtist = "",
            isValid = isValid,
            validationMessage = validationMsg
        )
    }
}

data class AudioFileMetadata(
    val uriString: String,
    val fileName: String,
    val mimeType: String,
    val extension: String,
    val sizeBytes: Long,
    val sizeLabel: String,
    val durationMillis: Long,
    val durationSeconds: Int,
    val durationLabel: String,
    val embeddedTitle: String = "",
    val embeddedArtist: String = "",
    val isValid: Boolean,
    val validationMessage: String
)

data class AudioExtractionOutcome(
    val transcript: String,
    val usedFallbackEditor: Boolean,
    val statusNote: String,
    val isSuccess: Boolean = true,
    val needsSpeechPermission: Boolean = false
)
