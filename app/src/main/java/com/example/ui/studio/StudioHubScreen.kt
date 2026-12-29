package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AiModelManagerSync
import com.example.core.SkripzoStoriesManager
import com.example.core.ToolConfigManager
import com.example.data.ai.StudioUtilityToolId
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptNoteEntity
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SkripzoStoryIconMark
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.viewmodel.MinesafMainViewModel
import kotlinx.coroutines.delay

private const val STUDIO_TAB_ALL = "all"
private const val STUDIO_TAB_NOTES = "notes"
private const val STUDIO_TAB_TELEPROMPTER = "teleprompter"
private const val STUDIO_TAB_WORKSPACE = "workspace"
private const val STUDIO_TAB_UTILITIES = "utilities"
private const val STUDIO_TAB_TEMPLATES = "templates"

@Composable
fun StudioHubScreen(
    viewModel: MinesafMainViewModel,
    onOpenNotifications: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenScriptNotes: () -> Unit,
    onOpenTeleprompter: () -> Unit,
    onLaunchCreateWithModule: (String?) -> Unit,
    onOpenUtilityTool: (StudioUtilityToolId) -> Unit,
    onOpenUploadReminder: () -> Unit = {},
    onOpenFeedPreview: () -> Unit = {},
    onOpenStoryViewer: () -> Unit = {}
) {
    SkripzoLightSystemBarsEffect()

    val focusManager = LocalFocusManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val reducedMotion = rememberSkripzoReducedMotion()

    val stories by SkripzoStoriesManager.stories.collectAsStateWithLifecycle()
    val hasUnseenStories by SkripzoStoriesManager.hasUnseenStories.collectAsStateWithLifecycle()
    val unreadNotifs by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val plansConfig by viewModel.plansConfig.collectAsStateWithLifecycle()
    val activePlanBadgeLabel = remember(
        profile?.activePlanName,
        profile?.planName,
        profile?.isTrialActive,
        profile?.activeGateway,
        profile?.billingSource,
        profile?.expiresAtMillis,
        isAdFree
    ) {
        if (!isAdFree) {
            "Get Pro"
        } else {
            val currentProfile = profile
            val activeName = currentProfile?.activePlanName?.trim().orEmpty()
                .ifBlank { currentProfile?.planName?.trim().orEmpty() }
            when {
                currentProfile?.isAdminGift == true -> {
                    val daysLeft = currentProfile.activePlanDaysRemaining()
                    if (daysLeft > 0) "Gifted • ${daysLeft}d" else "Gifted Plan"
                }
                activeName.isBlank() ||
                    activeName.equals("Free Plan", ignoreCase = true) ||
                    activeName.equals("Free", ignoreCase = true) -> {
                    if (currentProfile?.isTrialActive == true) "Pro Trial" else "Ad-Free"
                }
                else -> activeName
            }
        }
    }
    val scriptNotes by viewModel.scriptNotes.collectAsStateWithLifecycle()
    val localProjects by viewModel.localProjects.collectAsStateWithLifecycle()
    val referralRewards by viewModel.referralRewards.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(STUDIO_TAB_ALL) }
    var rawQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var searchScope by rememberSaveable { mutableStateOf(SmartSearchScope.ALL) }

    val isSearchActive = searchFocused || rawQuery.isNotBlank()

    LaunchedEffect(rawQuery) {
        if (rawQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(180)
            debouncedQuery = rawQuery.trim()
        }
    }

    BackHandler(enabled = isSearchActive) {
        rawQuery = ""
        debouncedQuery = ""
        searchFocused = false
        focusManager.clearFocus()
    }

    val dynamicPublicModels by AiModelManagerSync.visibleModels.collectAsStateWithLifecycle()
    val liveEngines by viewModel.engines.collectAsStateWithLifecycle()
    val toolConfigs by ToolConfigManager.configs.collectAsStateWithLifecycle()

    val isToolHidden: (String) -> Boolean = { toolId ->
        toolConfigs[toolId.lowercase()]?.isHiddenWhenDisabled == true
    }
    val isToolLocked: (String) -> Boolean = { toolId ->
        toolConfigs[toolId.lowercase()]?.isLockedWhenDisabled == true
    }

    val workspaceTools = remember(toolConfigs) {
        STUDIO_TOOLS.filter { it.category == StudioToolCategory.WORKSPACE && !isToolHidden(it.id) }
    }
    val aiTools = remember(dynamicPublicModels, liveEngines, toolConfigs) {
        val baseAi = STUDIO_TOOLS.filter { it.category == StudioToolCategory.AI }
        val resolved = if (dynamicPublicModels.isEmpty()) {
            baseAi.map { spec ->
                val engineId = (spec.target as? StudioToolTarget.AiModule)?.engineId
                val matched = engineId?.let { id -> liveEngines.firstOrNull { it.id == id } }
                if (matched != null && !matched.displayName.contains("voxiq", ignoreCase = true)) {
                    spec.copy(
                        title = matched.displayName,
                        shortSubtitle = matched.description.ifBlank { spec.shortSubtitle },
                        tag = matched.badge.ifBlank { spec.tag }
                    )
                } else spec
            }
        } else {
            val mediaShortcut = baseAi.firstOrNull { it.id == "voxiq" }
            val mappedDynamic = dynamicPublicModels.map { model ->
                val existingSpec = baseAi.firstOrNull {
                    (it.target as? StudioToolTarget.AiModule)?.engineId == model.canonicalEngineId
                }
                val iconKind = existingSpec?.iconKind ?: StudioToolIconKind.RANKIQ
                StudioToolSpec(
                    id = model.moduleId,
                    title = model.displayName,
                    shortSubtitle = model.subtitle.ifBlank { existingSpec?.shortSubtitle ?: "SKRIPZO AI engine" },
                    category = StudioToolCategory.AI,
                    tag = model.badge.ifBlank { existingSpec?.tag ?: "AI" },
                    iconKind = iconKind,
                    target = StudioToolTarget.AiModule(model.canonicalEngineId),
                    keywords = existingSpec?.keywords ?: listOf(model.displayName.lowercase(), model.badge.lowercase(), "ai")
                )
            }
            listOfNotNull(mediaShortcut) + mappedDynamic
        }
        resolved.filter { !isToolHidden(it.id) }
    }
    val utilityTools = remember(toolConfigs) {
        STUDIO_TOOLS.filter { it.category == StudioToolCategory.UTILITY && !isToolHidden(it.id) }
    }
    val templateTools = remember(toolConfigs) {
        STUDIO_TOOLS.filter { it.category == StudioToolCategory.TEMPLATES && !isToolHidden(it.id) }
    }
    val searchableTools = remember(workspaceTools, aiTools, utilityTools, templateTools) {
        workspaceTools + aiTools + utilityTools + templateTools
    }

    val referredUsers = remember(referralRewards) {
        buildReferredUsersFromRewards(referralRewards)
    }

    val recentToolIds by com.example.core.RecentToolsStore.recentToolIds.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        com.example.core.RecentToolsStore.load(context)
    }
    val recentTools = remember(recentToolIds, searchableTools) {
        recentToolIds.mapNotNull { id -> searchableTools.firstOrNull { it.id == id } }.take(6)
    }

    val openTool: (StudioToolSpec) -> Unit = { spec ->
        focusManager.clearFocus()
        com.example.core.RecentToolsStore.record(context, spec.id)
        when (val target = spec.target) {
            StudioToolTarget.ScriptNotes -> onOpenScriptNotes()
            StudioToolTarget.Teleprompter -> onOpenTeleprompter()
            StudioToolTarget.UploadReminder -> onOpenUploadReminder()
            StudioToolTarget.FeedPreview -> onOpenFeedPreview()
            is StudioToolTarget.AiModule -> onLaunchCreateWithModule(target.engineId)
            is StudioToolTarget.UtilitySheet -> onOpenUtilityTool(target.toolId)
        }
    }

    val studioSegments = remember {
        listOf(
            NeuSegmentItem(STUDIO_TAB_ALL, "All Tools", "studio_tab_all"),
            NeuSegmentItem(STUDIO_TAB_NOTES, "Notes", "studio_tab_notes"),
            NeuSegmentItem(STUDIO_TAB_TELEPROMPTER, "Teleprompter", "studio_tab_teleprompter"),
            NeuSegmentItem(STUDIO_TAB_UTILITIES, "Utilities", "studio_tab_utilities"),
            NeuSegmentItem(STUDIO_TAB_TEMPLATES, "Templates", "studio_tab_templates")
        ).distinctBy { it.key }
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.14f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // 1. Shared Header: Rounded SKRIPZO icon + bold "SKRIPZO" | Bell + Pro / AD-FREE pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val hasStories = stories.isNotEmpty()
                    val storyRingBrush = remember(hasStories, hasUnseenStories) {
                        when {
                            hasUnseenStories -> Brush.sweepGradient(
                                listOf(
                                    Color(0xFF0F9D6E),
                                    Color(0xFF22D39A),
                                    Color(0xFF0B7A54),
                                    Color(0xFF22D39A),
                                    Color(0xFF0F9D6E)
                                )
                            )
                            hasStories -> Brush.linearGradient(
                                listOf(Color(0xFFB8CCC5), Color(0xFFC8DBD4))
                            )
                            else -> Brush.linearGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .then(
                                if (hasStories) {
                                    Modifier
                                        .border(
                                            width = if (hasUnseenStories) 2.5.dp else 1.75.dp,
                                            brush = storyRingBrush,
                                            shape = CircleShape
                                        )
                                        .padding(3.dp)
                                } else {
                                    Modifier.padding(4.dp)
                                }
                            )
                            .clickable(
                                enabled = hasStories,
                                role = Role.Button,
                                onClick = { if (hasStories) onOpenStoryViewer() }
                            )
                            .semantics {
                                contentDescription = when {
                                    hasUnseenStories -> "Watch new SKRIPZO stories"
                                    hasStories -> "Watch SKRIPZO stories"
                                    else -> "SKRIPZO"
                                }
                            }
                            .testTag("studio_story_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        SkripzoStoryIconMark(
                            modifier = Modifier.fillMaxSize(),
                            contentDescription = "SKRIPZO Story Icon"
                        )
                    }
                    val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
                    Box(
                        modifier = Modifier.then(
                            if (festivalActive) {
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 13.dp, vertical = 4.dp)
                            } else Modifier
                        )
                    ) {
                        Text(
                            text = "SKRIPZO",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = SkripzoNeuTokens.InkPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioBellIconButton(
                        unreadCount = unreadNotifs,
                        onClick = onOpenNotifications
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SkripzoNeuTokens.MintAccentSoft,
                        border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenPlans)
                            .testTag("studio_hub_plan_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isAdFree) {
                                StudioStarVector(
                                    color = SkripzoNeuTokens.EmeraldActive,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = activePlanBadgeLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.EmeraldActive,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 2. Full-Width Recessed Global Smart Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFE9F2EE))
                    .border(
                        width = if (isSearchActive) 1.4.dp else 1.dp,
                        color = if (isSearchActive) SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.55f) else SkripzoNeuTokens.Divider,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(20.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (rawQuery.isEmpty()) {
                        Text(
                            text = "Search tools, projects, referrals...",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                            color = SkripzoNeuTokens.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = rawQuery,
                        onValueChange = { rawQuery = it.take(80) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.5.sp,
                            color = SkripzoNeuTokens.InkPrimary
                        ),
                        cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                if (state.isFocused) searchFocused = true
                            }
                            .testTag("studio_hub_search_input")
                    )
                }
                if (isSearchActive) {
                    IconButton(
                        onClick = {
                            rawQuery = ""
                            debouncedQuery = ""
                            searchFocused = false
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.testTag("studio_hub_search_clear_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close search",
                            tint = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (isSearchActive) {
                // Live Global Smart Search Overlay
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = com.example.ui.components.SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE)
                ) {
                    StudioGlobalSmartSearchResults(
                        query = debouncedQuery,
                        scope = searchScope,
                        onSelectScope = { searchScope = it },
                        tools = searchableTools,
                        projects = localProjects,
                        notes = scriptNotes,
                        referredUsers = referredUsers,
                        onSelectTool = openTool,
                        onOpenProject = { project ->
                            rawQuery = ""
                            debouncedQuery = ""
                            searchFocused = false
                            focusManager.clearFocus()
                            viewModel.openProjectInStudio(project)
                            onLaunchCreateWithModule(null)
                        },
                        onOpenNotes = {
                            rawQuery = ""
                            debouncedQuery = ""
                            searchFocused = false
                            focusManager.clearFocus()
                            onOpenScriptNotes()
                        },
                        onOpenReferrals = {
                            rawQuery = ""
                            debouncedQuery = ""
                            searchFocused = false
                            focusManager.clearFocus()
                            onOpenPlans()
                        }
                    )
                }
            } else {
                // 3. Horizontal Mint Breeze Filter Pills (Workspace | AI Tools | Utilities | Templates)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val scheme = MaterialTheme.colorScheme
                    studioSegments.forEach { item ->
                        val selected = activeTab == item.key
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) scheme.primary else scheme.surface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) scheme.primary else SkripzoNeuTokens.Divider
                            ),
                            modifier = Modifier
                                .clickable(role = Role.Tab) {
                                    when (item.key) {
                                        STUDIO_TAB_NOTES -> {
                                            com.example.core.RecentToolsStore.record(context, "script_notes")
                                            onOpenScriptNotes()
                                        }
                                        STUDIO_TAB_TELEPROMPTER -> {
                                            com.example.core.RecentToolsStore.record(context, "teleprompter")
                                            onOpenTeleprompter()
                                        }
                                        else -> activeTab = item.key
                                    }
                                }
                                .testTag(item.testTag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) scheme.onPrimary else scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // 4. Tab Content with smooth crossfade
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "studio_tab_crossfade",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(bottom = 115.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (tab) {
                            STUDIO_TAB_ALL -> {
                                if (recentTools.isNotEmpty()) {
                                    StudioSectionHeaderRow(
                                        title = "Recent Tools",
                                        meta = "${recentTools.size} Used"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        recentTools.forEach { tool ->
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                                modifier = Modifier
                                                    .width(136.dp)
                                                    .clickable(role = Role.Button) { openTool(tool) }
                                                    .testTag("recent_tool_${tool.id}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(SkripzoNeuTokens.MintAccentSoft),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        StudioToolVectorIcon(
                                                            kind = tool.iconKind,
                                                            color = SkripzoNeuTokens.EmeraldActive,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = tool.title,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = SkripzoNeuTokens.InkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = tool.tag,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                        color = SkripzoNeuTokens.InkMuted,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Single primary All Tools section containing AI engines right at the start + Workspace/Utilities/Templates
                                val allPrimaryToolsCount = aiTools.size + workspaceTools.size + utilityTools.size + templateTools.size
                                if (aiTools.isNotEmpty() || workspaceTools.isNotEmpty()) {
                                    StudioSectionHeaderRow(
                                        title = "All Tools",
                                        meta = "$allPrimaryToolsCount Tools"
                                    )
                                }
                                if (aiTools.isNotEmpty()) {
                                    StudioAiGroupCard(
                                        tools = aiTools,
                                        isToolLocked = isToolLocked,
                                        onSelectTool = openTool
                                    )
                                }
                                StudioWorkspaceTabContent(
                                    tools = workspaceTools,
                                    notes = scriptNotes,
                                    projects = localProjects,
                                    isToolLocked = isToolLocked,
                                    reducedMotion = reducedMotion,
                                    onSelectTool = openTool,
                                    onOpenNotes = onOpenScriptNotes,
                                    onOpenProject = { project ->
                                        viewModel.openProjectInStudio(project)
                                        onLaunchCreateWithModule(null)
                                    }
                                )
                                if (utilityTools.isNotEmpty()) {
                                    StudioSectionHeaderRow(
                                        title = "Utilities",
                                        meta = "${utilityTools.size} Tools"
                                    )
                                    StudioUtilitiesGrid(
                                        tools = utilityTools,
                                        isToolLocked = isToolLocked,
                                        reducedMotion = reducedMotion,
                                        onSelectTool = openTool
                                    )
                                }
                                if (templateTools.isNotEmpty()) {
                                    StudioSectionHeaderRow(
                                        title = "Templates",
                                        meta = "${templateTools.size} Packs"
                                    )
                                    StudioUtilitiesGrid(
                                        tools = templateTools,
                                        isToolLocked = isToolLocked,
                                        reducedMotion = reducedMotion,
                                        onSelectTool = openTool
                                    )
                                }
                            }

                            STUDIO_TAB_WORKSPACE -> {
                                StudioWorkspaceTabContent(
                                    tools = workspaceTools,
                                    notes = scriptNotes,
                                    projects = localProjects,
                                    isToolLocked = isToolLocked,
                                    reducedMotion = reducedMotion,
                                    onSelectTool = openTool,
                                    onOpenNotes = onOpenScriptNotes,
                                    onOpenProject = { project ->
                                        viewModel.openProjectInStudio(project)
                                        onLaunchCreateWithModule(null)
                                    }
                                )
                            }

                            STUDIO_TAB_UTILITIES -> {
                                StudioSectionHeaderRow(
                                    title = "Utilities",
                                    meta = "${utilityTools.size} Tools"
                                )
                                StudioUtilitiesGrid(
                                    tools = utilityTools,
                                    isToolLocked = isToolLocked,
                                    reducedMotion = reducedMotion,
                                    onSelectTool = openTool
                                )
                            }

                            STUDIO_TAB_TEMPLATES -> {
                                StudioSectionHeaderRow(
                                    title = "Templates",
                                    meta = "${templateTools.size} Packs"
                                )
                                StudioUtilitiesGrid(
                                    tools = templateTools,
                                    isToolLocked = isToolLocked,
                                    reducedMotion = reducedMotion,
                                    onSelectTool = openTool
                                )
                            }

                            else -> {
                                StudioWorkspaceTabContent(
                                    tools = workspaceTools,
                                    notes = scriptNotes,
                                    projects = localProjects,
                                    isToolLocked = isToolLocked,
                                    reducedMotion = reducedMotion,
                                    onSelectTool = openTool,
                                    onOpenNotes = onOpenScriptNotes,
                                    onOpenProject = { project ->
                                        viewModel.openProjectInStudio(project)
                                        onLaunchCreateWithModule(null)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionHeaderRow(
    title: String,
    meta: String? = null
) {
    val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
    val pillMod = if (festivalActive) {
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
            .padding(horizontal = 11.dp, vertical = 4.dp)
    } else Modifier

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = pillMod) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                ),
                color = SkripzoNeuTokens.InkPrimary
            )
        }
        if (!meta.isNullOrBlank()) {
            Box(modifier = pillMod) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SkripzoNeuTokens.InkMuted
                )
            }
        }
    }
}

@Composable
private fun StudioAiGroupCard(
    tools: List<StudioToolSpec>,
    isToolLocked: (String) -> Boolean = { false },
    onSelectTool: (StudioToolSpec) -> Unit
) {
    SkripzoNeuCard(
        cornerRadius = 24.dp,
        darkBlurPx = 30f,
        darkOffsetYPx = 10f,
        darkAlpha = 0.42f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            tools.forEachIndexed { idx, tool ->
                StudioListRow(
                    title = tool.title,
                    subtitle = tool.shortSubtitle,
                    iconKind = tool.iconKind,
                    trailingBadge = if (isToolLocked(tool.id)) "Paused" else null,
                    showDividerBelow = idx < tools.lastIndex,
                    onClick = { onSelectTool(tool) },
                    testTagName = "studio_module_card_${tool.id}"
                )
            }
        }
    }
}

@Composable
private fun StudioUtilitiesGrid(
    tools: List<StudioToolSpec>,
    isToolLocked: (String) -> Boolean = { false },
    reducedMotion: Boolean,
    onSelectTool: (StudioToolSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tools.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tool ->
                    StudioUtilityTile(
                        tool = tool,
                        isLocked = isToolLocked(tool.id),
                        reducedMotion = reducedMotion,
                        onClick = { onSelectTool(tool) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private data class StudioRecentDraft(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val kindLabel: String,
    val note: ScriptNoteEntity? = null,
    val project: ProjectEntity? = null
)

@Composable
private fun StudioWorkspaceTabContent(
    tools: List<StudioToolSpec>,
    notes: List<ScriptNoteEntity>,
    projects: List<ProjectEntity>,
    isToolLocked: (String) -> Boolean = { false },
    reducedMotion: Boolean,
    onSelectTool: (StudioToolSpec) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit
) {
    val recentDrafts = remember(notes, projects) {
        val noteItems = notes.filter { !it.archived }.map { n ->
            StudioRecentDraft(
                id = "note_${n.id}",
                title = n.title.ifBlank { "Untitled Note" },
                updatedAtMillis = n.updatedAtMillis,
                kindLabel = "Note",
                note = n
            )
        }
        val projItems = projects.map { p ->
            StudioRecentDraft(
                id = "proj_${p.id}",
                title = p.projectTitle.ifBlank { "Untitled Script" },
                updatedAtMillis = p.updatedAtMillis,
                kindLabel = "Script",
                project = p
            )
        }
        (noteItems + projItems)
            .sortedByDescending { it.updatedAtMillis }
            .take(5)
    }

    StudioSectionHeaderRow(
        title = "Workspace",
        meta = "${tools.size} Tools"
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tools.forEach { tool ->
            StudioWorkspaceListCard(
                tool = tool,
                isLocked = isToolLocked(tool.id),
                reducedMotion = reducedMotion,
                onClick = { onSelectTool(tool) }
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    StudioSectionHeaderRow(title = "Recent Drafts")

    if (recentDrafts.isEmpty()) {
        SkripzoNeuCard(
            cornerRadius = 22.dp,
            darkBlurPx = 24f,
            darkOffsetYPx = 8f,
            darkAlpha = 0.36f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "No recent drafts yet",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SkripzoNeuTokens.InkPrimary
                )
                Text(
                    text = "Start a script note or project to see it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkripzoNeuTokens.InkSecondary
                )
            }
        }
    } else {
        SkripzoNeuCard(
            cornerRadius = 24.dp,
            darkBlurPx = 28f,
            darkOffsetYPx = 9f,
            darkAlpha = 0.40f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                recentDrafts.forEachIndexed { idx, draft ->
                    StudioListRow(
                        title = draft.title,
                        subtitle = "Updated ${formatRelativeUpdated(draft.updatedAtMillis)} • ${draft.kindLabel}",
                        iconKind = StudioToolIconKind.SCRIPT_NOTES,
                        showDividerBelow = idx < recentDrafts.lastIndex,
                        onClick = {
                            val proj = draft.project
                            if (proj != null) onOpenProject(proj) else onOpenNotes()
                        },
                        testTagName = "studio_recent_draft_${draft.id}"
                    )
                }
            }
        }
    }
}
