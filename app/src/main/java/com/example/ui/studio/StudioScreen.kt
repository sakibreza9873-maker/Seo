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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AdPlacement
import com.example.core.MinesafAdManager
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.MinesafBannerAd
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.minesafSubtleHeaderGradient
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

    val isDark = LocalMinesafDarkTheme.current
    val hasAnyOutput = studio.toggleTitle || studio.toggleDescription || studio.toggleHashtags || studio.toggleKeywords

    Column(modifier = Modifier.fillMaxSize()) {
        // Edge-to-Edge Luminous Glass Header: Logo + Active Plan + Notifications + Ad-Free Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(minesafSubtleHeaderGradient(isDark))
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            shadowElevation = if (isDark) 2.dp else 2.dp,
                            modifier = Modifier.size(40.dp)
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
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Minesaf AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${profile?.planName ?: "Free Plan"} • ${studio.currentStep.shortTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(44.dp)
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

                    Spacer(Modifier.width(4.dp))

                    Surface(
                        color = if (isAdFree) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        shadowElevation = 0.dp,
                        border = BorderStroke(
                            1.dp,
                            if (isAdFree) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenPlans)
                            .testTag("ad_free_status_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isAdFree) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WorkspacePremium,
                                    contentDescription = if (isAdFree) "Ad-Free Active" else "Upgrade to Ad-Free",
                                    tint = if (isAdFree) Color.White else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isAdFree) "Ad-Free" else "Go Ad-Free",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdFree) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(minesafSpecularTopHighlight(isDark))
                )
            }
        }

        // Interactive 4-Step Wizard Tab Indicator
        StudioStepIndicatorBar(
            currentStep = studio.currentStep,
            highestUnlockedStep = studio.highestUnlockedStep,
            hasResultOrGenerating = studio.result != null || studio.isGenerating,
            onSelectStep = { step -> viewModel.jumpToWizardStep(step) }
        )

        // Active Step Body
        AnimatedContent(
            targetState = studio.currentStep,
            transitionSpec = {
                val forward = targetState.stepIndex >= initialState.stepIndex
                val slideIn = slideInHorizontally(tween(240)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))
                val slideOut = slideOutHorizontally(tween(200)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180))
                slideIn togetherWith slideOut
            },
            label = "studio_wizard_step_transition",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { activeStep ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (activeStep) {
                    StudioWizardStep.SCRIPT -> {
                        item {
                            ScriptStepContent(
                                studio = studio,
                                pasteLinkEnabled = apiProvidersConfig.pasteLinkEnabled,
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
                                onScriptChange = { v -> viewModel.updateStudio { it.copy(scriptText = v) } },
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
                                onToast = { msg -> viewModel.showToast(msg) }
                            )
                        }
                    }

                    StudioWizardStep.PLATFORM_ENGINE -> {
                        item {
                            SetupStepContent(
                                studio = studio,
                                engines = engines,
                                selectedEngine = selectedEngine,
                                onEditScriptClick = { viewModel.jumpToWizardStep(StudioWizardStep.SCRIPT) },
                                onSelectPlatform = { preset -> viewModel.selectPlatform(preset) },
                                onOpenInputLang = { showInputLangSheet = true },
                                onOpenOutputLang = { showOutputLangSheet = true },
                                onSelectEngine = { id -> viewModel.selectEngine(id) }
                            )
                        }
                    }

                    StudioWizardStep.OUTPUTS -> {
                        item {
                            OutputsStepContent(
                                studio = studio,
                                selectedEngine = selectedEngine,
                                isAdFree = isAdFree,
                                rewardedAdEnabled = adsConfig.adsEnabled && adsConfig.rewardedEnabled,
                                onToggleTitle = { viewModel.updateStudio { it.copy(toggleTitle = !it.toggleTitle) } },
                                onToggleDescription = { viewModel.updateStudio { it.copy(toggleDescription = !it.toggleDescription) } },
                                onToggleHashtags = { viewModel.updateStudio { it.copy(toggleHashtags = !it.toggleHashtags) } },
                                onToggleKeywords = { viewModel.updateStudio { it.copy(toggleKeywords = !it.toggleKeywords) } },
                                onSelectHashtagCount = { c -> viewModel.updateStudio { it.copy(hashtagCount = c) } }
                            )
                        }
                    }

                    StudioWizardStep.RESULTS -> {
                        if (studio.isGenerating) {
                            item {
                                StudioGenerationProgressCard(
                                    engineName = selectedEngine.displayName,
                                    stageLabel = studio.generationStageLabel
                                )
                            }
                        }

                        studio.result?.let { result ->
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.jumpToWizardStep(StudioWizardStep.OUTPUTS) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("results_edit_inputs_button")
                                    ) {
                                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Edit Inputs")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            MinesafAdManager.showInterstitialIfReady(
                                                activity = activity,
                                                placement = AdPlacement.POST_GENERATION_INTERSTITIAL
                                            ) {
                                                viewModel.startNewStudioSession()
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("results_new_project_button")
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("New Project")
                                    }
                                }
                            }

                            item {
                                StudioResultsSection(
                                    result = result,
                                    isTranslating = studio.isTranslating,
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

                // Clean Banner Ad #1 (automatically hidden for paid Ad-Free subscribers)
                item {
                    MinesafBannerAd(
                        placement = AdPlacement.STUDIO_FOOTER_BANNER,
                        adsConfig = adsConfig,
                        isAdFree = isAdFree
                    )
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }

        // Contextual Bottom Dock
        if (studio.currentStep != StudioWizardStep.RESULTS) {
            StudioWizardBottomBar(
                currentStep = studio.currentStep,
                canContinueStep1 = studio.scriptText.trim().length >= 10,
                hasAnyOutputSelected = hasAnyOutput,
                selectedEngine = selectedEngine,
                isGenerating = studio.isGenerating,
                isAdFree = isAdFree,
                rewardedAdEnabled = adsConfig.adsEnabled && adsConfig.rewardedEnabled,
                onBack = { viewModel.goBackWizardStep() },
                onContinueOrGenerate = {
                    if (studio.currentStep == StudioWizardStep.OUTPUTS) {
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
            GeminiEditChatBar(
                studio = studio,
                onSelectTarget = { target -> viewModel.updateStudio { it.copy(chatTarget = target) } },
                onToggleExpand = { viewModel.updateStudio { it.copy(chatExpanded = !it.chatExpanded) } },
                onPromptChange = { text -> viewModel.updateStudio { it.copy(chatPrompt = text) } },
                onQuickChipClick = { chipPrompt -> viewModel.sendChatEditCommand(chipPrompt) },
                onSend = { viewModel.sendChatEditCommand() }
            )
        }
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
