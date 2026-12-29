package com.example.data.ai

import kotlin.math.roundToInt

/**
 * Pure offline creator growth analysis & builder engines for the 3 new Studio tools:
 * 1) Script Duration & Pace Checker (Hindi + English WPM)
 * 2) Hook & Title Analyzer (Strength, Curiosity, Mobile Truncation Preview)
 * 3) Description & Hashtag Builder (Reusable YT/IG Templates + Social Links + CTA Presets)
 */
object CreatorGrowthToolsEngine {

    // -------------------------------------------------------------------------
    // 1. Script Duration & Pace Checker
    // -------------------------------------------------------------------------
    data class PaceResult(
        val wordCount: Int,
        val sentenceCount: Int,
        val avgWordsPerSentence: Double,
        val readabilityLabel: String,
        val slowSeconds: Int,
        val normalSeconds: Int,
        val fastSeconds: Int,
        val languageDetected: String,
        val formatFit: String,
        val tip: String
    )

    fun analyzeScriptPace(rawScript: String, languageMode: String = "Auto"): PaceResult {
        val text = rawScript.trim()
        if (text.isBlank()) {
            return PaceResult(
                wordCount = 0,
                sentenceCount = 0,
                avgWordsPerSentence = 0.0,
                readabilityLabel = "Waiting for script",
                slowSeconds = 0,
                normalSeconds = 0,
                fastSeconds = 0,
                languageDetected = languageMode,
                formatFit = "Paste a script to check fit",
                tip = "Aim for 130–160 words for a crisp 60-second Short or Reel."
            )
        }
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val wordCount = words.size
        val sentences = text.split(Regex("[.!?।\\n]+")).map { it.trim() }.filter { it.length >= 3 }
        val sentenceCount = sentences.size.coerceAtLeast(1)
        val avgWords = wordCount.toDouble() / sentenceCount.toDouble()

        val devanagariChars = text.count { it in '\u0900'..'\u097F' }
        val detectedHindi = when (languageMode.lowercase()) {
            "hindi" -> true
            "english" -> false
            else -> devanagariChars > (text.length * 0.12)
        }
        val langLabel = if (detectedHindi) "Hindi / Hinglish" else "English"

        // Realistic creator speaking rates (words per minute)
        val slowWpm = if (detectedHindi) 110.0 else 120.0
        val normalWpm = if (detectedHindi) 138.0 else 148.0
        val fastWpm = if (detectedHindi) 168.0 else 178.0

        val slowSec = ((wordCount / slowWpm) * 60.0).roundToInt().coerceAtLeast(1)
        val normalSec = ((wordCount / normalWpm) * 60.0).roundToInt().coerceAtLeast(1)
        val fastSec = ((wordCount / fastWpm) * 60.0).roundToInt().coerceAtLeast(1)

        val readability = when {
            avgWords <= 11.0 -> "Crisp & Punchy"
            avgWords <= 17.0 -> "Balanced"
            avgWords <= 24.0 -> "Slightly Dense"
            else -> "Long Sentences — Split"
        }

        val formatFit = when {
            normalSec <= 35 -> "Ideal for Fast Short / Reel (≤35s)"
            normalSec <= 60 -> "Fits YouTube Shorts (≤60s)"
            normalSec <= 90 -> "Fits Instagram Reel (≤90s)"
            normalSec <= 240 -> "Mini Video (2–4 min)"
            normalSec <= 600 -> "Sweet-Spot Long-Form (4–10 min)"
            else -> "Deep-Dive Long-Form (10+ min)"
        }

        val tip = when {
            avgWords > 20.0 -> "Break long sentences into shorter punchy beats to boost viewer retention."
            normalSec in 55..70 -> "Slightly trim ~10–15 words so your Short safely stays under 60 seconds."
            normalSec < 20 -> "Great for a hook or teaser! Add 1 concrete example for higher watch time."
            else -> "Pacing looks natural for $langLabel delivery. Pause 0.5s after your opening hook."
        }

        return PaceResult(
            wordCount = wordCount,
            sentenceCount = sentenceCount,
            avgWordsPerSentence = (avgWords * 10.0).roundToInt() / 10.0,
            readabilityLabel = readability,
            slowSeconds = slowSec,
            normalSeconds = normalSec,
            fastSeconds = fastSec,
            languageDetected = langLabel,
            formatFit = formatFit,
            tip = tip
        )
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return if (m > 0) "${m}m ${s.toString().padStart(2, '0')}s" else "${s}s"
    }

    // -------------------------------------------------------------------------
    // 2. Hook & Title Analyzer
    // -------------------------------------------------------------------------
    private val POWER_WORDS = setOf(
        "secret", "mistake", "mistakes", "truth", "stop", "never", "always", "free",
        "viral", "proven", "fast", "hack", "hacks", "simple", "easy", "guide", "tested",
        "shocking", "exposed", "real", "ultimate", "best", "worst", "hidden", "before",
        "money", "earn", "growth", "boost", "fix", "why", "how", "what", "new",
        "sahi", "galti", "sach", "kaise", "kyun", "bhai", "asal", "raaz", "kharab"
    )

    data class HookTitleResult(
        val charCount: Int,
        val wordCount: Int,
        val overallScore: Int,
        val gradeLabel: String,
        val curiosityScore: Int,
        val matchedPowerWords: List<String>,
        val hasNumber: Boolean,
        val hasQuestionOrHook: Boolean,
        val mobilePreview: String,
        val isTruncatedOnMobile: Boolean,
        val suggestions: List<String>
    )

    fun analyzeHookOrTitle(rawInput: String): HookTitleResult {
        val clean = rawInput.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) {
            return HookTitleResult(
                charCount = 0,
                wordCount = 0,
                overallScore = 0,
                gradeLabel = "Enter a title or hook",
                curiosityScore = 0,
                matchedPowerWords = emptyList(),
                hasNumber = false,
                hasQuestionOrHook = false,
                mobilePreview = "",
                isTruncatedOnMobile = false,
                suggestions = listOf("Include a specific outcome, number, or curiosity gap in the first 50 characters.")
            )
        }

        val chars = clean.length
        val tokens = clean.lowercase().split(Regex("[^a-z0-9\\u0900-\\u097F]+")).filter { it.isNotBlank() }
        val wordCount = tokens.size
        val matchedPower = tokens.filter { it in POWER_WORDS }.distinct()
        val hasNumber = Regex("\\d").containsMatchIn(clean)
        val hasQuestion = clean.contains("?") || tokens.any { it in setOf("why", "how", "what", "when", "kaise", "kyun", "kya") }
        val hasContrast = clean.contains("vs", ignoreCase = true) || clean.contains("without", ignoreCase = true) || clean.contains("not", ignoreCase = true) || clean.contains("bina", ignoreCase = true)

        var score = 38
        if (chars in 35..65) score += 20
        else if (chars in 20..80) score += 10
        else score -= 6

        if (matchedPower.isNotEmpty()) score += (matchedPower.size * 9).coerceAtMost(22)
        if (hasNumber) score += 10
        if (hasQuestion) score += 8
        if (hasContrast) score += 6
        if (clean == clean.uppercase() && chars > 10) score -= 12

        val finalScore = score.coerceIn(10, 100)
        val curiosity = (25 + (if (hasQuestion) 25 else 0) + (if (hasContrast) 18 else 0) + (matchedPower.size * 10) + (if (hasNumber) 10 else 0)).coerceIn(10, 100)

        val grade = when {
            finalScore >= 82 -> "Strong High-CTR"
            finalScore >= 65 -> "Solid — Minor Polish"
            finalScore >= 45 -> "Average — Needs Hook"
            else -> "Weak — Rewrite Hook"
        }

        val truncated = chars > 58
        val mobilePreview = if (truncated) clean.take(55).trimEnd() + "..." else clean

        val tips = mutableListOf<String>()
        if (chars > 65) tips += "Trim to under 60 chars so key words stay visible on mobile feeds."
        if (chars < 24) tips += "Add a specific benefit or context word to make the promise clearer."
        if (matchedPower.isEmpty()) tips += "Try 1 strong trigger word (e.g., Mistake, Proven, Truth, Secret, Fix)."
        if (!hasNumber) tips += "Adding a concrete number (e.g., 3 Mistakes, 7 Days) boosts clarity & CTR."
        if (!hasQuestion && !hasContrast) tips += "Open a curiosity loop using a 'Why/How' angle or a bold contrast ('without...')."
        if (clean == clean.uppercase() && chars > 10) tips += "Avoid ALL CAPS — use Title Case or highlight just 1–2 power words."
        if (tips.isEmpty()) tips += "Sharp length, strong power words, and clear mobile preview. Ready to test!"

        return HookTitleResult(
            charCount = chars,
            wordCount = wordCount,
            overallScore = finalScore,
            gradeLabel = grade,
            curiosityScore = curiosity,
            matchedPowerWords = matchedPower,
            hasNumber = hasNumber,
            hasQuestionOrHook = hasQuestion,
            mobilePreview = mobilePreview,
            isTruncatedOnMobile = truncated,
            suggestions = tips.take(4)
        )
    }

    // -------------------------------------------------------------------------
    // 3. Description & Hashtag Builder
    // -------------------------------------------------------------------------
    enum class DescPlatformPreset(val label: String, val maxHashtags: Int) {
        YOUTUBE("YouTube Video", 15),
        YOUTUBE_SHORTS("YouTube Shorts", 5),
        INSTAGRAM("Instagram Reel", 20)
    }

    val CTA_PRESETS = listOf(
        "Subscribe & turn on notifications so you never miss the next creator breakdown!",
        "Comment 'GUIDE' below and I'll pin the exact checklist for you.",
        "Save this post for your next upload and share it with a creator friend!",
        "Watch the next video on screen to double your retention today."
    )

    fun buildDescriptionAndTags(
        hookSummary: String,
        ctaText: String,
        rawHashtags: String,
        instagramUrl: String,
        youtubeUrl: String,
        businessEmail: String,
        preset: DescPlatformPreset,
        includeDisclaimer: Boolean
    ): String {
        val cleanTags = rawHashtags
            .split(Regex("[\\s,;\\n]+"))
            .map { it.trim().trimStart('#').replace(Regex("[^a-zA-Z0-9_\\u0900-\\u097F]"), "") }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }
            .take(preset.maxHashtags)
            .map { "#$it" }

        val sb = StringBuilder()
        val hook = hookSummary.trim().ifBlank { "In this video, we break down practical steps you can apply right away." }
        sb.appendLine(hook)
        sb.appendLine()

        if (ctaText.isNotBlank()) {
            sb.appendLine("▶ ${ctaText.trim()}")
            sb.appendLine()
        }

        val socials = buildList {
            if (youtubeUrl.isNotBlank()) add("YouTube: ${youtubeUrl.trim()}")
            if (instagramUrl.isNotBlank()) add("Instagram: ${instagramUrl.trim()}")
            if (businessEmail.isNotBlank()) add("Business Inquiries: ${businessEmail.trim()}")
        }
        if (socials.isNotEmpty()) {
            sb.appendLine("━━━━━━━━━━━━━━━━━━")
            sb.appendLine("Connect With Me:")
            socials.forEach { sb.appendLine("• $it") }
            sb.appendLine()
        }

        if (includeDisclaimer) {
            sb.appendLine("Disclaimer: This content is for educational and informational purposes only.")
            sb.appendLine()
        }

        if (cleanTags.isNotEmpty()) {
            sb.append(cleanTags.joinToString(" "))
        }
        return sb.toString().trim()
    }
}
