package com.example

import com.example.data.ai.ChannelSeoApplier
import com.example.data.local.CreatorChannelEntity
import com.example.data.local.CustomChannelLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChannelSeoApplierTest {

    private fun sampleChannel(
        name: String = "Main Tech",
        yt: String = "youtube.com/@maintech",
        fb: String = "facebook.com/maintech",
        ig: String = "",
        x: String = "x.com/maintech",
        tg: String = "",
        custom: List<CustomChannelLink> = listOf(
            CustomChannelLink(label = "Website", url = "https://minesaf.in"),
            CustomChannelLink(label = "Empty", url = "   ")
        ),
        keywords: String = "Tech, Hinglish, Crisp",
        hashtags: String = "#Skripzo #tech, smartphone",
        snippet: String = "Follow for daily creator tips."
    ): CreatorChannelEntity = CreatorChannelEntity(
        id = "ch_1",
        ownerUid = "u_1",
        name = name,
        youtubeUrl = yt,
        facebookUrl = fb,
        instagramUrl = ig,
        xUrl = x,
        telegramUrl = tg,
        customLinksJson = CreatorChannelEntity.encodeCustomLinks(custom),
        nicheKeywords = keywords,
        commonHashtags = hashtags,
        defaultDescriptionSnippet = snippet
    )

    @Test
    fun buildBrandContext_includesChannelNameAndTone_skipsBlankNiche() {
        val full = ChannelSeoApplier.buildBrandContext(sampleChannel())
        assertTrue(full.contains("Channel: Main Tech"))
        assertTrue(full.contains("Niche: Tech, Hinglish, Crisp"))
        assertTrue(full.contains("Tone: Tech, Hinglish, Crisp"))

        val minimal = ChannelSeoApplier.buildBrandContext(sampleChannel(keywords = ""))
        assertEquals("Channel: Main Tech", minimal)
        assertEquals("", ChannelSeoApplier.buildBrandContext(null))
    }

    @Test
    fun mergeHashtags_deduplicatesAndPrefixesHash() {
        val merged = ChannelSeoApplier.mergeHashtags(
            generatedHashtags = listOf("#NightMode", "Tech"),
            channel = sampleChannel()
        )
        assertEquals(listOf("#NightMode", "#Tech", "#Skripzo", "#smartphone"), merged)
    }

    @Test
    fun mergeKeywords_deduplicatesCaseInsensitively() {
        val merged = ChannelSeoApplier.mergeKeywords(
            generatedKeywords = listOf("smartphone camera", "tech"),
            channel = sampleChannel()
        )
        assertEquals(listOf("smartphone camera", "tech", "Hinglish", "Crisp"), merged)
    }

    @Test
    fun appendChannelFooterToDescription_skipsBlankFieldsAndDuplicates() {
        val desc = ChannelSeoApplier.appendChannelFooterToDescription(
            baseDescription = "Top 5 smartphone camera tips for crisp night shots.",
            channel = sampleChannel()
        )
        assertTrue(desc.contains("Follow for daily creator tips."))
        assertTrue(desc.contains("YouTube: youtube.com/@maintech"))
        assertTrue(desc.contains("Facebook: facebook.com/maintech"))
        assertTrue(desc.indexOf("YouTube:") < desc.indexOf("Facebook:"))
        assertTrue(desc.contains("X: x.com/maintech"))
        assertTrue(desc.contains("Website: https://minesaf.in"))
        assertFalse(desc.contains("Instagram:"))
        assertFalse(desc.contains("Telegram:"))
        assertFalse(desc.contains("Empty:"))
        assertFalse(desc.contains("\n\n\n"))

        val noExtras = ChannelSeoApplier.appendChannelFooterToDescription(
            baseDescription = "Only base copy.",
            channel = sampleChannel(yt = "", fb = "", ig = "", x = "", tg = "", custom = emptyList(), snippet = "")
        )
        assertEquals("Only base copy.", noExtras)
    }

    @Test
    fun enrichTitles_addsPrimaryKeywordWhenAbsentAndWithinLimit() {
        val titles = ChannelSeoApplier.enrichTitles(
            generatedTitles = listOf("5 Night Camera Tips", "Pro Tech Setup Guide"),
            channel = sampleChannel()
        )
        assertEquals("5 Night Camera Tips | Tech", titles[0])
        assertEquals("Pro Tech Setup Guide", titles[1])

        val longTitle = "A".repeat(70)
        val unchanged = ChannelSeoApplier.enrichTitles(listOf(longTitle), sampleChannel())
        assertEquals(longTitle, unchanged[0])
    }
}
