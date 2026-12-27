package com.example.data.ai

import com.example.data.local.TasteCacheStore
import com.example.data.local.TasteCachedBundle
import com.example.data.model.AgencyAngleDraft
import com.example.data.model.AgencyPackBundle
import com.example.data.model.AiEngineConfig
import com.example.data.model.CommunityPollDraft
import com.example.data.model.CoreContextV1
import com.example.data.model.CoreEngineConstants
import com.example.data.model.CoreEngineMeta
import com.example.data.model.FourStageAnalysisResult
import com.example.data.model.KeywordCategoryGroup
import com.example.data.model.LengthBudgetResult
import com.example.data.model.ModuleRoutingItem
import com.example.data.model.ModuleRoutingPlan
import com.example.data.model.NoiseQuarantineResult
import com.example.data.model.PlatformPreset
import com.example.data.model.PsychologyScores
import com.example.data.model.ScanIqVerificationResult
import com.example.data.model.SourceMeta
import com.example.data.model.StyleAngle
import com.example.data.model.StyleBiasRecommendation
import com.example.data.model.TitleScoreDetail
import com.example.data.model.ToneSegment
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * SKRIPZO — Core Engine Update 1.0 (~82% App-Side / ~18% Lightweight Server-Side).
 * Single Source of Truth 8-Step Feature Calling Pipeline:
 *  1. noiseQuarantine
 *  2. lengthBudgetGuard
 *  3. cacheLookup (`taste_cache_v1`)
 *  4. analyzeCoreContext (`sanitize_and_segment`, `topic_and_entity_extraction`, `value_and_benefit_mapping`, `tone_and_feeling_arc`)
 *  5. loadTasteBias (75% exploitation / 25% exploration + Reset Style Memory)
 *  6. routeModules (`VoxIQ`, `RankIQ` active primary, `HookIQ`, `CutIQ`, `ScanIQ`, gated `AgencyPack`)
 *  7. humanTonePolisher (`antiAiClicheBlacklist`, `titleChars` [38, 62], `hashtagsCount` [3, 5], `spoken_script` vs `estimated`, `estimateLabel`)
 *  8. scanIqVerifyAndModal (`ScanIqEngine`: `FIN_PUMP_01`, `OBS_FIR_02`, `DEF_IMP_03`, `MED_CLAIM_04`)
 */
object CoreEngine {

    val META = CoreEngineMeta()

    private val TIMESTAMP_REGEX = Regex("""\[\d{1,2}:\d{2}(?::\d{2})?]""")
    private val FILE_EXTENSION_NOISE_REGEX = Regex(
        """\b[\p{L}\p{N}_\-]+\.(?:mp4|mkv|mov|avi|m4a|mp3|wav|aac|ogg|webm)\b""",
        RegexOption.IGNORE_CASE
    )
    private val HEADER_LINE_REGEX = Regex(
        """^(?:source|title|creator|channel|platform|file|filename|extracted\s*from|mode|engine)\s*:\s*.*$""",
        RegexOption.IGNORE_CASE
    )

    private val FUNNY_TONE_CUES = listOf(
        "haha", "lol", "funny", "mazak", "mazaak", "comedy", "meme", "roast",
        "jok", "hasna", "hasi", "pagal", "ajeeb", "drama", "bhai kya", "wtf"
    )
    private val SERIOUS_TONE_CUES = listOf(
        "galti", "mistake", "warning", "rule", "sebi", "upi", "kyc", "gst",
        "important", "critical", "avoid", "loss", "step", "risk", "safe", "legal"
    )

    /**
     * Step 1: `noiseQuarantine`
     * Separates `sourceMeta` from `cleanScript`; strips MP4/filename/"Free script" unless spoken >= 2 times.
     */
    fun noiseQuarantine(
        rawScript: String,
        fileName: String? = null,
        headerLabels: List<String> = emptyList()
    ): NoiseQuarantineResult {
        val removedTokens = linkedSetOf<String>()
        val normalizedFileName = fileName?.trim()?.takeIf { it.isNotBlank() }

        val lines = rawScript.replace("\r\n", "\n").lines()
        val bodyLines = mutableListOf<String>()
        val headerOrigins = linkedSetOf<String>()

        headerLabels.mapNotNull { it.trim().takeIf(String::isNotBlank) }.forEach { headerOrigins.add(it) }
        normalizedFileName?.let { headerOrigins.add(it) }

        for (rawLine in lines) {
            var line = rawLine.trim()
            if (line.isBlank()) continue
            if (HEADER_LINE_REGEX.matches(line)) {
                headerOrigins.add(line)
                removedTokens.add(line.substringBefore(":").trim().lowercase(Locale.ROOT))
                continue
            }
            if (normalizedFileName != null && line.contains(normalizedFileName, ignoreCase = true)) {
                line = line.replace(normalizedFileName, " ").trim()
                removedTokens.add(normalizedFileName)
            }
            FILE_EXTENSION_NOISE_REGEX.findAll(line).forEach { m ->
                removedTokens.add(m.value)
            }
            line = FILE_EXTENSION_NOISE_REGEX.replace(line, " ").trim()
            if (line.isNotBlank()) bodyLines.add(line)
        }

        var working = bodyLines.joinToString("\n").trim()

        for (label in headerLabels) {
            val cleanLabel = label.trim()
            if (cleanLabel.length >= 3 && working.contains(cleanLabel, ignoreCase = true)) {
                working = working.replace(Regex(Regex.escape(cleanLabel), RegexOption.IGNORE_CASE), " ")
                removedTokens.add(cleanLabel)
            }
        }

        for (token in CoreEngineConstants.NOISE_BLACKLIST_UNLESS_SPOKEN) {
            val rx = Regex("""\b${Regex.escape(token)}\b""", RegexOption.IGNORE_CASE)
            val matches = rx.findAll(working).count()
            if (matches in 1 until CoreEngineConstants.MIN_SPOKEN_MENTIONS) {
                working = rx.replace(working, " ")
                removedTokens.add(token)
            }
        }

        val cleanScript = working
            .lines()
            .map { it.replace(Regex("""[ \t]+"""), " ").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()

        return NoiseQuarantineResult(
            sourceMeta = SourceMeta(
                origin = headerOrigins.firstOrNull(),
                fileName = normalizedFileName,
                rawLabelHidden = true,
                quarantinedTokens = removedTokens.toList()
            ),
            cleanScript = cleanScript,
            removedTokens = removedTokens.toList()
        )
    }

    /**
     * Step 2: `lengthBudgetGuard`
     * Chunks > 4500 chars into <= 6 chunks preserving `[MM:SS]`/`[HH:MM:SS]` timestamps; 5s cooldown guard.
     */
    fun lengthBudgetGuard(
        cleanScript: String,
        lastTriggerAtMillis: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): LengthBudgetResult {
        val elapsedMs = if (lastTriggerAtMillis > 0L) (nowMillis - lastTriggerAtMillis).coerceAtLeast(0L) else Long.MAX_VALUE
        val cooldownMs = CoreEngineConstants.COOLDOWN_SECONDS * 1000L
        val cooldownRemaining = if (elapsedMs < cooldownMs) {
            ceil((cooldownMs - elapsedMs) / 1000.0).toInt().coerceIn(1, CoreEngineConstants.COOLDOWN_SECONDS)
        } else {
            0
        }

        val trimmed = cleanScript.trim()
        val hasTimestamps = TIMESTAMP_REGEX.containsMatchIn(trimmed)
        if (trimmed.length <= CoreEngineConstants.CHUNK_THRESHOLD_CHARS) {
            return LengthBudgetResult(
                chunks = if (trimmed.isBlank()) emptyList() else listOf(trimmed),
                timestampsPreserved = hasTimestamps,
                totalChars = trimmed.length,
                wasChunked = false,
                cooldownRemainingSec = cooldownRemaining
            )
        }

        val lines = trimmed.lines().filter { it.isNotBlank() }
        val units = if (lines.size >= 4) {
            lines
        } else {
            trimmed.split(Regex("""(?<=[.!?।])\s+""")).filter { it.isNotBlank() }
        }

        val targetChunkChars = maxOf(
            CoreEngineConstants.CHUNK_THRESHOLD_CHARS,
            ceil(trimmed.length.toDouble() / CoreEngineConstants.MAX_CHUNKS.toDouble()).toInt()
        )

        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        for (unit in units) {
            val sep = if (current.isEmpty()) "" else "\n"
            if (current.isNotEmpty() &&
                current.length + sep.length + unit.length > targetChunkChars &&
                chunks.size < CoreEngineConstants.MAX_CHUNKS - 1
            ) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotEmpty()) current.append("\n")
            current.append(unit)
        }
        if (current.isNotEmpty()) {
            chunks.add(current.toString().trim())
        }

        val bounded = chunks.take(CoreEngineConstants.MAX_CHUNKS)
        val preserved = !hasTimestamps || bounded.any { TIMESTAMP_REGEX.containsMatchIn(it) }

        return LengthBudgetResult(
            chunks = bounded,
            timestampsPreserved = preserved,
            totalChars = trimmed.length,
            wasChunked = bounded.size > 1,
            cooldownRemainingSec = cooldownRemaining
        )
    }

    /**
     * Step 4: `analyzeCoreContext` (`fourStageAnalyzer`)
     * Stages: `["sanitize_and_segment", "topic_and_entity_extraction", "value_and_benefit_mapping", "tone_and_feeling_arc"]`
     */
    fun fourStageAnalyzer(
        chunks: List<String>,
        regionalLockIN: Boolean = true,
        outputLanguage: String = "hinglish"
    ): FourStageAnalysisResult {
        val rawJoined = chunks.joinToString("\n").trim()

        // Stage 1: sanitize_and_segment
        val toneSegments = extractToneSegments(rawJoined)
        val textWithoutTimestamps = rawJoined.replace(TIMESTAMP_REGEX, " ")
            .replace(Regex("""\[(?:Speaker\s*\d+|Music|Song)]""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""[ \t]+"""), " ")
            .trim()
        val sanitizedText = ScanIqEngine.sanitizeAllRiskyTokens(textWithoutTimestamps)

        // Preserve Indian local terms (`UPI`, `KYC`, `SEBI`, `IRCTC`, `CBSE`, `GST`) in exact uppercase
        val regionalTerms = CoreEngineConstants.PRESERVED_LOCAL_TERMS.filter { term ->
            Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawJoined)
        }

        // Stage 2: topic_and_entity_extraction
        val analysis = LocalMetadataGenerator.analyzeScriptLocally(
            sanitizedText.ifBlank { rawJoined.ifBlank { "Creator Video Guide" } }
        ).getOrNull()

        val sentences = sanitizedText
            .split(Regex("""(?<=[.!?।])\s+|\n+"""))
            .map { it.trim() }
            .filter { it.length >= 8 }

        val detectedLang = detectPreferredLanguageLabel(rawJoined, outputLanguage, regionalLockIN)
        val baseTopic = analysis?.keyTopics?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: extractFallbackTopic(sanitizedText)
        val cleanedTopic = baseTopic.replace(Regex("""^(?:Source|Title)\s*:\s*""", RegexOption.IGNORE_CASE), "").trim()
        val topic = restoreUppercaseTerms(cleanedTopic, regionalTerms)

        val secondaryRaw = analysis?.keyTopics?.getOrNull(1)
            ?.takeIf { !it.equals(topic, ignoreCase = true) }
            ?: regionalTerms.firstOrNull { !topic.contains(it, ignoreCase = true) }
            ?: if (regionalLockIN) "Creator Growth" else "Practical Guide"
        val secondaryTopic = restoreUppercaseTerms(secondaryRaw, regionalTerms)

        // Stage 3: value_and_benefit_mapping (problem, benefit, hiddenCatch)
        val problem = sentences.firstOrNull { s ->
            val l = s.lowercase(Locale.ROOT)
            l.contains("galti") || l.contains("mistake") || l.contains("problem") ||
                l.contains("galat") || l.contains("nahi") || l.contains("loss") ||
                l.contains("waste") || l.contains("fail") || l.contains("spam") || l.contains("confusion")
        } ?: sentences.firstOrNull()?.let { "Confusion around $topic (${it.take(64)})" }
            ?: "Common mistakes while working on $topic"

        val benefit = sentences.firstOrNull { s ->
            val l = s.lowercase(Locale.ROOT)
            l.contains("sahi") || l.contains("step") || l.contains("better") ||
                l.contains("behtar") || l.contains("result") || l.contains("grow") ||
                l.contains("fix") || l.contains("fast") || l.contains("asani") || l.contains("save")
        } ?: sentences.lastOrNull()?.let { "Clear step-by-step outcome for $topic (${it.take(64)})" }
            ?: "Step-by-step actionable clarity on $topic"

        val hiddenCatch = sentences.firstOrNull { s ->
            val l = s.lowercase(Locale.ROOT)
            l.contains("lekin") || l.contains("but") || l.contains("catch") ||
                l.contains("hidden") || l.contains("secret") || l.contains("asli") ||
                l.contains("miss") || l.contains("dhyaan") || l.contains("charge") || l.contains("limit")
        } ?: sentences.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: "One overlooked step in $topic decides whether your effort works"

        // Stage 4: tone_and_feeling_arc & psychologyScores
        val lower = sanitizedText.lowercase(Locale.ROOT)
        val hasQuestion = sanitizedText.contains("?") || lower.contains("kya") || lower.contains("kaise") || lower.contains("why")
        val hasMistakeCue = lower.contains("galti") || lower.contains("mistake") || lower.contains("avoid") || lower.contains("mat ") || lower.contains("wrong")
        val hasSelfCue = lower.contains("aap") || lower.contains("tum") || lower.contains("you") || lower.contains("creator") || lower.contains("apna")
        val hasStepCue = lower.contains("step") || lower.contains("tarika") || lower.contains("minute") || lower.contains("easy") || Regex("""\b\d+\b""").containsMatchIn(lower)

        val curiosityGap = (62 + (if (hasQuestion) 18 else 6) + (if (hiddenCatch.length >= 16) 8 else 4) + (if (topic.split(" ").size >= 2) 6 else 2)).coerceIn(40, 96)
        val lossAversion = (55 + (if (hasMistakeCue) 26 else 8) + (if (problem.length >= 20) 7 else 0)).coerceIn(35, 95)
        val selfRelevance = (60 + (if (hasSelfCue) 22 else 7) + (if (regionalLockIN && (detectedLang != "English" || regionalTerms.isNotEmpty())) 8 else 4)).coerceIn(40, 96)
        val effortToReward = (58 + (if (hasStepCue) 24 else 8) + (if (benefit.length >= 20) 7 else 0)).coerceIn(40, 96)

        val feelingArc = buildList {
            add("1. Hook (${if (hasQuestion) "Curiosity Question" else "Topic Spark"}): $topic")
            add("2. Friction (${if (hasMistakeCue) "Mistake / Loss Tension" else "Context Setup"}): ${trimAtWord(problem, 54)}")
            add("3. Hidden Catch: ${trimAtWord(hiddenCatch, 54)}")
            add("4. Payoff (Practical Solution): ${trimAtWord(benefit, 54)}")
        }

        return FourStageAnalysisResult(
            sanitizedText = sanitizedText,
            topic = topic,
            secondaryTopic = secondaryTopic,
            problem = trimAtWord(problem, 120),
            benefit = trimAtWord(benefit, 120),
            hiddenCatch = trimAtWord(hiddenCatch, 110),
            toneSegments = toneSegments,
            feelingArc = feelingArc,
            psychologyScores = PsychologyScores(
                curiosityGap = curiosityGap,
                lossAversion = lossAversion,
                selfRelevance = selfRelevance,
                effortToReward = effortToReward
            ),
            intentType = analysis?.searchIntent ?: "Educational Explainer",
            contentCategory = if (regionalLockIN) "Indian Creator & Search SEO" else "Creator Education",
            targetAudience = if (hasSelfCue) "Targeted Creators & Viewers" else "Search Viewers",
            detectedLanguage = detectedLang,
            regionalLockIN = regionalLockIN,
            regionalContextTerms = regionalTerms
        )
    }

    /**
     * Mandatory Decision Formula:
     * `TitleScore = 0.35 * TopicMatch + 0.25 * FeelingArcFit + 0.20 * PsychLever + 0.20 * TasteBias`
     * Selects 3–5 options across: `best_match`, `curiosity_gap`, `loss_aversion_or_intent`, `exploration_slot_1`, `exploration_slot_2`.
     */
    fun scoreTitleCandidate(
        candidateTitle: String,
        slot: String,
        contextV1: CoreContextV1,
        styleRec: StyleBiasRecommendation
    ): TitleScoreDetail {
        val lowerTitle = candidateTitle.lowercase(Locale.ROOT)
        val topicWords = contextV1.topic.lowercase(Locale.ROOT)
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 }
        val matchedTopicWords = topicWords.count { lowerTitle.contains(it) }
        val regionalMatchBoost = if (contextV1.regionalContextTerms.any { lowerTitle.contains(it.lowercase(Locale.ROOT)) }) 0.12 else 0.0
        val topicMatch = (
            (matchedTopicWords.toDouble() / topicWords.size.coerceAtLeast(1).toDouble()) * 0.88 +
                regionalMatchBoost
            ).coerceIn(0.25, 1.0)

        val inLengthSweetSpot = candidateTitle.length in CoreEngineConstants.TITLE_MIN_CHARS..CoreEngineConstants.TITLE_MAX_CHARS
        val hasProblemOrBenefitCue = listOf("galti", "mistake", "fix", "tarika", "step", "guide", "catch", "why", "kaise", "secret", "truth")
            .any { lowerTitle.contains(it) }
        val feelingArcFit = ((if (inLengthSweetSpot) 0.72 else 0.48) + (if (hasProblemOrBenefitCue) 0.26 else 0.08)).coerceIn(0.2, 1.0)

        val ps = contextV1.psychologyScores
        val psychRaw = when (slot) {
            "curiosity_gap" -> ps.curiosityGap
            "loss_aversion_or_intent" -> maxOf(ps.lossAversion, ps.selfRelevance)
            else -> (ps.curiosityGap + ps.lossAversion + ps.selfRelevance + ps.effortToReward) / 4
        }
        val psychLever = (psychRaw / 100.0).coerceIn(0.3, 1.0)

        val matchesBias = when (styleRec.styleBias) {
            StyleAngle.SEARCH_FOCUSED -> lowerTitle.contains("kaise") || lowerTitle.contains("how") || lowerTitle.contains("guide")
            StyleAngle.MISTAKE_CONTRAST -> lowerTitle.contains("galti") || lowerTitle.contains("mistake") || lowerTitle.contains("avoid")
            StyleAngle.CURIOSITY_GAP -> lowerTitle.contains("?") || lowerTitle.contains("miss") || lowerTitle.contains("why") || lowerTitle.contains("truth")
            StyleAngle.BENEFIT_HOWTO -> lowerTitle.contains("tarika") || lowerTitle.contains("step") || lowerTitle.contains("result")
        }
        val tasteBias = when {
            slot.startsWith("exploration_slot") -> CoreEngineConstants.EXPLORE_RATIO + 0.55
            matchesBias -> CoreEngineConstants.EXPLOIT_RATIO + 0.20
            else -> 0.58
        }.coerceIn(0.2, 1.0)

        val total = (
            CoreEngineConstants.TITLE_WEIGHT_TOPIC * topicMatch +
                CoreEngineConstants.TITLE_WEIGHT_FEELING * feelingArcFit +
                CoreEngineConstants.TITLE_WEIGHT_PSYCH * psychLever +
                CoreEngineConstants.TITLE_WEIGHT_TASTE * tasteBias
            ).let { (it * 1000.0).roundToInt() / 1000.0 }

        return TitleScoreDetail(
            title = candidateTitle,
            slot = slot,
            score = total,
            topicMatch = (topicMatch * 100.0).roundToInt() / 100.0,
            feelingArcFit = (feelingArcFit * 100.0).roundToInt() / 100.0,
            psychLever = (psychLever * 100.0).roundToInt() / 100.0,
            tasteBias = (tasteBias * 100.0).roundToInt() / 100.0
        )
    }

    /**
     * Step 6: `moduleRouting`
     */
    fun buildModuleRoutingPlan(
        selectedEngine: AiEngineConfig,
        agencyPackUnlocked: Boolean
    ): ModuleRoutingPlan {
        val engineId = selectedEngine.id.lowercase(Locale.ROOT)
        val isHook = engineId.contains("hook")
        val isCut = engineId.contains("short")

        val items = listOf(
            ModuleRoutingItem(
                name = "VoxIQ",
                role = "media_to_script",
                active = false,
                maxFileGb = 1
            ),
            ModuleRoutingItem(
                name = "RankIQ",
                role = "seo_intent_packaging",
                active = true,
                outputs = listOf("titles_3_5", "curiosity_gap_title", "description", "tags", "hashtags_3_5", "community_poll", "persona_queries", "trendsUrl")
            ),
            ModuleRoutingItem(
                name = "HookIQ",
                role = "opening_hooks_3_5s",
                active = isHook
            ),
            ModuleRoutingItem(
                name = "CutIQ",
                role = "shorts_reels_30_60s",
                active = isCut
            ),
            ModuleRoutingItem(
                name = "ScanIQ",
                role = "verification_legal_guardrail",
                active = true
            ),
            ModuleRoutingItem(
                name = "AgencyPack",
                role = "external_multi_angle_gated",
                active = agencyPackUnlocked,
                unlockModes = listOf("subscription", "rewarded_ad_unlock")
            )
        )

        return ModuleRoutingPlan(
            activePrimaryModule = "RankIQ",
            modules = items,
            agencyPackUnlocked = agencyPackUnlocked
        )
    }

    /**
     * Step 7: `humanTonePolisher`
     * - Strips `ANTI_AI_BLACKLIST`
     * - Scores & picks 3–5 titles across mandatory slots with `TitleScore`
     * - Enforces `titleChars` [38, 62] and `hashtagsCount` [3, 5]
     * - Assembles 3-part Description: Lines 1–2 (`problem` + `feelingArc[0]`), Middle (`benefit` + `[MM:SS]` funny/serious beats), End (`sourceAttribution` + 3–5 hashtags)
     * - Populates all 5 Keyword buckets with `Script-based estimate (not live Google traffic)`
     */
    fun humanTonePolisher(
        rawTitles: List<String>,
        rawDescription: String,
        rawHashtags: List<String>,
        rawKeywords: List<String>,
        contextV1: CoreContextV1,
        languageLocked: Boolean,
        quarantine: NoiseQuarantineResult,
        styleRec: StyleBiasRecommendation,
        hookIqHooks: List<String> = emptyList(),
        cutIqBeats: List<String> = emptyList()
    ): PolishedDraftBundle {
        val topic = contextV1.topic.ifBlank { "Creator Guide" }
        val isHinglish = contextV1.language.equals("hinglish", ignoreCase = true)

        // Filter out quarantined noise and ScanIQ hardBlockPublicSeo terms BEFORE scoring
        fun isCandidateSafeAndClean(text: String): Boolean {
            if (ScanIqEngine.containsHardBlockedTerms(text)) return false
            val lower = text.lowercase(Locale.ROOT)
            val leakedToken = quarantine.removedTokens.firstOrNull { tok ->
                tok.length >= 3 && Regex("""\b${Regex.escape(tok.lowercase(Locale.ROOT))}\b""").containsMatchIn(lower)
            }
            return leakedToken == null
        }

        // Build slot-targeted title pool
        val curiosityFromCatch = if (isHinglish) {
            fitTitleRange("${trimAtWord(contextV1.hiddenCatch, 44)}? ($topic)", topic, contextV1.language, languageLocked)
        } else {
            fitTitleRange("Why Most Miss This Catch in $topic", topic, contextV1.language, languageLocked)
        }
        val lossAversionTitle = if (isHinglish) {
            fitTitleRange("$topic Mein Ye Galti Mat Karna | Save Reach", topic, contextV1.language, languageLocked)
        } else {
            fitTitleRange("Avoid This Common $topic Mistake (Fix)", topic, contextV1.language, languageLocked)
        }
        val exploitTitle = fitTitleRange(
            styleAngleTitle(styleRec.styleBias, topic, isHinglish),
            topic, contextV1.language, languageLocked
        )
        val exploreTitle1 = fitTitleRange(
            styleAngleTitle(styleRec.explorationSlot, topic, isHinglish),
            topic, contextV1.language, languageLocked
        )
        val exploreTitle2 = fitTitleRange(
            if (isHinglish) "$topic Real Breakdown & Honest Results" else "$topic Practical Setup: What Actually Works",
            topic, contextV1.language, languageLocked
        )

        val cleanedBase = rawTitles
            .map { stripAntiAiCliches(it) }
            .filter { isCandidateSafeAndClean(it) }
            .map { fitTitleRange(it, topic, contextV1.language, languageLocked) }

        val slotCandidates = listOf(
            "best_match" to (listOf(exploitTitle) + cleanedBase).firstOrNull { isCandidateSafeAndClean(it) }.orEmpty(),
            "curiosity_gap" to curiosityFromCatch,
            "loss_aversion_or_intent" to lossAversionTitle,
            "exploration_slot_1" to exploreTitle1,
            "exploration_slot_2" to (cleanedBase.getOrNull(1)?.takeIf { !it.equals(exploitTitle, ignoreCase = true) } ?: exploreTitle2)
        ).filter { it.second.isNotBlank() && isCandidateSafeAndClean(it.second) }

        val scoredDetails = slotCandidates
            .distinctBy { it.second.lowercase(Locale.ROOT) }
            .map { (slot, title) ->
                scoreTitleCandidate(title, slot, contextV1, styleRec)
            }
            .let { list ->
                val sortedBestFirst = list.sortedByDescending {
                    if (it.slot == "best_match") it.score + 0.05 else it.score
                }
                if (sortedBestFirst.size >= 3) sortedBestFirst.take(5)
                else {
                    val extras = buildFallbackTitles(contextV1)
                        .map { fitTitleRange(stripAntiAiCliches(it), topic, contextV1.language, languageLocked) }
                        .filter { isCandidateSafeAndClean(it) }
                        .map { scoreTitleCandidate(it, "best_match", contextV1, styleRec) }
                    (sortedBestFirst + extras).distinctBy { it.title.lowercase(Locale.ROOT) }.take(5)
                }
            }

        val polishedTitles = scoredDetails.map { it.title }

        // Hashtags strictly 3–5 (no stuffing)
        val polishedHashtags = rawHashtags
            .map { stripAntiAiCliches(it).trim() }
            .filter { it.startsWith("#") && it.length >= 3 && !ScanIqEngine.containsHardBlockedTerms(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(CoreEngineConstants.HASHTAGS_MAX_COUNT)
            .let { tags ->
                if (tags.size >= CoreEngineConstants.HASHTAGS_MIN_COUNT) tags
                else {
                    val fallback = listOf(
                        "#${topic.replace(Regex("""[^A-Za-z0-9]"""), "").take(18).ifBlank { "CreatorGuide" }}",
                        "#YouTubeSEO",
                        "#CreatorTips"
                    ).distinct()
                    (tags + fallback).distinctBy { it.lowercase(Locale.ROOT) }
                        .take(CoreEngineConstants.HASHTAGS_MAX_COUNT)
                }
            }

        // Source attribution (`spoken_script` vs `estimated`)
        val cleanLower = contextV1.cleanScript.lowercase(Locale.ROOT)
        val topicTag = if (topic.split(" ").any { w -> w.length >= 3 && cleanLower.contains(w.lowercase(Locale.ROOT)) }) {
            CoreEngineConstants.SOURCE_TAG_SPOKEN
        } else {
            CoreEngineConstants.SOURCE_TAG_ESTIMATED
        }
        val hooksTag = if (contextV1.toneSegments.any { it.summary.length >= 12 }) {
            CoreEngineConstants.SOURCE_TAG_SPOKEN
        } else {
            CoreEngineConstants.SOURCE_TAG_ESTIMATED
        }

        val attribution = linkedMapOf(
            "topic_and_titles" to "${topicTag}: Grounded in '${contextV1.topic}' & TitleScore (0.35 Topic + 0.25 Arc + 0.20 Psych + 0.20 Taste, ${contextV1.language}, locked=$languageLocked)",
            "description" to "${CoreEngineConstants.SOURCE_TAG_SPOKEN}: Problem + FeelingArc[0] opening, Benefit + [MM:SS] funny/serious beats",
            "keywords" to "${CoreEngineConstants.SOURCE_TAG_ESTIMATED}: 5-bucket N-gram & regional India queries • ${CoreEngineConstants.ESTIMATE_LABEL}",
            "community_poll" to "$topicTag: Derived from cleanScript, hiddenCatch & feelingArc (${contextV1.language}, locked=$languageLocked)",
            "hooks_and_cuts" to "$hooksTag: Pacing beats derived from script turns",
            "source_meta" to "rawLabelHidden=${contextV1.sourceMeta.rawLabelHidden} (non-parsed Source badge only)"
        )

        // Mandatory Description Assembly Formula:
        // Lines 1–2 = problem + feelingArc[0] validation
        // Middle = benefit + toneSegments [MM:SS] beats (funny vs serious cues)
        // End = sourceAttribution ("spoken_script" vs "estimated") + 3–5 hashtags (no stuffing)
        val assembledDesc = assembleStructuredDescription(
            contextV1 = contextV1,
            fallbackRawDesc = rawDescription,
            polishedHashtags = polishedHashtags,
            topicSourceTag = topicTag
        )

        val cleanHooks = hookIqHooks.map { stripAntiAiCliches(it) }.filter { it.isNotBlank() }
        val cleanCuts = cutIqBeats.map { stripAntiAiCliches(it) }.filter { it.isNotBlank() }

        return PolishedDraftBundle(
            titles = polishedTitles,
            titleScores = scoredDetails,
            description = assembledDesc,
            hashtags = polishedHashtags,
            keywords = rawKeywords,
            hookIqHooks = cleanHooks,
            cutIqBeats = cleanCuts,
            sourceAttribution = attribution,
            estimateLabel = CoreEngineConstants.ESTIMATE_LABEL
        )
    }

    /**
     * Mandatory 5-Bucket Keyword Selection:
     * `["primary", "long_tail", "problem_first", "gen_z", "voice_search"]`
     * Grounded in `cleanScript` or `regionalContextLock`, labeled with `ESTIMATE_LABEL`.
     */
    fun buildFiveBucketKeywords(
        contextV1: CoreContextV1,
        baseKeywords: List<String>
    ): List<KeywordCategoryGroup> {
        val topicLower = contextV1.topic.lowercase(Locale.ROOT).trim().ifBlank { "video guide" }
        val regionalSuffix = if (contextV1.regionalLockINOrTerms()) "india" else "guide"
        val cleanFiltered = baseKeywords
            .filter { kw ->
                !ScanIqEngine.containsHardBlockedTerms(kw) &&
                    contextV1.sourceMeta.quarantinedTokens.none { q ->
                        q.length >= 3 && kw.equals(q, ignoreCase = true)
                    }
            }

        val primary = buildList {
            add(contextV1.topic)
            contextV1.regionalContextTerms.forEach { term -> add("$term ${contextV1.topic.split(" ").firstOrNull() ?: "guide"}".trim()) }
            cleanFiltered.take(3).forEach { add(it) }
        }.distinctBy { it.lowercase(Locale.ROOT) }.take(4)

        val longTail = buildList {
            add("$topicLower step by step in ${contextV1.language.lowercase(Locale.ROOT)}")
            add("$topicLower ka sahi tarika $regionalSuffix")
            cleanFiltered.drop(2).take(2).forEach { add("$it complete breakdown") }
        }.distinctBy { it.lowercase(Locale.ROOT) }.take(4)

        val problemFirst = buildList {
            add("$topicLower common mistake fix")
            add("why $topicLower fails $regionalSuffix")
            add("$topicLower mein galti kaise rokein")
        }.distinctBy { it.lowercase(Locale.ROOT) }.take(3)

        val genZ = buildList {
            add("$topicLower real talk no fluff")
            add("$topicLower hacks $regionalSuffix 2026")
            add("$topicLower quick breakdown shorts")
        }.distinctBy { it.lowercase(Locale.ROOT) }.take(3)

        val voiceSearch = buildList {
            add("how to fix $topicLower without mistakes")
            add("$topicLower kya hai aur kaise kaam karta hai")
            add("best way to start $topicLower today")
        }.distinctBy { it.lowercase(Locale.ROOT) }.take(3)

        return listOf(
            KeywordCategoryGroup("primary • Primary (${CoreEngineConstants.ESTIMATE_LABEL})", primary),
            KeywordCategoryGroup("long_tail • Long-Tail (${CoreEngineConstants.ESTIMATE_LABEL})", longTail),
            KeywordCategoryGroup("problem_first • Problem-First (${CoreEngineConstants.ESTIMATE_LABEL})", problemFirst),
            KeywordCategoryGroup("gen_z • Gen-Z & Hinglish (${CoreEngineConstants.ESTIMATE_LABEL})", genZ),
            KeywordCategoryGroup("voice_search • Voice Search (${CoreEngineConstants.ESTIMATE_LABEL})", voiceSearch)
        ).filter { it.items.isNotEmpty() }
    }

    /**
     * Full 8-step execution pipeline for SKRIPZO Core Engine Update 1.0.
     */
    fun runPipeline(
        rawScript: String,
        platform: PlatformPreset,
        inputLanguage: String,
        outputLanguage: String,
        engine: AiEngineConfig,
        includeTitle: Boolean,
        includeDescription: Boolean,
        includeHashtags: Boolean,
        hashtagCount: Int,
        includeKeywords: Boolean,
        includePoll: Boolean = true,
        brandContext: String = "",
        fileName: String? = null,
        headerLabels: List<String> = emptyList(),
        languageLocked: Boolean = true,
        regionalLockIN: Boolean = true,
        agencyPackUnlocked: Boolean = false,
        tasteCacheStore: TasteCacheStore? = null,
        bypassCache: Boolean = false,
        lastTriggerAtMillis: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<CoreEngineExecutionOutput> {
        // Step 1: noiseQuarantine
        val quarantine = noiseQuarantine(
            rawScript = rawScript,
            fileName = fileName,
            headerLabels = headerLabels
        )
        val effectiveClean = quarantine.cleanScript.ifBlank { rawScript.trim() }
        if (effectiveClean.length < 5) {
            return Result.failure(IllegalArgumentException("Enter a valid spoken or written script before generating."))
        }

        // Step 2: lengthBudgetGuard
        val budget = lengthBudgetGuard(
            cleanScript = effectiveClean,
            lastTriggerAtMillis = lastTriggerAtMillis,
            nowMillis = nowMillis
        )
        if (budget.cooldownRemainingSec > 0) {
            return Result.failure(
                CooldownActiveException(
                    remainingSeconds = budget.cooldownRemainingSec,
                    message = "Please wait ${budget.cooldownRemainingSec}s before starting another generation."
                )
            )
        }

        val resolvedLang = if (outputLanguage.equals("Auto-Detect", ignoreCase = true) ||
            outputLanguage.equals("Same as Input", ignoreCase = true)
        ) {
            detectPreferredLanguageLabel(effectiveClean, "hinglish", regionalLockIN)
        } else {
            outputLanguage.trim().ifBlank { "Hinglish" }
        }
        val scriptHash = sha256(effectiveClean)
        val modeKey = "${engine.id}_${platform.name}_${if (agencyPackUnlocked) "agency" else "std"}"

        // Step 3: cacheLookup (`taste_cache_v1`)
        if (!bypassCache && tasteCacheStore != null) {
            val lookup = tasteCacheStore.cacheLookup(scriptHash, modeKey, resolvedLang)
            if (lookup.cacheHit && lookup.cachedBundle != null) {
                val cached = lookup.cachedBundle
                val wwUrl = cached.trendsWorldwideUrl.ifBlank {
                    buildGoogleTrendsUrl(cached.contextV1.topic, regionalLockIN = false)
                }
                val cachedAgencyAngles = if (agencyPackUnlocked) {
                    buildAgencyMultiAngles(cached.contextV1, cached.trendsUrl)
                } else emptyList()

                val resolvedCachedPoll = if (includePoll) {
                    cached.communityPoll ?: generateCommunityPoll(
                        contextV1 = cached.contextV1,
                        platform = platform,
                        quarantine = quarantine,
                        styleBias = StyleAngle.CURIOSITY_GAP
                    )
                } else null

                val scanIq = ScanIqEngine.verify(
                    rawScript = rawScript,
                    draftTitles = if (includeTitle) cached.titles else emptyList(),
                    draftDescription = if (includeDescription) cached.description else "",
                    draftHashtags = if (includeHashtags) cached.hashtags else emptyList(),
                    draftKeywords = if (includeKeywords) cached.keywords else emptyList(),
                    contextV1 = cached.contextV1,
                    draftHooks = cached.hookIqHooks,
                    draftShortsScript = cached.cutIqBeats,
                    draftPoll = resolvedCachedPoll,
                    tasteCacheStore = tasteCacheStore,
                    actionTaken = "CACHE_HIT_VERIFY"
                )
                val safe = scanIq.publicSeoSafeBundle
                val safePaired = if (scanIq.hardBlocked) {
                    safe.titles.mapIndexed { idx, t ->
                        val tag = safe.hashtags.getOrElse(idx % safe.hashtags.size.coerceAtLeast(1)) { "#CreatorGuide" }
                        "$t $tag"
                    }
                } else {
                    cached.pairedTitlesWithHashtag
                }

                val bundleJson = buildExportBundleJson(
                    contextV1 = cached.contextV1,
                    titles = safe.titles,
                    description = safe.description,
                    hashtags = safe.hashtags,
                    keywords = safe.keywords,
                    keywordGroups = cached.keywordCategoryGroups,
                    hooks = cached.hookIqHooks,
                    cuts = cached.cutIqBeats,
                    communityPoll = safe.communityPoll,
                    scanIq = scanIq,
                    trendsUrl = cached.trendsUrl,
                    trendsWorldwideUrl = wwUrl
                )
                val cachedAgencyBundle = if (agencyPackUnlocked) {
                    buildAgencyPackBundle(cached.contextV1, safe.keywords, bundleJson)
                } else AgencyPackBundle()

                val response = SeoBundleResponse(
                    titles = safe.titles,
                    pairedTitlesWithHashtag = safePaired,
                    titleScores = cached.titleScores,
                    bestRecommendedTitleIndex = 0,
                    description = safe.description,
                    hashtags = safe.hashtags,
                    keywords = safe.keywords,
                    keywordCategoryGroups = cached.keywordCategoryGroups,
                    policyAlerts = ScanIqEngine.toPolicyAlerts(scanIq.findings),
                    qualityScore = cached.qualityScore,
                    syncBadgeNote = "${META.engine} • Instant Taste Cache (${cached.contextV1.language}) • ${CoreEngineConstants.ESTIMATE_LABEL}",
                    contextV1 = cached.contextV1,
                    trendsUrl = cached.trendsUrl,
                    trendsWorldwideUrl = wwUrl,
                    estimateLabel = CoreEngineConstants.ESTIMATE_LABEL,
                    agencyPackAngles = cachedAgencyAngles,
                    agencyPackBundle = cachedAgencyBundle,
                    agencyPackUnlocked = agencyPackUnlocked,
                    hookIqOpeningHooks = cached.hookIqHooks,
                    cutIqShortsBeats = cached.cutIqBeats,
                    communityPoll = safe.communityPoll,
                    scanIqResult = scanIq,
                    exportBundleJson = bundleJson,
                    fromTasteCache = true,
                    chunkCount = budget.chunks.size,
                    timestampsPreserved = budget.timestampsPreserved
                )
                return Result.success(
                    CoreEngineExecutionOutput(
                        response = response,
                        noiseQuarantine = quarantine,
                        lengthBudget = budget,
                        cacheHit = true,
                        routingPlan = buildModuleRoutingPlan(engine, agencyPackUnlocked)
                    )
                )
            }
        }

        // Step 4: analyzeCoreContext (`fourStageAnalyzer`)
        val fourStage = fourStageAnalyzer(
            chunks = budget.chunks,
            regionalLockIN = regionalLockIN,
            outputLanguage = resolvedLang
        )

        // Step 5: loadTasteBias (`preferenceMemory`: 75% exploit / 25% explore)
        val styleRec = tasteCacheStore?.resolveStyleBias(
            topic = fourStage.topic,
            deterministicSeed = scriptHash.hashCode()
        ) ?: StyleBiasRecommendation(
            styleBias = StyleAngle.SEARCH_FOCUSED,
            explorationSlot = StyleAngle.CURIOSITY_GAP
        )

        // Step 6: routeModules
        val routingPlan = buildModuleRoutingPlan(engine, agencyPackUnlocked)
        val formatLabel = when (platform) {
            PlatformPreset.YOUTUBE_SHORTS -> "shorts"
            PlatformPreset.INSTAGRAM_REELS,
            PlatformPreset.SNAPCHAT -> "reels"
            PlatformPreset.X_TWITTER -> "short_post"
            PlatformPreset.FACEBOOK,
            PlatformPreset.YOUTUBE_LONG,
            PlatformPreset.ALL_PLATFORMS -> "long"
        }

        val initialContext = CoreContextV1(
            key = CoreEngineConstants.CONTEXT_KEY,
            sourceMeta = quarantine.sourceMeta,
            cleanScript = effectiveClean,
            language = resolvedLang,
            languageLocked = languageLocked,
            format = formatLabel,
            topic = fourStage.topic,
            problem = fourStage.problem,
            benefit = fourStage.benefit,
            hiddenCatch = fourStage.hiddenCatch,
            toneSegments = fourStage.toneSegments,
            feelingArc = fourStage.feelingArc,
            psychologyScores = fourStage.psychologyScores,
            regionalContextTerms = fourStage.regionalContextTerms
        )

        val localResult = LocalMetadataGenerator.generateSeoAssets(
            script = effectiveClean,
            platform = platform,
            inputLanguage = inputLanguage,
            outputLanguage = resolvedLang,
            engine = engine,
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = hashtagCount.coerceIn(CoreEngineConstants.HASHTAGS_MIN_COUNT, CoreEngineConstants.HASHTAGS_MAX_COUNT),
            includeKeywords = true,
            brandContext = brandContext
        ).getOrElse { err ->
            return Result.failure(err)
        }

        val fiveBucketGroups = buildFiveBucketKeywords(initialContext, localResult.keywords)
        val flattenedKeywords = fiveBucketGroups.flatMap { it.items }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .ifEmpty { localResult.keywords }

        val hookIqDrafts = buildHookIqDrafts(initialContext)
        val cutIqDrafts = buildCutIqBeats(initialContext)

        // Step 7: humanTonePolisher (mandatory TitleScore, 3-part Description, 3–5 hashtags)
        val polished = humanTonePolisher(
            rawTitles = localResult.titles,
            rawDescription = localResult.description,
            rawHashtags = localResult.hashtags,
            rawKeywords = flattenedKeywords,
            contextV1 = initialContext,
            languageLocked = languageLocked,
            quarantine = quarantine,
            styleRec = styleRec,
            hookIqHooks = hookIqDrafts,
            cutIqBeats = cutIqDrafts
        )

        val finalContext = initialContext.copy(sourceAttribution = polished.sourceAttribution)
        val generatedPoll = generateCommunityPoll(
            contextV1 = finalContext,
            platform = platform,
            quarantine = quarantine,
            styleBias = styleRec.styleBias,
            variantSeed = scriptHash.hashCode()
        )
        val trendsUrl = buildGoogleTrendsUrl(finalContext.topic, regionalLockIN = regionalLockIN)
        val trendsWorldwideUrl = buildGoogleTrendsUrl(finalContext.topic, regionalLockIN = false)
        val pairedTitles = polished.titles.mapIndexed { idx, title ->
            val tag = polished.hashtags.getOrElse(idx % polished.hashtags.size) { "#YouTubeSEO" }
            "$title $tag"
        }

        // Step 8: scanIqVerifyAndModal (`ScanIQ`) across ALL outputs + Community Poll + script
        val scanIq = ScanIqEngine.verify(
            rawScript = rawScript,
            draftTitles = if (includeTitle) polished.titles else emptyList(),
            draftDescription = if (includeDescription) polished.description else "",
            draftHashtags = if (includeHashtags) polished.hashtags else emptyList(),
            draftKeywords = if (includeKeywords) polished.keywords else emptyList(),
            contextV1 = finalContext,
            draftHooks = polished.hookIqHooks,
            draftShortsScript = polished.cutIqBeats,
            draftPoll = if (includePoll) generatedPoll else null,
            tasteCacheStore = tasteCacheStore,
            actionTaken = "PIPELINE_VERIFY"
        )

        if (tasteCacheStore != null && !scanIq.hardBlocked) {
            tasteCacheStore.putCachedBundle(
                TasteCachedBundle(
                    cacheKey = TasteCacheStore.buildCacheKey(scriptHash, modeKey, resolvedLang),
                    scriptHash = scriptHash,
                    mode = modeKey,
                    language = resolvedLang,
                    titles = polished.titles,
                    pairedTitlesWithHashtag = pairedTitles,
                    titleScores = polished.titleScores,
                    description = polished.description,
                    hashtags = polished.hashtags,
                    keywords = polished.keywords,
                    keywordCategoryGroups = fiveBucketGroups,
                    contextV1 = finalContext,
                    trendsUrl = trendsUrl,
                    trendsWorldwideUrl = trendsWorldwideUrl,
                    qualityScore = localResult.qualityScore,
                    hookIqHooks = polished.hookIqHooks,
                    cutIqBeats = polished.cutIqBeats,
                    communityPoll = generatedPoll
                )
            )
        }

        val safe = scanIq.publicSeoSafeBundle
        val safePaired = if (scanIq.hardBlocked) {
            safe.titles.mapIndexed { idx, t ->
                val tag = safe.hashtags.getOrElse(idx % safe.hashtags.size.coerceAtLeast(1)) { "#CreatorGuide" }
                "$t $tag"
            }
        } else {
            pairedTitles
        }

        val bundleJson = buildExportBundleJson(
            contextV1 = finalContext,
            titles = if (includeTitle) safe.titles else emptyList(),
            description = if (includeDescription) safe.description else "",
            hashtags = if (includeHashtags) safe.hashtags else emptyList(),
            keywords = if (includeKeywords) safe.keywords else emptyList(),
            keywordGroups = if (includeKeywords && !scanIq.hardBlocked) fiveBucketGroups else emptyList(),
            hooks = polished.hookIqHooks,
            cuts = polished.cutIqBeats,
            communityPoll = if (includePoll) safe.communityPoll else null,
            scanIq = scanIq,
            trendsUrl = trendsUrl,
            trendsWorldwideUrl = trendsWorldwideUrl
        )

        val agencyAngles = if (agencyPackUnlocked) {
            buildAgencyMultiAngles(finalContext, trendsUrl)
        } else emptyList()
        val agencyBundle = if (agencyPackUnlocked) {
            buildAgencyPackBundle(finalContext, safe.keywords, bundleJson)
        } else AgencyPackBundle()

        val response = SeoBundleResponse(
            titles = if (includeTitle) safe.titles else emptyList(),
            pairedTitlesWithHashtag = if (includeTitle) safePaired else emptyList(),
            titleScores = if (includeTitle) polished.titleScores else emptyList(),
            bestRecommendedTitleIndex = 0,
            description = if (includeDescription) safe.description else "",
            hashtags = if (includeHashtags) safe.hashtags else emptyList(),
            keywords = if (includeKeywords) safe.keywords else emptyList(),
            keywordCategoryGroups = if (includeKeywords && !scanIq.hardBlocked) fiveBucketGroups else emptyList(),
            policyAlerts = ScanIqEngine.toPolicyAlerts(scanIq.findings),
            qualityScore = localResult.qualityScore,
            syncBadgeNote = "${META.engine} • ${engine.displayName} • ${styleRec.styleBias.label} • ${CoreEngineConstants.ESTIMATE_LABEL}",
            contextV1 = finalContext,
            trendsUrl = trendsUrl,
            trendsWorldwideUrl = trendsWorldwideUrl,
            estimateLabel = CoreEngineConstants.ESTIMATE_LABEL,
            agencyPackAngles = agencyAngles,
            agencyPackBundle = agencyBundle,
            agencyPackUnlocked = agencyPackUnlocked,
            hookIqOpeningHooks = polished.hookIqHooks,
            cutIqShortsBeats = polished.cutIqBeats,
            communityPoll = if (includePoll) safe.communityPoll else null,
            scanIqResult = scanIq,
            exportBundleJson = bundleJson,
            fromTasteCache = false,
            chunkCount = budget.chunks.size,
            timestampsPreserved = budget.timestampsPreserved
        )

        return Result.success(
            CoreEngineExecutionOutput(
                response = response,
                noiseQuarantine = quarantine,
                lengthBudget = budget,
                cacheHit = false,
                routingPlan = routingPlan
            )
        )
    }

    /**
     * 1-tap Google Trends YouTube India / Worldwide 3-month link (`date=today 3-m`, `gprop=youtube`).
     */
    fun buildGoogleTrendsUrl(topic: String, regionalLockIN: Boolean = true): String {
        val clean = topic.replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(64)
            .ifBlank { "youtube seo" }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        return if (regionalLockIN) {
            "https://trends.google.com/trends/explore?date=today%203-m&geo=IN&gprop=youtube&q=$encoded"
        } else {
            "https://trends.google.com/trends/explore?date=today%203-m&gprop=youtube&q=$encoded"
        }
    }

    fun stripAntiAiCliches(raw: String): String {
        var out = raw
        for (phrase in CoreEngineConstants.ANTI_AI_BLACKLIST) {
            out = out.replace(Regex("""\b${Regex.escape(phrase)}[,:\s\-]*""", RegexOption.IGNORE_CASE), " ")
        }
        return out.lines()
            .joinToString("\n") { line -> line.replace(Regex("""[ \t]+"""), " ").trim() }
            .trim()
    }

    fun fitTitleRange(
        rawTitle: String,
        topic: String,
        language: String,
        languageLocked: Boolean
    ): String {
        val noTrailingTag = rawTitle.replace(Regex("""\s*#[A-Za-z0-9_]+$"""), "").trim()
        var candidate = noTrailingTag.replace(Regex("""\s+"""), " ").trim()

        if (candidate.length > CoreEngineConstants.TITLE_MAX_CHARS) {
            candidate = trimAtWord(candidate, CoreEngineConstants.TITLE_MAX_CHARS)
        }

        if (candidate.length < CoreEngineConstants.TITLE_MIN_CHARS) {
            val suffix = when {
                languageLocked && language.equals("Hindi", ignoreCase = true) -> " | पूरी स्टेप-बाय-स्टेप गाइड"
                languageLocked && language.equals("Hinglish", ignoreCase = true) -> " | Step-by-Step Sahi Tarika"
                else -> " | Complete Step-by-Step Guide"
            }
            val cleanTopic = topic.trim().ifBlank { "Creator Tips" }
            candidate = if (!candidate.contains(cleanTopic, ignoreCase = true) && candidate.length + cleanTopic.length + 3 <= CoreEngineConstants.TITLE_MAX_CHARS) {
                "$cleanTopic: $candidate"
            } else {
                "$candidate$suffix"
            }
            if (candidate.length > CoreEngineConstants.TITLE_MAX_CHARS) {
                candidate = trimAtWord(candidate, CoreEngineConstants.TITLE_MAX_CHARS)
            }
            if (candidate.length < CoreEngineConstants.TITLE_MIN_CHARS) {
                val pad = if (language.equals("Hinglish", ignoreCase = true)) " — Full Breakdown Guide" else " — Practical Creator Guide"
                val combined = "$candidate$pad"
                candidate = if (combined.length > CoreEngineConstants.TITLE_MAX_CHARS) {
                    combined.take(CoreEngineConstants.TITLE_MAX_CHARS).trimEnd()
                } else {
                    combined
                }
            }
        }

        return candidate
    }

    fun buildAgencyMultiAngles(contextV1: CoreContextV1, trendsUrl: String): List<AgencyAngleDraft> {
        val topic = contextV1.topic.ifBlank { "Your Topic" }
        val isHinglish = contextV1.language.equals("hinglish", ignoreCase = true)
        return listOf(
            AgencyAngleDraft(
                angleTitle = "1. Search-First Authority",
                headline = fitTitleRange("$topic Ka Sahi Tarika | Step-by-Step Breakdown", topic, contextV1.language, contextV1.languageLocked),
                hookLine = if (isHinglish) "First 4s: \"$topic mein sabse badi confusion aaj 2 minute mein clear.\"" else "First 4s: \"Here is the clean step-by-step system for $topic.\"",
                seoNote = "Front-loads core query + links Trends 3m check ($trendsUrl)"
            ),
            AgencyAngleDraft(
                angleTitle = "2. Loss-Aversion / Mistake",
                headline = fitTitleRange("$topic Mein Ye Galti Mat Karna | Save Your Reach", topic, contextV1.language, contextV1.languageLocked),
                hookLine = "Targets Loss Aversion (${contextV1.psychologyScores.lossAversion}/100): ${trimAtWord(contextV1.problem, 64)}",
                seoNote = "High CTR for browse & suggested feed viewers"
            ),
            AgencyAngleDraft(
                angleTitle = "3. Curiosity Gap (Hidden Catch)",
                headline = fitTitleRange("Why Most Creators Miss This Catch in $topic", topic, contextV1.language, contextV1.languageLocked),
                hookLine = "Targets Curiosity Gap (${contextV1.psychologyScores.curiosityGap}/100): ${trimAtWord(contextV1.hiddenCatch, 64)}",
                seoNote = "Pairs cleanly with 3–5 focused hashtags"
            ),
            AgencyAngleDraft(
                angleTitle = "4. Fast Outcome / Benefit",
                headline = fitTitleRange("$topic Se Better Result Kaise Payein Easily", topic, contextV1.language, contextV1.languageLocked),
                hookLine = "Targets Effort-to-Reward (${contextV1.psychologyScores.effortToReward}/100): ${trimAtWord(contextV1.benefit, 64)}",
                seoNote = "Ideal for tutorials & evergreen search"
            )
        )
    }

    fun buildAgencyPackBundle(
        contextV1: CoreContextV1,
        keywords: List<String>,
        exportBundleJson: String
    ): AgencyPackBundle {
        val topic = contextV1.topic.ifBlank { "Creator Guide" }
        val chapteredDesc = buildString {
            appendLine("Problem Focus: ${contextV1.problem}")
            appendLine("Practical Payoff: ${contextV1.benefit}")
            if (contextV1.toneSegments.isNotEmpty()) {
                appendLine()
                appendLine("CHAPTERS:")
                contextV1.toneSegments.take(6).forEach { seg ->
                    appendLine("${seg.timestamp} [${seg.toneTag}] ${seg.summary}")
                }
            }
        }.trim()

        val tofu = keywords.take(3).ifEmpty { listOf("$topic explained", "$topic kya hai") }
        val mofu = listOf("$topic step by step", "$topic mistake fix", "$topic vs alternatives")
        val bofu = listOf("how to set up $topic", "$topic checklist india", "$topic action plan")

        return AgencyPackBundle(
            chapteredDescription = chapteredDesc,
            funnelKeywordMap = linkedMapOf(
                "ToFu (Awareness)" to tofu,
                "MoFu (Consideration)" to mofu,
                "BoFu (Action Intent)" to bofu
            ),
            creatorVoicePresets = listOf(
                "Direct Hinglish Mentor (No Hype, Action First)",
                "Calm Analyst (Problem -> Hidden Catch -> Proof)",
                "Punchy Shorts Narrator (3s Hook + Rapid Beats)"
            ),
            exportBundleJson = exportBundleJson
        )
    }

    fun buildExportBundleJson(
        contextV1: CoreContextV1,
        titles: List<String>,
        description: String,
        hashtags: List<String>,
        keywords: List<String>,
        keywordGroups: List<KeywordCategoryGroup>,
        hooks: List<String>,
        cuts: List<String>,
        communityPoll: CommunityPollDraft? = null,
        scanIq: ScanIqVerificationResult,
        trendsUrl: String,
        trendsWorldwideUrl: String
    ): String {
        return JSONObject().apply {
            put("engineMeta", JSONObject().apply {
                put("appName", META.app)
                put("studio", META.studio)
                put("engineName", META.engine)
                put("schemaVersion", META.schemaVersion)
                put("themeDefault", META.theme)
                put("removedFlows", JSONArray(META.removed))
            })
            put("context_v1", JSONObject().apply {
                put("language", contextV1.language)
                put("languageLocked", contextV1.languageLocked)
                put("topic", contextV1.topic)
                put("problem", contextV1.problem)
                put("benefit", contextV1.benefit)
                put("hiddenCatch", contextV1.hiddenCatch)
                put("regionalContextTerms", JSONArray(contextV1.regionalContextTerms))
                put("toneSegments", JSONArray().apply {
                    contextV1.toneSegments.forEach { s ->
                        put(JSONObject().apply {
                            put("timestamp", s.timestamp)
                            put("toneTag", s.toneTag)
                            put("summary", s.summary)
                        })
                    }
                })
                put("sourceMeta", JSONObject().apply {
                    put("origin", contextV1.sourceMeta.origin ?: "")
                    put("rawLabelHidden", contextV1.sourceMeta.rawLabelHidden)
                })
            })
            put("RankIQ", JSONObject().apply {
                put("titles", JSONArray(titles))
                put("description", description)
                put("hashtags", JSONArray(hashtags))
                put("keywords", JSONArray(keywords))
                put("keywordBuckets", JSONArray().apply {
                    keywordGroups.forEach { g ->
                        put(JSONObject().apply {
                            put("bucket", g.categoryTitle)
                            put("items", JSONArray(g.items))
                        })
                    }
                })
                if (communityPoll != null) {
                    put("communityPoll", JSONObject().apply {
                        put("question", communityPoll.question)
                        put("pollType", communityPoll.pollType)
                        put("options", JSONArray(communityPoll.options))
                        put("includeOtherReplySlot", communityPoll.includeOtherReplySlot)
                        if (communityPoll.includeOtherReplySlot) {
                            put("otherReplySlotLabel", communityPoll.otherReplySlotLabel)
                        }
                        put("language", communityPoll.language)
                    })
                }
                put("estimateLabel", CoreEngineConstants.ESTIMATE_LABEL)
                put("trendsIndiaUrl", trendsUrl)
                put("trendsWorldwideUrl", trendsWorldwideUrl)
            })
            put("HookIQ", JSONArray(hooks))
            put("CutIQ", JSONArray(cuts))
            put("ScanIQ", JSONObject().apply {
                put("verdict", scanIq.verdict.name)
                put("hardBlocked", scanIq.hardBlocked)
                put("selfVerified", scanIq.selfVerified)
                put("canDirectCopyExport", scanIq.canDirectCopyExport)
                put("disclaimer", scanIq.disclaimer)
                put("findingsCount", scanIq.findings.size)
            })
        }.toString(2)
    }

    /**
     * Community Poll Engine (Core Engine 1.0 -> RankIQ):
     * Analyzes `cleanScript`, `topic`, `hiddenCatch`, and `feelingArc` (strictly respecting
     * `languageLocked` and `noiseQuarantine`) to produce a sharp poll question + 2–4 context-aware
     * answer options (Yes/No or Choice/Alternative) + optional "Other / Reply below" slot.
     */
    fun generateCommunityPoll(
        contextV1: CoreContextV1,
        platform: PlatformPreset = PlatformPreset.YOUTUBE_LONG,
        quarantine: NoiseQuarantineResult? = null,
        styleBias: StyleAngle = StyleAngle.CURIOSITY_GAP,
        preferYesNo: Boolean? = null,
        includeOtherSlot: Boolean = true,
        variantSeed: Int = 0
    ): CommunityPollDraft {
        val quarantinedSet = (contextV1.sourceMeta.quarantinedTokens + (quarantine?.removedTokens ?: emptyList()))
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.length >= 3 }
            .toSet()

        fun scrubPollFragment(raw: String, maxChars: Int): String {
            var cleaned = stripAntiAiCliches(raw)
                .replace(TIMESTAMP_REGEX, " ")
                .replace(FILE_EXTENSION_NOISE_REGEX, " ")
                .replace(Regex("""\[(?:Speaker\s*\d+|Music|Song|Funny|Serious)]""", RegexOption.IGNORE_CASE), " ")
            for (tok in quarantinedSet) {
                cleaned = cleaned.replace(Regex("""\b${Regex.escape(tok)}\b""", RegexOption.IGNORE_CASE), " ")
            }
            cleaned = cleaned.replace(Regex("""\s+"""), " ").trim().trim('-', ':', '|', ',', '.')
            return trimAtWord(cleaned, maxChars)
        }

        val topic = scrubPollFragment(contextV1.topic.ifBlank { "Creator Topic" }, 34).ifBlank { "Creator Topic" }
        val cleanCatch = scrubPollFragment(contextV1.hiddenCatch, 44)
        val cleanProblem = scrubPollFragment(contextV1.problem, 42)
        val cleanBenefit = scrubPollFragment(contextV1.benefit, 42)
        val arcHook = scrubPollFragment(
            contextV1.feelingArc.getOrNull(1)?.substringAfter(":", "") ?: contextV1.feelingArc.firstOrNull().orEmpty(),
            40
        )

        val resolvedLanguage = if (contextV1.languageLocked) {
            contextV1.language.ifBlank { "Hinglish" }
        } else {
            detectPreferredLanguageLabel(contextV1.cleanScript, contextV1.language, contextV1.regionalContextTerms.isNotEmpty())
        }
        val langLower = resolvedLanguage.lowercase(Locale.ROOT)
        val isHindiScript = langLower == "hindi" || resolvedLanguage.contains("हिंदी")
        val isHinglish = !isHindiScript && (langLower == "hinglish" || (!langLower.contains("english") && contextV1.regionalContextTerms.isNotEmpty()))

        val scriptLower = contextV1.cleanScript.lowercase(Locale.ROOT)
        val binaryCue = contextV1.psychologyScores.lossAversion >= 78 ||
            Regex("""\b(?:kya|have you|should|worth|yes or no|sahi ya galat)\b""").containsMatchIn(scriptLower)
        val useYesNo = preferYesNo ?: (binaryCue && kotlin.math.abs(variantSeed) % 2 == 1)

        val platformNoun = when (platform) {
            PlatformPreset.YOUTUBE_SHORTS -> "Shorts"
            PlatformPreset.INSTAGRAM_REELS -> "Reels"
            PlatformPreset.X_TWITTER -> "post"
            PlatformPreset.SNAPCHAT -> "Snap"
            PlatformPreset.FACEBOOK -> "video"
            PlatformPreset.YOUTUBE_LONG,
            PlatformPreset.ALL_PLATFORMS -> if (isHindiScript) "वीडियो" else "video"
        }

        val otherSlotLabel = when {
            isHindiScript -> "अन्य (नीचे कमेंट में लिखें)"
            isHinglish -> "Other (Neeche comments mein reply karein)"
            else -> "Other (Reply below in comments)"
        }

        if (useYesNo) {
            val catchSnippet = cleanCatch.takeIf { it.length >= 12 } ?: cleanProblem.ifBlank { topic }
            val question = when {
                isHindiScript -> "$topic में क्या आपने भी यह बात नोटिस की: $catchSnippet?"
                isHinglish -> "$topic mein kya aapko bhi yeh issue face hota hai ($catchSnippet)?"
                else -> "Have you also run into this $topic catch: $catchSnippet?"
            }
            val options = when {
                isHindiScript -> listOf(
                    "हाँ, मेरे साथ भी यही प्रॉब्लम आई है",
                    "नहीं, मेरा सेटअप पहले से सही है",
                    "कन्फ्यूज़न है — पूरा स्टेप-बाय-स्टेप $platformNoun चाहिए"
                )
                isHinglish -> listOf(
                    "Haan, exact yahi galti/issue face ho raha hai",
                    "Nahi, mera setup already sort ho chuka hai",
                    "Confused hoon — full $platformNoun breakdown chahiye"
                )
                else -> listOf(
                    "Yes — running into this exact catch",
                    "No — already fixed in my workflow",
                    "Unsure — show a step-by-step $platformNoun fix"
                )
            }
            return CommunityPollDraft(
                question = trimAtWord(question, 115),
                pollType = "yes_no",
                options = options.map { scrubPollFragment(it, 56) }.filter { it.isNotBlank() }.distinct().take(4),
                includeOtherReplySlot = includeOtherSlot,
                otherReplySlotLabel = otherSlotLabel,
                language = resolvedLanguage,
                groundedInCatch = cleanCatch
            )
        }

        val question = when {
            isHindiScript -> when (styleBias) {
                StyleAngle.MISTAKE_CONTRAST -> "$topic में सबसे ज़्यादा किस चीज़ से दिक्कत आ रही है?"
                else -> "$topic पर अगला $platformNoun किस टॉपिक पर होना चाहिए?"
            }
            isHinglish -> when {
                kotlin.math.abs(variantSeed) % 2 == 1 -> "$topic mein aapka sabse bada blocker kaunsa hai?"
                styleBias == StyleAngle.MISTAKE_CONTRAST -> "$topic mein kaunsi galti aapko sabse zyada rok rahi hai?"
                else -> "$topic par next $platformNoun breakdown kis angle par chahiye?"
            }
            else -> when {
                kotlin.math.abs(variantSeed) % 2 == 1 -> "Which $topic challenge slows you down most right now?"
                styleBias == StyleAngle.MISTAKE_CONTRAST -> "Where do you get stuck most with $topic?"
                else -> "What should the next $topic $platformNoun cover first?"
            }
        }

        val toneCueOption = contextV1.toneSegments.firstOrNull()?.let { seg ->
            val tagText = if (seg.toneTag == "funny") {
                if (isHinglish) "Real-life relatable & light examples" else "Relatable examples & myth-busting"
            } else {
                if (isHinglish) "Serious rule check & live walkthrough" else "Live walkthrough & strict checklist"
            }
            tagText
        }
        val regionalOption = if (contextV1.regionalContextTerms.isNotEmpty()) {
            val terms = contextV1.regionalContextTerms.take(3).joinToString(" / ")
            when {
                isHindiScript -> "$terms के ऑफिशियल नियम और चेकलिस्ट"
                isHinglish -> "$terms official rules & safe checklist"
                else -> "$terms compliance & practical checklist"
            }
        } else null

        val rawChoices = buildList {
            if (cleanProblem.length >= 10) {
                add(
                    when {
                        isHindiScript -> "समस्या का हल: ${trimAtWord(cleanProblem, 34)}"
                        isHinglish -> "Fix mistake: ${trimAtWord(cleanProblem, 38)}"
                        else -> "Fix blocker: ${trimAtWord(cleanProblem, 38)}"
                    }
                )
            }
            if (cleanCatch.length >= 10 && !cleanCatch.equals(cleanProblem, ignoreCase = true)) {
                add(
                    when {
                        isHindiScript -> "असली कैच: ${trimAtWord(cleanCatch, 34)}"
                        isHinglish -> "Hidden catch: ${trimAtWord(cleanCatch, 38)}"
                        else -> "Hidden catch: ${trimAtWord(cleanCatch, 38)}"
                    }
                )
            }
            if (cleanBenefit.length >= 10) {
                add(
                    when {
                        isHindiScript -> "बेहतर रिजल्ट: ${trimAtWord(cleanBenefit, 34)}"
                        isHinglish -> "Action plan: ${trimAtWord(cleanBenefit, 38)}"
                        else -> "Fast outcome: ${trimAtWord(cleanBenefit, 38)}"
                    }
                )
            }
            if (!regionalOption.isNullOrBlank()) {
                add(regionalOption)
            } else if (!toneCueOption.isNullOrBlank()) {
                add(toneCueOption)
            } else if (arcHook.length >= 10) {
                add(arcHook)
            }
        }.map { scrubPollFragment(it, 56) }
            .filter { it.length >= 6 }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .toMutableList()

        val fallbackChoices = when {
            isHindiScript -> listOf(
                "$topic की आम गलतियाँ और समाधान",
                "$topic का आसान स्टेप-बाय-स्टेप सेटअप",
                "शुरुआती लोगों के लिए ज़रूरी चेकलिस्ट"
            )
            isHinglish -> listOf(
                "$topic ki common mistakes & quick fix",
                "$topic ka step-by-step sahi tarika",
                "Real practical breakdown without fluff"
            )
            else -> listOf(
                "Common $topic mistakes & how to avoid them",
                "Step-by-step $topic setup from scratch",
                "Real workflow test & honest results"
            )
        }
        for (fb in fallbackChoices) {
            if (rawChoices.size >= 4) break
            if (rawChoices.none { it.equals(fb, ignoreCase = true) }) {
                rawChoices.add(scrubPollFragment(fb, 56))
            }
        }

        return CommunityPollDraft(
            question = trimAtWord(question, 115),
            pollType = "choice",
            options = rawChoices.take(4),
            includeOtherReplySlot = includeOtherSlot,
            otherReplySlotLabel = otherSlotLabel,
            language = resolvedLanguage,
            groundedInCatch = cleanCatch
        )
    }

    private fun assembleStructuredDescription(
        contextV1: CoreContextV1,
        fallbackRawDesc: String,
        polishedHashtags: List<String>,
        topicSourceTag: String
    ): String {
        val hookLine1 = trimAtWord(contextV1.problem, 120)
        val hookLine2 = contextV1.feelingArc.firstOrNull()
            ?.substringAfter(":", contextV1.feelingArc.firstOrNull().orEmpty())
            ?.trim()
            ?.let { "${contextV1.topic}: $it" }
            ?: trimAtWord(stripAntiAiCliches(fallbackRawDesc.lineSequence().firstOrNull().orEmpty()), 120)

        val beatsBlock = if (contextV1.toneSegments.isNotEmpty()) {
            contextV1.toneSegments.take(5).joinToString("\n") { seg ->
                "${seg.timestamp} [${seg.toneTag.replaceFirstChar { it.uppercase() }}] ${seg.summary}"
            }
        } else {
            contextV1.feelingArc.joinToString("\n")
        }

        val hashtagsLine = polishedHashtags.joinToString(" ")
        val attributionLine = "Source: $topicSourceTag • ${CoreEngineConstants.ESTIMATE_LABEL}"

        return buildString {
            // Lines 1–2: Problem + feelingArc[0] validation (search-preview safe)
            appendLine(hookLine1)
            appendLine(hookLine2)
            appendLine()
            // Middle: Benefit + toneSegments [MM:SS] beats (funny vs serious cues)
            appendLine(contextV1.benefit)
            if (beatsBlock.isNotBlank()) {
                appendLine()
                appendLine("Script Beats:")
                appendLine(beatsBlock)
            }
            appendLine()
            // End: sourceAttribution + 3–5 hashtags
            appendLine(attributionLine)
            if (hashtagsLine.isNotBlank()) {
                append(hashtagsLine)
            }
        }.trim()
    }

    private fun extractToneSegments(rawJoined: String): List<ToneSegment> {
        val lines = rawJoined.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val result = mutableListOf<ToneSegment>()
        lines.take(8).forEachIndexed { idx, line ->
            val tsMatch = TIMESTAMP_REGEX.find(line)
            val timestamp = tsMatch?.value ?: "[00:${(idx * 15).coerceAtMost(59).toString().padStart(2, '0')}]"
            val body = line.replace(TIMESTAMP_REGEX, "").trim()
            if (body.length >= 6) {
                val lower = body.lowercase(Locale.ROOT)
                val toneTag = when {
                    FUNNY_TONE_CUES.any { lower.contains(it) } -> "funny"
                    SERIOUS_TONE_CUES.any { lower.contains(it) } -> "serious"
                    else -> if (idx % 3 == 1 && body.contains("!")) "funny" else "serious"
                }
                result.add(
                    ToneSegment(
                        timestamp = timestamp,
                        toneTag = toneTag,
                        summary = trimAtWord(ScanIqEngine.sanitizeHardTokens(body), 78)
                    )
                )
            }
        }
        return result
    }

    private fun restoreUppercaseTerms(text: String, regionalTerms: List<String>): String {
        var out = text
        for (term in regionalTerms) {
            out = out.replace(Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE), term)
        }
        return out
    }

    private fun CoreContextV1.regionalLockINOrTerms(): Boolean =
        regionalContextTerms.isNotEmpty() || !language.equals("English", ignoreCase = true)

    private fun styleAngleTitle(angle: StyleAngle, topic: String, isHinglish: Boolean): String = when (angle) {
        StyleAngle.SEARCH_FOCUSED ->
            if (isHinglish) "$topic Kaise Karein? Step-by-Step Guide" else "How to Master $topic Step-by-Step Guide"
        StyleAngle.MISTAKE_CONTRAST ->
            if (isHinglish) "$topic Mein Ye 1 Galti Mat Karna (Fix)" else "$topic Mistakes Most Creators Should Avoid"
        StyleAngle.CURIOSITY_GAP ->
            if (isHinglish) "90% Log $topic Mein Kya Miss Karte Hain?" else "What Most Creators Miss About $topic Today"
        StyleAngle.BENEFIT_HOWTO ->
            if (isHinglish) "$topic Ka Sahi Tarika For Faster Results" else "$topic Explained for Better Results Fast"
    }

    private fun buildHookIqDrafts(contextV1: CoreContextV1): List<String> {
        val topic = contextV1.topic.ifBlank { "this topic" }
        val isHinglish = contextV1.language.equals("hinglish", ignoreCase = true)
        return if (isHinglish) {
            listOf(
                "[0–3s Curiosity] \"$topic karte waqt ek chhoti si galti poori reach rok deti hai — dekho kaise fix karein.\"",
                "[0–4s Direct Benefit] \"Agar aap $topic ko sahi tarike se apply karna chahte hain, toh yeh 3 steps miss mat karna.\"",
                "[0–5s Loss Contrast] \"90% naye creators $topic mein wahi purani galti repeat karte hain — sahi formula yeh hai.\""
            )
        } else {
            listOf(
                "[0–3s Curiosity] \"One overlooked mistake in $topic quietly hurts your results — here is the fast fix.\"",
                "[0–4s Direct Benefit] \"Want cleaner results with $topic in half the effort? Start with these 3 steps.\"",
                "[0–5s Loss Contrast] \"Before you publish anything on $topic, check this one critical detail.\""
            )
        }
    }

    private fun buildCutIqBeats(contextV1: CoreContextV1): List<String> {
        val topic = contextV1.topic.ifBlank { "this topic" }
        return listOf(
            "[00:00–00:04] Hook: Contrast problem (${trimAtWord(contextV1.problem, 48)}) immediately.",
            "[00:05–00:22] Core Proof: Show exact step-by-step fix for $topic with on-screen labels.",
            "[00:23–00:45] Payoff: Deliver concrete benefit (${trimAtWord(contextV1.benefit, 48)}) with zero filler."
        )
    }

    private fun buildFallbackTitles(contextV1: CoreContextV1): List<String> {
        val topic = contextV1.topic.ifBlank { "Creator Topic" }
        return listOf(
            "$topic Ka Sahi Tarika: Complete Step Guide",
            "How to Use $topic Effectively Step by Step",
            "$topic Common Mistakes & Practical Solutions",
            "Practical $topic Breakdown for Faster Results"
        )
    }

    private fun detectPreferredLanguageLabel(text: String, requested: String, regionalLockIN: Boolean): String {
        val trimmedReq = requested.trim()
        if (trimmedReq.isNotBlank() &&
            !trimmedReq.equals("Auto-Detect", ignoreCase = true) &&
            !trimmedReq.equals("Same as Input", ignoreCase = true)
        ) {
            return trimmedReq
        }
        val devanagari = text.count { it in '\u0900'..'\u097F' }
        if (devanagari >= 4) return "Hindi"
        val lower = text.lowercase(Locale.ROOT)
        val hinglishHits = listOf("hai", "kaise", "kya", "mein", "aap", "galti", "tarika", "dosto", "karna", "nahi")
            .count { Regex("""\b$it\b""").containsMatchIn(lower) }
        return when {
            hinglishHits >= 2 -> "Hinglish"
            regionalLockIN && hinglishHits >= 1 -> "Hinglish"
            else -> "English"
        }
    }

    private fun extractFallbackTopic(text: String): String {
        return text.split(Regex("""\s+"""))
            .filter { it.length >= 4 }
            .take(3)
            .joinToString(" ")
            .ifBlank { "Creator Video" }
    }

    private fun trimAtWord(text: String, maxChars: Int): String {
        val clean = text.trim()
        if (clean.length <= maxChars) return clean
        val slice = clean.substring(0, min(clean.length, maxChars))
        val idx = slice.lastIndexOf(' ')
        return if (idx >= maxChars / 2) slice.substring(0, idx).trimEnd(':', '-', '|', ',') else slice.trim()
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }.take(24)
    }
}

data class PolishedDraftBundle(
    val titles: List<String>,
    val titleScores: List<TitleScoreDetail> = emptyList(),
    val description: String,
    val hashtags: List<String>,
    val keywords: List<String>,
    val hookIqHooks: List<String>,
    val cutIqBeats: List<String>,
    val sourceAttribution: Map<String, String>,
    val estimateLabel: String
)

data class CoreEngineExecutionOutput(
    val response: SeoBundleResponse,
    val noiseQuarantine: NoiseQuarantineResult,
    val lengthBudget: LengthBudgetResult,
    val cacheHit: Boolean,
    val routingPlan: ModuleRoutingPlan
)

class CooldownActiveException(
    val remainingSeconds: Int,
    message: String
) : IllegalStateException(message)
