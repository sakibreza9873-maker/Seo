package com.example.ui.studio

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AdPlacement
import com.example.core.MinesafAdManager
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.MinesafBannerAd
import com.example.ui.components.MinesafStudioTopBar
import com.example.viewmodel.MinesafMainViewModel
import com.example.viewmodel.StudioWizardStep

@Composable
fun StudioScreen(
    viewModel: MinesafMainViewModel,
    onOpenNotifications: () -> Unit,
    onOpenPlans: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findStudioActivity() }
    val haptic = LocalHapticFeedback.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val studio by viewModel.studioState.collectAsStateWithLifecycle()
    val engines by viewModel.engines.collectAsStateWithLifecycle()
    val apiProvidersConfig by viewModel.apiProvidersConfig.collectAsStateWithLifecycle()
    val studioControls by viewModel.studioControls.collectAsStateWithLifecycle()
    val adsConfig by viewModel.adsConfig.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val unreadNotifs by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val selectedEngine = remember(engines, studio.selectedEngineId) { viewModel.currentSelectedEngine() }

    var showInputLangSheet by remember { mutableStateOf(false) }
    var showOutputLangSheet by remember { mutableStateOf(false) }
    var showInstantTranslateSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = studio.currentStep != StudioWizardStep.SCRIPT && !studio.isGenerating) {
        viewModel.goBackWizardStep()
    }

    // Zero-permission Android Photo Picker for Video-to-Script (Play Policy compliant)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.extractSpokenScriptFromVideo(uri)
        }
    }

    val hasAnyOutput = (studio.toggleTitle && studioControls.allowTitleOutput) ||
        (studio.toggleDescription && studioControls.allowDescriptionOutput) ||
        (studio.toggleHashtags && studioControls.allowHashtagsOutput) ||
        (studio.toggleKeywords && studioControls.allowKeywordsOutput)
    val activeView = if (studio.currentStep == StudioWizardStep.OUTPUTS) {
        StudioWizardStep.PLATFORM_ENGINE
    } else {
        studio.currentStep
    }

    val headerContextSubtitle = when (activeView) {
        StudioWizardStep.SCRIPT -> "${profile?.planName ?: "Free Plan"} • Video SEO Studio"
        StudioWizardStep.PLATFORM_ENGINE,
        StudioWizardStep.OUTPUTS -> "${profile?.planName ?: "Free Plan"} • Studio Setup"
        StudioWizardStep.RESULTS -> "${profile?.planName ?: "Free Plan"} • SEO Results"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Crisp YouTube Studio / Google Workspace Slim Top App Bar
        MinesafStudioTopBar(
            title = "Minesaf AI",
            subtitle = headerContextSubtitle,
            leading = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(36.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_minesaf_logo_1795108928408),
                        contentDescription = "Minesaf AI Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("studio_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifs > 0) {
                                Badge {
                                    Text(if (unreadNotifs > 9) "9+" else "$unreadNotifs")
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = if (isAdFree) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenPlans)
                        .testTag("ad_free_status_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = if (isAdFree) "Ad-Free Active" else "Upgrade to Ad-Free",
                            tint = if (isAdFree) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isAdFree) "Ad-Free" else "Pro",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdFree) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        )

        // Viewport-Optimized Content Container (Zero Outer Page Scroll!)
        AnimatedContent(
            targetState = activeView,
            transitionSpec = {
                val forward = targetState.stepIndex >= initialState.stepIndex
                val slideIn = slideInHorizontally(tween(130)) { if (forward) it / 6 else -it / 6 } + fadeIn(tween(110))
                val slideOut = slideOutHorizontally(tween(100)) { if (forward) -it / 6 else it / 6 } + fadeOut(tween(90))
                slideIn togetherWith slideOut
            },
            label = "studio_continuous_flow_transition",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { currentView ->
            when (currentView) {
                StudioWizardStep.SCRIPT -> {
                    ScriptStepContent(
                        studio = studio,
                        selectedEngine = selectedEngine,
                        pasteLinkEnabled = studioControls.pasteLinkEnabled && apiProvidersConfig.pasteLinkEnabled,
                        uploadVideoEnabled = studioControls.uploadVideoEnabled,
                        pasteLinkLockMessage = apiProvidersConfig.effectivePasteLinkLockMessage,
                        onVideoLinkChange = { v ->
                            viewModel.updateStudio {
                                it.copy(
                                    videoLinkInput = v,
                                    linkExtractFailed = false,
                                    linkExtractFeedback = null
                                )
                            }
                        },
                        onExtractLink = { viewModel.extractFromVideoLink() },
                        onUploadVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onScriptChange = { v -> viewModel.updateStudio { it.copy(scriptText = v.take(5000)) } },
                        onClearAll = {
                            viewModel.updateStudio {
                                it.copy(
                                    scriptText = "",
                                    videoLinkInput = "",
                                    linkExtractFailed = false,
                                    linkExtractFeedback = null
                                )
                            }
                        },
                        onCustomizeDefaults = { viewModel.continueWizardStep() },
                        onToast = { msg -> viewModel.showToast(msg) }
                    )
                }

                StudioWizardStep.PLATFORM_ENGINE,
                StudioWizardStep.OUTPUTS -> {
                    SetupAndOutputsContent(
                        studio = studio,
                        engines = engines,
                        selectedEngine = selectedEngine,
                        studioControls = studioControls,
                        isAdFree = isAdFree,
                        rewardedAdEnabled = adsConfig.adsEnabled && adsConfig.rewardedEnabled,
                        onEditScriptClick = { viewModel.jumpToWizardStep(StudioWizardStep.SCRIPT) },
                        onSelectPlatform = { preset -> viewModel.selectPlatform(preset) },
                        onOpenInputLang = { showInputLangSheet = true },
                        onOpenOutputLang = { showOutputLangSheet = true },
                        onSelectEngine = { id -> viewModel.selectEngine(id) },
                        onToggleTitle = { viewModel.updateStudio { it.copy(toggleTitle = !it.toggleTitle) } },
                        onToggleDescription = { viewModel.updateStudio { it.copy(toggleDescription = !it.toggleDescription) } },
                        onToggleHashtags = { viewModel.updateStudio { it.copy(toggleHashtags = !it.toggleHashtags) } },
                        onToggleKeywords = { viewModel.updateStudio { it.copy(toggleKeywords = !it.toggleKeywords) } },
                        onSelectHashtagCount = { c -> viewModel.setHashtagCount(c) }
                    )
                }

                StudioWizardStep.RESULTS -> {
                    if (studio.isGenerating) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            StudioGenerationProgressCard(
                                engineName = selectedEngine.displayName,
                                stageLabel = studio.generationStageLabel
                            )
                        }
                    } else {
                        studio.result?.let { result ->
                            StudioResultsSection(
                                result = result,
                                activeTab = studio.activeResultTab,
                                isTranslating = studio.isTranslating,
                                onEditSetup = { viewModel.jumpToWizardStep(StudioWizardStep.PLATFORM_ENGINE) },
                                onNewProject = {
                                    MinesafAdManager.showInterstitialIfReady(
                                        activity = activity,
                                        placement = AdPlacement.POST_GENERATION_INTERSTITIAL
                                    ) {
                                        viewModel.startNewStudioSession()
                                    }
                                },
                                onSelectTab = { tab -> viewModel.setActiveResultTab(tab) },
                                onOpenLanguageSwitch = { showInstantTranslateSheet = true },
                                onCopy = { label, value ->
                                    copyTextToClipboard(context, label, value)
                                    viewModel.showToast("$label copied to clipboard.")
                                },
                                onEditTitle = { idx, updated -> viewModel.updateTitleAt(idx, updated) },
                                onFavoriteTitle = { idx -> viewModel.toggleFavoriteTitle(idx) },
                                onEditDescription = { updated -> viewModel.updateDescriptionText(updated) },
                                onRemoveHashtag = { tag -> viewModel.removeHashtag(tag) },
                                onAddKeyword = { kw -> viewModel.addKeyword(kw) },
                                onRemoveKeyword = { kw -> viewModel.removeKeyword(kw) },
                                onSaveToProjects = { viewModel.saveCurrentStudioToProjects() },
                                onRegenerateTitles = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(true, false, false, false, "Regenerate Titles")
                                    }
                                },
                                onRegenerateDescription = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(false, true, false, false, "Regenerate Description")
                                    }
                                },
                                onRegenerateHashtags = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(false, false, true, false, "Regenerate Hashtags")
                                    }
                                },
                                onRegenerateKeywords = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(false, false, false, true, "Regenerate Keywords")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Clean Banner Ad (automatically hidden for paid Ad-Free subscribers)
        if (!isAdFree && adsConfig.adsEnabled && adsConfig.bannerEnabled && activeView != StudioWizardStep.RESULTS) {
            MinesafBannerAd(
                placement = AdPlacement.STUDIO_FOOTER_BANNER,
                adsConfig = adsConfig,
                isAdFree = isAdFree
            )
        }

        // Docked Contextual Action Bar or Refine with AI Floating Dock
        if (activeView != StudioWizardStep.RESULTS) {
            StudioWizardBottomBar(
                currentStep = activeView,
                canContinueStep1 = studio.scriptText.trim().length >= 10,
                hasAnyOutputSelected = hasAnyOutput,
                selectedEngine = selectedEngine,
                isGenerating = studio.isGenerating,
                isAdFree = isAdFree,
                rewardedAdEnabled = adsConfig.adsEnabled && adsConfig.rewardedEnabled,
                onBack = { viewModel.goBackWizardStep() },
                onContinueOrGenerate = {
                    if (activeView == StudioWizardStep.PLATFORM_ENGINE) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        MinesafAdManager.showRewardedForGeneration(
                            activity = activity,
                            onStatusMessage = { viewModel.showToast(it) }
                        ) {
                            viewModel.generateAssets()
                        }
                    } else {
                        viewModel.continueWizardStep()
                    }
                }
            )
        } else if (studio.result != null && !studio.isGenerating) {
            RefineWithAiFloatingDock(
                activeScope = studio.activeResultTab,
                onOpenSheet = { viewModel.openRefineChatSheet() }
            )
        }
    }

    if (studio.chatExpanded && studio.result != null && !studio.isGenerating) {
        RefineWithAiBottomSheet(
            studio = studio,
            onSelectTarget = { target -> viewModel.updateStudio { it.copy(chatTarget = target) } },
            onPromptChange = { text -> viewModel.updateStudio { it.copy(chatPrompt = text) } },
            onQuickChipClick = { chipPrompt -> viewModel.sendChatEditCommand(chipPrompt) },
            onSend = { viewModel.sendChatEditCommand() },
            onApplyProposal = { msgId -> viewModel.applyChatProposal(msgId) },
            onRetryMessage = { msg -> viewModel.retryChatMessage(msg) },
            onDismiss = { viewModel.closeRefineChatSheet() }
        )
    }

    if (showInputLangSheet) {
        LanguagePickerBottomSheet(
            title = "Input Language",
            selectedLanguage = studio.inputLanguage,
            includeAutoDetect = true,
            onSelect = { lang -> viewModel.updateStudio { it.copy(inputLanguage = lang) } },
            onDismiss = { showInputLangSheet = false }
        )
    }

    if (showOutputLangSheet) {
        LanguagePickerBottomSheet(
            title = "Output Language",
            selectedLanguage = studio.outputLanguage,
            includeAutoDetect = false,
            onSelect = { lang -> viewModel.updateStudio { it.copy(outputLanguage = lang) } },
            onDismiss = { showOutputLangSheet = false }
        )
    }

    if (showInstantTranslateSheet) {
        LanguagePickerBottomSheet(
            title = "Instant Language Switch",
            selectedLanguage = studio.outputLanguage,
            includeAutoDetect = false,
            onSelect = { lang -> viewModel.translateCurrentResultToLanguage(lang) },
            onDismiss = { showInstantTranslateSheet = false }
        )
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private tailrec fun Context.findStudioActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findStudioActivity()
    else -> null
}
