package com.example.core

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * High-performance, native Android (MediaExtractor + MediaCodec + MediaMuxer) audio extraction &
 * speech compression utility — zero bloated FFmpeg binaries, 16KB page-size safe, runs on Dispatchers.IO.
 *
 * - For video uploads: extracts ONLY the audio track and compresses to compact mono 16kHz AAC/M4A (~40 kbps),
 *   often shrinking upload size 10x-30x while keeping Hindi / Hinglish / English speech crisp.
 * - For already-compact audio (.m4a/.mp3/.opus/.aac <= 6 MB): skips re-encoding and streams directly.
 * - Supports smart time-window chunking (> 180s) with 1.5s overlap, bounded parallel processing (2 concurrent),
 *   and overlap word deduplication.
 * - Guarantees immediate cache cleanup in callers via [cleanupTempFiles].
 */
object FastAudioCompressor {

    private const val TARGET_SAMPLE_RATE = 16_000
    private const val TARGET_CHANNEL_COUNT = 1
    private const val TARGET_BIT_RATE_BPS = 40_000 // ~40 kbps mono AAC-LC (crisp speech, tiny upload)
    private const val COMPACT_AUDIO_PASSTHROUGH_BYTES = 6L * 1024L * 1024L
    private const val CHUNK_THRESHOLD_US = 180L * 1_000_000L // > 3 minutes triggers chunking
    private const val CHUNK_LENGTH_US = 120L * 1_000_000L    // 2 minute chunks
    private const val CHUNK_OVERLAP_US = 1_500_000L          // 1.5s overlap for clean sentence joins
    private const val MAX_PARALLEL_CHUNKS = 2                // Bounded concurrency to avoid RAM/thermal spikes

    /** Shared HTTP/2 connection-pooled OkHttp singleton with keep-alive and bounded timeouts. */
    val streamingHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(PrivacyShieldInterceptor())
            .build()
    }

    data class PreparedMediaResult(
        val file: File,
        val mimeType: String,
        val durationMs: Long,
        val wasCompressed: Boolean,
        val isTempFile: Boolean,
        val tempFilesToClean: List<File>
    )

    data class AudioChunk(
        val index: Int,
        val file: File,
        val startMs: Long,
        val endMs: Long
    )

    /**
     * Streams a local [File] over HTTP without ever reading the whole file into RAM.
     */
    fun createStreamingRequestBody(
        file: File,
        contentType: MediaType?,
        onProgress: ((bytesWritten: Long, totalBytes: Long) -> Unit)? = null
    ): RequestBody = object : RequestBody() {
        override fun contentType(): MediaType? = contentType
        override fun contentLength(): Long = file.length()
        override fun writeTo(sink: BufferedSink) {
            val total = file.length().coerceAtLeast(1L)
            var written = 0L
            file.source().use { source ->
                var read: Long
                val buffer = okio.Buffer()
                while (source.read(buffer, 32 * 1024L).also { read = it } != -1L) {
                    sink.write(buffer, read)
                    written += read
                    onProgress?.invoke(written, total)
                }
            }
        }
    }

    /**
     * Prepares a picked video or audio Uri for fast upload on [Dispatchers.IO].
     * Always call [cleanupTempFiles] in a `finally` block.
     */
    suspend fun prepareCompactSpeechTrack(
        context: Context,
        uri: Uri,
        originalFileName: String,
        originalSizeBytes: Long,
        isVideoInput: Boolean,
        onStageProgress: (stage: String, fraction: Float) -> Unit = { _, _ -> }
    ): PreparedMediaResult = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val ext = originalFileName.substringAfterLast('.', "").lowercase(Locale.US)
        val alreadyCompactAudio = !isVideoInput &&
            ext in setOf("m4a", "mp3", "opus", "aac", "ogg") &&
            originalSizeBytes in 1..COMPACT_AUDIO_PASSTHROUGH_BYTES

        val workDir = File(context.cacheDir, "skripzo_fast_media").apply { mkdirs() }
        val unique = UUID.randomUUID().toString().take(8)

        if (alreadyCompactAudio) {
            onStageProgress("Preparing audio...", 0.25f)
            val safeExt = ext.ifBlank { "m4a" }
            val copy = File(workDir, "direct_$unique.$safeExt")
            context.contentResolver.openInputStream(uri)?.use { input ->
                copy.outputStream().use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
            } ?: error("Unable to open selected audio file.")
            val durationMs = readMediaDurationMs(context, uri)
            onStageProgress("Audio ready", 1f)
            return@withContext PreparedMediaResult(
                file = copy,
                mimeType = mimeForExtension(safeExt),
                durationMs = durationMs,
                wasCompressed = false,
                isTempFile = true,
                tempFilesToClean = listOf(copy)
            )
        }

        // Video or large audio: extract speech track & compress to mono 16kHz AAC/M4A (~40 kbps)
        onStageProgress("Preparing audio...", 0.08f)
        val outFile = File(workDir, "compact_$unique.m4a")
        val compressedOk = runCatching {
            extractAndEncodeToCompactM4a(
                context = context,
                uri = uri,
                outputFile = outFile,
                onProgress = { frac -> onStageProgress("Preparing audio...", 0.08f + frac * 0.88f) }
            )
        }.getOrElse { err ->
            if (err is CancellationException) {
                outFile.delete()
                throw err
            }
            false
        }

        if (compressedOk && outFile.exists() && outFile.length() > 1024L) {
            val durMs = readMediaDurationMs(outFile)
            onStageProgress("Uploading compact track...", 1f)
            return@withContext PreparedMediaResult(
                file = outFile,
                mimeType = "audio/mp4",
                durationMs = durMs,
                wasCompressed = true,
                isTempFile = true,
                tempFilesToClean = listOf(outFile)
            )
        }

        // Fallback: copy audio stream losslessly without re-encoding
        outFile.delete()
        val remuxFile = File(workDir, "remux_$unique.m4a")
        val remuxOk = runCatching { remuxAudioTrackOnly(context, uri, remuxFile) }.getOrDefault(false)
        if (remuxOk && remuxFile.exists() && remuxFile.length() > 512L) {
            val durMs = readMediaDurationMs(remuxFile)
            onStageProgress("Uploading compact track...", 1f)
            return@withContext PreparedMediaResult(
                file = remuxFile,
                mimeType = "audio/mp4",
                durationMs = durMs,
                wasCompressed = false,
                isTempFile = true,
                tempFilesToClean = listOf(remuxFile)
            )
        }
        remuxFile.delete()
        error("Could not extract an audio track from the selected media file.")
    }

    /**
     * Splits a long M4A file (> 3 minutes) into 2-minute chunks with 1.5s overlap using fast packet remuxing.
     * Short files are returned as a single chunk with zero overhead.
     */
    suspend fun splitIntoChunksIfLong(
        context: Context,
        sourceFile: File,
        durationMs: Long
    ): List<AudioChunk> = withContext(Dispatchers.IO) {
        val durationUs = durationMs * 1000L
        if (durationUs <= CHUNK_THRESHOLD_US) {
            return@withContext listOf(AudioChunk(0, sourceFile, 0L, durationMs))
        }
        val workDir = File(context.cacheDir, "skripzo_fast_media").apply { mkdirs() }
        val unique = UUID.randomUUID().toString().take(6)
        val chunks = mutableListOf<AudioChunk>()
        var startUs = 0L
        var idx = 0
        while (startUs < durationUs) {
            currentCoroutineContext().ensureActive()
            val endUs = (startUs + CHUNK_LENGTH_US).coerceAtMost(durationUs)
            val chunkFile = File(workDir, "chunk_${unique}_$idx.m4a")
            val ok = runCatching { remuxSegment(sourceFile, chunkFile, startUs, endUs) }.getOrDefault(false)
            if (ok && chunkFile.exists() && chunkFile.length() > 256L) {
                chunks.add(AudioChunk(idx, chunkFile, startUs / 1000L, endUs / 1000L))
            } else {
                chunkFile.delete()
            }
            if (endUs >= durationUs) break
            startUs = (endUs - CHUNK_OVERLAP_US).coerceAtLeast(startUs + 10_000_000L)
            idx++
        }
        if (chunks.isEmpty()) listOf(AudioChunk(0, sourceFile, 0L, durationMs)) else chunks
    }

    /**
     * Processes audio chunks with bounded concurrency (max 2 parallel) and merges transcripts cleanly.
     */
    suspend fun processChunksBoundedParallel(
        chunks: List<AudioChunk>,
        transcribeChunk: suspend (AudioChunk) -> String
    ): String = coroutineScope {
        val semaphore = Semaphore(MAX_PARALLEL_CHUNKS)
        val ordered = chunks.map { chunk ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    currentCoroutineContext().ensureActive()
                    chunk.index to transcribeChunk(chunk).trim()
                }
            }
        }.awaitAll().sortedBy { it.first }.map { it.second }.filter { it.isNotBlank() }

        mergeTranscriptChunks(ordered)
    }

    /**
     * Deduplicates brief overlapping words at chunk boundaries so sentences join smoothly.
     */
    fun mergeTranscriptChunks(parts: List<String>): String {
        if (parts.isEmpty()) return ""
        if (parts.size == 1) return parts.first().trim()
        val merged = StringBuilder(parts.first().trim())
        for (i in 1 until parts.size) {
            val prevWords = merged.toString().split(Regex("\\s+")).filter { it.isNotBlank() }
            val nextWords = parts[i].trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val maxOverlap = minOf(12, prevWords.size, nextWords.size)
            var matchedOverlap = 0
            for (len in maxOverlap downTo 2) {
                val tail = prevWords.takeLast(len).map { it.lowercase(Locale.US).trim('.', ',', '!', '?') }
                val head = nextWords.take(len).map { it.lowercase(Locale.US).trim('.', ',', '!', '?') }
                if (tail == head) {
                    matchedOverlap = len
                    break
                }
            }
            val remainder = nextWords.drop(matchedOverlap).joinToString(" ")
            if (remainder.isNotBlank()) {
                if (merged.isNotEmpty()) merged.append(' ')
                merged.append(remainder)
            }
        }
        return merged.toString().trim()
    }

    fun cleanupTempFiles(files: Collection<File>) {
        files.forEach { file -> runCatching { if (file.exists()) file.delete() } }
    }

    fun cancelCallSafely(call: Call?) {
        runCatching { call?.cancel() }
    }

    private fun extractAndEncodeToCompactM4a(
        context: Context,
        uri: Uri,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): Boolean {
        var pfd: ParcelFileDescriptor? = null
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxerTrackIndex = -1
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return false
            extractor.setDataSource(pfd.fileDescriptor)
            val audioTrackIndex = findAudioTrack(extractor)
            if (audioTrackIndex < 0) return false
            extractor.selectTrack(audioTrackIndex)
            val inputFormat = extractor.getTrackFormat(audioTrackIndex)
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return false
            val totalDurationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else 1L

            decoder = MediaCodec.createDecoderByType(inputMime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val encodeFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                TARGET_SAMPLE_RATE,
                TARGET_CHANNEL_COUNT
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, TARGET_BIT_RATE_BPS)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(encodeFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var decoderDone = false
            var encoderDone = false
            var srcSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else TARGET_SAMPLE_RATE
            var srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else TARGET_CHANNEL_COUNT
            var syntheticPtsUs = 0L

            while (!encoderDone) {
                if (Thread.currentThread().isInterrupted) return false

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                            extractor.advance()
                            if (totalDurationUs > 1L) {
                                onProgress((ptsUs.toFloat() / totalDurationUs.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }

                if (!decoderDone) {
                    val decOutIdx = decoder.dequeueOutputBuffer(decInfo, 10_000)
                    when {
                        decOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val fmt = decoder.outputFormat
                            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                srcSampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                srcChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                        decOutIdx >= 0 -> {
                            val decBuf = decoder.getOutputBuffer(decOutIdx)
                            val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            if (decBuf != null && decInfo.size > 0) {
                                decBuf.position(decInfo.offset)
                                decBuf.limit(decInfo.offset + decInfo.size)
                                val mono16k = downsamplePcmToMono16k(decBuf, decInfo.size, srcSampleRate, srcChannels)
                                var offset = 0
                                while (offset < mono16k.size) {
                                    val encInIdx = encoder.dequeueInputBuffer(10_000)
                                    if (encInIdx >= 0) {
                                        val encInBuf = encoder.getInputBuffer(encInIdx)!!
                                        encInBuf.clear()
                                        val toCopy = minOf(encInBuf.remaining(), mono16k.size - offset)
                                        encInBuf.put(mono16k, offset, toCopy)
                                        val frames = toCopy / 2
                                        encoder.queueInputBuffer(encInIdx, 0, toCopy, syntheticPtsUs, 0)
                                        syntheticPtsUs += (frames * 1_000_000L) / TARGET_SAMPLE_RATE
                                        offset += toCopy
                                    } else {
                                        drainEncoder(encoder, encInfo, muxer, { muxerTrackIndex }, { idx ->
                                            muxerTrackIndex = idx
                                            if (!muxerStarted) {
                                                muxer.start()
                                                muxerStarted = true
                                            }
                                        }, { muxerStarted }) {
                                            encoderDone = true
                                        }
                                    }
                                }
                            }
                            decoder.releaseOutputBuffer(decOutIdx, false)
                            if (isEos) {
                                decoderDone = true
                                val encInIdx = encoder.dequeueInputBuffer(10_000)
                                if (encInIdx >= 0) {
                                    encoder.queueInputBuffer(encInIdx, 0, 0, syntheticPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                }
                            }
                        }
                    }
                }

                drainEncoder(encoder, encInfo, muxer, { muxerTrackIndex }, { idx ->
                    muxerTrackIndex = idx
                    if (!muxerStarted) {
                        muxer.start()
                        muxerStarted = true
                    }
                }, { muxerStarted }) {
                    encoderDone = true
                }
            }
            return muxerStarted && outputFile.exists() && outputFile.length() > 512L
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { pfd?.close() }
        }
    }

    private inline fun drainEncoder(
        encoder: MediaCodec,
        info: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        getTrackIndex: () -> Int,
        onTrackAdded: (Int) -> Unit,
        isMuxerStarted: () -> Boolean,
        onEos: () -> Unit
    ) {
        var outIdx = encoder.dequeueOutputBuffer(info, 0)
        while (outIdx >= 0 || outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val trackIdx = muxer.addTrack(encoder.outputFormat)
                onTrackAdded(trackIdx)
            } else {
                val outBuf = encoder.getOutputBuffer(outIdx)
                if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    info.size = 0
                }
                if (info.size > 0 && isMuxerStarted() && outBuf != null) {
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    muxer.writeSampleData(getTrackIndex(), outBuf, info)
                }
                val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                encoder.releaseOutputBuffer(outIdx, false)
                if (isEos) {
                    onEos()
                    return
                }
            }
            outIdx = encoder.dequeueOutputBuffer(info, 0)
        }
    }

    private fun downsamplePcmToMono16k(
        src: ByteBuffer,
        sizeBytes: Int,
        srcSampleRate: Int,
        srcChannels: Int
    ): ByteArray {
        val channels = srcChannels.coerceAtLeast(1)
        val totalShorts = sizeBytes / 2
        val totalFrames = totalShorts / channels
        if (totalFrames <= 0) return ByteArray(0)
        val ratio = (srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()).coerceAtLeast(1.0)
        val outFrames = (totalFrames / ratio).toInt().coerceAtLeast(1)
        val out = ByteArray(outFrames * 2)
        val srcOrder = src.asShortBuffer()
        for (i in 0 until outFrames) {
            val frameIdx = (i * ratio).toInt().coerceIn(0, totalFrames - 1)
            var sum = 0
            val base = frameIdx * channels
            for (c in 0 until channels) {
                sum += srcOrder.get(base + c).toInt()
            }
            val mono = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i * 2] = (mono and 0xFF).toByte()
            out[i * 2 + 1] = ((mono shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun remuxAudioTrackOnly(context: Context, uri: Uri, outputFile: File): Boolean {
        var pfd: ParcelFileDescriptor? = null
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return false
            extractor.setDataSource(pfd.fileDescriptor)
            val trackIdx = findAudioTrack(extractor)
            if (trackIdx < 0) return false
            extractor.selectTrack(trackIdx)
            val format = extractor.getTrackFormat(trackIdx)
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val dstTrack = muxer.addTrack(format)
            muxer.start()
            started = true
            val buf = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buf, 0)
                if (info.size < 0) break
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_SYNC_FRAME
                } else 0
                muxer.writeSampleData(dstTrack, buf, info)
                extractor.advance()
            }
            return outputFile.exists() && outputFile.length() > 512L
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { pfd?.close() }
        }
    }

    private fun remuxSegment(srcFile: File, dstFile: File, startUs: Long, endUs: Long): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(srcFile.absolutePath)
            val trackIdx = findAudioTrack(extractor)
            if (trackIdx < 0) return false
            extractor.selectTrack(trackIdx)
            val format = extractor.getTrackFormat(trackIdx)
            muxer = MediaMuxer(dstFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val dstTrack = muxer.addTrack(format)
            muxer.start()
            started = true
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            val buf = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            var basePtsUs = -1L
            while (true) {
                val samplePts = extractor.sampleTime
                if (samplePts < 0 || samplePts > endUs) break
                info.offset = 0
                info.size = extractor.readSampleData(buf, 0)
                if (info.size < 0) break
                if (basePtsUs < 0L) basePtsUs = samplePts
                info.presentationTimeUs = (samplePts - basePtsUs).coerceAtLeast(0L)
                info.flags = MediaCodec.BUFFER_FLAG_SYNC_FRAME
                muxer.writeSampleData(dstTrack, buf, info)
                extractor.advance()
            }
            return dstFile.exists() && dstFile.length() > 256L
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    private fun readMediaDurationMs(context: Context, uri: Uri): Long = runCatching {
        val extractor = MediaExtractor()
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching 0L
        try {
            extractor.setDataSource(pfd.fileDescriptor)
            val idx = findAudioTrack(extractor)
            if (idx >= 0) extractor.getTrackFormat(idx).getLong(MediaFormat.KEY_DURATION) / 1000L else 0L
        } finally {
            runCatching { extractor.release() }
            runCatching { pfd.close() }
        }
    }.getOrDefault(0L)

    private fun readMediaDurationMs(file: File): Long = runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            val idx = findAudioTrack(extractor)
            if (idx >= 0) extractor.getTrackFormat(idx).getLong(MediaFormat.KEY_DURATION) / 1000L else 0L
        } finally {
            runCatching { extractor.release() }
        }
    }.getOrDefault(0L)

    private fun mimeForExtension(ext: String): String = when (ext) {
        "mp3" -> "audio/mpeg"
        "m4a", "aac", "mp4" -> "audio/mp4"
        "opus", "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        else -> "audio/mp4"
    }
}
