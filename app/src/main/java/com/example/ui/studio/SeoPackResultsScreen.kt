package com.example.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkripzoTtsManager
import com.example.data.model.CommunityPollDraft
import com.example.data.model.EditTarget
import com.example.data.model.PlatformPreset
import com.example.data.model.StudioGenerationResult
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow

/**
 * Exact Soft Neumorphism "SEO Pack Results" screen matching the Mint Breeze • Light design system.
 * Uses ONE locked header, action row, meta strip, standalone pill tabs, card header skeleton,
 * and dark-ink bottom "Refine with AI..." floating dock across ALL 6 output tabs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeoPackResultsScreen(
    result: StudioGenerationResult,
    platform: PlatformPreset,
    channelName: String,
    activeTab: EditTarget,
    onBack: () -> Unit,
    onSelectTab: (EditTarget) -> Unit,
    onOpenLanguageSwitch: () -> Unit,
    onOpenCopyPackSheet: () -> Unit,
    onOpenSaveProjectSheet: () -> Unit,
    onOpenRefineSheet: () -> Unit,
    onCopy: (label: String, text: String) -> Unit,
    onEditTitle: (index: Int, updated: String) -> Unit,
    onFavoriteTitle: (index: Int) -> Unit,
    onEditDescription: (updated: String) -> Unit,
    onAddHashtag: (tag: String) -> Unit,
    onRemoveHashtag: (tag: String) -> Unit,
    onAddKeyword: (keyword: String) -> Unit,
    onRemoveKeyword: (keyword: String) -> Unit,
    onUpdatePoll: (CommunityPollDraft) -> Unit,
    onRegeneratePoll: (preferYesNo: Boolean?) -> Unit,
    onEditPinnedComment: (updated: String) -> Unit,
    onRegenerateTitles: () -> Unit,
    onRegenerateDescription: () -> Unit,
    onRegenerateHashtags: () -> Unit,
    onRegenerateKeywords: () -> Unit,
    onRegeneratePinnedComment: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    val context = LocalContext.current
    val isMuted by SkripzoTtsManager.isMuted.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val activeTtsKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            SkripzoTtsManager.stop()
        }
    }

    val skipsDescription = platform.skipsDescription
    val availableTabs = remember(skipsDescription) {
        buildList {
            add(EditTarget.TITLE)
            if (!skipsDescription) add(EditTarget.DESCRIPTION)
            add(EditTarget.HASHTAGS)
            add(EditTarget.KEYWORDS)
            add(EditTarget.POLL)
            add(EditTarget.COMMENT)
        }
    }
    val currentTab = if (activeTab in availableTabs) activeTab else availableTabs.first()

    // Inline Edit Dialog State
    var editingTitleIdx by remember { mutableStateOf<Int?>(null) }
    var editingDescription by remember { mutableStateOf(false) }
    var editingComment by remember { mutableStateOf(false) }

    val seoScore = result.qualityAlignmentScore.takeIf { it > 0 }?.coerceIn(72, 99) ?: 96
    val speakSection: (key: String, text: String) -> Unit = { key, text ->
        SkripzoTtsManager.toggleSpeak(
            context = context,
            utteranceKey = key,
            text = text,
            languageLabel = result.outputLanguage,
            isPublicSeoField = true,
            selfVerified = result.scanIqResult?.selfVerified ?: false,
            onBlockedByScanIq = { verdict -> onToast(verdict.message) },
            onStatusMessage = onToast
        )
    }

    val fontScale = LocalDensity.current.fontScale
    val bottomDockClearance = (204f + ((fontScale - 1f).coerceAtLeast(0f) * 32f)).dp

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.16f) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWatchWidth = maxWidth < 260.dp
            val outerPad = if (isWatchWidth) 8.dp else 14.dp
            val cardInnerPad = if (isWatchWidth) 12.dp else 14.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = outerPad)
                    .padding(top = 8.dp, bottom = bottomDockClearance)
            ) {
                // 1. LOCKED TOP HEADER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    NeuCircleCanvasButton(
                        contentDescription = "Back to setup",
                        onClick = onBack,
                        testTag = "results_back_button"
                    ) {
                        ResBackArrowIcon(
                            color = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = "SEO Pack Results",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SkripzoNeuTokens.InkPrimary,
                        letterSpacing = (-0.3).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(Modifier.width(8.dp))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft)
                            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SeoSparkleIcon(
                            color = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$seoScore% SEO",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SkripzoNeuTokens.EmeraldActive,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 2. EQUAL-WIDTH ACTION ROW: Copy Pack | Save Project
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .skripzoNeuShadow(
                                cornerRadius = 16.dp,
                                darkBlurPx = 18f,
                                darkOffsetXPx = 2f,
                                darkOffsetYPx = 6f,
                                darkAlpha = 0.42f,
                                lightBlurPx = 12f,
                                lightOffsetPx = 4f,
                                lightAlpha = 0.96f
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(SkripzoNeuTokens.CardSurface)
                            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button, onClick = onOpenCopyPackSheet)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("results_copy_pack_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SeoCopyIcon(
                                color = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Copy Pack",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .skripzoNeuShadow(
                                cornerRadius = 16.dp,
                                darkBlurPx = 22f,
                                darkOffsetXPx = 0f,
                                darkOffsetYPx = 8f,
                                darkAlpha = 0.28f,
                                lightBlurPx = 0f,
                                lightOffsetPx = 0f,
                                lightAlpha = 0f
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981))
                                )
                            )
                            .clickable(role = Role.Button, onClick = onOpenSaveProjectSheet)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("results_save_project_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ResSaveFloppyIcon(
                                color = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Save Project",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 3. META STRIP: Horizontal scrolling standalone raised pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaInfoPill(
                        label = result.outputLanguage.ifBlank { "English" },
                        onClick = onOpenLanguageSwitch,
                        testTag = "results_meta_lang"
                    ) {
                        SeoGlobeIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(15.dp))
                    }
                    MetaInfoPill(
                        label = if (isMuted) "Muted" else "Sound",
                        onClick = { SkripzoTtsManager.toggleMute(onToast) },
                        testTag = "results_meta_sound"
                    ) {
                        if (isMuted) {
                            ResMuteSpeakerIcon(color = SkripzoNeuTokens.InkSecondary, modifier = Modifier.size(15.dp))
                        } else {
                            SeoSpeakerIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(15.dp))
                        }
                    }
                    MetaInfoPill(
                        label = result.aiEngineName.ifBlank { "RankIQ" },
                        testTag = "results_meta_engine"
                    ) {
                        ResBoltIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(15.dp))
                    }
                    MetaInfoPill(
                        label = channelName.ifBlank { "Default" },
                        testTag = "results_meta_channel"
                    ) {
                        ResTagIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(15.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 4. STANDALONE OUTPUT SECTION TAB PILLS (NOT inside a shared bar!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableTabs.forEach { tab ->
                        val selected = tab == currentTab
                        val tabLabel = when (tab) {
                            EditTarget.TITLE -> "Title (${result.titles.size})"
                            EditTarget.DESCRIPTION -> "Description"
                            EditTarget.HASHTAGS -> "Hashtags (${result.hashtags.size})"
                            EditTarget.KEYWORDS -> "Keywords (${result.keywords.size})"
                            EditTarget.POLL -> "Poll"
                            EditTarget.COMMENT -> "Comment"
                            EditTarget.SCRIPT -> "Script"
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .skripzoNeuShadow(
                                    cornerRadius = 14.dp,
                                    darkBlurPx = if (selected) 16f else 12f,
                                    darkOffsetXPx = 2f,
                                    darkOffsetYPx = 4f,
                                    darkAlpha = if (selected) 0.25f else 0.30f,
                                    lightBlurPx = if (selected) 0f else 10f,
                                    lightOffsetPx = if (selected) 0f else 3f,
                                    lightAlpha = if (selected) 0f else 0.88f
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) SkripzoNeuTokens.EmeraldActive
                                    else SkripzoNeuTokens.CardSurface
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.ChipBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(role = Role.Tab, onClick = { onSelectTab(tab) })
                                .padding(horizontal = 13.dp, vertical = 10.dp)
                                .testTag("result_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selected) {
                                    ResCheckIcon(color = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = tabLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) Color.White else SkripzoNeuTokens.InkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }

                Spacer(Modifier.height(14.dp))

                // 5. MAIN RESULT CARD (Exact locked card header across ALL 6 tabs)
                SkripzoNeuCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    darkBlurPx = 32f,
                    darkOffsetYPx = 10f,
                    darkAlpha = 0.44f
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(cardInnerPad)
                    ) {
                        when (currentTab) {
                            EditTarget.TITLE -> {
                                LockedCardHeader(
                                    title = "SEO Titles",
                                    subtitle = "Recommended titles",
                                    isPlayingSound = isSpeaking && activeTtsKey == "all_titles",
                                    onSound = {
                                        speakSection("all_titles", result.titles.joinToString(". "))
                                    },
                                    onCopyAll = {
                                        onCopy("All Titles", result.titles.joinToString("\n"))
                                    },
                                    onRegenerate = onRegenerateTitles,
                                    iconContent = {
                                        ResTitleBadgeIcon(
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                )
                                Spacer(Modifier.height(14.dp))
                                TitlesTabContent(
                                    result = result,
                                    activeTtsKey = activeTtsKey,
                                    isSpeaking = isSpeaking,
                                    onSpeakTitle = { idx, t -> speakSection("title_$idx", t) },
                                    onFavoriteTitle = onFavoriteTitle,
                                    onEditTitle = { idx -> editingTitleIdx = idx },
                                    onCopyTitle = { t -> onCopy("Title", t) }
                                )
                            }

                            EditTarget.DESCRIPTION -> {
                                LockedCardHeader(
                                    title = "Description",
                                    subtitle = "Channel-ready SEO box",
                                    isPlayingSound = isSpeaking && activeTtsKey == "description_all",
                                    onSound = { speakSection("description_all", result.description) },
                                    onCopyAll = { onCopy("Description", result.description) },
                                    onRegenerate = onRegenerateDescription,
                                    iconContent = {
                                        ResDocIcon(
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                )
                                Spacer(Modifier.height(14.dp))
                                DescriptionTabContent(
                                    description = result.description,
                                    onEdit = { editingDescription = true }
                                )
                            }

                            EditTarget.HASHTAGS -> {
                                LockedCardHeader(
                                    title = "Hashtags",
                                    subtitle = "Tap × to remove or add",
                                    isPlayingSound = isSpeaking && activeTtsKey == "hashtags_all",
                                    onSound = { speakSection("hashtags_all", result.hashtags.joinToString(", ")) },
                                    onCopyAll = { onCopy("Hashtags", result.hashtags.joinToString(" ")) },
                                    onRegenerate = onRegenerateHashtags,
                                    iconContent = {
                                        ResHashIcon(
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )
                                Spacer(Modifier.height(14.dp))
                                HashtagsTabContent(
                                    hashtags = result.hashtags,
                                    onAddHashtag = onAddHashtag,
                                    onRemoveHashtag = onRemoveHashtag
                                )
                            }

                            EditTarget.KEYWORDS -> {
                                LockedCardHeader(
                                    title = "Keywords",
                                    subtitle = "Primary & long-tail tags",
                                    isPlayingSound = isSpeaking && activeTtsKey == "keywords_all",
                                    onSound = { speakSection("keywords_all", result.keywords.joinToString(", ")) },
                                    onCopyAll = { onCopy("Keywords", result.keywords.joinToString(", ")) },
                                    onRegenerate = onRegenerateKeywords,
                                    iconContent = {
                                        ResTagIcon(
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )
                                Spacer(Modifier.height(14.dp))
                                KeywordsTabContent(
                                    keywords = result.keywords,
                                    onAddKeyword = onAddKeyword,
                                    onRemoveKeyword = onRemoveKeyword
                                )
                            }

                            EditTarget.POLL -> {
                                val poll = result.communityPoll ?: CommunityPollDraft(
                                    question = "Which part of this topic should we cover next?",
                                    pollType = "yes_no",
                                    options = listOf("Yes, definitely!", "No, try another topic")
                                )
                                LockedCardHeader(
                                    title = "Community Poll",
                                    subtitle = "Boost audience replies",
                                    isPlayingSound = isSpeaking && activeTtsKey == "poll_all",
                                    onSound = { speakSection("poll_all", poll.toFormattedCopyText()) },
                                    onCopyAll = { onCopy("Community Poll", poll.toFormattedCopyText()) },
                                    onRegenerate = { onRegeneratePoll(null) },
                                    iconContent = {
                                        ResPollBarsIcon(
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )
                                Spacer(Modifier.height(14.dp))
                                CommunityPollTabContent(
                                    poll = poll,
                                    onSwitchType = { preferYesNo -> onRegeneratePoll(preferYesNo) },
                                    onSelectPollOption = { chosen ->
                                        onCopy("Poll Option", chosen)
                                    },
                                    onUpdatePoll = onUpdatePoll
                                )
                            }

                            EditTarget.COMMENT,
                            EditTarget.SCRIPT -> {
                                val commentText = result.pinnedComment.ifBlank {
                                    "Which tip helped you most today? Drop your thoughts below!"
                                }
                                LockedCardHeader(
                                    title = "Pinned Comment",
                                    subtitle = "Spark viewer conversation",
                                    isPlayingSound = isSpeaking && activeTtsKey == "comment_all",
                                    onSound = { speakSection("comment_all", commentText) },
                                    onCopyAll = { onCopy("Pinned Comment", commentText) },
                                    onRegenerate = onRegeneratePinnedComment,
                                    iconContent = {
                                        ResCommentBubbleIcon(
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )
                                Spacer(Modifier.height(14.dp))
                                PinnedCommentTabContent(
                                    comment = commentText,
                                    onEdit = { editingComment = true }
                                )
                            }
                        }
                    }
                }
            }

            // 6. BOTTOM FLOATING DARK-INK "Refine with AI..." PILL (above shared bottom bar)
            val dockScopeLabel = when (currentTab) {
                EditTarget.TITLE -> "Title"
                EditTarget.DESCRIPTION -> "Desc"
                EditTarget.HASHTAGS -> "Hashtags"
                EditTarget.KEYWORDS -> "Keywords"
                EditTarget.POLL -> "Poll"
                EditTarget.COMMENT -> "Comment"
                EditTarget.SCRIPT -> "Script"
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = 600.dp)
                    .padding(start = outerPad, end = outerPad, top = 8.dp, bottom = 94.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .skripzoNeuShadow(
                            cornerRadius = 18.dp,
                            darkBlurPx = 28f,
                            darkOffsetXPx = 0f,
                            darkOffsetYPx = 10f,
                            darkAlpha = 0.30f,
                            lightBlurPx = 0f,
                            lightOffsetPx = 0f,
                            lightAlpha = 0f
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(com.example.ui.components.SkripzoNeuTokens.InkPrimary, Color(0xFF153128))
                            )
                        )
                        .clickable(role = Role.Button, onClick = onOpenRefineSheet)
                        .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("results_refine_floating_dock"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SeoSparkleIcon(
                            color = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Refine with AI...",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.EmeraldActive)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dockScopeLabel,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.width(5.dp))
                        ResUpTriangleIcon(
                            color = Color.White,
                            modifier = Modifier.size(8.dp)
                        )
                    }
                }
            }
        }
    }

    // Inline Edit Dialogs
    editingTitleIdx?.let { idx ->
        val original = result.titles.getOrNull(idx).orEmpty()
        NeuEditTextDialog(
            title = "Edit Title",
            initialValue = original,
            maxChars = 100,
            singleLine = true,
            onSave = { updated ->
                onEditTitle(idx, updated)
                editingTitleIdx = null
            },
            onDismiss = { editingTitleIdx = null }
        )
    }
    if (editingDescription) {
        NeuEditTextDialog(
            title = "Edit Description",
            initialValue = result.description,
            maxChars = 5000,
            singleLine = false,
            onSave = { updated ->
                onEditDescription(updated)
                editingDescription = false
            },
            onDismiss = { editingDescription = false }
        )
    }
    if (editingComment) {
        NeuEditTextDialog(
            title = "Edit Pinned Comment",
            initialValue = result.pinnedComment,
            maxChars = 600,
            singleLine = false,
            onSave = { updated ->
                onEditPinnedComment(updated)
                editingComment = false
            },
            onDismiss = { editingComment = false }
        )
    }
}

@Composable
private fun MetaInfoPill(
    label: String,
    testTag: String,
    onClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .skripzoNeuShadow(
                cornerRadius = 999.dp,
                darkBlurPx = 12f,
                darkOffsetXPx = 2f,
                darkOffsetYPx = 4f,
                darkAlpha = 0.28f,
                lightBlurPx = 8f,
                lightOffsetPx = 3f,
                lightAlpha = 0.9f
            )
            .clip(RoundedCornerShape(999.dp))
            .background(SkripzoNeuTokens.CardSurface)
            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LockedCardHeader(
    title: String,
    subtitle: String,
    isPlayingSound: Boolean,
    onSound: () -> Unit,
    onCopyAll: () -> Unit,
    onRegenerate: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Keep header on ONE neat row on all standard phones (320–430dp); wrap only on ultra-narrow / Wear OS displays
        val isCompactWidth = maxWidth < 265.dp

        if (isCompactWidth) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft)
                            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        iconContent()
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SkripzoNeuTokens.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            color = SkripzoNeuTokens.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    HeaderRegenerateButton(onClick = onRegenerate)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderSoundPill(isPlayingSound = isPlayingSound, onClick = onSound)
                    Spacer(Modifier.width(6.dp))
                    HeaderCopyAllPill(onClick = onCopyAll)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    iconContent()
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 10.8.sp,
                        lineHeight = 13.sp,
                        color = SkripzoNeuTokens.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderSoundPill(isPlayingSound = isPlayingSound, onClick = onSound)
                    HeaderCopyAllPill(onClick = onCopyAll)
                    HeaderRegenerateButton(onClick = onRegenerate)
                }
            }
        }
    }
}

@Composable
private fun HeaderSoundPill(
    isPlayingSound: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (isPlayingSound) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.MintAccentSoft)
            .border(
                1.dp,
                if (isPlayingSound) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.MintRing,
                RoundedCornerShape(999.dp)
            )
            .semantics { contentDescription = "Read aloud" }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag("card_header_sound_button"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SeoSpeakerIcon(
            color = if (isPlayingSound) Color.White else SkripzoNeuTokens.EmeraldActive,
            modifier = Modifier.size(11.5.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = if (isPlayingSound) "Stop" else "Sound",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPlayingSound) Color.White else SkripzoNeuTokens.EmeraldActive,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun HeaderCopyAllPill(
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SkripzoNeuTokens.MintAccentSoft)
            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
            .semantics { contentDescription = "Copy all" }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag("card_header_copy_all_button"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SeoCopyIcon(
            color = SkripzoNeuTokens.EmeraldActive,
            modifier = Modifier.size(11.5.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = "Copy All",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = SkripzoNeuTokens.EmeraldActive,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun HeaderRegenerateButton(
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(SkripzoNeuTokens.MintAccentSoft)
            .border(1.dp, SkripzoNeuTokens.MintRing, CircleShape)
            .semantics { contentDescription = "Regenerate section" }
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("card_header_regenerate_button"),
        contentAlignment = Alignment.Center
    ) {
        ResRefreshIcon(
            color = SkripzoNeuTokens.EmeraldActive,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun TitlesTabContent(
    result: StudioGenerationResult,
    activeTtsKey: String?,
    isSpeaking: Boolean,
    onSpeakTitle: (Int, String) -> Unit,
    onFavoriteTitle: (Int) -> Unit,
    onEditTitle: (Int) -> Unit,
    onCopyTitle: (String) -> Unit
) {
    if (result.titles.isEmpty()) {
        EmptySectionPlaceholder("No titles generated yet. Tap Regenerate above to craft fresh options.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        result.titles.forEachIndexed { idx, title ->
            val isBest = idx == result.bestRecommendedTitleIndex
            val isFav = idx == result.favoriteTitleIndex
            val rawScore = result.titleScores.getOrNull(idx)?.score
            val scorePct = when {
                rawScore != null && rawScore > 1.0 -> rawScore.toInt().coerceIn(72, 99)
                rawScore != null && rawScore > 0.0 -> (rawScore * 100.0).toInt().coerceIn(72, 99)
                else -> (94 - idx * 5).coerceAtLeast(78)
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                // Match pill badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isBest) {
                        ResStarIcon(
                            color = SkripzoNeuTokens.EmeraldActive,
                            filled = true,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Best Match • $scorePct%",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.EmeraldActive
                        )
                    } else {
                        Text(
                            text = "$scorePct% Match",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.EmeraldActive
                        )
                    }
                }

                Spacer(Modifier.height(7.dp))

                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary,
                    lineHeight = 21.sp
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${title.length} chars",
                        fontSize = 12.sp,
                        color = SkripzoNeuTokens.InkSecondary
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val playingThis = isSpeaking && activeTtsKey == "title_$idx"
                        SmallRowIconButton(
                            contentDescription = "Listen to title",
                            onClick = { onSpeakTitle(idx, title) }
                        ) {
                            SeoSpeakerIcon(
                                color = if (playingThis) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        SmallRowIconButton(
                            contentDescription = if (isFav) "Remove favorite" else "Favorite title",
                            onClick = { onFavoriteTitle(idx) }
                        ) {
                            ResStarIcon(
                                color = if (isFav) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                                filled = isFav,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        SmallRowIconButton(
                            contentDescription = "Edit title",
                            onClick = { onEditTitle(idx) }
                        ) {
                            ResEditOutlineIcon(
                                color = SkripzoNeuTokens.InkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        SmallRowIconButton(
                            contentDescription = "Copy title",
                            onClick = { onCopyTitle(title) }
                        ) {
                            SeoCopyIcon(
                                color = SkripzoNeuTokens.InkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (idx < result.titles.lastIndex) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(SkripzoNeuTokens.Divider)
                    )
                }
            }
        }
    }
}

@Composable
private fun DescriptionTabContent(
    description: String,
    onEdit: () -> Unit
) {
    if (description.isBlank()) {
        EmptySectionPlaceholder("No description generated yet. Tap Regenerate above to create one.")
        return
    }
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF6FBF9))
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text(
                text = description,
                fontSize = 13.5.sp,
                color = SkripzoNeuTokens.InkPrimary,
                lineHeight = 20.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${description.length} chars",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.EmeraldActive
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.CardSurface)
                    .border(1.dp, SkripzoNeuTokens.ChipBorder, RoundedCornerShape(999.dp))
                    .clickable(role = Role.Button, onClick = onEdit)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("description_edit_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ResEditOutlineIcon(
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Edit",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HashtagsTabContent(
    hashtags: List<String>,
    onAddHashtag: (String) -> Unit,
    onRemoveHashtag: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    Column {
        if (hashtags.isEmpty()) {
            EmptySectionPlaceholder("No hashtags yet. Add one below or tap Regenerate.")
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hashtags.forEach { tag ->
                    RemovableMintChip(
                        label = if (tag.startsWith("#")) tag else "#$tag",
                        onRemove = { onRemoveHashtag(tag) }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        AddCustomChipInput(
            value = input,
            placeholder = "Add custom hashtag...",
            onValueChange = { input = it },
            onAdd = {
                if (input.isNotBlank()) {
                    onAddHashtag(input)
                    input = ""
                }
            },
            inputTestTag = "add_hashtag_input",
            buttonTestTag = "add_hashtag_button"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordsTabContent(
    keywords: List<String>,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val usedChars = remember(keywords) { keywords.joinToString(", ").length }
    val progress = (usedChars / 500f).coerceIn(0f, 1f)
    val primary = remember(keywords) { keywords.filter { it.trim().split(" ").size <= 2 }.ifEmpty { keywords.take(8) } }
    val longTail = remember(keywords, primary) { keywords.filterNot { it in primary } }

    Column {
        // Progress Bar: X / 500 chars
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "YouTube Tags Budget",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkripzoNeuTokens.InkSecondary
            )
            Text(
                text = "$usedChars / 500 chars",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (usedChars > 460) SkripzoNeuTokens.WarningInk else SkripzoNeuTokens.EmeraldActive
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(SkripzoNeuTokens.RecessedTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.EmeraldActive)
            )
        }

        Spacer(Modifier.height(14.dp))

        if (keywords.isEmpty()) {
            EmptySectionPlaceholder("No keywords yet. Add one below or tap Regenerate.")
        } else {
            if (primary.isNotEmpty()) {
                Text(
                    text = "Primary Keywords",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    primary.forEach { kw ->
                        RemovableMintChip(label = kw, onRemove = { onRemoveKeyword(kw) })
                    }
                }
            }

            if (longTail.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Long-Tail Keywords",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    longTail.forEach { kw ->
                        RemovableMintChip(label = kw, onRemove = { onRemoveKeyword(kw) })
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        AddCustomChipInput(
            value = input,
            placeholder = "Add custom keyword...",
            onValueChange = { input = it },
            onAdd = {
                if (input.isNotBlank()) {
                    onAddKeyword(input)
                    input = ""
                }
            },
            inputTestTag = "add_keyword_input",
            buttonTestTag = "add_keyword_button"
        )
    }
}

@Composable
private fun CommunityPollTabContent(
    poll: CommunityPollDraft,
    onSwitchType: (preferYesNo: Boolean) -> Unit,
    onSelectPollOption: (String) -> Unit,
    onUpdatePoll: (CommunityPollDraft) -> Unit
) {
    val isYesNo = poll.pollType == "yes_no"
    var selectedIdx by remember(poll.question, poll.pollType) { mutableStateOf(0) }

    Column {
        // Smart Poll Type Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(SkripzoNeuTokens.RecessedTrack)
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
                .padding(4.dp)
        ) {
            listOf(true to "Yes / No Poll", false to "Multiple Choice").forEach { (yesNoMode, label) ->
                val active = isYesNo == yesNoMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) SkripzoNeuTokens.CardSurface else Color.Transparent)
                        .clickable(role = Role.Tab, onClick = { if (!active) onSwitchType(yesNoMode) })
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag(if (yesNoMode) "poll_type_yes_no" else "poll_type_mc"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) SkripzoNeuTokens.InkPrimary else SkripzoNeuTokens.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = poll.question.ifBlank { "Which tip are you excited to try first?" },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = SkripzoNeuTokens.InkPrimary,
            lineHeight = 21.sp
        )

        Spacer(Modifier.height(12.dp))

        if (isYesNo) {
            val yesLabel = poll.options.getOrNull(0).orEmpty().ifBlank { "Yes, love it!" }
            val noLabel = poll.options.getOrNull(1).orEmpty().ifBlank { "No, not for me" }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PollInteractiveButton(
                    label = yesLabel,
                    prefixGlyph = "✓",
                    isSelected = selectedIdx == 0,
                    onClick = {
                        selectedIdx = 0
                        onSelectPollOption(yesLabel)
                    },
                    modifier = Modifier.weight(1f)
                )
                PollInteractiveButton(
                    label = noLabel,
                    prefixGlyph = "×",
                    isSelected = selectedIdx == 1,
                    onClick = {
                        selectedIdx = 1
                        onSelectPollOption(noLabel)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            val mcOptions = poll.options.ifEmpty {
                listOf("Option 1", "Option 2", "Option 3", "Option 4")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                mcOptions.forEachIndexed { idx, opt ->
                    PollInteractiveButton(
                        label = opt,
                        prefixGlyph = "${idx + 1}.",
                        isSelected = selectedIdx == idx,
                        onClick = {
                            selectedIdx = idx
                            onSelectPollOption(opt)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "Ready to post • Copy Title + Options",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = SkripzoNeuTokens.InkSecondary
        )
    }
}

@Composable
private fun PollInteractiveButton(
    label: String,
    prefixGlyph: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) SkripzoNeuTokens.MintAccentSoft else Color(0xFFF6FBF9))
            .border(
                width = 1.dp,
                color = if (isSelected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = prefixGlyph,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isSelected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinnedCommentTabContent(
    comment: String,
    onEdit: () -> Unit
) {
    Column {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Spark conversation", "Friendly").forEach { chip ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = chip,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF6FBF9))
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text(
                text = comment,
                fontSize = 14.sp,
                color = SkripzoNeuTokens.InkPrimary,
                lineHeight = 20.sp
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${comment.length} chars",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.EmeraldActive
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.CardSurface)
                    .border(1.dp, SkripzoNeuTokens.ChipBorder, RoundedCornerShape(999.dp))
                    .clickable(role = Role.Button, onClick = onEdit)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("pinned_comment_edit_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ResEditOutlineIcon(
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Edit",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
            }
        }
    }
}

@Composable
private fun RemovableMintChip(
    label: String,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SkripzoNeuTokens.MintAccentSoft)
            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
            .padding(start = 11.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1
        )
        Spacer(Modifier.width(5.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                .semantics { contentDescription = "Remove $label" }
                .clickable(role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            ResCloseIcon(
                color = SkripzoNeuTokens.EmeraldActive,
                modifier = Modifier.size(9.dp)
            )
        }
    }
}

@Composable
private fun AddCustomChipInput(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit,
    inputTestTag: String,
    buttonTestTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SkripzoNeuTokens.RecessedTrack.copy(alpha = 0.72f))
            .border(1.dp, SkripzoNeuTokens.ChipBorder, RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isBlank()) {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = SkripzoNeuTokens.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = SkripzoNeuTokens.InkPrimary,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SkripzoNeuTokens.EmeraldActive)
                .semantics { contentDescription = "Add item" }
                .clickable(role = Role.Button, onClick = onAdd)
                .testTag(buttonTestTag),
            contentAlignment = Alignment.Center
        ) {
            ResPlusIcon(color = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SmallRowIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

@Composable
private fun EmptySectionPlaceholder(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF6FBF9))
            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = SkripzoNeuTokens.InkSecondary
        )
    }
}
