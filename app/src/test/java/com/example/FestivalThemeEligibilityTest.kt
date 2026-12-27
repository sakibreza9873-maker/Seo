package com.example

import com.example.core.FestivalThemeConfig
import com.example.core.FestivalThemeEligibility
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FestivalThemeEligibilityTest {

    private fun baseConfig(
        isActive: Boolean = true,
        themeVersion: Int = 1,
        festivalId: String = "diwali_2026",
        canvasBgUrl: String = "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0736506839.firebasestorage.app/o/app_theme%2Fdiwali_v1.webp?alt=media",
        canvasBgOpacity: Float = 0.45f,
        audienceMode: String = "all_users",
        targetUserIds: List<String> = emptyList(),
        startDate: String = "2026-10-25",
        endDate: String = "2026-11-10"
    ) = FestivalThemeConfig(
        isActive = isActive,
        themeVersion = themeVersion,
        festivalId = festivalId,
        canvasBgUrl = canvasBgUrl,
        canvasBgOpacity = canvasBgOpacity,
        audienceMode = audienceMode,
        targetUserIds = targetUserIds,
        startDate = startDate,
        endDate = endDate
    )

    @Test
    fun `isAllowedThemeImageUrl allows public HTTPS and rejects unsafe URLs`() {
        assertTrue(FestivalThemeEligibility.isAllowedThemeImageUrl("https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0736506839.firebasestorage.app/o/app_theme%2Ftest.webp?alt=media"))
        assertTrue(FestivalThemeEligibility.isAllowedThemeImageUrl("https://cdn.minesaf.in/themes/diwali.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("http://cdn.minesaf.in/themes/diwali.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("https://localhost/theme.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("https://127.0.0.1/theme.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("https://10.0.0.5/theme.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("https://192.168.1.1/theme.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("https://user:pass@cdn.minesaf.in/theme.webp"))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl(""))
    }

    @Test
    fun `date window checks handle start and expiry accurately`() {
        val cfg = baseConfig(startDate = "2026-10-25", endDate = "2026-11-10")
        assertTrue(FestivalThemeEligibility.isNotStartedYet(cfg.startDate, "2026-10-24"))
        assertFalse(FestivalThemeEligibility.isNotStartedYet(cfg.startDate, "2026-10-25"))
        assertFalse(FestivalThemeEligibility.isExpired(cfg.endDate, "2026-11-10"))
        assertTrue(FestivalThemeEligibility.isExpired(cfg.endDate, "2026-11-11"))
    }

    @Test
    fun `audience targeting handles off, selected_users, and all_users`() {
        assertTrue(FestivalThemeEligibility.isEligible(baseConfig(audienceMode = "all_users"), "uid_any", "2026-11-01"))
        assertFalse(FestivalThemeEligibility.isEligible(baseConfig(audienceMode = "off"), "uid_any", "2026-11-01"))
        assertFalse(FestivalThemeEligibility.isEligible(baseConfig(isActive = false, audienceMode = "all_users"), "uid_any", "2026-11-01"))
        val selectedCfg = baseConfig(audienceMode = "selected_users", targetUserIds = listOf("uid_tester_1", "uid_tester_2"))
        assertTrue(FestivalThemeEligibility.isEligible(selectedCfg, "uid_tester_1", "2026-11-01"))
        assertFalse(FestivalThemeEligibility.isEligible(selectedCfg, "uid_other", "2026-11-01"))
        assertFalse(FestivalThemeEligibility.isEligible(selectedCfg, null, "2026-11-01"))
    }

    @Test
    fun `expired or future theme is not eligible even for all_users`() {
        val cfg = baseConfig(startDate = "2026-10-25", endDate = "2026-11-10")
        assertFalse(FestivalThemeEligibility.isEligible(cfg, "uid_1", "2026-10-24"))
        assertTrue(FestivalThemeEligibility.isEligible(cfg, "uid_1", "2026-10-25"))
        assertTrue(FestivalThemeEligibility.isEligible(cfg, "uid_1", "2026-11-10"))
        assertFalse(FestivalThemeEligibility.isEligible(cfg, "uid_1", "2026-11-11"))
    }

    @Test
    fun `isAllowedThemeImageUrl accepts compact WebP data URL and rejects unsafe data URLs`() {
        val validWebp = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA="
        assertTrue(FestivalThemeEligibility.isDataImageUrl(validWebp))
        assertTrue(FestivalThemeEligibility.isAllowedThemeImageUrl(validWebp))
        assertFalse(FestivalThemeEligibility.isAllowedThemeImageUrl("data:text/html;base64,PHNjcmlwdD4="))
        assertFalse(FestivalThemeEligibility.isDataImageUrl("https://cdn.minesaf.in/theme.webp"))
    }

    @Test
    fun `StoryMediaHelpers validates video URLs, YouTube embeds, and data URLs`() {
        val validWebp = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA="
        assertTrue(com.example.core.StoryMediaHelpers.isDataWebpUrl(validWebp))
        assertTrue(com.example.core.StoryMediaHelpers.isSafeHttpsUrl("https://minesaf.in"))
        assertFalse(com.example.core.StoryMediaHelpers.isSafeHttpsUrl("http://minesaf.in"))
        assertFalse(com.example.core.StoryMediaHelpers.isSafeHttpsUrl("https://localhost/video.mp4"))
        assertTrue(com.example.core.StoryMediaHelpers.isDirectVideoUrl("https://res.cloudinary.com/demo/video/upload/v1/sample.mp4"))
        assertFalse(com.example.core.StoryMediaHelpers.isDirectVideoUrl("https://youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(
            com.example.core.StoryMediaHelpers.extractYouTubeEmbedUrl("https://youtu.be/dQw4w9WgXcQ")
                == "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?autoplay=1&playsinline=1&rel=0&modestbranding=1"
        )
        assertTrue(
            com.example.core.StoryMediaHelpers.extractYouTubeEmbedUrl("https://youtube.com/shorts/abcDEF12345")
                == "https://www.youtube-nocookie.com/embed/abcDEF12345?autoplay=1&playsinline=1&rel=0&modestbranding=1"
        )
    }
}
