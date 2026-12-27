package com.example

import com.example.core.AiModelRolloutEligibility
import com.example.core.DynamicAiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelRolloutEligibilityTest {

    private fun baseModel(
        moduleId: String = "rankiq",
        displayName: String = "RankIQ + Poll",
        isEnabled: Boolean = true,
        isVisible: Boolean = true,
        isHidden: Boolean = false,
        rolloutMode: String = "all_users",
        targetTestUids: List<String> = emptyList(),
        sortOrder: Int = 10
    ) = DynamicAiModel(
        moduleId = moduleId,
        displayName = displayName,
        subtitle = "SEO titles and tags",
        badge = "SEO",
        isEnabled = isEnabled,
        isVisible = isVisible,
        isHidden = isHidden,
        rolloutMode = rolloutMode,
        targetTestUids = targetTestUids,
        sortOrder = sortOrder
    )

    @Test
    fun coreSlugMappingMatchesLegacyEngineIds() {
        assertEquals("msr_seo", AiModelRolloutEligibility.mapSlugToEngineId("rankiq"))
        assertEquals("msr_hook", AiModelRolloutEligibility.mapSlugToEngineId("hookiq"))
        assertEquals("msr_shorts", AiModelRolloutEligibility.mapSlugToEngineId("cutiq"))
        assertEquals("msr_verify", AiModelRolloutEligibility.mapSlugToEngineId("scaniq"))
        assertEquals("viralx", AiModelRolloutEligibility.mapSlugToEngineId("ViralX"))
    }

    @Test
    fun hiddenVoxIqIsAlwaysSuppressed() {
        val bySlug = baseModel(moduleId = "voxiq", displayName = "Core Engine")
        val byFlag = baseModel(moduleId = "custom", displayName = "Custom Engine", isHidden = true)
        val byName = baseModel(moduleId = "custom2", displayName = "Powered by VoxIQ Pro")

        assertFalse(AiModelRolloutEligibility.isVisibleToUser(bySlug, "uid_1"))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(byFlag, "uid_1"))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(byName, "uid_1"))
    }

    @Test
    fun disabledOrInvisibleModelsAreSuppressed() {
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(baseModel(isEnabled = false), "uid_1"))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(baseModel(isVisible = false), "uid_1"))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(baseModel(rolloutMode = "off"), "uid_1"))
    }

    @Test
    fun selectedUsersBetaGatingAllowsOnlyTargetTesters() {
        val beta = baseModel(
            moduleId = "beta_hook",
            displayName = "Beta Hook",
            rolloutMode = "selected_users",
            targetTestUids = listOf("uid_tester_a", "uid_tester_b")
        )
        assertTrue(AiModelRolloutEligibility.isVisibleToUser(beta, "uid_tester_a"))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(beta, "uid_regular"))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(beta, null))
        assertFalse(AiModelRolloutEligibility.isVisibleToUser(beta, ""))
    }

    @Test
    fun allUsersRolloutAndOrderingWorkCorrectly() {
        val filtered = AiModelRolloutEligibility.filterVisibleModels(
            allModels = listOf(
                baseModel(moduleId = "voxiq", displayName = "VoxIQ", sortOrder = 0),
                baseModel(moduleId = "beta_only", displayName = "Beta Only", rolloutMode = "selected_users", targetTestUids = listOf("uid_other"), sortOrder = 1),
                baseModel(moduleId = "scaniq", displayName = "ScanIQ", sortOrder = 40),
                baseModel(moduleId = "rankiq", displayName = "RankIQ+", sortOrder = 10)
            ),
            currentUid = "uid_me"
        )
        assertEquals(listOf("rankiq", "scaniq"), filtered.map { it.moduleId })
    }
}
