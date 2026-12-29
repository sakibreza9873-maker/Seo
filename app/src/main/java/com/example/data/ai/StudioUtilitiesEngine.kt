package com.example.data.ai

import com.example.data.model.CoreContextV1
import com.example.data.model.CoreEngineConstants
import com.example.data.model.PlatformPreset
import com.example.data.model.ScanIqVerificationResult
import kotlin.math.min

enum class StudioUtilityToolId(
    val title: String,
    val subtitle: String,
    val badge: String
) {
    CHAPTER_IQ(
        title = "ChapterIQ",
        subtitle = "Auto YouTube timestamps",
        badge = "Chapters"
    ),
    TONE_SHIFT(
        title = "ToneShift",
        subtitle = "Rewrite tone & style",
        badge = "Tone"
    ),
    TITLE_LAB(
        title = "TitleLab",
        subtitle = "Score & compare titles",
        badge = "A/B Score"
    ),
    CAPTION_SRT_CLEAN(
        title = "Caption Clean",
        subtitle = "Clean subtitles & text",
        badge = "Clean"
    ),
    SPONSOR_SAFE_CHECK(
        title = "SponsorSafe",
        subtitle = "Ad & sponsor safety check",
        badge = "Verify"
    ),
    EXPORT_BUNDLE(
        title = "Export Pack",
        subtitle = "Download or share bundle",
        badge = "Export"
    ),
    // Batch 1: 8 Zero-API Offline Utility Tools
    HASHTAG_COUNTER(
        title = "Hashtag Counter",
        subtitle = "Count, clean & dedupe tags",
        badge = "30 Max"
    ),
    SCRIPT_TIMER(
        title = "Script Timer",
        subtitle = "Estimate speaking duration",
        badge = "Length"
    ),
    CHAR_LINE_COUNTER(
        title = "Char & Line Counter",
        subtitle = "YT & IG live limits",
        badge = "Limits"
    ),
    SYMBOL_PACK(
        title = "Emoji & Symbols",
        subtitle = "1-tap creator symbol board",
        badge = "Copy"
    ),
    TIMESTAMP_VALIDATOR(
        title = "Timestamp Check",
        subtitle = "Validate YouTube chapters",
        badge = "Rules"
    ),
    BIO_DISCLAIMER_PACK(
        title = "Bio & Disclaimers",
        subtitle = "Ready offline templates",
        badge = "Templates"
    ),
    KEYWORD_DENSITY(
        title = "Keyword Density",
        subtitle = "Top repeated words & %",
        badge = "Analyzer"
    ),
    TEXT_CASE_CLEANER(
        title = "Text Case & Clean",
        subtitle = "Convert case & strip junk",
        badge = "Format"
    ),
    SCRIPT_PACE_CHECKER(
        title = "Script Pace Checker",
        subtitle = "Hindi & English WPM duration",
        badge = "New"
    ),
    HOOK_TITLE_ANALYZER(
        title = "Hook & Title Analyzer",
        subtitle = "CTR score & mobile preview",
        badge = "New"
    ),
    DESC_HASHTAG_BUILDER(
        title = "Desc & Hashtag Builder",
        subtitle = "Reusable YT/IG template pack",
        badge = "New"
    )
}

enum class ToneShiftMode(val label: String) {
    CRISP("Crisp & Direct"),
    FUNNY("Funny & Relatable"),
    SERIOUS("Serious & Authoritative"),
    STORYTELLING("Story Arc")
}

data class TitleLabComparison(
    val scoreA: Int,
    val scoreB: Int,
    val winnerLabel: String,
    val notesA: List<String>,
    val notesB: List<String>,
    val upgradedVariants: List<String>
)

object StudioUtilitiesEngine {

    /**
     * ChapterIQ: extracts existing [MM:SS] markers or builds structured creator chapters across the script.
     */
    fun generateChapters(rawScript: String): String {
        val quarantine = CoreEngine.noiseQuarantine(rawScript)
        val clean = quarantine.cleanScript.ifBlank { rawScript }.trim()
        if (clean.isBlank()) return ""

        val tsRegex = Regex("""\[?(\d{1,2}:\d{2}(?::\d{2})?)\]?\s*[-–:]?\s*(.+)""")
        val matchedChapters = mutableListOf<String>()
        var lastMinuteOffset = -1

        clean.lines().forEach { line ->
            val trimmed = line.trim()
            val m = tsRegex.find(trimmed)
            if (m != null) {
                val ts = m.groupValues[1]
                val body = m.groupValues[2].trim()
                val parts = ts.split(":").mapNotNull { it.toIntOrNull() }
                val totalSec = when (parts.size) {
                    2 -> parts[0] * 60 + parts[1]
                    3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                    else -> 0
                }
                if ((matchedChapters.isEmpty() || totalSec - lastMinuteOffset >= 25) && body.length >= 8) {
                    val label = body.split(Regex("""[.!?]""")).firstOrNull()?.trim()?.take(52).orEmpty()
                    if (label.isNotBlank()) {
                        matchedChapters.add("${if (ts.length == 4) "0$ts" else ts} $label")
                        lastMinuteOffset = totalSec
                    }
                }
            }
        }

        if (matchedChapters.size >= 3) {
            if (!matchedChapters.first().startsWith("00:00")) {
                val firstText = matchedChapters.first().substringAfter(" ", "Intro & Hook")
                matchedChapters[0] = "00:00 $firstText"
            }
            return matchedChapters.take(12).joinToString("\n")
        }

        // Synthesize paced chapters from sentences/sections (estimated ~140 words/min)
        val sentences = clean.split(Regex("""(?<=[.!?।])\s+|\n+"""))
            .map { it.replace(tsRegex, "$2").trim() }
            .filter { it.length >= 12 }

        if (sentences.isEmpty()) {
            return "00:00 Intro & Hook\n00:30 Core Breakdown\n01:15 Practical Takeaway"
        }

        val stepCount = min(6, maxOf(3, sentences.size / 2)).coerceAtMost(sentences.size)
        val bucketSize = (sentences.size.toFloat() / stepCount).coerceAtLeast(1f)
        val result = mutableListOf<String>()
        var elapsedSec = 0

        for (i in 0 until stepCount) {
            val idx = (i * bucketSize).toInt().coerceIn(0, sentences.lastIndex)
            val snippet = sentences[idx]
                .split(" ")
                .take(7)
                .joinToString(" ")
                .replace(Regex("""[,;:!?।]+$"""), "")
            val mm = (elapsedSec / 60).toString().padStart(2, '0')
            val ss = (elapsedSec % 60).toString().padStart(2, '0')
            val chapterTitle = when (i) {
                0 -> "Intro: $snippet"
                stepCount - 1 -> "Wrap-Up: $snippet"
                else -> snippet
            }.take(56)
            result.add("$mm:$ss $chapterTitle")
            val wordsInBucket = sentences.subList(
                idx,
                ((i + 1) * bucketSize).toInt().coerceIn(idx + 1, sentences.size)
            ).sumOf { it.split(Regex("""\s+""")).size }
            elapsedSec += (wordsInBucket * 60 / 135).coerceIn(22, 95)
        }
        return result.joinToString("\n")
    }

    /**
     * ToneShift: reshapes the opening + closing delivery using CoreEngine fourStageAnalyzer context.
     */
    fun shiftTone(
        rawScript: String,
        targetTone: ToneShiftMode,
        outputLanguage: String = "Hinglish"
    ): String {
        val quarantine = CoreEngine.noiseQuarantine(rawScript)
        val clean = quarantine.cleanScript.ifBlank { rawScript }.trim()
        if (clean.isBlank()) return ""

        val analysis = CoreEngine.fourStageAnalyzer(
            chunks = listOf(clean),
            regionalLockIN = true,
            outputLanguage = outputLanguage
        )
        val coreLines = clean.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val bodyBlock = coreLines.joinToString("\n")
        val isHinglish = outputLanguage.contains("hinglish", ignoreCase = true) ||
            outputLanguage.contains("hindi", ignoreCase = true)

        return when (targetTone) {
            ToneShiftMode.CRISP -> buildString {
                val opener = if (isHinglish) {
                    "Seedhi baat: ${analysis.topic} mein sabse bada trap hai ${analysis.hiddenCatch}."
                } else {
                    "Straight to the point: ${analysis.topic} comes down to fixing ${analysis.hiddenCatch}."
                }
                appendLine(opener)
                appendLine()
                appendLine(CoreEngine.stripAntiAiCliches(bodyBlock))
                appendLine()
                append(if (isHinglish) "Next step clear rakho: ${analysis.benefit}." else "Key takeaway: ${analysis.benefit}.")
            }.trim()

            ToneShiftMode.FUNNY -> buildString {
                val opener = if (isHinglish) {
                    "Sach bolna, ${analysis.topic} dekh ke sabne ek baar toh galti ki hai 😅 — par asli twist yeh hai:"
                } else {
                    "Be honest — we've all overcomplicated ${analysis.topic} at least once, until this reality check hits:"
                }
                appendLine(opener)
                appendLine()
                appendLine(CoreEngine.stripAntiAiCliches(bodyBlock))
                appendLine()
                append(if (isHinglish) "Ab galti repeat mat karna — comments mein batao tumne kaunsa step miss kiya!" else "Save this before doing it the hard way again!")
            }.trim()

            ToneShiftMode.SERIOUS -> buildString {
                val opener = if (isHinglish) {
                    "${analysis.topic} par data-backed reality check: ${analysis.problem} ko ignore karne ki cost heavy padti hai."
                } else {
                    "Here is the grounded reality behind ${analysis.topic}: ignoring ${analysis.problem} costs real results."
                }
                appendLine(opener)
                appendLine()
                appendLine(CoreEngine.stripAntiAiCliches(bodyBlock))
                appendLine()
                append(if (isHinglish) "Verified takeaway: ${analysis.benefit}." else "Actionable takeaway: ${analysis.benefit}.")
            }.trim()

            ToneShiftMode.STORYTELLING -> buildString {
                val opener = if (isHinglish) {
                    "Story yahan se shuru hoti hai: jab ${analysis.problem} samne aaya, tab samajh aaya ki ${analysis.hiddenCatch} sab kuch badal deta hai."
                } else {
                    "It started with a simple frustration around ${analysis.problem} — until discovering how ${analysis.hiddenCatch} changes everything."
                }
                appendLine(opener)
                appendLine()
                appendLine(CoreEngine.stripAntiAiCliches(bodyBlock))
                appendLine()
                append(if (isHinglish) "Climax simple tha: ${analysis.benefit}." else "That single shift unlocked ${analysis.benefit}.")
            }.trim()
        }
    }

    /**
     * TitleLab: evaluates two titles A vs B for CTR strength, clarity, length, and risk compliance.
     */
    fun analyzeTitleLab(
        titleA: String,
        titleB: String,
        scriptHint: String = ""
    ): TitleLabComparison {
        fun scoreSingle(title: String): Pair<Int, List<String>> {
            val trimmed = title.trim()
            if (trimmed.isBlank()) return 0 to listOf("Enter a title to score.")
            var score = 52
            val notes = mutableListOf<String>()

            if (trimmed.length in 38..68) {
                score += 18
                notes.add("Ideal mobile width (${trimmed.length} chars)")
            } else if (trimmed.length < 30) {
                score += 4
                notes.add("Short (${trimmed.length} chars) — add outcome or hook")
            } else {
                score += 7
                notes.add("Long (${trimmed.length} chars) — may truncate on mobile")
            }

            if (Regex("""\b(kaise|how|why|kyun|mistake|truth|real|best|step|guide|secret|avoid|check|\d+)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                score += 16
                notes.add("Strong curiosity / intent trigger")
            } else {
                notes.add("Add a clear 'How / Why / Mistake / Number' trigger")
            }

            if (trimmed.count { it.isUpperCase() } > trimmed.length * 0.65f && trimmed.length > 8) {
                score -= 10
                notes.add("Avoid ALL CAPS shouting")
            } else {
                score += 8
                notes.add("Clean natural capitalization")
            }

            val scan = ScanIqEngine.verify(
                rawScript = scriptHint,
                draftTitles = listOf(trimmed),
                draftDescription = "",
                draftHashtags = emptyList<String>(),
                draftKeywords = emptyList<String>(),
                contextV1 = CoreContextV1(cleanScript = scriptHint.ifBlank { trimmed }, topic = trimmed)
            )
            if (scan.findings.isNotEmpty()) {
                score -= 14
                notes.add("Contains ${scan.findings.size} ScanIQ caution term(s)")
            } else {
                score += 6
                notes.add("ScanIQ brand/ad-safe")
            }
            return score.coerceIn(10, 99) to notes
        }

        val (scoreA, notesA) = scoreSingle(titleA)
        val (scoreB, notesB) = scoreSingle(titleB)
        val winner = when {
            titleA.isBlank() && titleB.isBlank() -> "Enter Titles A & B"
            scoreA > scoreB -> "Option A leads (+${scoreA - scoreB} pts)"
            scoreB > scoreA -> "Option B leads (+${scoreB - scoreA} pts)"
            else -> "Tie ($scoreA pts)"
        }

        val baseSeed = titleA.trim().ifBlank { titleB.trim() }.ifBlank { scriptHint.lineSequence().firstOrNull().orEmpty().take(50) }
        val cleanBase = baseSeed.replace(Regex("""[|•]+"""), " ").trim().take(48)
        val variants: List<String> = if (cleanBase.isBlank()) {
            emptyList()
        } else {
            listOf(
                "$cleanBase — What Nobody Tells You",
                "Stop Doing $cleanBase Wrong (Step-by-Step)",
                "The Real Truth Behind $cleanBase"
            ).map { candidate ->
                CoreEngine.fitTitleRange(CoreEngine.stripAntiAiCliches(candidate), cleanBase, "English", true)
            }
        }

        return TitleLabComparison(
            scoreA = scoreA,
            scoreB = scoreB,
            winnerLabel = winner,
            notesA = notesA,
            notesB = notesB,
            upgradedVariants = variants
        )
    }

    /**
     * Caption / SRT Clean: removes SRT numbers, optional timestamps, stage tags ([Music]),
     * HTML entities, and consecutive duplicate lines cleanly without clipping content.
     */
    fun cleanSrtOrCaptions(
        rawText: String,
        stripTimestamps: Boolean
    ): String {
        if (rawText.isBlank()) return ""
        val decoded = rawText
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("""<[^>]+>"""), " ")

        val srtSeqRegex = Regex("""^\d{1,5}$""")
        val srtArrowRegex = Regex("""^\d{2}:\d{2}:\d{2}[,\.]\d{3}\s*-->\s*\d{2}:\d{2}:\d{2}[,\.]\d{3}.*$""")
        val inlineTsRegex = Regex("""^\[?(\d{1,2}:\d{2}(?::\d{2})?)\]?\s*""")
        val cueNoiseRegex = Regex("""\[(?:music|applause|laughter|background|cheering)\]""", RegexOption.IGNORE_CASE)

        val seenRecent = ArrayDeque<String>(6)
        val outLines = mutableListOf<String>()

        decoded.lines().forEach { rawLine ->
            var line = rawLine.trim()
            if (line.isBlank()) return@forEach
            if (srtSeqRegex.matches(line)) return@forEach
            if (srtArrowRegex.matches(line)) return@forEach
            line = cueNoiseRegex.replace(line, "").trim()
            if (stripTimestamps) {
                line = inlineTsRegex.replace(line, "").trim()
            }
            line = line.replace(Regex("""\s+"""), " ").trim()
            if (line.isBlank()) return@forEach

            val norm = line.lowercase()
            if (!seenRecent.contains(norm)) {
                outLines.add(line)
                seenRecent.addLast(norm)
                if (seenRecent.size > 5) seenRecent.removeFirst()
            }
        }

        return if (stripTimestamps) {
            outLines.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
        } else {
            outLines.joinToString("\n")
        }
    }

    /**
     * SponsorSafe Check: runs ScanIQ pre-publish guardrail over script + metadata.
     */
    fun runSponsorSafeAudit(
        scriptText: String,
        title: String = "",
        description: String = "",
        hashtags: List<String> = emptyList()
    ): ScanIqVerificationResult {
        val quarantine = CoreEngine.noiseQuarantine(scriptText)
        val clean = quarantine.cleanScript.ifBlank { scriptText }
        val previewTitle = title.ifBlank {
            clean.lineSequence().firstOrNull()?.take(60) ?: "Untitled Creator Draft"
        }
        return ScanIqEngine.verify(
            rawScript = clean,
            draftTitles = listOf(previewTitle),
            draftDescription = description.ifBlank { clean.take(400) },
            draftHashtags = hashtags,
            draftKeywords = emptyList<String>(),
            contextV1 = CoreContextV1(cleanScript = clean, topic = previewTitle)
        )
    }

    fun buildQuickExportSummary(
        scriptText: String,
        contextTopic: String = "Creator Pack"
    ): String {
        val chapters = generateChapters(scriptText)
        val audit = runSponsorSafeAudit(scriptText)
        return """
            {
              "app": "${CoreEngine.META.app}",
              "engine": "${CoreEngineConstants.ENGINE_NAME}",
              "topic": "${contextTopic.replace("\"", "'")}",
              "scanIqVerdict": "${audit.verdict.label}",
              "findingsCount": ${audit.findings.size},
              "chapters": "${chapters.replace("\"", "'").replace("\n", "\\n")}"
            }
        """.trimIndent()
    }
}
