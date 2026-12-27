package com.example

import com.example.data.ai.LocalMetadataGenerator
import com.example.data.ai.OfflineUtilityToolsEngine
import com.example.data.ai.TextCaseMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineUtilityToolsTest {

    @Test
    fun hashtagCounterDedupesAndFlagsOverLimit() {
        val res = OfflineUtilityToolsEngine.cleanAndCountHashtags("#seo seo, #YouTube; #shorts   #Shorts")
        assertEquals(3, res.totalCount)
        assertEquals(2, res.removedDuplicates)
        assertFalse(res.overLimit)
        assertEquals("#seo #YouTube #shorts", res.formattedSpace)

        val many = (1..32).joinToString(" ") { "#tag$it" }
        val over = OfflineUtilityToolsEngine.cleanAndCountHashtags(many)
        assertEquals(32, over.totalCount)
        assertTrue(over.overLimit)
    }

    @Test
    fun scriptTimerEstimatesDurationAndShortsFit() {
        val shortText = (1..70).joinToString(" ") { "word" }
        val timer = OfflineUtilityToolsEngine.calculateScriptTimer(shortText)
        assertEquals(70, timer.wordCount)
        assertTrue(timer.fitsShorts)
        assertTrue(timer.slowSeconds > timer.normalSeconds)
        assertTrue(timer.normalSeconds > timer.fastSeconds)
    }

    @Test
    fun charAndLineCounterTracksLimits() {
        val res = OfflineUtilityToolsEngine.countCharsAndLines("Line one\nLine two")
        assertEquals(17, res.charCount)
        assertEquals(4, res.wordCount)
        assertEquals(2, res.lineCount)
        assertFalse(res.ytTitleExceeded)
        assertFalse(res.igBioExceeded)
    }

    @Test
    fun timestampValidatorChecksYouTubeRules() {
        val valid = OfflineUtilityToolsEngine.validateTimestamps(
            "00:00 Intro\n00:25 Setup\n01:10 Demo\n02:00 Outro"
        )
        assertTrue(valid.allPassed)
        assertEquals(4, valid.chapterCount)

        val badStart = OfflineUtilityToolsEngine.validateTimestamps(
            "00:05 Intro\n00:25 Setup\n01:00 Demo"
        )
        assertFalse(badStart.startsAtZero)
        assertFalse(badStart.allPassed)

        val smallGap = OfflineUtilityToolsEngine.validateTimestamps(
            "00:00 Intro\n00:06 Quick\n00:30 Main"
        )
        assertFalse(smallGap.meetsMinGap)
        assertFalse(smallGap.allPassed)
    }

    @Test
    fun keywordDensityFiltersStopWordsAndCalculatesPercentages() {
        val res = OfflineUtilityToolsEngine.analyzeKeywordDensity(
            "youtube seo helps youtube creators rank youtube videos fast with clean seo titles"
        )
        assertTrue(res.topWords.isNotEmpty())
        assertEquals("youtube", res.topWords.first().word)
        assertEquals(3, res.topWords.first().count)
    }

    @Test
    fun textCaseCleanerTransformsAndStripsHiddenSymbols() {
        val dirty = "hello\u200B   world\n\n\n\nnext  line\u00A0here"
        assertEquals("hello world\n\nnext line here", OfflineUtilityToolsEngine.transformTextCaseAndClean(dirty, TextCaseMode.CLEAN))
        assertEquals("HELLO WORLD\n\nNEXT LINE HERE", OfflineUtilityToolsEngine.transformTextCaseAndClean(dirty, TextCaseMode.UPPER))
        assertEquals("Hello World\n\nNext Line Here", OfflineUtilityToolsEngine.transformTextCaseAndClean(dirty, TextCaseMode.TITLE))
    }

    @Test
    fun refineGuardrailRespondsPolitelyToOutOfScopeRequests() {
        val imgReply = LocalMetadataGenerator.checkOutOfScopeRefinement("Generate a photo for my video")
        assertNotNull(imgReply)
        assertEquals("none", imgReply!!.applyKind)
        assertTrue(imgReply.reply.contains("can't generate images", ignoreCase = true))

        val normalReply = LocalMetadataGenerator.checkOutOfScopeRefinement("Make this title shorter and punchier")
        assertNull(normalReply)
    }
}
