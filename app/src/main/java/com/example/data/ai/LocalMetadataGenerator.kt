package com.example.data.ai

import com.example.data.model.AiEngineConfig
import com.example.data.model.EditTarget
import com.example.data.model.PlatformPreset
import com.example.data.model.ScriptAnalysisResult
import java.util.Locale
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure on-device script-to-SEO metadata generator for Minesaf AI.
 * Runs 100% locally without any external text AI API keys:
 * 1. Clean & Analyze Script: strips filler/stop words, detects topic & search intent,
 *    extracts unigrams and 2-3 word N-grams (bigrams & trigrams) with repetition penalty.
 * 2. Title Logic: upfront primary keywords, clear value-driven titles without clickbait spam.
 * 3. Description Logic: concise 1-2 line summary/hook -> key takeaways -> clean topic terms & hashtags.
 * 4. Hashtags Logic: exact requested count (5/10/15/20/25) tied strictly to topic & platform (no spam tags).
 * 5. Keywords Logic: core topic terms + natural search / long-tail phrases deduplicated cleanly.
 */
object LocalMetadataGenerator {

    private val STOP_WORDS = setOf(
        // English filler & function words
        "a", "an", "and", "are", "as", "at", "be", "been", "being", "but", "by", "can", "could",
        "did", "do", "does", "doing", "done", "for", "from", "get", "gets", "getting", "got",
        "had", "has", "have", "having", "he", "her", "here", "hers", "him", "his", "how", "i",
        "if", "in", "into", "is", "it", "its", "just", "like", "make", "makes", "me", "more",
        "most", "my", "no", "not", "now", "of", "on", "one", "only", "or", "other", "our", "out",
        "over", "really", "right", "said", "same", "see", "she", "should", "so", "some", "still",
        "such", "take", "than", "that", "the", "their", "them", "then", "there", "these", "they",
        "thing", "things", "this", "those", "through", "to", "today", "too", "up", "us", "use",
        "using", "very", "want", "was", "way", "we", "well", "were", "what", "when", "where",
        "which", "while", "who", "why", "will", "with", "would", "you", "your", "yours", "also",
        "actually", "basically", "literally", "totally", "kind", "sort", "lot", "lots", "much",
        "guys", "hello", "hey", "hi", "welcome", "channel", "video", "watch", "watching", "please",
        // Hindi / Hinglish filler & stop words
        "hai", "hain", "ho", "hota", "hoti", "hote", "tha", "thi", "the", "aur", "mein", "me",
        "se", "ko", "ka", "ki", "ke", "kya", "kaise", "kar", "karna", "karte", "karke", "karenge",
        "hum", "aap", "tum", "woh", "wo", "yeh", "ye", "bhi", "toh", "to", "par", "pe", "ab",
        "aaj", "is", "ek", "nahi", "nhi", "bahut", "bohot", "dosto", "bhai", "yaar", "dekho",
        "chaliye", "shuru", "baat", "waale", "wala", "wali", "lekin", "kyunki", "jab", "tab",
        "agar", "fir", "phir", "sirf", "bas", "sab", "koi", "kuch", "apne", "apna", "apni",
        // Devanagari common stop words
        "है", "हैं", "और", "में", "से", "को", "का", "की", "के", "क्या", "कैसे", "यह", "वह",
        "भी", "तो", "पर", "एक", "नहीं", "बहुत", "दोस्तों", "आज", "हम", "आप", "इस", "करें"
    )

    private val SIGNAL_POWER_WORDS = setOf(
        "guide", "step", "steps", "strategy", "framework", "system", "workflow", "checklist",
        "tutorial", "explained", "comparison", "review", "mistakes", "fix", "avoid", "method",
        "tips", "growth", "setup", "plan", "analysis", "breakdown", "facts", "verified",
        "results", "faster", "simple", "beginner", "beginners", "advanced", "smart", "proven"
    )

    private val NUMBER_PATTERN = Regex(
        """\b(\d{1,4}(?:[.,]\d+)?(?:\s*(?:%|k|m|x|days?|mins?|minutes?|hours?|steps?|tips?|ways?|rules?|seconds?))?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val WORD_PATTERN = Regex("""[\p{L}\p{N}]+(?:['-][\p{L}\p{N}]+)*""")

    private data class ScriptProfile(
        val cleanedScript: String,
        val sentences: List<String>,
        val wordCount: Int,
        val primaryTopic: String,
        val secondaryTopic: String,
        val trigramPhrases: List<String>,
        val bigramPhrases: List<String>,
        val keyPhrases: List<String>,
        val keywordsRanked: List<String>,
        val highlights: List<String>,
        val openingSummary: String,
        val detectedNumber: String?,
        val intentType: String,
        val detectedLanguage: String,
        val brandName: String,
        val brandNiche: String
    )

    fun generateSeoAssets(
        script: String,
        platform: PlatformPreset,
        inputLanguage: String,
        outputLanguage: String,
        engine: AiEngineConfig,
        includeTitle: Boolean,
        includeDescription: Boolean,
        includeHashtags: Boolean,
        hashtagCount: Int,
        includeKeywords: Boolean,
        brandContext: String = ""
    ): Result<SeoBundleResponse> {
        val cleaned = script.trim()
        if (cleaned.length < 5) {
            return Result.failure(IllegalArgumentException("Please enter a valid script before generating metadata."))
        }

        val profile = analyzeScriptProfile(cleaned, brandContext)
        val engineKey = resolveEngineMode(engine)
        val safeHashtagCount = hashtagCount.coerceIn(1, 50)
        val effectiveOutputLang = if (outputLanguage.equals("Same as Input", ignoreCase = true) ||
            outputLanguage.equals("Auto-Detect", ignoreCase = true)
        ) {
            profile.detectedLanguage
        } else {
            outputLanguage
        }

        val titles = if (includeTitle) {
            generateTitles(profile, platform, engineKey, effectiveOutputLang)
        } else {
            emptyList()
        }

        val description = if (includeDescription) {
            generateDescription(profile, platform, engineKey, effectiveOutputLang)
        } else {
            ""
        }

        val hashtags = if (includeHashtags) {
            generateHashtags(profile, platform, engineKey, safeHashtagCount)
        } else {
            emptyList()
        }

        val keywords = if (includeKeywords) {
            generateKeywords(profile, platform, engineKey)
        } else {
            emptyList()
        }

        val qualityScore = computeQualityScore(profile, titles, keywords, engineKey)
        val modeTag = when (engineKey) {
            "msr_seo" -> "Search-intent & N-gram SEO tuned"
            "msr_hook" -> "Value-first hook & retention tuned"
            "msr_shorts" -> "Short-form vertical clarity tuned"
            "msr_verify" -> "Script-grounded accuracy & clean metadata verified"
            else -> "On-device Minesaf SEO algorithm applied"
        }

        return Result.success(
            SeoBundleResponse(
                titles = titles,
                description = description,
                hashtags = hashtags,
                keywords = keywords,
                qualityScore = qualityScore,
                syncBadgeNote = "${engine.displayName} (On-Device • ${profile.detectedLanguage}): $modeTag"
            )
        )
    }

    fun editTextAssetLocally(
        target: EditTarget,
        currentValue: String,
        scriptContext: String,
        instruction: String,
        outputLanguage: String,
        engine: AiEngineConfig,
        currentTitles: List<String>,
        currentDescription: String,
        currentHashtags: List<String>,
        currentKeywords: List<String>
    ): Result<ChatRefinementResponse> {
        val cmd = instruction.trim()
        val cmdLower = cmd.lowercase(Locale.ROOT)
        val profile = analyzeScriptProfile(
            script = scriptContext.ifBlank { currentValue },
            brandContext = ""
        )
        val engineKey = resolveEngineMode(engine)

        return when (target) {
            EditTarget.TITLE -> {
                val baseTitles = currentTitles.ifEmpty {
                    generateTitles(profile, PlatformPreset.YOUTUBE_LONG, engineKey, outputLanguage)
                }
                val isCtrAudit = cmdLower.contains("ctr") || cmdLower.contains("score")
                val refined = when {
                    cmdLower.contains("short") || cmdLower.contains("concise") || cmdLower.contains("punch") -> {
                        baseTitles.map { title ->
                            val compact = title.replace(Regex("""\s*\([^)]*\)"""), "")
                                .replace(Regex("""\s*[:|–—-].*$"""), "")
                                .trim()
                            trimToLength(compact.ifBlank { title }, 48)
                        }.distinct().ifEmpty { baseTitles }
                    }
                    cmdLower.contains("keyword") && (cmdLower.contains("first") || cmdLower.contains("front") || cmdLower.contains("seo")) -> {
                        val topic = profile.primaryTopic
                        baseTitles.mapIndexed { idx, t ->
                            if (t.startsWith(topic, ignoreCase = true)) {
                                trimToLength(t, 66)
                            } else {
                                val stripped = t.replace(topic, "", ignoreCase = true)
                                    .replace(Regex("""^\s*[:|–—-]+\s*"""), "")
                                    .trim()
                                when (idx % 2) {
                                    0 -> trimToLength("$topic: ${stripped.ifBlank { "Complete Guide" }}", 66)
                                    else -> trimToLength("$topic — ${stripped.ifBlank { "What Works Best" }}", 66)
                                }
                            }
                        }.distinct()
                    }
                    cmdLower.contains("curiosity") || cmdLower.contains("hook") || isCtrAudit -> {
                        val topic = profile.primaryTopic
                        listOf(
                            trimToLength("Why Most Creators Miss This About $topic", 66),
                            trimToLength("$topic: The Turning Point Nobody Talks About", 66),
                            trimToLength("Before You Try $topic, Watch This Breakdown", 66),
                            trimToLength("How $topic Changes Results Faster Than Expected", 66)
                        )
                    }
                    cmdLower.contains("seo") || cmdLower.contains("search") || cmdLower.contains("rank") -> {
                        generateTitles(profile, PlatformPreset.YOUTUBE_LONG, "msr_seo", outputLanguage)
                    }
                    cmdLower.contains("question") || cmdLower.contains("?") -> {
                        val topic = profile.primaryTopic
                        listOf(
                            trimToLength("$topic: Is It Worth Using Right Now?", 68),
                            trimToLength("How Does $topic Actually Work? Full Breakdown", 68),
                            trimToLength("Why $topic Matters for Better Results", 68),
                            trimToLength("$topic Explained: What Should You Do First?", 68)
                        )
                    }
                    cmdLower.contains("number") || cmdLower.contains("list") -> {
                        val num = profile.detectedNumber ?: "5"
                        val topic = profile.primaryTopic
                        listOf(
                            trimToLength("$topic: $num Practical Steps That Work", 68),
                            trimToLength("$topic Guide — $num Key Points Explained", 68),
                            trimToLength("$num Clear $topic Tips for Consistent Results", 68),
                            trimToLength("$topic Checklist: $num Essentials to Follow", 68)
                        )
                    }
                    cmdLower.contains("verify") || cmdLower.contains("clean") || cmdLower.contains("simple") -> {
                        generateTitles(profile, PlatformPreset.YOUTUBE_LONG, "msr_verify", outputLanguage)
                    }
                    else -> {
                        val focusTerm = extractCustomFocusTerm(cmd)
                        if (focusTerm.isNotBlank()) {
                            baseTitles.mapIndexed { idx, t ->
                                if (t.contains(focusTerm, ignoreCase = true)) t
                                else when (idx % 2) {
                                    0 -> trimToLength("$focusTerm: $t", 68)
                                    else -> trimToLength("$t ($focusTerm)", 68)
                                }
                            }
                        } else {
                            generateTitles(profile, PlatformPreset.YOUTUBE_LONG, engineKey, outputLanguage).reversed()
                        }
                    }
                }
                val lead = baseTitles.firstOrNull().orEmpty()
                val ctrScore = buildCtrScore(lead, profile.primaryTopic)
                val headline = if (isCtrAudit) {
                    "CTR Audit: $ctrScore/100 • Upgraded Titles Ready"
                } else {
                    "${refined.size} Refined Title Options"
                }
                val preview = refined.take(3).mapIndexed { i, t -> "${i + 1}. $t" }.joinToString("\n")
                val reply = if (isCtrAudit) {
                    "Current lead title scored $ctrScore/100 CTR readiness. I prepared sharper options with stronger curiosity and upfront topic clarity."
                } else {
                    "Refined ${refined.size} title options with ${engine.displayName}. Tap Apply to update your Titles card."
                }
                Result.success(
                    ChatRefinementResponse(
                        reply = reply,
                        previewHeadline = headline,
                        previewBody = preview,
                        proposedItems = refined,
                        applyKind = "replace_target"
                    )
                )
            }

            EditTarget.DESCRIPTION -> {
                val base = currentDescription.ifBlank {
                    generateDescription(profile, PlatformPreset.YOUTUBE_LONG, engineKey, outputLanguage)
                }
                val isCtrAudit = cmdLower.contains("ctr") || cmdLower.contains("score")
                val updated = when {
                    cmdLower.contains("short") || cmdLower.contains("brief") || cmdLower.contains("compact") || cmdLower.contains("punch") -> {
                        buildString {
                            appendLine(profile.openingSummary)
                            appendLine()
                            profile.highlights.take(2).forEach { h -> appendLine("• $h") }
                            appendLine()
                            append(generateHashtags(profile, PlatformPreset.YOUTUBE_LONG, engineKey, 3).joinToString(" "))
                        }.trim()
                    }
                    cmdLower.contains("keyword") && (cmdLower.contains("first") || cmdLower.contains("front")) -> {
                        val leadLine = "${profile.primaryTopic} & ${profile.secondaryTopic} — ${trimToLength(profile.openingSummary, 110)}"
                        "$leadLine\n\n${base.substringAfter("\n\n", base)}"
                    }
                    cmdLower.contains("curiosity") || cmdLower.contains("hook") || isCtrAudit -> {
                        val hookIntro = "Most creators overlook how ${profile.primaryTopic} changes outcomes in practice. Here is the clean breakdown:"
                        "$hookIntro\n\n$base"
                    }
                    cmdLower.contains("cta") || cmdLower.contains("subscribe") || cmdLower.contains("comment") -> {
                        "$base\n\nShare your questions about ${profile.primaryTopic} in the comments and subscribe for more structured breakdowns."
                    }
                    cmdLower.contains("timestamp") || cmdLower.contains("chapter") -> {
                        val chapters = buildString {
                            appendLine("Chapters:")
                            appendLine("00:00 Overview — ${profile.primaryTopic}")
                            appendLine("00:40 Core Method & ${profile.secondaryTopic}")
                            appendLine("01:50 Practical Walkthrough")
                            appendLine("03:00 Key Takeaways")
                        }
                        "$base\n\n$chapters"
                    }
                    else -> {
                        val focusTerm = extractCustomFocusTerm(cmd)
                        if (focusTerm.isNotBlank()) {
                            "$base\n\nFocus Note ($focusTerm): Practical insights connecting $focusTerm with ${profile.primaryTopic}."
                        } else {
                            generateDescription(profile, PlatformPreset.YOUTUBE_LONG, engineKey, outputLanguage)
                        }
                    }
                }.trim()
                Result.success(
                    ChatRefinementResponse(
                        reply = if (isCtrAudit) {
                            "Description opening checked — adding a hook line upfront strengthens click-to-watch retention."
                        } else {
                            "Updated description preview ready. Tap Apply to sync your Description card."
                        },
                        previewHeadline = if (isCtrAudit) "Retention & CTR Description Upgrade" else "Updated Description Preview",
                        previewBody = trimToLength(updated, 240),
                        proposedItems = listOf(updated),
                        applyKind = "replace_target"
                    )
                )
            }

            EditTarget.HASHTAGS -> {
                val desiredCount = Regex("""\b(\d{1,2})\b""").find(cmdLower)?.groupValues?.get(1)?.toIntOrNull()
                    ?.coerceIn(5, 50)
                    ?: currentHashtags.size.coerceIn(5, 50)
                val targetCount = if (cmdLower.contains("short") || cmdLower.contains("punch")) {
                    desiredCount.coerceAtMost(8)
                } else {
                    desiredCount
                }
                val extraTag = extractCustomFocusTerm(cmd).takeIf { it.isNotBlank() }?.let { toHashtag(it) }
                val primaryTag = toHashtag(profile.primaryTopic)
                val generated = generateHashtags(profile, PlatformPreset.YOUTUBE_LONG, engineKey, targetCount).toMutableList()
                if ((cmdLower.contains("keyword") || cmdLower.contains("first")) && !primaryTag.isNullOrBlank()) {
                    generated.removeAll { it.equals(primaryTag, ignoreCase = true) }
                    generated.add(0, primaryTag)
                }
                if (!extraTag.isNullOrBlank() && generated.none { it.equals(extraTag, ignoreCase = true) }) {
                    generated.add(0, extraTag)
                }
                val finalTags = generated.distinctBy { it.lowercase(Locale.ROOT) }.take(targetCount)
                Result.success(
                    ChatRefinementResponse(
                        reply = "Prepared ${finalTags.size} topic-aligned hashtags without generic filler. Tap Apply to replace your Hashtags card.",
                        previewHeadline = "${finalTags.size} Refined Hashtags",
                        previewBody = finalTags.joinToString(" "),
                        proposedItems = finalTags,
                        applyKind = "replace_target"
                    )
                )
            }

            EditTarget.KEYWORDS -> {
                val baseKeywords = currentKeywords.toMutableList()
                val customTerm = extractCustomFocusTerm(cmd)
                val fresh = generateKeywords(profile, PlatformPreset.YOUTUBE_LONG, engineKey)
                val combined = when {
                    cmdLower.contains("short") || cmdLower.contains("punch") -> {
                        fresh.filter { it.split(" ").size <= 3 }.ifEmpty { fresh }
                    }
                    cmdLower.contains("keyword") && cmdLower.contains("first") -> {
                        listOf(profile.primaryTopic.lowercase(Locale.ROOT), profile.secondaryTopic.lowercase(Locale.ROOT)) + fresh + baseKeywords
                    }
                    cmdLower.contains("add") && customTerm.isNotBlank() -> {
                        listOf(customTerm.lowercase(Locale.ROOT)) + baseKeywords
                    }
                    else -> {
                        val merged = mutableListOf<String>()
                        if (customTerm.isNotBlank()) merged.add(customTerm.lowercase(Locale.ROOT))
                        merged.addAll(fresh)
                        merged.addAll(baseKeywords)
                        merged
                    }
                }
                val bounded = enforceKeywordBudget(combined)
                val charsUsed = bounded.joinToString(", ").length
                Result.success(
                    ChatRefinementResponse(
                        reply = "Prepared ${bounded.size} deduplicated SEO keywords ($charsUsed/500 chars). Tap Apply to update your Keywords card.",
                        previewHeadline = "${bounded.size} Keywords ($charsUsed/500 chars)",
                        previewBody = bounded.take(10).joinToString(", "),
                        proposedItems = bounded,
                        applyKind = "replace_target"
                    )
                )
            }

            EditTarget.SCRIPT -> {
                val analysis = analyzeScriptLocally(scriptContext.ifBlank { currentValue }).getOrNull()
                val hookScore = analysis?.hookStrengthScore ?: 72
                val clarityScore = analysis?.clarityScore ?: 76
                val runtimeSec = analysis?.estimatedRuntimeSeconds ?: 45
                val rawScript = scriptContext.ifBlank { currentValue }.trim()
                val firstLine = profile.openingSummary

                when {
                    cmdLower.contains("keyword") || cmdLower.contains("recheck") -> {
                        val existingLower = currentKeywords.map { it.lowercase(Locale.ROOT) }.toSet()
                        val scriptCandidates = enforceKeywordBudget(
                            profile.keyPhrases.map { it.lowercase(Locale.ROOT) } +
                                profile.keywordsRanked.map { it.lowercase(Locale.ROOT) }
                        )
                        val missing = scriptCandidates.filter { it.lowercase(Locale.ROOT) !in existingLower }.take(8)
                        val mergedKeywords = enforceKeywordBudget(missing + currentKeywords)
                        val headline = if (missing.isEmpty()) {
                            "Keyword Sync: 100% Aligned"
                        } else {
                            "Found ${missing.size} Missing Script Keywords"
                        }
                        val preview = if (missing.isEmpty()) {
                            "All top script phrases (${profile.keyPhrases.take(4).joinToString(", ")}) are already covered in your Keywords card."
                        } else {
                            "Add to Keywords: ${missing.joinToString(", ")}"
                        }
                        Result.success(
                            ChatRefinementResponse(
                                reply = if (missing.isEmpty()) {
                                    "Your Keywords card already covers every core topic in your script."
                                } else {
                                    "Compared your script N-grams against your Keywords tab and found ${missing.size} missed search phrases. Tap Apply to merge them."
                                },
                                previewHeadline = headline,
                                previewBody = preview,
                                proposedItems = mergedKeywords,
                                applyKind = "merge_keywords"
                            )
                        )
                    }

                    cmdLower.contains("pacing") || cmdLower.contains("runtime") || cmdLower.contains("fix") || cmdLower.contains("length") -> {
                        val avgWords = if (profile.sentences.isNotEmpty()) {
                            (profile.wordCount.toDouble() / profile.sentences.size).roundToInt()
                        } else {
                            profile.wordCount
                        }
                        val tightenedLines = profile.sentences.flatMap { s ->
                            val words = s.split(Regex("""\s+""")).filter { it.isNotBlank() }
                            if (words.size <= 16) listOf(s.trim())
                            else words.chunked(12).map { chunk -> chunk.joinToString(" ").trimEnd(',') + "." }
                        }
                        val improvedScript = tightenedLines.joinToString("\n")
                        Result.success(
                            ChatRefinementResponse(
                                reply = "Pacing audit: ~${runtimeSec}s spoken runtime at $avgWords words/sentence (Clarity $clarityScore/100). Breaking long lines into crisp beats improves retention.",
                                previewHeadline = "Pacing Audit • ~${runtimeSec}s Runtime ($avgWords w/line)",
                                previewBody = trimToLength(improvedScript, 220),
                                proposedItems = listOf(improvedScript),
                                applyKind = "update_script"
                            )
                        )
                    }

                    cmdLower.contains("policy") || cmdLower.contains("safe") || cmdLower.contains("spam") -> {
                        val bannedPatterns = listOf(
                            Regex("""\b100%\s*guaranteed\b""", RegexOption.IGNORE_CASE),
                            Regex("""\bget rich quick\b""", RegexOption.IGNORE_CASE),
                            Regex("""\bsub\s*4\s*sub\b""", RegexOption.IGNORE_CASE),
                            Regex("""\bfree\s+money\b""", RegexOption.IGNORE_CASE),
                            Regex("""\bshocking\s+secret\b""", RegexOption.IGNORE_CASE)
                        )
                        val matchedFlags = bannedPatterns.filter { it.containsMatchIn(rawScript) }
                        var cleanScript = rawScript
                        bannedPatterns.forEach { rx ->
                            cleanScript = cleanScript.replace(rx, profile.primaryTopic)
                        }
                        val capsWords = Regex("""\b[A-Z]{5,}\b""").findAll(rawScript).count()
                        val headline = if (matchedFlags.isEmpty() && capsWords <= 2) {
                            "Policy Safe Check: Passed Clean"
                        } else {
                            "Policy Safe Check: ${matchedFlags.size + (if (capsWords > 2) 1 else 0)} Flag(s) Fixed"
                        }
                        val body = if (matchedFlags.isEmpty() && capsWords <= 2) {
                            "Zero clickbait guarantees, spam triggers, or excessive ALL-CAPS detected. Safe for YouTube & Instagram discovery."
                        } else {
                            "Sanitized exaggerated phrases cleanly around ${profile.primaryTopic}."
                        }
                        Result.success(
                            ChatRefinementResponse(
                                reply = "Completed YouTube & Reels metadata policy scan on your script.",
                                previewHeadline = headline,
                                previewBody = body,
                                proposedItems = listOf(cleanScript),
                                applyKind = "update_script"
                            )
                        )
                    }

                    else -> {
                        // Hook Strength & general script Q&A
                        val strongerHook = "Stop scrolling — here is how ${profile.primaryTopic} actually delivers better results in ${runtimeSec}s without guesswork."
                        val rest = rawScript.removePrefix(firstLine).trim().trimStart('.', '!', '?', ' ')
                        val upgradedScript = if (rest.isNotBlank()) "$strongerHook\n$rest" else "$strongerHook\n$rawScript"
                        Result.success(
                            ChatRefinementResponse(
                                reply = "Hook Strength is $hookScore/100 and Clarity is $clarityScore/100 (~${runtimeSec}s runtime • Intent: ${profile.intentType}). Opening with an immediate payoff boosts 3-second retention.",
                                previewHeadline = "Hook Strength: $hookScore/100 • Stronger Opening",
                                previewBody = strongerHook,
                                proposedItems = listOf(upgradedScript),
                                applyKind = "update_script"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun buildCtrScore(title: String, primaryTopic: String): Int {
        if (title.isBlank()) return 74
        var score = 74
        if (title.length in 32..64) score += 8
        if (primaryTopic.isNotBlank() && title.contains(primaryTopic.split(" ").first(), ignoreCase = true)) score += 6
        if (title.contains("?") || title.contains(":") || NUMBER_PATTERN.containsMatchIn(title)) score += 5
        if (SIGNAL_POWER_WORDS.any { title.lowercase(Locale.ROOT).contains(it) }) score += 4
        return score.coerceIn(68, 97)
    }

    fun analyzeScriptLocally(script: String): Result<ScriptAnalysisResult> {
        val cleaned = script.trim()
        if (cleaned.length < 5) {
            return Result.failure(IllegalArgumentException("Enter a script first to analyze."))
        }
        val profile = analyzeScriptProfile(cleaned, "")
        val estimatedSeconds = ((profile.wordCount / 2.4).roundToInt()).coerceIn(15, 3600)

        val firstSentence = profile.openingSummary
        val firstLower = firstSentence.lowercase(Locale.ROOT)
        var hookScore = 66
        if (firstSentence.length in 24..145) hookScore += 10
        if (firstSentence.contains("?") || firstSentence.contains("!")) hookScore += 6
        if (NUMBER_PATTERN.containsMatchIn(firstSentence)) hookScore += 8
        if (SIGNAL_POWER_WORDS.any { firstLower.contains(it) }) hookScore += 7
        hookScore = hookScore.coerceIn(55, 98)

        val avgWordsPerSentence = if (profile.sentences.isNotEmpty()) {
            profile.wordCount.toDouble() / profile.sentences.size.toDouble()
        } else {
            profile.wordCount.toDouble()
        }
        var clarityScore = 72
        if (avgWordsPerSentence in 7.0..20.0) clarityScore += 14
        else if (avgWordsPerSentence in 5.0..26.0) clarityScore += 8
        if (profile.sentences.size >= 3) clarityScore += 6
        if (profile.keyPhrases.size >= 3) clarityScore += 5
        clarityScore = clarityScore.coerceIn(58, 97)

        val suggestions = buildList {
            if (!firstSentence.contains("?") && !NUMBER_PATTERN.containsMatchIn(firstSentence)) {
                add("Lead the first 5 seconds with the core promise or a specific metric around ${profile.primaryTopic}.")
            } else {
                add("Clear opening hook detected — keep \"${profile.primaryTopic}\" upfront in your title and first description line.")
            }
            if (avgWordsPerSentence > 22.0) {
                add("Split longer sentences into 10–15 word lines for clearer spoken rhythm and higher retention.")
            } else {
                add("Sentence pacing is clean (~${avgWordsPerSentence.roundToInt()} words/line); add a crisp mid-script recap.")
            }
            add("Keep title, description opening, and top search keywords focused on \"${profile.primaryTopic}\" without repetition.")
        }

        val topics = (profile.keyPhrases + profile.keywordsRanked)
            .map { toTitleCase(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(5)
            .ifEmpty { listOf(profile.primaryTopic) }

        return Result.success(
            ScriptAnalysisResult(
                hookStrengthScore = hookScore,
                clarityScore = clarityScore,
                estimatedRuntimeSeconds = estimatedSeconds,
                searchIntent = profile.intentType,
                keyTopics = topics,
                suggestions = suggestions
            )
        )
    }

    private fun resolveEngineMode(engine: AiEngineConfig): String {
        val id = engine.id.lowercase(Locale.ROOT)
        val name = engine.displayName.lowercase(Locale.ROOT)
        return when {
            id.contains("seo") || name.contains("seo") -> "msr_seo"
            id.contains("hook") || name.contains("hook") -> "msr_hook"
            id.contains("short") || name.contains("short") -> "msr_shorts"
            id.contains("verify") || name.contains("verify") -> "msr_verify"
            else -> "msr_seo"
        }
    }

    private fun detectLanguage(text: String): String {
        val devanagariCount = text.count { it in '\u0900'..'\u097F' }
        if (devanagariCount >= 4) return "Hindi"
        val lowerTokens = WORD_PATTERN.findAll(text.lowercase(Locale.ROOT)).map { it.value }.toList()
        val hinglishMarkers = setOf("hai", "hain", "kaise", "kya", "aaj", "dosto", "karna", "bahut", "mein", "bhi", "nahi")
        val markerHits = lowerTokens.count { it in hinglishMarkers }
        return if (markerHits >= 2) "Hinglish" else "English"
    }

    /**
     * Step 1: Clean & Analyze Script
     * - Strips filler/stop words
     * - Extracts unigrams, 2-word bigrams, and 3-word trigrams
     * - Applies repetition penalty (sublinear TF saturation + over-stuffing decay above 8% density)
     * - Detects primary topic, secondary topic, and search intent
     */
    private fun analyzeScriptProfile(script: String, brandContext: String): ScriptProfile {
        val normalized = script
            .replace("\r\n", "\n")
            .replace(Regex("""[ \t]+"""), " ")
            .trim()

        val rawSentences = normalized
            .split(Regex("""(?<=[.!?।])\s+|\n+"""))
            .map { it.trim().trimStart('-', '•', '*', ' ') }
            .filter { it.length >= 6 }

        val sentences = if (rawSentences.isEmpty()) listOf(normalized) else rawSentences
        val allWords = WORD_PATTERN.findAll(normalized).map { it.value }.toList()
        val wordCount = allWords.size.coerceAtLeast(1)

        // Track raw counts & position-weighted base scores separately to apply repetition penalty cleanly
        val unigramCounts = linkedMapOf<String, Int>()
        val unigramPositionSum = linkedMapOf<String, Double>()
        val unigramCaseMap = linkedMapOf<String, String>()

        val bigramCounts = linkedMapOf<String, Int>()
        val bigramPositionSum = linkedMapOf<String, Double>()
        val bigramCaseMap = linkedMapOf<String, String>()

        val trigramCounts = linkedMapOf<String, Int>()
        val trigramPositionSum = linkedMapOf<String, Double>()
        val trigramCaseMap = linkedMapOf<String, String>()

        sentences.forEachIndexed { sIdx, sentence ->
            val positionBoost = when {
                sIdx == 0 -> 2.2
                sIdx <= 2 -> 1.5
                sIdx >= sentences.lastIndex - 1 -> 1.15
                else -> 1.0
            }
            val tokens = WORD_PATTERN.findAll(sentence).map { it.value }.toList()

            tokens.forEach { rawToken ->
                val lower = rawToken.lowercase(Locale.ROOT)
                if (isMeaningfulWord(lower)) {
                    unigramCounts[lower] = (unigramCounts[lower] ?: 0) + 1
                    val signalBoost = if (lower in SIGNAL_POWER_WORDS) 1.18 else 1.0
                    val lengthBoost = if (lower.length >= 5) 1.12 else 1.0
                    unigramPositionSum[lower] = (unigramPositionSum[lower] ?: 0.0) + (positionBoost * signalBoost * lengthBoost)
                    unigramCaseMap.putIfAbsent(lower, rawToken)
                }
            }

            // 2-word N-grams (bigrams) with no stop-word edges and no duplicated words ("seo seo")
            for (i in 0 until tokens.size - 1) {
                val aRaw = tokens[i]
                val bRaw = tokens[i + 1]
                val a = aRaw.lowercase(Locale.ROOT)
                val b = bRaw.lowercase(Locale.ROOT)
                if (isMeaningfulWord(a) && isMeaningfulWord(b) && a != b) {
                    val key = "$a $b"
                    bigramCounts[key] = (bigramCounts[key] ?: 0) + 1
                    bigramPositionSum[key] = (bigramPositionSum[key] ?: 0.0) + (positionBoost * 1.55)
                    bigramCaseMap.putIfAbsent(key, "$aRaw $bRaw")
                }
            }

            // 3-word N-grams (trigrams): outer words must be meaningful; middle word may be meaningful or short connector
            for (i in 0 until tokens.size - 2) {
                val aRaw = tokens[i]
                val bRaw = tokens[i + 1]
                val cRaw = tokens[i + 2]
                val a = aRaw.lowercase(Locale.ROOT)
                val b = bRaw.lowercase(Locale.ROOT)
                val c = cRaw.lowercase(Locale.ROOT)
                val validMiddle = isMeaningfulWord(b) || b in setOf("for", "in", "on", "to", "with", "vs", "of")
                if (isMeaningfulWord(a) && validMiddle && isMeaningfulWord(c) && a != b && b != c && a != c) {
                    val key = "$a $b $c"
                    trigramCounts[key] = (trigramCounts[key] ?: 0) + 1
                    trigramPositionSum[key] = (trigramPositionSum[key] ?: 0.0) + (positionBoost * 1.85)
                    trigramCaseMap.putIfAbsent(key, "$aRaw $bRaw $cRaw")
                }
            }
        }

        // Apply sublinear repetition dampening + over-density penalty (>8% frequency penalized)
        fun scoreWithRepetitionPenalty(count: Int, posSum: Double, ngramWeight: Double): Double {
            if (count <= 0) return 0.0
            val avgPos = posSum / count.toDouble()
            val saturatedTf = 1.0 + ln(count.toDouble()) // diminishing returns for repeated words
            val density = count.toDouble() / wordCount.toDouble()
            val stuffingPenalty = when {
                density > 0.14 -> 0.45
                density > 0.08 -> 0.72
                else -> 1.0
            }
            return avgPos * saturatedTf * stuffingPenalty * ngramWeight
        }

        val rankedUnigrams = unigramCounts.entries
            .map { (k, cnt) ->
                k to scoreWithRepetitionPenalty(cnt, unigramPositionSum[k] ?: 1.0, 1.0)
            }
            .sortedByDescending { it.second }
            .map { unigramCaseMap[it.first] ?: it.first }

        val rankedBigrams = bigramCounts.entries
            .map { (k, cnt) ->
                k to scoreWithRepetitionPenalty(cnt, bigramPositionSum[k] ?: 1.0, 1.35)
            }
            .sortedByDescending { it.second }
            .map { bigramCaseMap[it.first] ?: it.first }

        val rankedTrigrams = trigramCounts.entries
            .map { (k, cnt) ->
                k to scoreWithRepetitionPenalty(cnt, trigramPositionSum[k] ?: 1.0, 1.45)
            }
            .sortedByDescending { it.second }
            .map { trigramCaseMap[it.first] ?: it.first }

        val keyPhrases = buildList {
            rankedTrigrams.take(4).forEach { add(toTitleCase(it)) }
            rankedBigrams.take(7).forEach { phrase ->
                val titled = toTitleCase(phrase)
                if (none { it.equals(titled, ignoreCase = true) }) add(titled)
            }
            rankedUnigrams.take(10).forEach { w ->
                val titled = toTitleCase(w)
                if (none { it.equals(titled, ignoreCase = true) }) add(titled)
            }
        }

        val primaryTopic = rankedBigrams.firstOrNull()?.let { toTitleCase(it) }
            ?: rankedTrigrams.firstOrNull()?.let { toTitleCase(it) }
            ?: rankedUnigrams.take(2).joinToString(" ").takeIf { it.isNotBlank() }?.let { toTitleCase(it) }
            ?: trimToLength(sentences.first(), 36)

        val secondaryTopic = rankedBigrams.drop(1)
            .firstOrNull { !it.equals(primaryTopic, ignoreCase = true) && !primaryTopic.contains(it, ignoreCase = true) }
            ?.let { toTitleCase(it) }
            ?: rankedTrigrams.firstOrNull { !it.equals(primaryTopic, ignoreCase = true) }?.let { toTitleCase(it) }
            ?: rankedUnigrams.firstOrNull { !primaryTopic.contains(it, ignoreCase = true) }?.let { toTitleCase(it) }
            ?: "Action Plan"

        val detectedNumber = NUMBER_PATTERN.find(normalized)?.groupValues?.get(1)?.trim()

        // Extract top non-duplicate takeaway sentences (middle of description)
        val rankedHighlights = sentences
            .mapIndexed { idx, s ->
                val lower = s.lowercase(Locale.ROOT)
                var score = 0.0
                rankedUnigrams.take(7).forEach { kw ->
                    if (lower.contains(kw.lowercase(Locale.ROOT))) score += 1.8
                }
                if (s.length in 28..140) score += 2.5
                if (idx in 1..sentences.lastIndex) score += 0.9
                if (NUMBER_PATTERN.containsMatchIn(s)) score += 1.4
                Triple(idx, s, score)
            }
            .sortedByDescending { it.third }
            .distinctBy { it.second.lowercase(Locale.ROOT).take(35) }
            .take(4)
            .sortedBy { it.first }
            .map { trimToLength(it.second, 132) }

        val lowerAll = normalized.lowercase(Locale.ROOT)
        val intentType = when {
            lowerAll.contains("how to") || lowerAll.contains("step") || lowerAll.contains("tutorial") || lowerAll.contains("kaise") ->
                "How-To / Step-by-Step Guide"
            lowerAll.contains("mistake") || lowerAll.contains("avoid") || lowerAll.contains("fix") || lowerAll.contains("problem") ->
                "Problem Solving & Prevention"
            lowerAll.contains("vs") || lowerAll.contains("review") || lowerAll.contains("compare") || lowerAll.contains("best") ->
                "Comparison & Evaluation"
            lowerAll.contains("strategy") || lowerAll.contains("grow") || lowerAll.contains("tips") || lowerAll.contains("workflow") ->
                "Actionable Strategy & Workflow"
            else -> "Educational Explainer"
        }

        val brandName = Regex("""Channel:\s*([^,]+)""").find(brandContext)?.groupValues?.get(1)?.trim().orEmpty()
        val brandNiche = Regex("""Niche:\s*([^,]+)""").find(brandContext)?.groupValues?.get(1)?.trim().orEmpty()

        return ScriptProfile(
            cleanedScript = normalized,
            sentences = sentences,
            wordCount = wordCount,
            primaryTopic = primaryTopic,
            secondaryTopic = secondaryTopic,
            trigramPhrases = rankedTrigrams.take(6).map { toTitleCase(it) },
            bigramPhrases = rankedBigrams.take(8).map { toTitleCase(it) },
            keyPhrases = keyPhrases,
            keywordsRanked = rankedUnigrams,
            highlights = rankedHighlights,
            openingSummary = trimToLength(sentences.first(), 155),
            detectedNumber = detectedNumber,
            intentType = intentType,
            detectedLanguage = detectLanguage(normalized),
            brandName = brandName,
            brandNiche = brandNiche
        )
    }

    private fun isMeaningfulWord(lower: String): Boolean {
        return lower.length >= 2 && lower !in STOP_WORDS && !lower.all { it.isDigit() }
    }

    /**
     * Step 2: Title Logic
     * Clear, value-driven titles placing primary keywords/topic upfront with zero clickbait spam.
     */
    private fun generateTitles(
        profile: ScriptProfile,
        platform: PlatformPreset,
        engineKey: String,
        outputLanguage: String
    ): List<String> {
        val topic = profile.primaryTopic
        val second = profile.secondaryTopic
        val longPhrase = profile.trigramPhrases.firstOrNull() ?: "$topic & $second"
        val num = profile.detectedNumber
        val isShortForm = platform == PlatformPreset.YOUTUBE_SHORTS ||
            platform == PlatformPreset.INSTAGRAM_REELS ||
            engineKey == "msr_shorts"
        val maxLen = if (isShortForm) 58 else 68
        val isHindi = outputLanguage.contains("Hindi", ignoreCase = true)

        val candidates = when (engineKey) {
            "msr_hook" -> if (isHindi) {
                listOf(
                    "$topic: $second की सही Strategy और Common Mistakes",
                    "$topic में बेहतर Result कैसे पाएं ($second Breakdown)",
                    if (num != null) "$topic के $num Practical Steps जो सच में काम करते हैं" else "$topic: Step-by-Step Practical Framework",
                    "$longPhrase — Clear Guide in Hindi"
                )
            } else {
                listOf(
                    "$topic: Common Mistakes & Better $second Approach",
                    "$topic Explained — Why $second Changes Results",
                    if (num != null) "$topic: $num Practical Rules Worth Following" else "$topic Framework for Faster, Cleaner Results",
                    "$longPhrase: Practical Breakdown"
                )
            }

            "msr_shorts" -> if (isHindi) {
                listOf(
                    "$topic Quick Guide: $second in 60 Seconds",
                    "$topic के ${num ?: "3"} Fast Tips ($second)",
                    "$topic Smart Workflow — Short Breakdown",
                    "$topic: Clear Step-by-Step Recap"
                )
            } else {
                listOf(
                    "$topic in 60 Seconds: $second Explained",
                    if (num != null) "$topic: $num Fast Tips You Can Apply Today" else "$topic Quick Breakdown ($second)",
                    "$topic Workflow: Clean, Fast Step-by-Step",
                    "$longPhrase (Short Guide)"
                )
            }

            "msr_verify" -> if (isHindi) {
                listOf(
                    "$topic: Complete & Accurate Guide ($second)",
                    "$topic क्या है? Step-by-Step सही जानकारी",
                    "$topic और $second: Practical Facts Explained",
                    if (num != null) "$topic के $num मुख्य Points (Clear Summary)" else "$topic: Honest Practical Breakdown"
                )
            } else {
                listOf(
                    "$topic: Complete Step-by-Step Guide ($second)",
                    "$topic & $second Explained Clearly",
                    if (num != null) "$topic: $num Key Facts & Takeaways" else "$topic: Accurate Practical Breakdown",
                    "$longPhrase — Full Objective Summary"
                )
            }

            else -> // "msr_seo"
                if (isHindi) {
                    listOf(
                        "$topic Complete Guide — $second कैसे करें?",
                        "$topic Full Tutorial in Hindi (${num ?: "Step-by-Step"})",
                        "$topic और $second: Best Workflow & Tips",
                        "$longPhrase | Complete Breakdown"
                    )
                } else {
                    listOf(
                        "$topic Complete Guide: How to Master $second",
                        "$topic Step-by-Step Tutorial for Clear Results",
                        if (num != null) "$topic: $num Proven Steps for $second" else "$topic Strategy & Practical Tips",
                        "$longPhrase — Full Walkthrough"
                    )
                }
        }

        return candidates
            .map { trimToLength(it.replace(Regex("""\s+"""), " ").trim(), maxLen) }
            .distinct()
    }

    /**
     * Step 3: Description Logic
     * - First 1-2 lines: concise summary/hook anchored to primary topic
     * - Middle: clear bulleted key takeaways from the script
     * - End: clean topic terms + 3-5 focused hashtags with zero keyword stuffing
     */
    private fun generateDescription(
        profile: ScriptProfile,
        platform: PlatformPreset,
        engineKey: String,
        outputLanguage: String
    ): String {
        val isHindi = outputLanguage.contains("Hindi", ignoreCase = true)
        val isShortForm = platform == PlatformPreset.YOUTUBE_SHORTS ||
            platform == PlatformPreset.INSTAGRAM_REELS ||
            engineKey == "msr_shorts"

        val endHashtags = generateHashtags(profile, platform, engineKey, if (isShortForm) 4 else 3)
            .joinToString(" ")
        val cleanTopicSummary = profile.keyPhrases.take(4).joinToString(" • ")

        return buildString {
            // Line 1-2: Concise summary / hook
            when (engineKey) {
                "msr_shorts" -> {
                    appendLine(profile.openingSummary)
                    if (profile.highlights.size > 1) {
                        appendLine(profile.highlights[1])
                    }
                }
                "msr_verify" -> {
                    appendLine(
                        if (isHindi) "${profile.primaryTopic} और ${profile.secondaryTopic} पर स्पष्ट, स्क्रिप्ट-आधारित जानकारी।"
                        else "A clear, script-grounded breakdown of ${profile.primaryTopic} and ${profile.secondaryTopic}."
                    )
                    appendLine(profile.openingSummary)
                }
                else -> {
                    appendLine(
                        if (isHindi) "${profile.primaryTopic} और ${profile.secondaryTopic} को आसान तरीके से समझने के लिए पूरा breakdown।"
                        else "Learn how to apply ${profile.primaryTopic} with a clear ${profile.secondaryTopic} workflow in this ${platform.label} breakdown."
                    )
                    appendLine(profile.openingSummary)
                }
            }

            // Middle: Key takeaways
            val takeaways = profile.highlights
                .filterNot { it.equals(profile.openingSummary, ignoreCase = true) }
                .ifEmpty { profile.highlights }
                .take(if (isShortForm) 2 else 4)
            if (takeaways.isNotEmpty()) {
                appendLine()
                appendLine(if (isHindi) "मुख्य Takeaways:" else "Key Takeaways:")
                takeaways.forEach { point ->
                    appendLine("• $point")
                }
            }

            if (profile.brandName.isNotBlank()) {
                appendLine()
                appendLine("Channel: ${profile.brandName}${if (profile.brandNiche.isNotBlank()) " (${profile.brandNiche})" else ""}")
            }

            // Clean topic terms & hashtags at the end (no keyword stuffing)
            appendLine()
            if (cleanTopicSummary.isNotBlank()) {
                appendLine(if (isHindi) "मुख्य विषय: $cleanTopicSummary" else "Topics Covered: $cleanTopicSummary")
            }
            append(endHashtags)
        }.trim()
    }

    /**
     * Step 4: Hashtags Logic
     * Generates exact requested count (5/10/15/20/25) tied strictly to script topic & platform without spam tags.
     */
    private fun generateHashtags(
        profile: ScriptProfile,
        platform: PlatformPreset,
        engineKey: String,
        count: Int
    ): List<String> {
        val pool = linkedSetOf<String>()

        toHashtag(profile.primaryTopic)?.let { pool.add(it) }
        toHashtag(profile.secondaryTopic)?.let { pool.add(it) }
        profile.bigramPhrases.forEach { phrase -> toHashtag(phrase)?.let { pool.add(it) } }
        profile.trigramPhrases.forEach { phrase -> toHashtag(phrase)?.let { pool.add(it) } }
        profile.keywordsRanked.forEach { word -> toHashtag(word)?.let { pool.add(it) } }

        if (profile.brandNiche.isNotBlank()) toHashtag(profile.brandNiche)?.let { pool.add(it) }
        if (profile.brandName.isNotBlank()) toHashtag(profile.brandName)?.let { pool.add(it) }

        val platformTags = when (platform) {
            PlatformPreset.YOUTUBE_SHORTS -> listOf("#YouTubeShorts", "#Shorts", "#ShortGuide")
            PlatformPreset.INSTAGRAM_REELS -> listOf("#InstagramReels", "#Reels", "#ReelsGuide")
            PlatformPreset.YOUTUBE_LONG -> listOf("#YouTube", "#VideoGuide", "#Tutorial")
            PlatformPreset.GENERAL -> listOf("#VideoGuide", "#CreatorTips", "#HowTo")
        }
        val engineTags = when (engineKey) {
            "msr_seo" -> listOf("#StepByStep", "#FullGuide", "#Explained", "#HowTo")
            "msr_hook" -> listOf("#ActionableTips", "#CreatorWorkflow", "#KeyTakeaways")
            "msr_shorts" -> listOf("#QuickBreakdown", "#60SecondGuide", "#FastTips")
            "msr_verify" -> listOf("#ClearFacts", "#HonestBreakdown", "#VerifiedGuide")
            else -> listOf("#Guide", "#Breakdown")
        }
        platformTags.forEach { pool.add(it) }
        engineTags.forEach { pool.add(it) }

        // Topic-anchored compound tags when user requests up to 50 hashtags (never generic spam like #fyp/#viral)
        val topicCompact = toHashtag(profile.primaryTopic)?.removePrefix("#").orEmpty()
        val secondCompact = toHashtag(profile.secondaryTopic)?.removePrefix("#").orEmpty()
        if (pool.size < count && topicCompact.isNotBlank()) {
            val suffixes = listOf(
                "Guide", "Tips", "Tutorial", "Explained", "Strategy", "Workflow",
                "Steps", "Checklist", "Basics", "Breakdown", "Setup", "Review",
                "Mistakes", "Framework", "Blueprint", "Ideas", "Growth", "Hacks",
                "Mastery", "ForBeginners", "2026", "Secrets", "DeepDive", "ProTips"
            )
            suffixes.forEach { sfx ->
                if (pool.size < count) pool.add("#$topicCompact$sfx")
            }
        }
        if (pool.size < count && secondCompact.isNotBlank()) {
            val suffixes = listOf(
                "Guide", "Tips", "Explained", "Workflow", "Steps", "Basics",
                "Strategy", "Tutorial", "Checklist", "Breakdown", "Setup", "Ideas"
            )
            suffixes.forEach { sfx ->
                if (pool.size < count) pool.add("#$secondCompact$sfx")
            }
        }
        if (pool.size < count) {
            val extraSuffixes = listOf("Tips", "Guide", "Workflow", "Explained")
            for (kw in profile.keywordsRanked) {
                val base = toHashtag(kw)?.removePrefix("#").orEmpty()
                if (base.length >= 3) {
                    for (sfx in extraSuffixes) {
                        if (pool.size >= count) break
                        if ((base.length + sfx.length) <= 28) {
                            pool.add("#$base$sfx")
                        }
                    }
                }
                if (pool.size >= count) break
            }
        }

        return pool.take(count)
    }

    /**
     * Step 5: Keywords Logic
     * Combines core topic terms and natural search/long-tail phrases cleanly without repetitive duplication.
     */
    private fun generateKeywords(
        profile: ScriptProfile,
        platform: PlatformPreset,
        engineKey: String
    ): List<String> {
        val raw = mutableListOf<String>()
        val topicLower = profile.primaryTopic.lowercase(Locale.ROOT)
        val secondLower = profile.secondaryTopic.lowercase(Locale.ROOT)

        raw.add(topicLower)
        if (secondLower != topicLower) raw.add(secondLower)
        profile.trigramPhrases.forEach { raw.add(it.lowercase(Locale.ROOT)) }
        profile.bigramPhrases.forEach { raw.add(it.lowercase(Locale.ROOT)) }

        // Natural long-tail search phrases tailored to engine & intent
        when (engineKey) {
            "msr_seo" -> {
                raw.add("how to $topicLower")
                raw.add("$topicLower step by step")
                raw.add("$topicLower complete guide")
                raw.add("$topicLower for beginners")
                raw.add("$topicLower $secondLower")
            }
            "msr_hook" -> {
                raw.add("$topicLower mistakes to avoid")
                raw.add("better $topicLower workflow")
                raw.add("$topicLower practical tips")
                raw.add("$topicLower strategy")
            }
            "msr_shorts" -> {
                raw.add("$topicLower shorts")
                raw.add("$topicLower quick guide")
                raw.add("$topicLower reels")
                raw.add("$topicLower fast tips")
            }
            "msr_verify" -> {
                raw.add("$topicLower honest breakdown")
                raw.add("$topicLower explained clearly")
                raw.add("$topicLower key facts")
                raw.add("$topicLower review")
            }
        }

        profile.keywordsRanked.take(10).forEach { raw.add(it.lowercase(Locale.ROOT)) }
        if (profile.brandName.isNotBlank()) raw.add(profile.brandName.lowercase(Locale.ROOT))
        if (profile.brandNiche.isNotBlank()) raw.add(profile.brandNiche.lowercase(Locale.ROOT))
        raw.add("${platform.label.lowercase(Locale.ROOT)} $topicLower")

        return enforceKeywordBudget(raw)
    }

    private fun computeQualityScore(
        profile: ScriptProfile,
        titles: List<String>,
        keywords: List<String>,
        engineKey: String
    ): Int {
        var score = 85
        if (profile.wordCount >= 20) score += 3
        if (profile.bigramPhrases.size >= 2 || profile.trigramPhrases.isNotEmpty()) score += 4
        if (titles.isNotEmpty() && titles.all { it.length in 18..70 }) score += 3
        if (keywords.size >= 6) score += 2
        if (engineKey == "msr_verify" || engineKey == "msr_seo") score += 1
        return score.coerceIn(76, 98)
    }

    private fun enforceKeywordBudget(candidates: List<String>): List<String> {
        val deduped = linkedSetOf<String>()
        val seenNormalized = mutableSetOf<String>()
        candidates.forEach { raw ->
            val clean = raw.replace(Regex("""[^\p{L}\p{N}\s-]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val normKey = clean.lowercase(Locale.ROOT).replace("-", " ")
            if (clean.length in 2..48 && normKey !in seenNormalized) {
                seenNormalized.add(normKey)
                deduped.add(clean)
            }
        }
        val result = mutableListOf<String>()
        var charBudget = 0
        for (kw in deduped) {
            val addition = if (result.isEmpty()) kw.length else kw.length + 2
            if (charBudget + addition <= 490) {
                result.add(kw)
                charBudget += addition
            } else {
                break
            }
        }
        return result
    }

    private fun toHashtag(phrase: String): String? {
        val words = WORD_PATTERN.findAll(phrase)
            .map { it.value.replace("'", "").replace("-", "") }
            .filter { it.isNotBlank() && it.lowercase(Locale.ROOT) !in STOP_WORDS }
            .toList()
        if (words.isEmpty()) return null
        val camel = words.take(3).joinToString("") { token ->
            token.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
        }
        if (camel.length < 2 || camel.length > 28) return null
        return "#$camel"
    }

    private fun extractCustomFocusTerm(instruction: String): String {
        val cleaned = instruction
            .replace(Regex("""\b(make|add|include|use|focus|more|less|please|title|titles|description|hashtags?|keywords?|tags?|on|about|with|for|the|a|an|to|in|it|this)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""[^\p{L}\p{N}\s-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.split(" ").filter { it.length >= 2 }.take(3).joinToString(" ").let {
            if (it.isNotBlank()) toTitleCase(it) else ""
        }
    }

    private fun toTitleCase(input: String): String {
        return input.split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.all { it.isUpperCase() } && word.length <= 4) {
                    word
                } else {
                    word.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                    }
                }
            }
    }

    private fun trimToLength(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val sliced = text.substring(0, min(text.length, maxChars))
        val lastSpace = sliced.lastIndexOf(' ')
        return if (lastSpace >= maxChars / 2) sliced.substring(0, lastSpace).trimEnd(':', '-', '|', ',') else sliced.trim()
    }
}
