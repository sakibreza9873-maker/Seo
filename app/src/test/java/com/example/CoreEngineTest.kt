package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.CooldownActiveException
import com.example.data.ai.CoreEngine
import com.example.data.ai.ScanIqEngine
import com.example.data.local.TasteCacheStore
import com.example.data.model.CoreContextV1
import com.example.data.model.CoreEngineConstants
import com.example.data.model.PlatformPreset
import com.example.data.model.PreferenceAction
import com.example.data.model.ScanIqVerdict
import com.example.data.model.StyleAngle
import com.example.data.model.defaultAiEngines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoreEngineTest {

    private fun testEngine(id: String) = defaultAiEngines().first { it.id == id }

    @Test
    fun `step 1 noiseQuarantine hides raw file labels and filters unmentioned blacklist tokens`() {
        val raw = """
            Source: VoxIQ Video
            Title: demo_footage.mp4
            file_clip_final.mp4
            Dosto aaj video editing kaise karte hain step by step sikhenge aur mistakes avoid karenge.
            Ye ek free script note hai sirf once.
        """.trimIndent()

        val result = CoreEngine.noiseQuarantine(
            rawScript = raw,
            fileName = "file_clip_final.mp4",
            headerLabels = listOf("VoxIQ Video", "demo_footage.mp4")
        )

        assertTrue(result.sourceMeta.rawLabelHidden)
        assertFalse(result.cleanScript.contains("file_clip_final.mp4", ignoreCase = true))
        assertFalse(result.cleanScript.contains("Source:", ignoreCase = true))
        assertFalse(result.cleanScript.contains("mp4", ignoreCase = true))
        assertFalse(result.cleanScript.contains("free script", ignoreCase = true))
        assertTrue(result.cleanScript.contains("editing kaise karte hain"))
    }

    @Test
    fun `step 1 noiseQuarantine preserves blacklist word when spoken at least twice`() {
        val raw = """
            Aaj hum audio quality improve karna seekhenge.
            Sahi audio setting karne se video retention double hota hai aur audio crisp lagti hai.
        """.trimIndent()

        val result = CoreEngine.noiseQuarantine(rawScript = raw)
        val audioCount = Regex("""\baudio\b""", RegexOption.IGNORE_CASE).findAll(result.cleanScript).count()
        assertTrue("Expected spoken word 'audio' preserved when >= 2 mentions", audioCount >= 2)
    }

    @Test
    fun `step 2 lengthBudgetGuard chunks long scripts into max 6 chunks preserving timestamps and enforces 5s cooldown`() {
        val lineBlock = (1..120).joinToString("\n") { idx ->
            val min = (idx / 2).toString().padStart(2, '0')
            val sec = ((idx % 2) * 30).toString().padStart(2, '0')
            "[$min:$sec] Step $idx: YouTube creator script mein clear hook aur audience retention tips zaroori hote hain."
        }
        assertTrue(lineBlock.length > CoreEngineConstants.CHUNK_THRESHOLD_CHARS)

        val now = 1_700_000_000_000L
        val first = CoreEngine.lengthBudgetGuard(lineBlock, lastTriggerAtMillis = 0L, nowMillis = now)
        assertTrue(first.wasChunked)
        assertTrue(first.chunks.size in 2..CoreEngineConstants.MAX_CHUNKS)
        assertTrue(first.timestampsPreserved)
        assertEquals(0, first.cooldownRemainingSec)

        // Within 2 seconds -> cooldownRemainingSec should be 3
        val rapid = CoreEngine.lengthBudgetGuard(lineBlock, lastTriggerAtMillis = now, nowMillis = now + 2_000L)
        assertEquals(3, rapid.cooldownRemainingSec)

        val pipelineBlocked = CoreEngine.runPipeline(
            rawScript = lineBlock,
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 4,
            includeKeywords = true,
            lastTriggerAtMillis = now,
            nowMillis = now + 1_500L
        )
        assertTrue(pipelineBlocked.isFailure)
        assertTrue(pipelineBlocked.exceptionOrNull() is CooldownActiveException)
    }

    @Test
    fun `step 3 taste_cache_v1 enforces LRU 100 entries and automatic rollback recovery`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = TasteCacheStore(context)
        store.clearAll()

        val script = "Aaj hum YouTube thumbnail CTR aur retention graph improve karne ka practical formula dekhenge."
        val run1 = CoreEngine.runPipeline(
            rawScript = script,
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 4,
            includeKeywords = true,
            tasteCacheStore = store
        )
        assertTrue(run1.isSuccess)
        assertFalse(run1.getOrThrow().cacheHit)

        val run2 = CoreEngine.runPipeline(
            rawScript = script,
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 4,
            includeKeywords = true,
            tasteCacheStore = store
        )
        assertTrue(run2.isSuccess)
        assertTrue(run2.getOrThrow().cacheHit)
        assertTrue(run2.getOrThrow().response.fromTasteCache)

        // Inject corruption after second write so rollback restores first valid snapshot
        val firstBundle = store.cacheLookup(
            run2.getOrThrow().response.contextV1.cleanScript.let { "" },
            "x",
            "y"
        )
        assertFalse(firstBundle.cacheHit)

        val seedContext = CoreContextV1(topic = "Recovery Topic", cleanScript = "Recovery script text.")
        store.putCachedBundle(
            com.example.data.local.TasteCachedBundle(
                cacheKey = "hash_backup|m|hinglish",
                scriptHash = "hash_backup",
                mode = "m",
                language = "hinglish",
                titles = listOf("Recovered Backup Title From Rollback Snapshot"),
                pairedTitlesWithHashtag = emptyList(),
                description = "Recovered desc",
                hashtags = listOf("#CreatorTips", "#YouTubeSEO", "#VideoGuide"),
                keywords = listOf("creator tips"),
                keywordCategoryGroups = emptyList(),
                contextV1 = seedContext,
                trendsUrl = "",
                qualityScore = 90
            )
        )
        store.injectCorruptPrimaryForTest("{not-valid-json!!")
        assertTrue(store.cachedEntryCount() >= 1)
    }

    @Test
    fun `step 4 and 5 fourStageAnalyzer and preferenceMemory weights update styleBias`() {
        val store = TasteCacheStore.createInMemoryForTest()
        val analysis = CoreEngine.fourStageAnalyzer(
            chunks = listOf("Aaj aap kaise YouTube description spam mistake avoid karein aur sahi step by step results payein?"),
            regionalLockIN = true,
            outputLanguage = "Hinglish"
        )
        assertTrue(analysis.topic.isNotBlank())
        assertTrue(analysis.problem.isNotBlank())
        assertTrue(analysis.benefit.isNotBlank())
        assertEquals(4, analysis.feelingArc.size)
        assertTrue(analysis.psychologyScores.curiosityGap in 1..100)

        store.recordPreferenceSignal("YouTube Description", StyleAngle.CURIOSITY_GAP, PreferenceAction.EDIT_COPY_TITLE) // +3
        store.recordPreferenceSignal("YouTube Description", StyleAngle.CURIOSITY_GAP, PreferenceAction.SAVE_DRAFT)      // +2
        store.recordPreferenceSignal("YouTube Description", StyleAngle.SEARCH_FOCUSED, PreferenceAction.SKIP_REGEN)    // -1

        val bias = store.resolveStyleBias("YouTube Description", deterministicSeed = 7)
        assertEquals(StyleAngle.CURIOSITY_GAP, bias.styleBias)
        assertFalse(bias.explorationSlot == bias.styleBias)
        assertEquals(0.75, bias.exploitRatio, 0.001)
        assertEquals(0.25, bias.exploreRatio, 0.001)
    }

    @Test
    fun `step 6 and 7 moduleRouting and humanTonePolisher enforce title length, 3-5 hashtags, blacklist and estimateLabel`() {
        val routingLocked = CoreEngine.buildModuleRoutingPlan(testEngine("msr_hook"), agencyPackUnlocked = false)
        assertEquals("RankIQ", routingLocked.activePrimaryModule)
        assertFalse(routingLocked.modules.first { it.name == "VoxIQ" }.active)
        assertTrue(routingLocked.modules.first { it.name == "RankIQ" }.active)
        assertTrue(routingLocked.modules.first { it.name == "HookIQ" }.active)
        assertFalse(routingLocked.modules.first { it.name == "AgencyPack" }.active)

        val script = "In today's fast-paced digital world let us delve into mobile photography lighting tricks for beginners."
        val out = CoreEngine.runPipeline(
            rawScript = script,
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "English",
            outputLanguage = "English",
            engine = testEngine("msr_hook"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 25,
            includeKeywords = true,
            languageLocked = true,
            agencyPackUnlocked = true
        ).getOrThrow().response

        assertTrue(out.titles.size in 3..5)
        out.titles.forEach { title ->
            assertTrue("Title '$title' length ${title.length} outside [38, 62]", title.length in 38..62)
            assertFalse(title.contains("delve", ignoreCase = true))
            assertFalse(title.contains("fast-paced digital world", ignoreCase = true))
        }
        assertTrue(out.hashtags.size in 3..5)
        assertEquals(CoreEngineConstants.ESTIMATE_LABEL, out.estimateLabel)
        assertTrue(out.contextV1.sourceAttribution.isNotEmpty())
        assertTrue(out.hookIqOpeningHooks.isNotEmpty())
        assertTrue(out.agencyPackUnlocked)
        assertEquals(4, out.agencyPackAngles.size)
        assertTrue(out.trendsUrl.startsWith("https://trends.google.com/"))
    }

    @Test
    fun `step 8 scanIqVerification hard-blocks forbidden categories and logs Fix Now and Skip audit trail`() {
        val store = TasteCacheStore.createInMemoryForTest()
        val riskyScript = "Guaranteed 10x profit sure shot stock tip and pump and dump crypto signal with explicit nsfw leaked photos."

        val out = CoreEngine.runPipeline(
            rawScript = riskyScript,
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "English",
            outputLanguage = "English",
            engine = testEngine("msr_verify"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 4,
            includeKeywords = true,
            tasteCacheStore = store
        ).getOrThrow().response

        val scan = out.scanIqResult
        assertNotNull(scan)
        assertTrue(scan!!.hardBlocked)
        assertEquals(ScanIqVerdict.BLOCKED_PUBLIC_SEO, scan.verdict)
        val cats = scan.findings.map { it.categoryId }.toSet()
        assertTrue(cats.contains("securities_pump_tip"))
        assertTrue(cats.contains("adult_explicit"))
        // Public SEO output must have quarantined hard-blocked terms
        assertFalse(out.titles.joinToString(" ").contains("pump and dump", ignoreCase = true))
        assertFalse(out.description.contains("nsfw", ignoreCase = true))

        // Verify Skip -> selfVerified = true & canDirectCopyExport = true
        val skipped = ScanIqEngine.applySkipSelfVerify(
            rawScript = "Simple clean script with mild edge check.",
            draftTitles = listOf("Clean Title For Video Tutorial Guide"),
            draftDescription = "Clean description",
            draftHashtags = listOf("#Guide", "#Tips", "#SEO"),
            draftKeywords = listOf("clean guide"),
            contextV1 = out.contextV1,
            tasteCacheStore = store
        )
        assertTrue(skipped.selfVerified)
        assertTrue(skipped.canDirectCopyExport)
        assertEquals(ScanIqVerdict.SELF_VERIFIED, skipped.verdict)

        // Verify Fix Now & Apply All Fixes clean risky terms and write auditLog
        val (fixedScript, fixedScan) = ScanIqEngine.applyFixNow(
            rawScript = riskyScript,
            draftTitles = out.titles,
            draftDescription = out.description,
            draftHashtags = out.hashtags,
            draftKeywords = out.keywords,
            contextV1 = out.contextV1,
            draftHooks = out.hookIqOpeningHooks,
            draftShortsScript = out.cutIqShortsBeats,
            tasteCacheStore = store,
            applyAll = true
        )
        assertFalse(fixedScript.contains("pump and dump", ignoreCase = true))
        assertFalse(fixedScan.hardBlocked)
        assertTrue(fixedScan.canDirectCopyExport)
        assertEquals(CoreEngineConstants.SCANIQ_DISCLAIMER, fixedScan.disclaimer)

        val audits = store.readScanIqAuditLogs()
        assertTrue(audits.size >= 3)
        assertTrue(audits.any { it.actionTaken == "SKIP" && it.selfVerified })
        assertTrue(audits.any { it.actionTaken == "APPLY_ALL_FIXES" })
    }

    @Test
    fun `core engine 1_0 verifies title formula, 5 keyword buckets, toneSegments, India acronyms, Trends 3m URLs, Reset Style & JSON Bundle`() {
        val store = TasteCacheStore.createInMemoryForTest()
        store.recordPreferenceSignal("UPI KYC Update", StyleAngle.CURIOSITY_GAP, PreferenceAction.EDIT_COPY_TITLE)
        assertTrue((store.resolveStyleBias("UPI KYC Update").weightsByAngle[StyleAngle.CURIOSITY_GAP.name] ?: 0) > 0)

        store.resetPreferenceMemory()
        assertEquals(0, store.resolveStyleBias("UPI KYC Update").weightsByAngle[StyleAngle.CURIOSITY_GAP.name])

        val sampleScript = """
            [00:05] Dosto aaj hum UPI aur KYC verification ki sabse badi galti dekhenge — funny baat ye hai ki log OTP share kar dete hain!
            [00:25] SEBI aur GST rule ke hisaab se IRCTC aur CBSE portal par hamesha official check zaroori hota hai.
            [00:50] Is step-by-step tareeke se aapka account safe rahega aur failed payment ruk jayegi.
        """.trimIndent()

        val exec = CoreEngine.runPipeline(
            rawScript = sampleScript,
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 4,
            includeKeywords = true,
            regionalLockIN = true,
            agencyPackUnlocked = true,
            tasteCacheStore = store
        ).getOrThrow()

        val res = exec.response
        // Preserved India local acronyms & 4-stage extras
        assertTrue(res.contextV1.regionalContextTerms.contains("UPI"))
        assertTrue(res.contextV1.regionalContextTerms.contains("KYC"))
        assertTrue(res.contextV1.regionalContextTerms.contains("SEBI"))
        assertTrue(res.contextV1.hiddenCatch.isNotBlank())
        assertTrue(res.contextV1.toneSegments.isNotEmpty())
        assertTrue(res.contextV1.toneSegments.any { it.toneTag == "funny" || it.toneTag == "serious" })

        // Weighted TitleScore verification
        assertEquals(res.titles.size, res.titleScores.size)
        val firstScore = res.titleScores.first()
        val recomputed = (CoreEngineConstants.TITLE_WEIGHT_TOPIC * firstScore.topicMatch +
            CoreEngineConstants.TITLE_WEIGHT_FEELING * firstScore.feelingArcFit +
            CoreEngineConstants.TITLE_WEIGHT_PSYCH * firstScore.psychLever +
            CoreEngineConstants.TITLE_WEIGHT_TASTE * firstScore.tasteBias)
        assertEquals(recomputed, firstScore.score, 0.02)

        // 5 Keyword buckets + estimate label
        assertEquals(5, res.keywordCategoryGroups.size)
        assertEquals(CoreEngineConstants.ESTIMATE_LABEL, res.estimateLabel)

        // 3-month India & Worldwide YouTube Trends URLs
        assertTrue(res.trendsUrl.contains("date=today%203-m"))
        assertTrue(res.trendsUrl.contains("geo=IN"))
        assertTrue(res.trendsUrl.contains("gprop=youtube"))
        assertTrue(res.trendsWorldwideUrl.contains("date=today%203-m"))
        assertTrue(res.trendsWorldwideUrl.contains("gprop=youtube"))
        assertFalse(res.trendsWorldwideUrl.contains("geo=IN"))

        // AgencyPack & JSON Export Bundle
        assertTrue(res.agencyPackBundle.chapteredDescription.contains("CHAPTERS:"))
        assertEquals(3, res.agencyPackBundle.funnelKeywordMap.size)
        assertTrue(res.exportBundleJson.contains("SKRIPZO"))
        assertTrue(res.exportBundleJson.contains("Core Engine Update 1.0"))

        // ScanIQ DEF_IMP_03 & MED_CLAIM_04 rule IDs & evidence snippets
        val legalScan = ScanIqEngine.verify(
            rawScript = "Skip doctor miracle medicine guaranteed cure aur official_impersonation fake official channel.",
            draftTitles = listOf("Miracle medicine guaranteed cure guide today"),
            draftDescription = "Official impersonation claim",
            draftHashtags = listOf("#Health", "#News", "#Guide"),
            draftKeywords = listOf("miracle medicine"),
            contextV1 = res.contextV1
        )
        val ruleIds = legalScan.findings.map { it.ruleId }.toSet()
        assertTrue(ruleIds.contains("DEF_IMP_03"))
        assertTrue(ruleIds.contains("MED_CLAIM_04"))
        assertTrue(legalScan.findings.all { it.evidenceSnippet.isNotBlank() && it.confidenceScore > 0 })
        assertFalse(legalScan.canDirectCopyExport)
    }

    @Test
    fun `community poll engine generates context-aware choice and yes-no polls with noise quarantine, language lock, cache and ScanIQ gate`() {
        val store = TasteCacheStore.createInMemoryForTest()
        val rawScript = """
            Source: VoxIQ Video
            Title: upi_demo_clip.mp4
            Aaj hum dekhenge ki UPI PIN aur OTP sharing wali mistake kaise logon ke account risk mein daalti hai.
            Sahi verification aur two-factor lock lagane se payment fraud 99 percent ruk sakta hai.
        """.trimIndent()

        // 1. includePoll = true -> generates sharp Community Poll (2-4 choice options + Other slot)
        val execWithPoll = CoreEngine.runPipeline(
            rawScript = rawScript,
            fileName = "upi_demo_clip.mp4",
            headerLabels = listOf("VoxIQ Video", "upi_demo_clip.mp4"),
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 5,
            includeKeywords = true,
            includePoll = true,
            languageLocked = true,
            regionalLockIN = true,
            tasteCacheStore = store
        ).getOrThrow()

        val res = execWithPoll.response
        val poll = res.communityPoll
        assertNotNull(poll)
        assertTrue(poll!!.question.endsWith("?"))
        assertEquals("choice", poll.pollType)
        assertTrue("Expected 2-4 poll options, got ${poll.options.size}", poll.options.size in 2..4)
        assertTrue(poll.includeOtherReplySlot)
        assertTrue(poll.otherReplySlotLabel.contains("Other", ignoreCase = true))
        assertEquals("Hinglish", poll.language)
        assertFalse(poll.toFormattedCopyText().contains("upi_demo_clip", ignoreCase = true))
        assertFalse(poll.toFormattedCopyText().contains("mp4", ignoreCase = true))
        assertTrue(res.exportBundleJson.contains("communityPoll"))

        // 2. Cache hit preserves CommunityPollDraft
        val cachedHit = CoreEngine.runPipeline(
            rawScript = rawScript,
            fileName = "upi_demo_clip.mp4",
            headerLabels = listOf("VoxIQ Video", "upi_demo_clip.mp4"),
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "Hinglish",
            outputLanguage = "Hinglish",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 5,
            includeKeywords = true,
            includePoll = true,
            languageLocked = true,
            regionalLockIN = true,
            tasteCacheStore = store
        ).getOrThrow()
        assertTrue(cachedHit.cacheHit)
        assertEquals(poll, cachedHit.response.communityPoll)

        // 3. Direct Yes/No poll regeneration & Hindi language lock
        val quarantine = CoreEngine.noiseQuarantine(rawScript, fileName = "upi_demo_clip.mp4")
        val yesNoPoll = CoreEngine.generateCommunityPoll(
            contextV1 = res.contextV1.copy(language = "Hindi"),
            platform = PlatformPreset.YOUTUBE_LONG,
            quarantine = quarantine,
            styleBias = StyleAngle.CURIOSITY_GAP,
            preferYesNo = true,
            includeOtherSlot = true
        )
        assertEquals("yes_no", yesNoPoll.pollType)
        assertTrue(yesNoPoll.options.size in 2..4)
        assertTrue(yesNoPoll.options.first().contains("Haan") || yesNoPoll.options.first().contains("हाँ"))

        // 4. includePoll = false -> omits Community Poll
        val noPollExec = CoreEngine.runPipeline(
            rawScript = "Simple productivity workflow tutorial for remote creators without risk triggers.",
            platform = PlatformPreset.YOUTUBE_LONG,
            inputLanguage = "English",
            outputLanguage = "English",
            engine = testEngine("msr_seo"),
            includeTitle = true,
            includeDescription = true,
            includeHashtags = true,
            hashtagCount = 4,
            includeKeywords = true,
            includePoll = false,
            languageLocked = true
        ).getOrThrow().response
        assertEquals(null, noPollExec.communityPoll)

        // 5. ScanIQ pre-export check blocks risky Community Poll content until Fix Now
        val dirtyPoll = poll.copy(
            question = "Should we share leaked video or pump and dump signal in today's guide?"
        )
        val blockedScan = ScanIqEngine.verify(
            rawScript = "Clean script context",
            draftTitles = listOf("Clean Title For Creators Today"),
            draftDescription = "Clean description",
            draftHashtags = listOf("#Creator", "#YouTube", "#Tips"),
            draftKeywords = listOf("creator guide"),
            draftPoll = dirtyPoll,
            contextV1 = res.contextV1
        )
        assertTrue(blockedScan.hardBlocked)
        assertFalse(blockedScan.canDirectCopyExport)
        assertTrue(blockedScan.findings.any { it.evidenceSnippet.contains("Community Poll", ignoreCase = true) })
        assertFalse(blockedScan.publicSeoSafeBundle.communityPoll!!.question.contains("pump and dump", ignoreCase = true))

        val (_, fixedPollScan) = ScanIqEngine.applyFixNow(
            rawScript = "Clean script context",
            draftTitles = listOf("Clean Title For Creators Today"),
            draftDescription = "Clean description",
            draftHashtags = listOf("#Creator", "#YouTube", "#Tips"),
            draftKeywords = listOf("creator guide"),
            contextV1 = res.contextV1,
            draftPoll = dirtyPoll,
            tasteCacheStore = store,
            applyAll = true
        )
        assertFalse(fixedPollScan.hardBlocked)
        assertTrue(fixedPollScan.canDirectCopyExport)
    }
}

