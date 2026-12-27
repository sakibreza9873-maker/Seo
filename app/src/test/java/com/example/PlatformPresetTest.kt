package com.example

import com.example.data.model.PlatformPreset
import com.example.viewmodel.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformPresetTest {

    @Test
    fun platformOrder_startsWithAllPlatformsAndMatchesSpec() {
        assertEquals(
            listOf(
                PlatformPreset.ALL_PLATFORMS,
                PlatformPreset.YOUTUBE_LONG,
                PlatformPreset.YOUTUBE_SHORTS,
                PlatformPreset.INSTAGRAM_REELS,
                PlatformPreset.FACEBOOK,
                PlatformPreset.X_TWITTER,
                PlatformPreset.SNAPCHAT
            ),
            PlatformPreset.entries
        )
    }

    @Test
    fun skipsDescription_trueOnlyForIgReelsXAndSnapchat() {
        assertFalse(PlatformPreset.ALL_PLATFORMS.skipsDescription)
        assertFalse(PlatformPreset.YOUTUBE_LONG.skipsDescription)
        assertFalse(PlatformPreset.YOUTUBE_SHORTS.skipsDescription)
        assertFalse(PlatformPreset.FACEBOOK.skipsDescription)

        assertTrue(PlatformPreset.INSTAGRAM_REELS.skipsDescription)
        assertTrue(PlatformPreset.X_TWITTER.skipsDescription)
        assertTrue(PlatformPreset.SNAPCHAT.skipsDescription)
    }

    @Test
    fun fromLabel_resolvesLegacyAliasesGracefully() {
        assertEquals(PlatformPreset.ALL_PLATFORMS, PlatformPreset.fromLabel("General"))
        assertEquals(PlatformPreset.INSTAGRAM_REELS, PlatformPreset.fromLabel("IG Reels"))
        assertEquals(PlatformPreset.X_TWITTER, PlatformPreset.fromLabel("X"))
        assertEquals(PlatformPreset.SNAPCHAT, PlatformPreset.fromLabel("Snapchat"))
        assertEquals(PlatformPreset.ALL_PLATFORMS, PlatformPreset.fromLabel("UnknownPlatform"))
    }

    @Test
    fun studioUiState_defaultsMatchSeoPackSetupSpec() {
        val state = StudioUiState()
        assertEquals(PlatformPreset.ALL_PLATFORMS, state.selectedPlatform)
        assertEquals("Auto-Detect", state.inputLanguage)
        assertEquals("English", state.outputLanguage)
        assertEquals(3, state.titleCount)
        assertEquals(25, state.keywordCount)
        assertEquals(5, state.hashtagCount)
        assertTrue(state.togglePinnedComment)
        assertTrue(state.languageLocked)
        assertEquals(1, state.generationStepIndex)
        assertEquals(0f, state.generationProgress)
    }

    @Test
    fun editTarget_includesPinnedCommentScope() {
        assertEquals("Pinned Comment", com.example.data.model.EditTarget.COMMENT.label)
        assertEquals("Comment", com.example.data.model.EditTarget.COMMENT.shortLabel)
    }
}
