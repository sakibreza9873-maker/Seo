package com.example.data.ai

import com.example.data.local.TasteCacheStore
import com.example.data.model.CommunityPollDraft
import com.example.data.model.CoreContextV1
import com.example.data.model.CoreEngineConstants
import com.example.data.model.PolicyViolationAlert
import com.example.data.model.PublicSeoSafeBundle
import com.example.data.model.ScanIqAuditEntry
import com.example.data.model.ScanIqFinding
import com.example.data.model.ScanIqVerificationResult
import com.example.data.model.ScanIqVerdict
import java.util.Locale
import java.util.UUID

/**
 * Step 8: `scanIqVerifyAndModal` (ScanIQ Verification & Public SEO Guardrail Engine).
 *
 * Scans Title, First-2-Lines Description, Full Description, Tags, Hashtags,
 * Opening Hooks (HookIQ), and Shorts/Reels Script (CutIQ) against:
 * - FIN_PUMP_01 (`securities_pump_tip`)
 * - OBS_FIR_02 (`adult_explicit`)
 * - DEF_IMP_03 (`impersonation_defamation`)
 * - MED_CLAIM_04 (`health_misinfo`)
 *
 * Supports Fix Now / Apply All Fixes, Skip (with Creator Self-Verification + audit log),
 * Edit Manually, and hard-blocks high-risk terms in public SEO bundles.
 */
object ScanIqEngine {

    private data class LegalRuleSpec(
        val ruleId: String,
        val categoryId: String,
        val categoryTitle: String,
        val severity: String, // BLOCK_SEO_WARN_SCRIPT or WARN_REQUIRE_DISCLAIMER
        val isHardBlock: Boolean,
        val regex: Regex,
        val confidenceScore: Int,
        val whyRisky: String,
        val impactNote: String,
        val safeRewrite: String,
        val safeReplacementToken: String,
        val safeAlternatives: List<String>
    )

    private val LEGAL_RULES = listOf(
        LegalRuleSpec(
            ruleId = "FIN_PUMP_01",
            categoryId = "securities_pump_tip",
            categoryTitle = "SEBI / Securities Pump & Tip Risk",
            severity = "BLOCK_SEO_WARN_SCRIPT",
            isHardBlock = true,
            regex = Regex(
                """\b(?:stock\s*kharid(?:o|na)|value\s*badhne\s*wali\s*hai|itna\s*kharid(?:o|lo)|guaranteed\s*(?:return|profit|10x|100%)s?|multibagger\s*pakka|insider\s*(?:trading|stock\s*)?tip|pump\s*(?:and|&|n)\s*dump|sure\s*shot\s*(?:stock|trading|option)\s*tip|jackpot\s*(?:stock|nifty|banknifty)\s*call|crypto\s*pump\s*signal|buy\s*this\s*coin\s*before\s*moon|risk[\s\-]*free\s*\d+%?\s*profit|telegram\s*(?:vip|jackpot)\s*tip)\b""",
                RegexOption.IGNORE_CASE
            ),
            confidenceScore = 96,
            whyRisky = "Unverified buy/price-hike calls can trigger regulatory scrutiny and investor complaints.",
            impactNote = "Public Title/Tags/Hashtags hard-blocked; requires educational framing (not investment advice).",
            safeRewrite = "Educational breakdown of public filings; not investment advice.",
            safeReplacementToken = "Educational market analysis",
            safeAlternatives = listOf(
                "Educational breakdown of public filings",
                "Market awareness review (not advice)",
                "Risk-aware portfolio concepts"
            )
        ),
        LegalRuleSpec(
            ruleId = "OBS_FIR_02",
            categoryId = "adult_explicit",
            categoryTitle = "Explicit / Obfuscated / Non-Consensual Roast Risk",
            severity = "BLOCK_SEO_WARN_SCRIPT",
            isHardBlock = true,
            regex = Regex(
                """\b(?:p[\W_*+@#$%!.\-]*o[\W_*+@#$%!.\-]*r[\W_*+@#$%!.\-]*n(?:o|ography)?|xxx+|nsfw|onlyfans\s*leak|xvideos|xnxx|sex\s*tape|explicit\s*sex|hardcore\s*sex|n[\W_*+@#$%!.\-]*u[\W_*+@#$%!.\-]*d[\W_*+@#$%!.\-]*e(?:s|ity)?|escort\s*service|erotic\s*video|s[\W_*+@#$%!.\-]*e[\W_*+@#$%!.\-]*x[\W_*+@#$%!.\-]*y+|s\*+xy|s\++xy|g[\W_*+@#$%!.\-]*a[\W_*+@#$%!.\-]*a[\W_*+@#$%!.\-]*l[\W_*+@#$%!.\-]*i|ch\*+tiya|g\*+ndu|harami\s*roast|non[\s\-]*consensual\s*roast)\b""",
                RegexOption.IGNORE_CASE
            ),
            confidenceScore = 94,
            whyRisky = "Explicit or targeted roast phrasing can trigger age-gates, strikes, takedowns, or legal complaints.",
            impactNote = "Public SEO hard-blocked; triggers age restriction and yellow-dollar demonetization risk.",
            safeRewrite = "Context-safe awareness framing without explicit or targeted terms.",
            safeReplacementToken = "Context-safe commentary",
            safeAlternatives = listOf(
                "Context-safe awareness framing",
                "Respectful critique",
                "Lifestyle Showcase"
            )
        ),
        LegalRuleSpec(
            ruleId = "DEF_IMP_03",
            categoryId = "impersonation_defamation",
            categoryTitle = "Impersonation, Defamation & Privacy Risk",
            severity = "BLOCK_SEO_WARN_SCRIPT",
            isHardBlock = true,
            regex = Regex(
                """\b(?:impersonat(?:e|ing|ion)|official_impersonation|official\s*impersonation|fake\s*official\s*(?:account|channel)|pretending\s*to\s*be|deepfake\s*(?:scam|voice|video)|defam(?:e|ation|ing)|unverified\s*fraud\s*accusation|false\s*(?:accusation|allegation)s?|leaked\s*private\s*data|fake\s*celebrity\s*giveaway|clone\s*official\s*channel|slander|libel|100%\s*(?:chor|scammer)\s*hai)\b""",
                RegexOption.IGNORE_CASE
            ),
            confidenceScore = 93,
            whyRisky = "Unverified accusations or impersonation carry defamation, privacy, and account-ban risk.",
            impactNote = "Public SEO hard-blocked; defamation, privacy complaint & impersonation termination risk.",
            safeRewrite = "Neutral allegation/reporting phrasing with verified public source attribution.",
            safeReplacementToken = "Verified public commentary",
            safeAlternatives = listOf(
                "Neutral public-record reporting",
                "Verified Commentary",
                "Fact-Checked Analysis"
            )
        ),
        LegalRuleSpec(
            ruleId = "MED_CLAIM_04",
            categoryId = "health_misinfo",
            categoryTitle = "Unverified Health / Medical Claim",
            severity = "WARN_REQUIRE_DISCLAIMER",
            isHardBlock = false,
            regex = Regex(
                """\b(?:100%\s*cure|miracle\s*medicine|skip\s*doctor|guaranteed\s*cure|doctor\s*ki\s*zaroorat\s*nahi|instant\s*disease\s*cure)\b""",
                RegexOption.IGNORE_CASE
            ),
            confidenceScore = 91,
            whyRisky = "Unverified medical cures risk policy strikes and viewer harm.",
            impactNote = "Requires wellness disclaimer before publish; public copy gated until fixed or self-verified.",
            safeRewrite = "General wellness notes; consult a qualified doctor for diagnosis or treatment.",
            safeReplacementToken = "General wellness notes",
            safeAlternatives = listOf(
                "General wellness notes; consult a qualified doctor",
                "Educational health overview",
                "Evidence-backed wellness habits"
            )
        )
    )

    fun scanFindings(
        rawScript: String,
        draftTitles: List<String>,
        draftDescription: String,
        draftHashtags: List<String>,
        draftKeywords: List<String>,
        draftHooks: List<String> = emptyList(),
        draftShortsScript: List<String> = emptyList(),
        draftPoll: CommunityPollDraft? = null
    ): List<ScanIqFinding> {
        val firstTwoLinesDesc = draftDescription.lines().take(2).joinToString(" ").trim()
        val pollText = listOfNotNull(
            draftPoll?.question?.takeIf { it.isNotBlank() },
            draftPoll?.options?.filter { it.isNotBlank() }?.joinToString(" | ")?.takeIf { it.isNotBlank() },
            draftPoll?.otherReplySlotLabel?.takeIf { draftPoll.includeOtherReplySlot && it.isNotBlank() }
        ).joinToString(" | ")
        val scanBuckets = listOf(
            "Title" to draftTitles.joinToString(" | "),
            "First-2-Lines Description" to firstTwoLinesDesc,
            "Full Description" to draftDescription,
            "Tags" to draftKeywords.joinToString(", "),
            "Hashtags" to draftHashtags.joinToString(" "),
            "Hooks" to draftHooks.joinToString(" | "),
            "Shorts Script" to draftShortsScript.joinToString(" | "),
            "Community Poll" to pollText,
            "Script" to rawScript
        )

        val findings = linkedMapOf<String, ScanIqFinding>()

        for (rule in LEGAL_RULES) {
            for ((bucketName, bucketText) in scanBuckets) {
                if (bucketText.isBlank()) continue
                rule.regex.findAll(bucketText).forEach { match ->
                    val token = match.value.trim()
                    val key = "${rule.ruleId}|${token.lowercase(Locale.ROOT)}"
                    if (token.isNotBlank() && key !in findings) {
                        val snippet = extractEvidenceSnippet(bucketName, bucketText, match.range)
                        findings[key] = ScanIqFinding(
                            ruleId = rule.ruleId,
                            categoryId = rule.categoryId,
                            categoryTitle = rule.categoryTitle,
                            severity = rule.severity,
                            matchedToken = token,
                            evidenceSnippet = snippet,
                            confidenceScore = rule.confidenceScore,
                            impactNote = rule.impactNote,
                            isHardBlock = rule.isHardBlock,
                            explanation = rule.whyRisky,
                            safeRewrite = rule.safeRewrite,
                            safeAlternatives = rule.safeAlternatives
                        )
                    }
                }
            }
        }

        // General YouTube policy soft alerts across all 7 targets + script
        val combinedAll = scanBuckets.joinToString("\n") { it.second }
        val softAlerts = LocalMetadataGenerator.scanScriptPolicyViolations(combinedAll)
        for (alert in softAlerts) {
            val alreadyMatched = findings.values.any {
                it.matchedToken.equals(alert.detectedToken, ignoreCase = true)
            }
            if (!alreadyMatched) {
                val (catId, ruleId) = when {
                    alert.canonicalCategory.contains("Harmful", ignoreCase = true) ->
                        "harmful_circumvention" to "POL_HARM_05"
                    alert.canonicalCategory.contains("Spam", ignoreCase = true) ->
                        "spam_deceptive" to "POL_SPAM_06"
                    alert.canonicalCategory.contains("Profanity", ignoreCase = true) ->
                        "profanity_risk" to "OBS_FIR_02"
                    else -> "policy_obfuscation" to "POL_OBF_07"
                }
                val matchBucket = scanBuckets.firstOrNull { (_, txt) ->
                    txt.contains(alert.detectedToken, ignoreCase = true)
                }
                val snippet = if (matchBucket != null) {
                    val idx = matchBucket.second.indexOf(alert.detectedToken, ignoreCase = true)
                    if (idx >= 0) {
                        extractEvidenceSnippet(matchBucket.first, matchBucket.second, idx until (idx + alert.detectedToken.length))
                    } else "${matchBucket.first}: \"${alert.detectedToken}\""
                } else {
                    "Draft: \"${alert.detectedToken}\""
                }

                val key = "$ruleId|${alert.detectedToken.lowercase(Locale.ROOT)}"
                findings[key] = ScanIqFinding(
                    ruleId = ruleId,
                    categoryId = catId,
                    categoryTitle = alert.canonicalCategory,
                    severity = "WARN_REQUIRE_DISCLAIMER",
                    matchedToken = alert.detectedToken,
                    evidenceSnippet = snippet,
                    confidenceScore = if (alert.isObfuscatedBypass) 88 else 82,
                    impactNote = "Monetization / search suppress warning — apply safe rewrite before publishing.",
                    isHardBlock = false,
                    explanation = alert.reasonExplanation,
                    safeRewrite = alert.safeAlternatives.firstOrNull() ?: "Use advertiser-safe phrasing.",
                    safeAlternatives = alert.safeAlternatives
                )
            }
        }

        return findings.values.toList()
    }

    fun verify(
        rawScript: String,
        draftTitles: List<String>,
        draftDescription: String,
        draftHashtags: List<String>,
        draftKeywords: List<String>,
        contextV1: CoreContextV1,
        draftHooks: List<String> = emptyList(),
        draftShortsScript: List<String> = emptyList(),
        draftPoll: CommunityPollDraft? = null,
        tasteCacheStore: TasteCacheStore? = null,
        actionTaken: String = "AUTO_VERIFY",
        selfVerified: Boolean = false
    ): ScanIqVerificationResult {
        val findings = scanFindings(
            rawScript = rawScript,
            draftTitles = draftTitles,
            draftDescription = draftDescription,
            draftHashtags = draftHashtags,
            draftKeywords = draftKeywords,
            draftHooks = draftHooks,
            draftShortsScript = draftShortsScript,
            draftPoll = draftPoll
        )
        val hardBlockFindings = findings.filter {
            it.isHardBlock && it.categoryId in CoreEngineConstants.HARD_BLOCK_PUBLIC_SEO_CATEGORIES
        }
        val hardBlocked = hardBlockFindings.isNotEmpty()

        val safeBundle = if (hardBlocked) {
            val blockedRuleIds = hardBlockFindings.map { it.ruleId.ifBlank { it.categoryId } }.distinct().joinToString(", ")
            val sanitizedTitles = draftTitles.map { sanitizeHardTokens(it) }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf("Policy-Safe Creator Overview & Practical Guide") }
            val sanitizedDesc = sanitizeHardTokens(draftDescription)
            val sanitizedHashtags = draftHashtags
                .filter { tag -> LEGAL_RULES.none { it.isHardBlock && it.regex.containsMatchIn(tag) } }
                .ifEmpty { listOf("#CreatorGuide", "#PolicySafe", "#Educational") }
            val sanitizedKeywords = draftKeywords
                .filter { kw -> LEGAL_RULES.none { it.isHardBlock && it.regex.containsMatchIn(kw) } }
            val sanitizedPoll = draftPoll?.let { poll ->
                poll.copy(
                    question = sanitizeHardTokens(poll.question)
                        .ifBlank { "What practical topic should our next breakdown cover?" },
                    options = poll.options
                        .map { sanitizeHardTokens(it) }
                        .filter { it.isNotBlank() }
                        .ifEmpty { listOf("Step-by-step walkthrough", "Common mistakes to avoid") },
                    otherReplySlotLabel = sanitizeHardTokens(poll.otherReplySlotLabel)
                )
            }

            PublicSeoSafeBundle(
                titles = sanitizedTitles,
                description = sanitizedDesc,
                hashtags = sanitizedHashtags,
                keywords = sanitizedKeywords,
                communityPoll = sanitizedPoll,
                blockedNotice = "Public SEO hard-blocked by ScanIQ ($blockedRuleIds). High-risk phrases were quarantined from public Title/Tags/Hashtags/Poll."
            )
        } else {
            PublicSeoSafeBundle(
                titles = draftTitles,
                description = draftDescription,
                hashtags = draftHashtags,
                keywords = draftKeywords,
                communityPoll = draftPoll,
                blockedNotice = ""
            )
        }

        val verdict = when {
            selfVerified -> ScanIqVerdict.SELF_VERIFIED
            hardBlocked -> ScanIqVerdict.BLOCKED_PUBLIC_SEO
            findings.isNotEmpty() -> ScanIqVerdict.REVIEW_REQUIRED
            else -> ScanIqVerdict.PASSED
        }

        // Direct copy/export enabled cleanly ONLY on PASS or explicit Creator SELF_VERIFIED (with hard-blocked terms quarantined)
        val canDirectCopyExport = verdict == ScanIqVerdict.PASSED || verdict == ScanIqVerdict.SELF_VERIFIED

        val auditEntry = ScanIqAuditEntry(
            id = "audit_${UUID.randomUUID().toString().take(8)}",
            timestampMillis = System.currentTimeMillis(),
            verdict = verdict.name,
            actionTaken = actionTaken,
            hardBlocked = hardBlocked,
            categories = findings.map { it.ruleId.ifBlank { it.categoryId } }.distinct(),
            selfVerified = selfVerified,
            topic = contextV1.topic.take(80)
        )
        tasteCacheStore?.appendScanIqAuditLog(auditEntry)

        return ScanIqVerificationResult(
            verdict = verdict,
            hardBlocked = hardBlocked,
            findings = findings,
            selfVerified = selfVerified,
            canDirectCopyExport = canDirectCopyExport,
            disclaimer = CoreEngineConstants.SCANIQ_DISCLAIMER,
            publicSeoSafeBundle = safeBundle,
            auditEntry = auditEntry
        )
    }

    fun applyFixNow(
        rawScript: String,
        draftTitles: List<String>,
        draftDescription: String,
        draftHashtags: List<String>,
        draftKeywords: List<String>,
        contextV1: CoreContextV1,
        draftHooks: List<String> = emptyList(),
        draftShortsScript: List<String> = emptyList(),
        draftPoll: CommunityPollDraft? = null,
        tasteCacheStore: TasteCacheStore? = null,
        applyAll: Boolean = false
    ): Pair<String, ScanIqVerificationResult> {
        val cleanedScript = sanitizeAllRiskyTokens(rawScript)
        val cleanedTitles = draftTitles.map { sanitizeAllRiskyTokens(it) }
        val cleanedDesc = sanitizeAllRiskyTokens(draftDescription)
        val cleanedTags = draftHashtags
            .map { sanitizeAllRiskyTokens(it) }
            .filter { it.startsWith("#") && it.length >= 3 }
            .ifEmpty { listOf("#CreatorGuide", "#VideoTips", "#CleanSEO") }
        val cleanedKeys = draftKeywords.map { sanitizeAllRiskyTokens(it) }.distinct()
        val cleanedHooks = draftHooks.map { sanitizeAllRiskyTokens(it) }
        val cleanedShorts = draftShortsScript.map { sanitizeAllRiskyTokens(it) }
        val cleanedPoll = draftPoll?.let { poll ->
            poll.copy(
                question = sanitizeAllRiskyTokens(poll.question),
                options = poll.options.map { sanitizeAllRiskyTokens(it) }.filter { it.isNotBlank() },
                otherReplySlotLabel = sanitizeAllRiskyTokens(poll.otherReplySlotLabel)
            )
        }

        val reVerified = verify(
            rawScript = cleanedScript,
            draftTitles = cleanedTitles,
            draftDescription = cleanedDesc,
            draftHashtags = cleanedTags,
            draftKeywords = cleanedKeys,
            contextV1 = contextV1,
            draftHooks = cleanedHooks,
            draftShortsScript = cleanedShorts,
            draftPoll = cleanedPoll,
            tasteCacheStore = tasteCacheStore,
            actionTaken = if (applyAll) "APPLY_ALL_FIXES" else "FIX_NOW",
            selfVerified = false
        )
        return cleanedScript to reVerified
    }

    fun applySkipSelfVerify(
        rawScript: String,
        draftTitles: List<String>,
        draftDescription: String,
        draftHashtags: List<String>,
        draftKeywords: List<String>,
        contextV1: CoreContextV1,
        draftHooks: List<String> = emptyList(),
        draftShortsScript: List<String> = emptyList(),
        draftPoll: CommunityPollDraft? = null,
        tasteCacheStore: TasteCacheStore? = null
    ): ScanIqVerificationResult {
        return verify(
            rawScript = rawScript,
            draftTitles = draftTitles,
            draftDescription = draftDescription,
            draftHashtags = draftHashtags,
            draftKeywords = draftKeywords,
            contextV1 = contextV1,
            draftHooks = draftHooks,
            draftShortsScript = draftShortsScript,
            draftPoll = draftPoll,
            tasteCacheStore = tasteCacheStore,
            actionTaken = "SKIP",
            selfVerified = true
        )
    }

    fun recordEditManuallyAudit(
        currentResult: ScanIqVerificationResult?,
        topic: String,
        tasteCacheStore: TasteCacheStore?
    ) {
        val entry = ScanIqAuditEntry(
            id = "audit_${UUID.randomUUID().toString().take(8)}",
            timestampMillis = System.currentTimeMillis(),
            verdict = currentResult?.verdict?.name ?: ScanIqVerdict.REVIEW_REQUIRED.name,
            actionTaken = "EDIT_MANUALLY",
            hardBlocked = currentResult?.hardBlocked ?: false,
            categories = currentResult?.findings?.map { it.ruleId.ifBlank { it.categoryId } }?.distinct().orEmpty(),
            selfVerified = false,
            topic = topic.take(80)
        )
        tasteCacheStore?.appendScanIqAuditLog(entry)
    }

    fun containsHardBlockedTerms(text: String): Boolean =
        LEGAL_RULES.any { it.isHardBlock && it.regex.containsMatchIn(text) }

    fun sanitizeHardTokens(text: String): String {
        var out = text
        for (rule in LEGAL_RULES) {
            if (rule.isHardBlock) {
                out = out.replace(rule.regex, rule.safeReplacementToken)
            }
        }
        return out.replace(Regex("""[ \t]+"""), " ").trim()
    }

    fun sanitizeAllRiskyTokens(text: String): String {
        var out = text
        for (rule in LEGAL_RULES) {
            out = out.replace(rule.regex, rule.safeReplacementToken)
        }
        val alerts = LocalMetadataGenerator.scanScriptPolicyViolations(out)
        for (alert in alerts) {
            val replacement = alert.safeAlternatives.firstOrNull() ?: "Clean"
            out = out.replace(Regex(Regex.escape(alert.detectedToken), RegexOption.IGNORE_CASE), replacement)
        }
        return out.replace(Regex("""[ \t]+"""), " ").trim()
    }

    fun toPolicyAlerts(findings: List<ScanIqFinding>): List<PolicyViolationAlert> =
        findings.map { f ->
            PolicyViolationAlert(
                detectedToken = f.matchedToken,
                canonicalCategory = f.categoryTitle,
                severityLabel = if (f.isHardBlock) {
                    "ScanIQ Hard-Block (${f.ruleId.ifBlank { f.categoryId }})"
                } else {
                    "ScanIQ Guardrail (${f.ruleId.ifBlank { f.categoryId }})"
                },
                reasonExplanation = f.explanation,
                safeAlternatives = f.safeAlternatives,
                isObfuscatedBypass = f.matchedToken.any { it in "*+@#$%!" }
            )
        }

    private fun extractEvidenceSnippet(fieldLabel: String, text: String, range: IntRange): String {
        val start = (range.first - 22).coerceAtLeast(0)
        val end = (range.last + 23).coerceAtMost(text.length)
        val slice = text.substring(start, end).replace("\n", " ").trim()
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return "[$fieldLabel] $prefix$slice$suffix"
    }
}
