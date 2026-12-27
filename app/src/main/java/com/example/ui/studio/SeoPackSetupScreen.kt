package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiEngineConfig
import com.example.data.model.PlatformPreset
import com.example.data.model.StudioControlsConfig
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.viewmodel.StudioUiState

/**
 * Step 2 — "SEO Pack Setup" screen matching the 9:16 Soft Neumorphism reference images
 * (All Platforms, IG Reels / Instagram, and X (Twitter) states) with a single locked skeleton.
 */
@Composable
fun SeoPackSetupScreen(
    studio: StudioUiState,
    engines: List<AiEngineConfig>,
    selectedEngine: AiEngineConfig,
    studioControls: StudioControlsConfig,
    isAdFree: Boolean,
    onBack: () -> Unit,
    onEditScript: () -> Unit,
    onSelectPlatform: (PlatformPreset) -> Unit,
    onOpenInputLang: () -> Unit,
    onOpenOutputLang: () -> Unit,
    onToggleLanguageLocked: () -> Unit,
    onSelectEngine: (String) -> Unit,
    onOpenPlans: () -> Unit,
    onToggleTitle: () -> Unit,
    onToggleDescription: () -> Unit,
    onToggleHashtags: () -> Unit,
    onToggleKeywords: () -> Unit,
    onTogglePinnedComment: () -> Unit,
    onTogglePoll: () -> Unit,
    onTitleCountChange: (Int) -> Unit,
    onKeywordCountChange: (Int) -> Unit,
    onHashtagCountChange: (Int) -> Unit,
    onGenerate: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()

    var showHelpDialog by remember { mutableStateOf(false) }
    var lockedPromptEngine by remember { mutableStateOf<AiEngineConfig?>(null) }

    // Order visible AI engines cleanly (never expose hidden core engine VoxIQ)
    val orderedEngines = remember(engines) {
        val rankOrder = mapOf("msr_seo" to 0, "msr_hook" to 1, "msr_shorts" to 2, "msr_verify" to 3)
        engines
            .filterNot { it.id.equals("voxiq", ignoreCase = true) || it.displayName.contains("voxiq", ignoreCase = true) }
            .sortedBy { rankOrder[it.id] ?: 99 }
    }
    val hasPaidSub = isAdFree

    val platformSkipsDesc = studio.selectedPlatform.skipsDescription
    val selectedOutputCount = remember(
        studio.toggleTitle,
        studio.toggleDescription,
        studio.toggleHashtags,
        studio.toggleKeywords,
        studio.togglePinnedComment,
        studio.togglePoll,
        platformSkipsDesc,
        studioControls
    ) {
        listOf(
            studio.toggleTitle && studioControls.allowTitleOutput,
            !platformSkipsDesc && studio.toggleDescription && studioControls.allowDescriptionOutput,
            studio.toggleHashtags && studioControls.allowHashtagsOutput,
            studio.toggleKeywords && studioControls.allowKeywordsOutput,
            studio.togglePinnedComment,
            studio.togglePoll && studioControls.allowPollOutput
        ).count { it }
    }

    val scriptPreview = remember(studio.scriptText) {
        val singleLine = studio.scriptText.trim().replace(Regex("\\s+"), " ")
        if (singleLine.isBlank()) "No script yet — tap pencil to add" else singleLine
    }

    val outputSummaryLabel = if (platformSkipsDesc) {
        "$selectedOutputCount Selected • Description Skipped"
    } else {
        "$selectedOutputCount Selected"
    }

    val engineScrollState = rememberScrollState()
    val platformScrollState = rememberScrollState()
    val outputsScrollState = rememberScrollState()

    val carouselDotsCount = orderedEngines.size.coerceAtLeast(1)
    val activeDotIndex = if (engineScrollState.maxValue <= 0) {
        0
    } else {
        ((engineScrollState.value.toFloat() / engineScrollState.maxValue.toFloat()) * (carouselDotsCount - 1))
            .toInt()
            .coerceIn(0, carouselDotsCount - 1)
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.14f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // 1. Minimal Locked Header: circular raised Back | bold "SEO Pack Setup" | circular raised Help (?)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularNeuIconButton(
                    contentDescription = "Back to Content SEO Hub",
                    testTag = "seo_setup_back_header_btn",
                    onClick = onBack
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "SEO Pack Setup",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("seo_setup_title")
                )

                Spacer(Modifier.width(8.dp))

                CircularNeuIconButton(
                    contentDescription = "SEO Pack Setup Help",
                    testTag = "seo_setup_help_btn",
                    onClick = { showHelpDialog = true }
                ) {
                    SeoQuestionCircleIcon(
                        color = SkripzoNeuTokens.InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2. Scroll-safe Body with Locked Skeleton (fits cleanly on 9:16 mobile screens!)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Slim Script Summary Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, Color(0xFFD0E3DC), RoundedCornerShape(13.dp))
                        .clickable(role = Role.Button, onClick = onEditScript)
                        .padding(start = 12.dp, end = 6.dp)
                        .testTag("seo_setup_script_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(1.6.dp, SkripzoNeuTokens.EmeraldActive, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = "Script (${studio.scriptText.length}c) • $scriptPreview",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onEditScript)
                            .semantics { contentDescription = "Edit Script" }
                            .testTag("seo_setup_edit_script_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        SeoEditPencilIcon(
                            color = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // 3. Card 1 — "Target Platform"
                SkripzoNeuCard(
                    cornerRadius = 20.dp,
                    darkBlurPx = 24f,
                    darkOffsetYPx = 7f,
                    darkAlpha = 0.36f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Target Platform",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )

                        // Single horizontal side-scrolling row (ALL 7 platforms, uniform height — zero jumps!)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(platformScrollState)
                                    .padding(end = 26.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformPreset.entries.forEach { preset ->
                                    val selected = studio.selectedPlatform == preset
                                    PlatformTargetChip(
                                        preset = preset,
                                        selected = selected,
                                        onClick = { onSelectPlatform(preset) }
                                    )
                                }
                            }
                            if (platformScrollState.canScrollForward) {
                                ScrollRightHintBadge(
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                )
                            }
                        }

                        // Side-by-side Input & Output Language Dropdown Pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LanguageDropdownPill(
                                label = "Input: ${studio.inputLanguage}",
                                testTag = "seo_setup_input_lang_btn",
                                onClick = onOpenInputLang,
                                modifier = Modifier.weight(1f)
                            )
                            LanguageDropdownPill(
                                label = "Output: ${studio.outputLanguage}",
                                testTag = "seo_setup_output_lang_btn",
                                onClick = onOpenOutputLang,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Slim 1-line Language Lock Pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFECF6F2))
                                .border(1.dp, Color(0xFFD0E2DB), RoundedCornerShape(10.dp))
                                .clickable(role = Role.Switch, onClick = onToggleLanguageLocked)
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("seo_setup_language_lock_pill"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (studio.languageLocked) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (studio.languageLocked) {
                                        "Language Lock: ON (${studio.outputLanguage})"
                                    } else {
                                        "Language Lock: OFF (Flexible)"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.8.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = SkripzoNeuTokens.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (studio.languageLocked) SkripzoNeuTokens.EmeraldActive else Color(0xFFD4E1DC)
                            ) {
                                Text(
                                    text = if (studio.languageLocked) "LOCKED" else "OFF",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp
                                    ),
                                    color = if (studio.languageLocked) Color.White else SkripzoNeuTokens.InkSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Card 2 — "AI Engine Model" (2.3 cards visible horizontal carousel)
                SkripzoNeuCard(
                    cornerRadius = 20.dp,
                    darkBlurPx = 24f,
                    darkOffsetYPx = 7f,
                    darkAlpha = 0.36f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AI Engine Model",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = if (hasPaidSub) "Swipe ↔ All Unlocked" else "Swipe ↔ Pro / Free",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = SkripzoNeuTokens.EmeraldActive,
                                    maxLines = 1
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    repeat(4) { dotIdx ->
                                        val isActive = dotIdx == activeDotIndex.coerceAtMost(3)
                                        Box(
                                            modifier = Modifier
                                                .size(5.5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isActive) SkripzoNeuTokens.EmeraldActive
                                                    else Color(0xFFC6D9D1)
                                                )
                                        )
                                    }
                                }
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val cardWidth = ((maxWidth - 28.dp - 18.dp) / 2.32f).coerceIn(124.dp, 168.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(engineScrollState)
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                orderedEngines.forEach { engine ->
                                    val isSelected = selectedEngine.id == engine.id
                                    val isLocked = engine.isLockedForUser(hasPaidSub)
                                    val shortDesc = when (engine.id) {
                                        "msr_seo" -> "Tags, Titles & Keys"
                                        "msr_hook" -> "Catch attention"
                                        "msr_shorts" -> "Fast edits & cuts"
                                        "msr_verify" -> "Policy & risk check"
                                        else -> engine.description.take(22)
                                    }
                                    EngineCarouselCard(
                                        title = engine.displayName,
                                        tierLabel = "${engine.badge} • ${if (engine.requiresSubscription) "PRO" else "FREE"}",
                                        subtitle = if (!engine.enabled) "Disabled" else shortDesc,
                                        tooltipText = com.example.ui.components.SkripzoToolTooltips.tipForModuleId(engine.id),
                                        selected = isSelected,
                                        locked = isLocked,
                                        enabled = engine.enabled,
                                        width = cardWidth,
                                        testTag = "engine_card_${engine.id}",
                                        onClick = {
                                            if (!engine.enabled) {
                                                onToast(engine.effectiveDisabledReason)
                                            } else if (isLocked) {
                                                lockedPromptEngine = engine
                                            } else {
                                                onSelectEngine(engine.id)
                                            }
                                        }
                                    )
                                }

                            }
                        }
                    }
                }

                // 5. Card 3 — "SEO Outputs & Quantities"
                SkripzoNeuCard(
                    cornerRadius = 20.dp,
                    darkBlurPx = 24f,
                    darkOffsetYPx = 7f,
                    darkAlpha = 0.36f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SEO Outputs & Quantities",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.8.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = outputSummaryLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.2.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (platformSkipsDesc) SkripzoNeuTokens.InkSecondary else SkripzoNeuTokens.EmeraldActive,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 168.dp)
                                    .testTag("seo_outputs_summary_label")
                            )
                        }

                        // Horizontal side-scrolling row of 6 Output Toggle Chips
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(outputsScrollState)
                                    .padding(end = 26.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutputToggleChip(
                                    label = "Titles",
                                    selected = studio.toggleTitle && studioControls.allowTitleOutput,
                                    enabled = studioControls.allowTitleOutput,
                                    testTag = "output_chip_titles",
                                    onClick = onToggleTitle
                                )
                                OutputToggleChip(
                                    label = if (platformSkipsDesc) "Description" else "Description",
                                    subLabel = if (platformSkipsDesc) "Skipped for ${studio.selectedPlatform.shortSkipLabel}" else null,
                                    selected = !platformSkipsDesc && studio.toggleDescription && studioControls.allowDescriptionOutput,
                                    enabled = !platformSkipsDesc && studioControls.allowDescriptionOutput,
                                    testTag = "output_chip_description",
                                    onClick = {
                                        if (platformSkipsDesc) {
                                            onToast("Description is auto-skipped for ${studio.selectedPlatform.label}.")
                                        } else {
                                            onToggleDescription()
                                        }
                                    }
                                )
                                OutputToggleChip(
                                    label = "# Tags",
                                    selected = studio.toggleHashtags && studioControls.allowHashtagsOutput,
                                    enabled = studioControls.allowHashtagsOutput,
                                    testTag = "output_chip_hashtags",
                                    onClick = onToggleHashtags
                                )
                                OutputToggleChip(
                                    label = "Keywords",
                                    selected = studio.toggleKeywords && studioControls.allowKeywordsOutput,
                                    enabled = studioControls.allowKeywordsOutput,
                                    testTag = "output_chip_keywords",
                                    onClick = onToggleKeywords
                                )
                                OutputToggleChip(
                                    label = "Pinned\nComment",
                                    selected = studio.togglePinnedComment,
                                    enabled = true,
                                    testTag = "output_chip_pinned_comment",
                                    onClick = onTogglePinnedComment
                                )
                                OutputToggleChip(
                                    label = "Community\nPoll",
                                    selected = studio.togglePoll && studioControls.allowPollOutput,
                                    enabled = studioControls.allowPollOutput,
                                    testTag = "output_chip_poll",
                                    onClick = onTogglePoll
                                )
                            }
                            if (outputsScrollState.canScrollForward) {
                                ScrollRightHintBadge(
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                )
                            }
                        }

                        // 3 crisp horizontal minus/plus stepper rows
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuantityStepperRow(
                                label = "Titles",
                                value = studio.titleCount.coerceIn(1, 6),
                                min = 1,
                                max = 6,
                                rangeText = "1-6",
                                rightHint = "Default: 3",
                                testTagPrefix = "stepper_titles",
                                onValueChange = onTitleCountChange
                            )
                            QuantityStepperRow(
                                label = "Keywords",
                                value = studio.keywordCount.coerceIn(1, 50),
                                min = 1,
                                max = 50,
                                rangeText = "1-50",
                                rightHint = "Target: 25",
                                testTagPrefix = "stepper_keywords",
                                onValueChange = onKeywordCountChange
                            )
                            QuantityStepperRow(
                                label = "Hashtags (#)",
                                value = studio.hashtagCount.coerceIn(3, 15),
                                min = 3,
                                max = 15,
                                rangeText = "3-15",
                                rightHint = "Cap: 5",
                                testTagPrefix = "stepper_hashtags",
                                onValueChange = onHashtagCountChange
                            )
                        }
                    }
                }
            }

            // 6. Pinned Footer Divider + Bottom Action Row: Compact raised "← Back" | wide emerald "Generate SEO Pack →"
            com.example.ui.components.SkripzoModalFooterDivider(
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .widthIn(min = 96.dp)
                        .heightIn(min = 50.dp)
                        .skripzoNeuShadow(cornerRadius = 14.dp, darkBlurPx = 16f, darkOffsetYPx = 5f, darkAlpha = 0.34f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, Color(0xFFDCEAE4), RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(horizontal = 14.dp)
                        .testTag("seo_setup_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Back",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                    }
                }

                SkripzoNeuButton(
                    onClick = {
                        when {
                            studio.scriptText.trim().length < 10 ->
                                onToast("Enter at least 10 characters in your script before generating.")
                            selectedOutputCount == 0 ->
                                onToast("Select at least one SEO output chip above.")
                            else -> onGenerate()
                        }
                    },
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("seo_setup_generate_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = "Generate SEO Pack",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(114.dp))
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = com.example.ui.components.SkripzoNeuTokens.CardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    "SEO Pack Setup Tips",
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• All Platforms generates a versatile pack across YouTube, Shorts, IG Reels, Facebook, X, and Snapchat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                    Text(
                        "• IG Reels, X (Twitter), and Snapchat automatically skip long Descriptions and focus on hooks, tags, and keywords.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                    Text(
                        "• Language Lock keeps every title, keyword, and hashtag anchored strictly to your chosen Output Language.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                    Text(
                        "• Saved channel links, niche keywords, and common #hashtags blend automatically into every generated pack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHelpDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.EmeraldActive),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Got it", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    lockedPromptEngine?.let { locked ->
        AlertDialog(
            onDismissRequest = { lockedPromptEngine = null },
            containerColor = com.example.ui.components.SkripzoNeuTokens.CardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    "${locked.displayName} is PRO",
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
            },
            text = {
                Text(
                    "Unlock ${locked.displayName} and go 100% Ad-Free with any SKRIPZO plan. You can also keep using free engines anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SkripzoNeuTokens.InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        lockedPromptEngine = null
                        onOpenPlans()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.EmeraldActive),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("View Plans", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { lockedPromptEngine = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", color = SkripzoNeuTokens.InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlatformTargetChip(
    preset: PlatformPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("platform_chip_${preset.name.lowercase()}")
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (selected) SkripzoNeuTokens.EmeraldActive else Color(0xFFF6FBF9),
            border = BorderStroke(
                1.dp,
                if (selected) SkripzoNeuTokens.EmeraldActive else Color(0xFFCCE0D8)
            ),
            modifier = Modifier
                .heightIn(min = 42.dp)
                .clickable(role = Role.RadioButton, onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = preset.chipLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.2.sp,
                        lineHeight = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) Color.White else SkripzoNeuTokens.InkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                if (selected && preset == PlatformPreset.ALL_PLATFORMS) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        if (selected && preset != PlatformPreset.ALL_PLATFORMS) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .padding(1.dp)
                    .clip(CircleShape)
                    .background(SkripzoNeuTokens.EmeraldActive),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(9.dp)
                )
            }
        }
    }
}

@Composable
private fun LanguageDropdownPill(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFECF6F2))
            .border(1.dp, Color(0xFFCEE1DA), RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.weight(1f)
        ) {
            SeoGlobeIcon(
                color = SkripzoNeuTokens.EmeraldActive,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.2.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SmallDownTriangle(
            color = SkripzoNeuTokens.InkSecondary,
            modifier = Modifier.size(10.dp)
        )
    }
}

@Composable
private fun EngineCarouselCard(
    title: String,
    tierLabel: String,
    subtitle: String,
    tooltipText: String = "",
    selected: Boolean,
    locked: Boolean,
    enabled: Boolean,
    width: Dp,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        selected -> Color(0xFFECF8F2)
        !enabled -> Color(0xFFF3F6F5)
        else -> Color.White
    }
    val borderColor = when {
        selected -> SkripzoNeuTokens.EmeraldActive
        else -> Color(0xFFDCEAE4)
    }

    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 88.dp)
            .skripzoNeuShadow(
                cornerRadius = 14.dp,
                darkBlurPx = if (selected) 18f else 12f,
                darkOffsetYPx = 4f,
                darkAlpha = if (selected) 0.28f else 0.22f
            )
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !enabled -> SkripzoNeuTokens.InkMuted
                                    selected -> SkripzoNeuTokens.EmeraldActive
                                    else -> SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.85f)
                                }
                            )
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (enabled) SkripzoNeuTokens.InkPrimary else SkripzoNeuTokens.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(4.dp))

                when {
                    selected -> Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.EmeraldActive),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    locked -> Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "PRO locked",
                        tint = SkripzoNeuTokens.InkMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = tierLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.2.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = SkripzoNeuTokens.InkSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.2.sp),
                        color = SkripzoNeuTokens.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (tooltipText.isNotBlank()) {
                    com.example.ui.components.AiToolInfoTooltipButton(
                        title = title,
                        tip = tooltipText,
                        compactCircle = true,
                        circleSize = 26.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun OutputToggleChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    subLabel: String? = null
) {
    val bgColor = when {
        !enabled -> Color(0xFFF1F5F3)
        selected -> Color(0xFFEAF7F1)
        else -> Color(0xFFF9FCFB)
    }
    val borderColor = when {
        !enabled -> Color(0xFFD5E1DC)
        selected -> SkripzoNeuTokens.EmeraldActive
        else -> Color(0xFFCEE0D8)
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .testTag(testTag)
    ) {
        if (subLabel != null) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = SkripzoNeuTokens.InkMuted,
                    maxLines = 1
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        lineHeight = 10.5.sp
                    ),
                    color = SkripzoNeuTokens.InkMuted,
                    maxLines = 1
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (enabled) SkripzoNeuTokens.InkPrimary else SkripzoNeuTokens.InkMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun QuantityStepperRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    rangeText: String,
    rightHint: String,
    testTagPrefix: String,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(8.dp))

        // Crisp segmented stepper: [ − | value | + ]
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                .border(1.dp, Color(0xFFCADCD5), RoundedCornerShape(8.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .widthIn(min = 34.dp)
                    .heightIn(min = 36.dp)
                    .background(com.example.ui.components.SkripzoNeuTokens.Canvas)
                    .clickable(enabled = value > min, role = Role.Button) {
                        onValueChange((value - 1).coerceIn(min, max))
                    }
                    .semantics { contentDescription = "Decrease $label" }
                    .testTag("${testTagPrefix}_minus"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(10.dp)
                        .height(1.8.dp)
                        .background(
                            if (value > min) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                            RoundedCornerShape(1.dp)
                        )
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(Color(0xFFCADCD5))
            )
            Box(
                modifier = Modifier
                    .widthIn(min = 38.dp)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$value",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 1,
                    modifier = Modifier.testTag("${testTagPrefix}_value")
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(Color(0xFFCADCD5))
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .widthIn(min = 34.dp)
                    .heightIn(min = 36.dp)
                    .background(com.example.ui.components.SkripzoNeuTokens.Canvas)
                    .clickable(enabled = value < max, role = Role.Button) {
                        onValueChange((value + 1).coerceIn(min, max))
                    }
                    .semantics { contentDescription = "Increase $label" }
                    .testTag("${testTagPrefix}_plus"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (value < max) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = rangeText,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = SkripzoNeuTokens.InkSecondary,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 30.dp)
        )

        Spacer(Modifier.width(6.dp))

        Text(
            text = rightHint,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = SkripzoNeuTokens.InkSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 56.dp)
        )
    }
}

@Composable
private fun CircularNeuIconButton(
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .skripzoNeuShadow(cornerRadius = 20.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.42f)
            .clip(CircleShape)
            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

@Composable
private fun ScrollRightHintBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(26.dp)
            .skripzoNeuShadow(cornerRadius = 13.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.35f)
            .clip(CircleShape)
            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.dp, Color(0xFFDCEAE4), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = SkripzoNeuTokens.InkSecondary,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun SeoQuestionCircleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawCircle(
            color = color,
            radius = w * 0.42f,
            style = Stroke(width = stroke)
        )
        val qPath = Path().apply {
            moveTo(w * 0.37f, h * 0.37f)
            cubicTo(w * 0.37f, h * 0.25f, w * 0.63f, h * 0.25f, w * 0.63f, h * 0.39f)
            cubicTo(w * 0.63f, h * 0.48f, w * 0.50f, h * 0.49f, w * 0.50f, h * 0.58f)
        }
        drawPath(
            path = qPath,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = color,
            radius = stroke * 0.72f,
            center = Offset(w * 0.50f, h * 0.71f)
        )
    }
}

@Composable
private fun SmallDownTriangle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.14f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.30f)
            lineTo(w * 0.50f, h * 0.74f)
            close()
        }
        drawPath(path = p, color = color)
    }
}
