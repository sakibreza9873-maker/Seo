package com.example.core

import android.text.Html
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.regex.Pattern

data class CaptionTrackCandidate(
    val baseUrl: String,
    val languageCode: String,
    val kind: String = "",
    val vssId: String = "",
    val name: String = ""
) {
    val isAsr: Boolean
        get() = kind.equals("asr", ignoreCase = true) ||
            vssId.startsWith("a.", ignoreCase = true)
}

data class TranscriptLine(
    val startSec: Double,
    val text: String
) {
    fun formattedTimestamp(): String {
        val total = startSec.toInt().coerceAtLeast(0)
        val hrs = total / 3600
        val mins = (total % 3600) / 60
        val secs = total % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}

data class ParsedCaptionResult(
    val fullTranscript: String,
    val timestampedLines: List<TranscriptLine>,
    val languageCode: String = "auto"
)

/**
 * Pure parser for YouTube JSON3, YouTube XML, WebVTT, and SRT caption formats,
 * plus track prioritization and anti-fake spoken-transcript validation.
 */
object UniversalCaptionParser {

    const val MIN_VALID_TRANSCRIPT_CHARS = 30

    /**
     * Strict anti-fake validation: rejects empty strings, short title-like lines (< 30 chars),
     * raw URLs, or hashtag-only descriptions.
     */
    fun isValidSpokenTranscript(text: String, sourceUrl: String = ""): Boolean {
        val clean = normalizeWhitespace(text)
        if (clean.length < MIN_VALID_TRANSCRIPT_CHARS) return false

        val lower = clean.lowercase(Locale.US)
        val urlClean = sourceUrl.trim().lowercase(Locale.US)
        if (urlClean.isNotBlank() && (lower == urlClean || lower.replace("www.", "") == urlClean.replace("www.", ""))) {
            return false
        }
        if (Regex("^https?://\\S+$", RegexOption.IGNORE_CASE).matches(clean)) return false

        val words = clean.split(" ").filter { it.isNotBlank() }
        val nonTagWords = words.filterNot { it.startsWith("#") || it.startsWith("@") }
        if (nonTagWords.size < 5) return false

        val letterCount = nonTagWords.joinToString("").count { it.isLetter() }
        return letterCount >= 18
    }

    /**
     * Priority order for YouTube caption tracks:
     * 1. Manual Hindi (hi)
     * 2. Manual English (en / en-IN)
     * 3. Auto Hindi (a.hi)
     * 4. Auto English (a.en)
     * 5. First available track
     */
    fun selectBestYouTubeTrack(tracks: List<CaptionTrackCandidate>): CaptionTrackCandidate? {
        if (tracks.isEmpty()) return null
        val usable = tracks.filter { it.baseUrl.startsWith("http", ignoreCase = true) }
        if (usable.isEmpty()) return null

        fun matchManual(prefixes: List<String>): CaptionTrackCandidate? =
            usable.firstOrNull { t ->
                !t.isAsr && prefixes.any { p ->
                    t.languageCode.equals(p, ignoreCase = true) ||
                        t.languageCode.startsWith("$p-", ignoreCase = true)
                }
            }

        fun matchAuto(prefixes: List<String>): CaptionTrackCandidate? =
            usable.firstOrNull { t ->
                t.isAsr && prefixes.any { p ->
                    t.languageCode.equals(p, ignoreCase = true) ||
                        t.languageCode.startsWith("$p-", ignoreCase = true) ||
                        t.vssId.equals("a.$p", ignoreCase = true) ||
                        t.vssId.startsWith("a.$p-", ignoreCase = true)
                }
            }

        return matchManual(listOf("hi"))
            ?: matchManual(listOf("en-IN", "en"))
            ?: matchAuto(listOf("hi"))
            ?: matchAuto(listOf("en-IN", "en"))
            ?: usable.firstOrNull()
    }

    fun parseTracksFromJsonArray(arr: JSONArray?): List<CaptionTrackCandidate> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("baseUrl").trim()
                if (url.isBlank()) continue
                val nameObj = obj.optJSONObject("name")
                val name = nameObj?.optString("simpleText").orEmpty()
                    .ifBlank {
                        nameObj?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty()
                    }
                add(
                    CaptionTrackCandidate(
                        baseUrl = url,
                        languageCode = obj.optString("languageCode").trim(),
                        kind = obj.optString("kind").trim(),
                        vssId = obj.optString("vssId").trim(),
                        name = name.trim()
                    )
                )
            }
        }
    }

    fun parseAny(raw: String, languageCode: String = "auto"): ParsedCaptionResult? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        val lines = when {
            trimmed.startsWith("{") -> parseJson3(trimmed)
            trimmed.startsWith("WEBVTT", ignoreCase = true) ||
                trimmed.contains("-->") -> parseVttOrSrt(trimmed)
            trimmed.contains("<text", ignoreCase = true) -> parseYouTubeXml(trimmed)
            else -> parsePlainText(trimmed)
        }

        val deduped = dedupeRollingLines(lines)
        val full = normalizeWhitespace(deduped.joinToString(" ") { it.text })
        if (full.isBlank()) return null
        return ParsedCaptionResult(
            fullTranscript = full,
            timestampedLines = deduped,
            languageCode = languageCode.ifBlank { "auto" }
        )
    }

    fun parseJson3(jsonStr: String): List<TranscriptLine> {
        return runCatching {
            val root = JSONObject(jsonStr)
            val events = root.optJSONArray("events") ?: return emptyList()
            buildList {
                for (i in 0 until events.length()) {
                    val ev = events.optJSONObject(i) ?: continue
                    val segs = ev.optJSONArray("segs") ?: continue
                    val sb = StringBuilder()
                    for (j in 0 until segs.length()) {
                        val utf8 = segs.optJSONObject(j)?.optString("utf8").orEmpty()
                        sb.append(utf8)
                    }
                    val clean = cleanCaptionFragment(sb.toString())
                    if (clean.isNotBlank()) {
                        val startSec = ev.optDouble("tStartMs", 0.0) / 1000.0
                        add(TranscriptLine(startSec = startSec.coerceAtLeast(0.0), text = clean))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun parseYouTubeXml(xmlStr: String): List<TranscriptLine> {
        val out = mutableListOf<TranscriptLine>()
        val pattern = Pattern.compile(
            "<text[^>]*start=\"([0-9.]+)\"[^>]*>(.*?)</text>",
            Pattern.DOTALL or Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(xmlStr)
        while (matcher.find()) {
            val start = matcher.group(1)?.toDoubleOrNull() ?: 0.0
            val clean = cleanCaptionFragment(matcher.group(2).orEmpty())
            if (clean.isNotBlank()) {
                out.add(TranscriptLine(startSec = start.coerceAtLeast(0.0), text = clean))
            }
        }
        return out
    }

    fun parseVttOrSrt(raw: String): List<TranscriptLine> {
        val lines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        val timeRegex = Pattern.compile(
            "(?:(\\d{1,2}):)?(\\d{2}):(\\d{2})[.,](\\d{3})\\s*-->\\s*(?:\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3}"
        )
        val out = mutableListOf<TranscriptLine>()
        var currentStart = -1.0
        val buffer = StringBuilder()

        fun flush() {
            if (currentStart >= 0.0 && buffer.isNotEmpty()) {
                val clean = cleanCaptionFragment(buffer.toString())
                if (clean.isNotBlank()) {
                    out.add(TranscriptLine(startSec = currentStart, text = clean))
                }
            }
            buffer.clear()
        }

        for (line in lines) {
            val t = line.trim()
            if (t.isBlank()) {
                flush()
                currentStart = -1.0
                continue
            }
            if (t.startsWith("WEBVTT", ignoreCase = true) ||
                t.startsWith("NOTE", ignoreCase = true) ||
                t.startsWith("STYLE", ignoreCase = true) ||
                t.all { it.isDigit() }
            ) {
                continue
            }
            val matcher = timeRegex.matcher(t)
            if (matcher.find()) {
                flush()
                val h = matcher.group(1)?.toIntOrNull() ?: 0
                val m = matcher.group(2)?.toIntOrNull() ?: 0
                val s = matcher.group(3)?.toIntOrNull() ?: 0
                val ms = matcher.group(4)?.toIntOrNull() ?: 0
                currentStart = h * 3600.0 + m * 60.0 + s + ms / 1000.0
            } else if (currentStart >= 0.0) {
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(t)
            }
        }
        flush()
        return out
    }

    private fun parsePlainText(raw: String): List<TranscriptLine> {
        val clean = cleanCaptionFragment(raw)
        if (clean.isBlank()) return emptyList()
        return splitIntoEstimatedLines(clean)
    }

    fun splitIntoEstimatedLines(text: String): List<TranscriptLine> {
        val normalized = normalizeWhitespace(text)
        if (normalized.isBlank()) return emptyList()
        val sentences = normalized
            .split(Regex("(?<=[.?!।])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        var elapsed = 0.0
        return sentences.map { sentence ->
            val item = TranscriptLine(startSec = elapsed, text = sentence)
            val wordCount = sentence.split(" ").size.coerceAtLeast(1)
            elapsed += (wordCount / 2.3)
            item
        }
    }

    fun formatCleanScript(fullTranscript: String): String {
        val normalized = normalizeWhitespace(fullTranscript)
        if (normalized.isBlank()) return ""

        val sentences = normalized
            .split(Regex("(?<=[.?!।])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (sentences.size <= 3) {
            return normalized
        }

        val hook = sentences.take(2).joinToString(" ")
        val ctaStart = (sentences.size - 2).coerceAtLeast(2)
        val bodySentences = sentences.subList(2, ctaStart)
        val cta = sentences.subList(ctaStart, sentences.size).joinToString(" ")

        return buildString {
            appendLine("HOOK")
            appendLine(hook)
            if (bodySentences.isNotEmpty()) {
                appendLine()
                appendLine("MAIN SCRIPT")
                bodySentences.chunked(3).forEachIndexed { idx, chunk ->
                    if (idx > 0) appendLine()
                    appendLine(chunk.joinToString(" "))
                }
            }
            if (cta.isNotBlank()) {
                appendLine()
                appendLine("CTA")
                appendLine(cta)
            }
        }.trim()
    }

    fun decodeHtmlEntities(input: String): String {
        if (input.isBlank()) return ""
        return runCatching {
            Html.fromHtml(input, Html.FROM_HTML_MODE_LEGACY).toString()
        }.getOrElse {
            input
                .replace("&amp;", "&")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&quot;", "\"")
                .replace("&gt;", ">")
                .replace("&lt;", "<")
                .replace("&nbsp;", " ")
        }
    }

    fun cleanCaptionFragment(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded = decodeHtmlEntities(raw)
        val noTags = decoded.replace(Regex("<[^>]+>"), " ")
        val noMusicNoise = noTags.replace(Regex("\\[\\s*(music|applause|laughter|inaudible)\\s*]", RegexOption.IGNORE_CASE), " ")
        return normalizeWhitespace(noMusicNoise)
    }

    fun normalizeWhitespace(input: String): String =
        input.replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun dedupeRollingLines(lines: List<TranscriptLine>): List<TranscriptLine> {
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<TranscriptLine>()
        for (line in lines) {
            val prev = result.lastOrNull()
            if (prev == null) {
                result.add(line)
                continue
            }
            val prevLower = prev.text.lowercase(Locale.US)
            val curLower = line.text.lowercase(Locale.US)
            if (prevLower == curLower) continue
            if (curLower.startsWith(prevLower)) {
                result[result.lastIndex] = prev.copy(text = line.text)
            } else {
                result.add(line)
            }
        }
        return result
    }
}
