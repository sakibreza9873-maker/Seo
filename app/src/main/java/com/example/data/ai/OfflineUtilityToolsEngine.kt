package com.example.data.ai

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Pure, 100% offline local-logic implementations for SKRIPZO Batch 1 Utility Tools.
 * Zero network calls, zero API cost, fast and unit-testable.
 */
data class HashtagCleanResult(
    val cleanedTags: List<String>,
    val removedDuplicates: Int,
    val totalCount: Int,
    val overLimit: Boolean,
    val formattedSpace: String,
    val formattedComma: String
)

data class ScriptTimerResult(
    val wordCount: Int,
    val charCount: Int,
    val slowSeconds: Int,
    val normalSeconds: Int,
    val fastSeconds: Int,
    val fitsShorts: Boolean,
    val formatBadge: String
)

data class CharLineCounterResult(
    val charCount: Int,
    val charNoSpaces: Int,
    val wordCount: Int,
    val lineCount: Int,
    val ytTitleProgress: Float,
    val ytTitleExceeded: Boolean,
    val ytDescProgress: Float,
    val ytDescExceeded: Boolean,
    val igBioProgress: Float,
    val igBioExceeded: Boolean
)

data class SymbolCategory(
    val title: String,
    val symbols: List<String>
)

data class TimestampLineCheck(
    val lineNumber: Int,
    val rawLine: String,
    val seconds: Int?,
    val label: String,
    val isValid: Boolean,
    val issue: String?
)

data class TimestampValidationResult(
    val checks: List<TimestampLineCheck>,
    val chapterCount: Int,
    val startsAtZero: Boolean,
    val strictlyAscending: Boolean,
    val meetsMinCount: Boolean,
    val meetsMinGap: Boolean,
    val allPassed: Boolean,
    val summary: String
)

data class OfflineTemplateItem(
    val id: String,
    val title: String,
    val category: String,
    val body: String
)

data class KeywordDensityItem(
    val word: String,
    val count: Int,
    val densityPercent: Double
)

data class KeywordDensityResult(
    val totalWords: Int,
    val analyzedWords: Int,
    val uniqueWords: Int,
    val topWords: List<KeywordDensityItem>
)

enum class TextCaseMode(val label: String) {
    UPPER("UPPERCASE"),
    LOWER("lowercase"),
    TITLE("Title Case"),
    SENTENCE("Sentence case"),
    CLEAN("Clean Only")
}

object OfflineUtilityToolsEngine {

    private val STOP_WORDS = setOf(
        "the", "and", "for", "are", "but", "not", "you", "all", "can", "had", "her", "was", "one",
        "our", "out", "day", "get", "has", "him", "his", "how", "man", "new", "now", "old", "see",
        "two", "way", "who", "boy", "did", "its", "let", "put", "say", "she", "too", "use", "with",
        "this", "that", "from", "have", "will", "what", "when", "your", "more", "some", "into",
        "than", "them", "then", "they", "been", "just", "like", "make", "only", "over", "such",
        "take", "very", "also", "back", "even", "most", "much", "here", "there", "where", "which",
        "while", "about", "after", "again", "could", "would", "should", "their", "these", "those",
        "being", "other", "going", "doing", "every", "still", "thing", "things", "really", "actually",
        "video", "today", "hai", "hain", "aur", "kya", "nahi", "mein", "bhi", "kar", "ke", "ka",
        "ki", "ko", "se", "par", "toh", "yeh", "woh", "aap", "hum", "tum", "kuch", "bahut", "lekin"
    )

    val CREATOR_SYMBOL_CATEGORIES: List<SymbolCategory> = listOf(
        SymbolCategory(
            title = "Arrows & Bullets",
            symbols = listOf("→", "➜", "➤", "▸", "▶", "►", "↳", "⇒", "↗", "↓", "•", "◦", "◆", "◇", "■", "□")
        ),
        SymbolCategory(
            title = "Highlights & Badges",
            symbols = listOf("★", "☆", "✓", "✔", "✗", "✕", "⚡", "🔥", "🎯", "🚀", "💡", "📌", "🔔", "🎬", "⏱", "💎")
        ),
        SymbolCategory(
            title = "Clean Dividers",
            symbols = listOf(
                "━━━━━━━━━━━━━━",
                "──────────────",
                "• • • • • • • •",
                "✦ ✦ ✦",
                "════════════════",
                "▸▸▸",
                "│",
                "·"
            )
        ),
        SymbolCategory(
            title = "Social & Callouts",
            symbols = listOf("👇", "👆", "👉", "🔗", "📩", "📧", "🎁", "📢", "⚠", "ℹ", "🛡", "📈", "🏆", "💬", "❤", "⭐")
        )
    )

    val OFFLINE_TEMPLATES: List<OfflineTemplateItem> = listOf(
        OfflineTemplateItem(
            id = "copyright_107",
            title = "YouTube Copyright Disclaimer (Sec. 107)",
            category = "Disclaimer",
            body = "Copyright Disclaimer under Section 107 of the Copyright Act 1976: allowance is made for \"fair use\" for purposes such as criticism, comment, news reporting, teaching, scholarship, and research. Fair use is a use permitted by copyright statute that might otherwise be infringing. Non-profit, educational, or personal use tips the balance in favor of fair use."
        ),
        OfflineTemplateItem(
            id = "affiliate_disclosure",
            title = "Affiliate Disclosure",
            category = "Disclosure",
            body = "Disclosure: Some of the links in this description are affiliate links. If you click and make a purchase, I may earn a small commission at no extra cost to you. This helps support the channel and allows me to keep creating helpful content. Thank you for your support!"
        ),
        OfflineTemplateItem(
            id = "sponsor_note",
            title = "Sponsorship Note",
            category = "Disclosure",
            body = "Paid Promotion: This video includes a paid sponsorship by [Brand Name]. All opinions, testing, and recommendations shared in this video are completely my own."
        ),
        OfflineTemplateItem(
            id = "edu_disclaimer",
            title = "General / Educational Disclaimer",
            category = "Disclaimer",
            body = "Disclaimer: The information shared in this video is strictly for educational and informational purposes only. Please do your own research and consult a qualified professional before making any financial, medical, or legal decisions."
        ),
        OfflineTemplateItem(
            id = "bio_tech",
            title = "Channel Bio — Tech & Tutorials",
            category = "Channel Bio",
            body = "Simple tech guides, smart creator tools & honest reviews.\nNew practical videos every week — no fluff, just clear steps.\nBusiness inquiries: hello@yourchannel.com"
        ),
        OfflineTemplateItem(
            id = "bio_short_ig",
            title = "IG / Shorts Bio — Creator",
            category = "Channel Bio",
            body = "Helping creators grow faster with crisp scripts & SEO.\nDaily tips • Templates • Tutorials\nGrab free resources below 👇"
        ),
        OfflineTemplateItem(
            id = "bio_edu",
            title = "Channel Bio — Finance / Education",
            category = "Channel Bio",
            body = "Breaking down complex ideas into simple 5-minute lessons.\nActionable strategies • Real examples • Weekly uploads\nSubscribe & learn one smart thing every day!"
        )
    )

    // 1. Hashtag Counter & Cleaner
    fun cleanAndCountHashtags(rawInput: String): HashtagCleanResult {
        val rawTokens = rawInput
            .replace("\n", " ")
            .replace(",", " ")
            .replace(";", " ")
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val seen = LinkedHashSet<String>()
        val cleaned = mutableListOf<String>()
        var duplicates = 0

        for (token in rawTokens) {
            val stripped = token.trimStart('#').replace(Regex("""[^\p{L}\p{N}_]"""), "")
            if (stripped.isBlank()) continue
            val normalized = "#$stripped"
            val key = normalized.lowercase(Locale.ROOT)
            if (seen.add(key)) {
                cleaned.add(normalized)
            } else {
                duplicates++
            }
        }

        return HashtagCleanResult(
            cleanedTags = cleaned,
            removedDuplicates = duplicates,
            totalCount = cleaned.size,
            overLimit = cleaned.size > 30,
            formattedSpace = cleaned.joinToString(" "),
            formattedComma = cleaned.joinToString(", ")
        )
    }

    // 2. Script Timer (Length Calc)
    fun calculateScriptTimer(rawScript: String): ScriptTimerResult {
        val trimmed = rawScript.trim()
        val words = if (trimmed.isBlank()) 0 else trimmed.split(Regex("""\s+""")).count { it.isNotBlank() }
        val chars = trimmed.length

        // Standard narration paces: Slow 110 WPM, Normal 140 WPM, Fast 175 WPM
        val slowSec = if (words == 0) 0 else ceil((words / 110.0) * 60.0).toInt()
        val normalSec = if (words == 0) 0 else ceil((words / 140.0) * 60.0).toInt()
        val fastSec = if (words == 0) 0 else ceil((words / 175.0) * 60.0).toInt()

        val fitsShorts = normalSec in 1..59
        val badge = when {
            words == 0 -> "Add script to estimate"
            normalSec < 60 -> "Fits Shorts / Reels (<60s)"
            normalSec <= 180 -> "Short-Form / Mid Video"
            else -> "Long-Form Video"
        }

        return ScriptTimerResult(
            wordCount = words,
            charCount = chars,
            slowSeconds = slowSec,
            normalSeconds = normalSec,
            fastSeconds = fastSec,
            fitsShorts = fitsShorts,
            formatBadge = badge
        )
    }

    fun formatDurationMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    // 3. Char & Line Counter
    fun countCharsAndLines(rawText: String): CharLineCounterResult {
        val chars = rawText.length
        val noSpaces = rawText.count { !it.isWhitespace() }
        val words = if (rawText.isBlank()) 0 else rawText.trim().split(Regex("""\s+""")).count { it.isNotBlank() }
        val lines = if (rawText.isEmpty()) 0 else rawText.split("\n").size

        return CharLineCounterResult(
            charCount = chars,
            charNoSpaces = noSpaces,
            wordCount = words,
            lineCount = lines,
            ytTitleProgress = (chars / 100f).coerceIn(0f, 1f),
            ytTitleExceeded = chars > 100,
            ytDescProgress = (chars / 5000f).coerceIn(0f, 1f),
            ytDescExceeded = chars > 5000,
            igBioProgress = (chars / 150f).coerceIn(0f, 1f),
            igBioExceeded = chars > 150
        )
    }

    // 5. YouTube Timestamp Validator
    fun validateTimestamps(rawInput: String): TimestampValidationResult {
        val lines = rawInput
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) {
            return TimestampValidationResult(
                checks = emptyList(),
                chapterCount = 0,
                startsAtZero = false,
                strictlyAscending = false,
                meetsMinCount = false,
                meetsMinGap = false,
                allPassed = false,
                summary = "Paste your YouTube chapters (one per line) to validate."
            )
        }

        val timestampRegex = Regex("""^((?:\d{1,2}:)?\d{1,2}:\d{2})\s*[-–—:|]?\s*(.*)$""")
        val checks = mutableListOf<TimestampLineCheck>()
        var prevSeconds: Int? = null
        var startsAtZero = false
        var strictlyAscending = true
        var meetsMinGap = true
        var validCount = 0

        lines.forEachIndexed { index, line ->
            val match = timestampRegex.find(line)
            if (match == null) {
                strictlyAscending = false
                checks.add(
                    TimestampLineCheck(
                        lineNumber = index + 1,
                        rawLine = line,
                        seconds = null,
                        label = "",
                        isValid = false,
                        issue = "Missing valid timestamp (use 00:00 Title)."
                    )
                )
            } else {
                val ts = match.groupValues[1]
                val label = match.groupValues[2].trim()
                val sec = parseTimestampSeconds(ts)
                val issues = mutableListOf<String>()

                if (sec == null) {
                    issues.add("Invalid time value (seconds must be 00–59).")
                } else {
                    if (index == 0) {
                        startsAtZero = sec == 0
                        if (sec != 0) issues.add("First chapter must start at 00:00.")
                    }
                    if (prevSeconds != null) {
                        when {
                            sec <= prevSeconds!! -> {
                                strictlyAscending = false
                                issues.add("Must be after previous timestamp (${formatDurationMmSs(prevSeconds!!)}).")
                            }
                            sec - prevSeconds!! < 10 -> {
                                meetsMinGap = false
                                issues.add("Gap is only ${sec - prevSeconds!!}s (min 10s required).")
                            }
                        }
                    }
                    prevSeconds = sec
                    validCount++
                }
                if (label.isBlank()) {
                    issues.add("Add a chapter title after $ts.")
                }
                checks.add(
                    TimestampLineCheck(
                        lineNumber = index + 1,
                        rawLine = line,
                        seconds = sec,
                        label = label,
                        isValid = issues.isEmpty(),
                        issue = issues.takeIf { it.isNotEmpty() }?.joinToString(" ")
                    )
                )
            }
        }

        val meetsMinCount = validCount >= 3
        val allPassed = startsAtZero && strictlyAscending && meetsMinCount && meetsMinGap && checks.all { it.isValid }
        val summary = when {
            allPassed -> "All YouTube chapter rules passed ($validCount chapters ready)."
            !startsAtZero -> "First chapter must start at 00:00."
            !meetsMinCount -> "Add at least 3 chapters (found $validCount)."
            !strictlyAscending -> "Fix timestamp order so every chapter ascends."
            !meetsMinGap -> "Ensure at least a 10-second gap between chapters."
            else -> "Review highlighted lines above before publishing."
        }

        return TimestampValidationResult(
            checks = checks,
            chapterCount = validCount,
            startsAtZero = startsAtZero,
            strictlyAscending = strictlyAscending,
            meetsMinCount = meetsMinCount,
            meetsMinGap = meetsMinGap,
            allPassed = allPassed,
            summary = summary
        )
    }

    private fun parseTimestampSeconds(raw: String): Int? {
        val parts = raw.split(":").map { it.toIntOrNull() ?: return null }
        return when (parts.size) {
            2 -> {
                val (m, s) = parts
                if (s !in 0..59 || m < 0) null else m * 60 + s
            }
            3 -> {
                val (h, m, s) = parts
                if (m !in 0..59 || s !in 0..59 || h < 0) null else h * 3600 + m * 60 + s
            }
            else -> null
        }
    }

    // 7. Word & Keyword Density Analyzer
    fun analyzeKeywordDensity(rawText: String, topLimit: Int = 15): KeywordDensityResult {
        val allWords = Regex("""[\p{L}\p{N}']+""")
            .findAll(rawText.lowercase(Locale.ROOT))
            .map { it.value.trim('\'') }
            .filter { it.length >= 2 }
            .toList()

        if (allWords.isEmpty()) {
            return KeywordDensityResult(0, 0, 0, emptyList())
        }

        val meaningful = allWords.filter { it !in STOP_WORDS && !it.all(Char::isDigit) }
        val freq = meaningful.groupingBy { it }.eachCount()
        val denominator = allWords.size.coerceAtLeast(1)

        val top = freq.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(topLimit)
            .map { (word, count) ->
                val pct = ((count.toDouble() / denominator) * 1000.0).roundToInt() / 10.0
                KeywordDensityItem(word = word, count = count, densityPercent = pct)
            }

        return KeywordDensityResult(
            totalWords = allWords.size,
            analyzedWords = meaningful.size,
            uniqueWords = freq.size,
            topWords = top
        )
    }

    // 8. Text Case & Cleaner
    fun transformTextCaseAndClean(rawInput: String, mode: TextCaseMode): String {
        // Strip zero-width, BOM, soft-hyphen, replacement chars, normalize NBSP & CRLF
        var cleaned = rawInput
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace('\u00A0', ' ')
            .replace(Regex("""[\u200B-\u200F\u202A-\u202E\u2060\uFEFF\uFFFD\u00AD]"""), "")

        // Collapse multiple horizontal spaces & trim each line
        cleaned = cleaned.lines()
            .joinToString("\n") { line ->
                line.replace(Regex("""[ \t]{2,}"""), " ").trim()
            }

        // Collapse 3+ consecutive newlines down to single blank line
        cleaned = cleaned.replace(Regex("""\n{3,}"""), "\n\n").trim()

        return when (mode) {
            TextCaseMode.CLEAN -> cleaned
            TextCaseMode.UPPER -> cleaned.uppercase(Locale.getDefault())
            TextCaseMode.LOWER -> cleaned.lowercase(Locale.getDefault())
            TextCaseMode.TITLE -> toTitleCase(cleaned)
            TextCaseMode.SENTENCE -> toSentenceCase(cleaned)
        }
    }

    private fun toTitleCase(text: String): String {
        val sb = StringBuilder(text.length)
        var capitalizeNext = true
        for (ch in text) {
            when {
                ch.isLetter() -> {
                    sb.append(if (capitalizeNext) ch.titlecaseChar() else ch.lowercaseChar())
                    capitalizeNext = false
                }
                ch.isWhitespace() || ch in "-_/|([{:" -> {
                    sb.append(ch)
                    capitalizeNext = true
                }
                else -> {
                    sb.append(ch)
                    capitalizeNext = false
                }
            }
        }
        return sb.toString()
    }

    private fun toSentenceCase(text: String): String {
        val sb = StringBuilder(text.length)
        var capitalizeNext = true
        for (ch in text) {
            when {
                ch.isLetter() -> {
                    sb.append(if (capitalizeNext) ch.titlecaseChar() else ch.lowercaseChar())
                    capitalizeNext = false
                }
                ch in ".!?\n" -> {
                    sb.append(ch)
                    capitalizeNext = true
                }
                else -> {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }
}
