package com.example.core

import android.media.AudioFormat
import android.media.MediaExtractor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class DecodedAudioSegment(
    val startSec: Double,
    val endSec: Double,
    val pcm16MonoBytes: ByteArray,
    val rms: Double,
    val zeroCrossingRate: Double,
    val sustainedHarmonicScore: Double,
    val pitchProxyHz: Double
)

internal data class ExtractedMediaCue(
    val startSec: Double,
    val text: String,
    val isMusicOnly: Boolean = false,
    val isSinging: Boolean = false,
    val pitchProxyHz: Double = 0.0,
    val zeroCrossingRate: Double = 0.0
)

internal object MediaAcousticTranscriptFormatter {

    const val TARGET_SAMPLE_RATE = 16_000

    /**
     * Converts raw MediaCodec output PCM (8-bit, 16-bit, 24-bit packed, 32-bit int, or 32-bit IEEE float)
     * into 16 kHz Mono 16-bit Little-Endian PCM suitable for Android SpeechRecognizer audio pipes
     * and acoustic music/speaker-turn analysis.
     */
    fun convertPcmTo16kMono16Bit(
        rawPcm: ByteArray,
        sampleRate: Int,
        channels: Int,
        pcmEncoding: Int
    ): ByteArray {
        val safeChannels = channels.coerceAtLeast(1)
        val monoSamples: ShortArray = when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_8BIT -> {
                val frameCount = rawPcm.size / safeChannels
                if (frameCount <= 0) return ByteArray(0)
                ShortArray(frameCount) { f ->
                    var sum = 0
                    val base = f * safeChannels
                    for (c in 0 until safeChannels) {
                        val unsigned = rawPcm[base + c].toInt() and 0xFF
                        sum += (unsigned - 128) shl 8
                    }
                    (sum / safeChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatCount = rawPcm.size / 4
                val frameCount = floatCount / safeChannels
                if (frameCount <= 0) return ByteArray(0)
                val floatBuf = ByteBuffer.wrap(rawPcm).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                ShortArray(frameCount) { f ->
                    var sum = 0f
                    val base = f * safeChannels
                    for (c in 0 until safeChannels) {
                        sum += floatBuf.get(base + c).coerceIn(-1f, 1f)
                    }
                    ((sum / safeChannels) * 32767f)
                        .roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val sampleCount = rawPcm.size / 3
                val frameCount = sampleCount / safeChannels
                if (frameCount <= 0) return ByteArray(0)
                ShortArray(frameCount) { f ->
                    var sum = 0L
                    val base = f * safeChannels * 3
                    for (c in 0 until safeChannels) {
                        val idx = base + c * 3
                        val b0 = rawPcm[idx].toInt() and 0xFF
                        val b1 = rawPcm[idx + 1].toInt() and 0xFF
                        val b2 = rawPcm[idx + 2].toInt() // signed high byte
                        val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                        sum += (sample24 shr 8).toLong()
                    }
                    (sum / safeChannels).coerceIn(Short.MIN_VALUE.toLong(), Short.MAX_VALUE.toLong()).toShort()
                }
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val intCount = rawPcm.size / 4
                val frameCount = intCount / safeChannels
                if (frameCount <= 0) return ByteArray(0)
                val intBuf = ByteBuffer.wrap(rawPcm).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
                ShortArray(frameCount) { f ->
                    var sum = 0L
                    val base = f * safeChannels
                    for (c in 0 until safeChannels) {
                        sum += (intBuf.get(base + c) shr 16).toLong()
                    }
                    (sum / safeChannels).coerceIn(Short.MIN_VALUE.toLong(), Short.MAX_VALUE.toLong()).toShort()
                }
            }
            else -> {
                // Standard ENCODING_PCM_16BIT
                val totalShorts = rawPcm.size / 2
                val frameCount = totalShorts / safeChannels
                if (frameCount <= 0) return ByteArray(0)
                val shortBuf = ByteBuffer.wrap(rawPcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                if (safeChannels == 1) {
                    ShortArray(frameCount).also { shortBuf.get(it, 0, frameCount) }
                } else {
                    ShortArray(frameCount) { f ->
                        var sum = 0
                        val base = f * safeChannels
                        for (c in 0 until safeChannels) {
                            sum += shortBuf.get(base + c).toInt()
                        }
                        (sum / safeChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }
            }
        }

        val finalMono = if (sampleRate == TARGET_SAMPLE_RATE || sampleRate <= 0) {
            monoSamples
        } else {
            val ratio = sampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
            val outLen = (monoSamples.size / ratio).toInt().coerceAtLeast(1)
            val resampled = ShortArray(outLen)
            val maxIdx = monoSamples.size - 1
            for (i in 0 until outLen) {
                val srcPos = i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, maxIdx)
                val idx1 = (idx0 + 1).coerceAtMost(maxIdx)
                val frac = srcPos - idx0
                val interpolated = monoSamples[idx0] * (1.0 - frac) + monoSamples[idx1] * frac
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

    fun computeFrameRms(pcmBytes: ByteArray): Double {
        val totalShorts = pcmBytes.size / 2
        if (totalShorts <= 0) return 0.0
        val shortBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val step = 4
        var sumSq = 0.0
        var count = 0
        var i = 0
        while (i < totalShorts) {
            val s = shortBuf.get(i).toDouble()
            sumSq += s * s
            count++
            i += step
        }
        return sqrt(sumSq / count.coerceAtLeast(1))
    }

    /**
     * Lightweight real acoustic feature extraction over 16 kHz mono PCM:
     * - RMS loudness
     * - Zero-Crossing Rate (voice timbre / spectral brightness proxy)
     * - Sustained harmonic continuity (detects singing / steady musical accompaniment vs short pauses in speech)
     * - Fundamental voiced pitch proxy (85 Hz - 350 Hz) for neutral [Speaker 1]/[Speaker 2] turn shifts
     */
    fun analyzePcmSegmentAcoustics(
        pcmBytes: ByteArray,
        startSec: Double,
        endSec: Double
    ): DecodedAudioSegment {
        val totalShorts = pcmBytes.size / 2
        if (totalShorts < 160) {
            return DecodedAudioSegment(startSec, endSec, pcmBytes, 0.0, 0.0, 0.0, 0.0)
        }
        val shortBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()

        var sumSq = 0.0
        var zcrCrossings = 0
        var prevSample = shortBuf.get(0).toInt()
        for (i in 0 until totalShorts) {
            val s = shortBuf.get(i).toInt()
            sumSq += s.toDouble() * s.toDouble()
            if ((s >= 0 && prevSample < 0) || (s < 0 && prevSample >= 0)) {
                zcrCrossings++
            }
            prevSample = s
        }
        val rms = sqrt(sumSq / totalShorts)
        val zcr = zcrCrossings.toDouble() / totalShorts.toDouble()

        // Measure 50ms frame energy continuity (music/singing maintains steady voiced/harmonic energy with fewer micro-silences)
        val frameSize = TARGET_SAMPLE_RATE / 20 // 800 samples = 50ms
        val frameCount = totalShorts / frameSize
        var activeFrames = 0
        var sustainedRuns = 0
        var currentRun = 0
        if (frameCount > 0) {
            for (f in 0 until frameCount) {
                val base = f * frameSize
                var fSq = 0.0
                var k = 0
                while (k < frameSize) {
                    val v = shortBuf.get(base + k).toDouble()
                    fSq += v * v
                    k += 4
                }
                val fRms = sqrt(fSq / (frameSize / 4))
                if (fRms > 190.0) {
                    activeFrames++
                    currentRun++
                    if (currentRun >= 10) { // >= 500ms uninterrupted energy
                        sustainedRuns++
                    }
                } else {
                    currentRun = 0
                }
            }
        }
        val activeRatio = if (frameCount > 0) activeFrames.toDouble() / frameCount.toDouble() else 0.0
        val sustainedRatio = if (frameCount > 0) (sustainedRuns.toDouble() / frameCount.toDouble()).coerceIn(0.0, 1.0) else 0.0
        val sustainedHarmonicScore = (activeRatio * 0.55 + sustainedRatio * 0.45).coerceIn(0.0, 1.0)

        // Simple autocorrelation pitch estimate in voiced 85 Hz - 350 Hz range (lags 45..188 at 16 kHz)
        var pitchSum = 0.0
        var pitchHits = 0
        val winSize = 512
        val stride = TARGET_SAMPLE_RATE / 4 // sample every 250ms
        var offset = 0
        while (offset + winSize + 190 < totalShorts) {
            var winSq = 0.0
            for (i in 0 until winSize step 4) {
                val v = shortBuf.get(offset + i).toDouble()
                winSq += v * v
            }
            val winRms = sqrt(winSq / (winSize / 4))
            if (winRms > 240.0) {
                var bestLag = -1
                var bestCorr = 0.0
                var zeroLagEnergy = 1.0
                for (i in 0 until winSize step 2) {
                    val v = shortBuf.get(offset + i).toDouble()
                    zeroLagEnergy += v * v
                }
                for (lag in 46..185 step 2) {
                    var corr = 0.0
                    for (i in 0 until winSize step 2) {
                        corr += shortBuf.get(offset + i).toDouble() * shortBuf.get(offset + i + lag).toDouble()
                    }
                    val normCorr = corr / zeroLagEnergy
                    if (normCorr > bestCorr) {
                        bestCorr = normCorr
                        bestLag = lag
                    }
                }
                if (bestLag > 0 && bestCorr > 0.42) {
                    pitchSum += TARGET_SAMPLE_RATE.toDouble() / bestLag.toDouble()
                    pitchHits++
                }
            }
            offset += stride
        }
        val pitchProxyHz = if (pitchHits > 0) pitchSum / pitchHits else 0.0

        return DecodedAudioSegment(
            startSec = startSec,
            endSec = endSec,
            pcm16MonoBytes = pcmBytes,
            rms = rms,
            zeroCrossingRate = zcr,
            sustainedHarmonicScore = sustainedHarmonicScore,
            pitchProxyHz = pitchProxyHz
        )
    }

    fun formatMediaTimestamp(totalSeconds: Double, forceHours: Boolean = false): String {
        val clamped = totalSeconds.roundToInt().coerceAtLeast(0)
        val hours = clamped / 3600
        val mins = (clamped % 3600) / 60
        val secs = clamped % 60
        return if (forceHours || hours > 0) {
            String.format(Locale.US, "[%02d:%02d:%02d]", hours, mins, secs)
        } else {
            String.format(Locale.US, "[%02d:%02d]", mins, secs)
        }
    }

    /**
     * Formats recognized speech, song/music cues, and neutral acoustic speaker turns ([Speaker 1], [Speaker 2])
     * in strict chronological order with [MM:SS] or [HH:MM:SS] timestamps. Never invents real person names.
     */
    fun formatChronologicalMediaTranscript(
        cues: List<ExtractedMediaCue>,
        totalDurationSec: Int
    ): String {
        if (cues.isEmpty()) return ""
        val sorted = cues.sortedBy { it.startSec }
        val maxTimeSec = maxOf(totalDurationSec.toDouble(), sorted.lastOrNull()?.startSec ?: 0.0)
        val useHours = maxTimeSec >= 3600.0

        // Acoustic speaker clustering ONLY over cues with actual recognized speech & valid voice profile
        val speakerClusters = mutableListOf<Pair<Double, Double>>() // (avgPitchHz, avgZcr)
        val assignedSpeakers = IntArray(sorted.size) { -1 }

        for (i in sorted.indices) {
            val cue = sorted[i]
            if (cue.isMusicOnly || cue.text.isBlank()) continue
            val pitch = cue.pitchProxyHz
            val zcr = cue.zeroCrossingRate
            if (pitch <= 40.0 && zcr <= 0.01) continue

            var bestIdx = -1
            var bestDist = Double.MAX_VALUE
            for (cIdx in speakerClusters.indices) {
                val (cPitch, cZcr) = speakerClusters[cIdx]
                val pitchDiff = if (pitch > 40.0 && cPitch > 40.0) abs(pitch - cPitch) / 42.0 else 0.0
                val zcrDiff = abs(zcr - cZcr) / 0.065
                val dist = pitchDiff + zcrDiff
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = cIdx
                }
            }
            if (bestIdx >= 0 && bestDist <= 1.35) {
                assignedSpeakers[i] = bestIdx + 1
                val (oldP, oldZ) = speakerClusters[bestIdx]
                val updatedP = if (pitch > 40.0 && oldP > 40.0) (oldP * 0.7 + pitch * 0.3) else oldP
                val updatedZ = oldZ * 0.7 + zcr * 0.3
                speakerClusters[bestIdx] = updatedP to updatedZ
            } else if (speakerClusters.size < 4) {
                speakerClusters.add(pitch to zcr)
                assignedSpeakers[i] = speakerClusters.size
            } else if (bestIdx >= 0) {
                assignedSpeakers[i] = bestIdx + 1
            }
        }

        val hasMultipleSpeakers = speakerClusters.size >= 2
        val lines = mutableListOf<String>()
        var lastMusicTimestamp = -999.0
        var lastNonMusicText = ""
        var lastSpeakerNumber = -1

        for (i in sorted.indices) {
            val cue = sorted[i]
            val ts = formatMediaTimestamp(cue.startSec, useHours)
            if (cue.isMusicOnly) {
                // Collapse consecutive instrumental [Music] cues closer than 18s
                if (cue.startSec - lastMusicTimestamp >= 18.0) {
                    lines.add("$ts [Music]")
                    lastMusicTimestamp = cue.startSec
                }
                continue
            }

            val normalized = cue.text
                .replace(Regex("\\s+"), " ")
                .trim()
            if (normalized.isBlank()) continue
            if (normalized.equals(lastNonMusicText, ignoreCase = true)) continue
            lastNonMusicText = normalized

            val formattedBody = normalized.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
            }

            val hasExistingMarker = formattedBody.contains("[Music]", ignoreCase = true) ||
                formattedBody.contains("[Song]", ignoreCase = true) ||
                formattedBody.contains("♪")

            val songPrefix = if (cue.isSinging && !hasExistingMarker) "[Song] ♪ " else ""

            val spk = assignedSpeakers[i]
            val speakerPrefix = if (hasMultipleSpeakers && spk > 0 && spk != lastSpeakerNumber) {
                lastSpeakerNumber = spk
                "[Speaker $spk] "
            } else {
                ""
            }

            lines.add("$ts $speakerPrefix$songPrefix$formattedBody")
        }

        return lines.joinToString("\n").take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)
    }

    fun parseEmbeddedSubtitleStream(
        extractor: MediaExtractor,
        totalDurationSec: Int
    ): String {
        var subtitleTrack = -1
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(android.media.MediaFormat.KEY_MIME).orEmpty().lowercase(Locale.US)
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
        val cues = mutableListOf<ExtractedMediaCue>()
        var samples = 0
        var lastCleaned = ""
        val maxSamples = 4000

        while (samples < maxSamples) {
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size <= 0) break
            val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
            val bytes = ByteArray(size)
            buffer.get(bytes)
            val cleaned = cleanSubtitleSample(bytes)
            if (cleaned.isNotBlank() && !cleaned.equals(lastCleaned, ignoreCase = true)) {
                lastCleaned = cleaned
                val isMusicOnly = cleaned.equals("[Music]", ignoreCase = true) ||
                    cleaned.equals("[Song]", ignoreCase = true) ||
                    cleaned == "♪"
                val hasSinging = cleaned.contains("♪") || cleaned.contains("[Song]", ignoreCase = true)
                cues.add(
                    ExtractedMediaCue(
                        startSec = ptsUs / 1_000_000.0,
                        text = cleaned,
                        isMusicOnly = isMusicOnly,
                        isSinging = hasSinging
                    )
                )
            }
            samples++
            if (!extractor.advance()) break
        }
        if (cues.isEmpty()) return ""
        val useHours = totalDurationSec >= 3600 || (cues.lastOrNull()?.startSec ?: 0.0) >= 3600.0
        return cues.joinToString("\n") { cue ->
            "${formatMediaTimestamp(cue.startSec, useHours)} ${cue.text}"
        }.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)
    }

    private fun cleanSubtitleSample(raw: ByteArray): String {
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
}
