package com.example.ui.studio

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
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
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AdPlacement
import com.example.core.MinesafAdManager
import com.example.core.OnDeviceVideoTranscriber
import com.example.data.local.CreatorChannelEntity
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.MinesafBannerAd
import com.example.ui.components.MinesafStudioTopBar
import com.example.ui.components.SkripzoWordmarkLockup
import com.example.viewmodel.MinesafMainViewModel
import com.example.viewmodel.StudioWizardStep

@Composable
fun StudioScreen(
    viewModel: MinesafMainViewModel,
    onOpenTeleprompter: () -> Unit = {},
    onOpenNotifications: () -> Unit,
    onOpenPlans: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findStudioActivity() }
    val haptic = LocalHapticFeedback.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val studio by viewModel.studioState.collectAsStateWithLifecycle()
    val engines by viewModel.engines.collectAsStateWithLifecycle()
    val studioControls by viewModel.studioControls.collectAsStateWithLifecycle()
    val adsConfig by viewModel.adsConfig.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val unreadNotifs by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val channels by viewModel.creatorChannels.collectAsStateWithLifecycle()
    val selectedEngine = remember(engines, studio.selectedEngineId) { viewModel.currentSelectedEngine() }

    var showInputLangSheet by remember { mutableStateOf(false) }
    var showOutputLangSheet by remember { mutableStateOf(false) }
    var showInstantTranslateSheet by remember { mutableStateOf(false) }
    var showFullScriptEditor by rememberSaveable { mutableStateOf(false) }
    var showChannelManagerSheet by remember { mutableStateOf(false) }
    var showChannelEditor by remember { mutableStateOf(false) }
    var editingChannel by remember { mutableStateOf<CreatorChannelEntity?>(null) }
    var showCopyPackSheet by remember { mutableStateOf(false) }
    var showSaveProjectSheet by remember { mutableStateOf(false) }

    BackHandler(
        enabled = !showFullScriptEditor &&
            !showChannelEditor &&
            studio.currentStep != StudioWizardStep.SCRIPT &&
            !studio.isGenerating
    ) {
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

    // Zero-permission Storage Access Framework Picker for Audio File-to-Script (MP3, WAV, M4A, AAC, OGG)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.onAudioFileSelected(uri)
        }
    }

    // System Speech Dialog Fallback Launcher (if direct SpeechRecognizer service isn't bound)
    val speechIntentFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        viewModel.updateMicListeningState(false, "", "")
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.appendDictatedTextToScript(spoken)
                viewModel.showToast("Voice dictation added to script.")
            }
        }
    }

    // Live On-Device Microphone SpeechRecognizer instance for Write Script dictation
    val micScope = rememberCoroutineScope()
    var liveMicRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var micLatestPartial by remember { mutableStateOf("") }
    var micCommittedSession by remember { mutableStateOf(false) }
    var micFinalizeJob by remember { mutableStateOf<Job?>(null) }
    var micAwaitingFinal by remember { mutableStateOf(false) }
    val currentInputLang by rememberUpdatedState(studio.inputLanguage)

    val cleanupMicRecognizer: () -> Unit = {
        micFinalizeJob?.cancel()
        micFinalizeJob = null
        micAwaitingFinal = false
        val rec = liveMicRecognizer
        liveMicRecognizer = null
        runCatching { rec?.cancel() }
        runCatching { rec?.destroy() }
        viewModel.updateMicListeningState(false, "", "")
    }

    val commitMicTranscriptAndCleanup: (String, Boolean) -> Unit = { rawText, showEmptyWarning ->
        val clean = rawText.trim()
        if (!micCommittedSession) {
            if (clean.isNotBlank()) {
                micCommittedSession = true
                viewModel.appendDictatedTextToScript(clean)
                viewModel.showToast("Voice dictation added to script.")
            } else if (showEmptyWarning) {
                viewModel.showToast("No speech detected. Tap Mic and speak clearly.")
            }
        }
        micLatestPartial = ""
        cleanupMicRecognizer()
    }

    val finalizeMicDictation: () -> Unit = {
        if (micAwaitingFinal) {
            commitMicTranscriptAndCleanup(micLatestPartial, false)
        } else {
            val rec = liveMicRecognizer
            if (rec == null) {
                commitMicTranscriptAndCleanup(micLatestPartial, false)
            } else {
                micAwaitingFinal = true
                viewModel.updateMicListeningState(
                    isListening = false,
                    statusLabel = "Finalizing spoken script...",
                    partialTranscript = micLatestPartial
                )
                runCatching { rec.stopListening() }.onFailure {
                    commitMicTranscriptAndCleanup(micLatestPartial, true)
                }
                micFinalizeJob?.cancel()
                micFinalizeJob = micScope.launch {
                    // Give SpeechRecognizer a brief grace window to deliver final onResults()
                    delay(1000L)
                    if (micAwaitingFinal) {
                        commitMicTranscriptAndCleanup(micLatestPartial, true)
                    }
                }
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE ||
                event == androidx.lifecycle.Lifecycle.Event.ON_STOP
            ) {
                cleanupMicRecognizer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cleanupMicRecognizer()
        }
    }

    val startLiveMicDictation: () -> Unit = {
        val localeTag = OnDeviceVideoTranscriber.resolveSpeechLocaleTag(currentInputLang)
        val langLabel = if (currentInputLang == "Auto-Detect") "Device Language ($localeTag)" else "$currentInputLang ($localeTag)"
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your script in $currentInputLang...")
        }

        cleanupMicRecognizer()
        micLatestPartial = ""
        micCommittedSession = false
        micAwaitingFinal = false

        if (runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            if (recognizer != null) {
                liveMicRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        viewModel.updateMicListeningState(
                            isListening = true,
                            statusLabel = "Listening in $langLabel • Speak aloud...",
                            partialTranscript = ""
                        )
                    }

                    override fun onBeginningOfSpeech() {
                        viewModel.updateMicListeningState(
                            isListening = true,
                            statusLabel = "Capturing speech in $langLabel...",
                            partialTranscript = micLatestPartial
                        )
                    }

                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        viewModel.updateMicListeningState(
                            isListening = true,
                            statusLabel = "Finalizing spoken script...",
                            partialTranscript = micLatestPartial
                        )
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            micLatestPartial = partial
                            viewModel.updateMicListeningState(
                                isListening = true,
                                statusLabel = "Listening ($langLabel)...",
                                partialTranscript = partial
                            )
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val finalSpoken = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                            .ifBlank { micLatestPartial }
                        commitMicTranscriptAndCleanup(finalSpoken, true)
                    }

                    override fun onError(error: Int) {
                        if (micLatestPartial.isNotBlank()) {
                            commitMicTranscriptAndCleanup(micLatestPartial, false)
                        } else {
                            val msg = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap Mic and speak clearly."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice dictation."
                                else -> "Voice dictation paused. Tap Mic again or type directly."
                            }
                            micCommittedSession = true
                            cleanupMicRecognizer()
                            viewModel.showToast(msg)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                viewModel.updateMicListeningState(
                    isListening = true,
                    statusLabel = "Starting Mic ($langLabel)...",
                    partialTranscript = ""
                )
                runCatching { recognizer.startListening(speechIntent) }.onFailure {
                    cleanupMicRecognizer()
                    runCatching { speechIntentFallbackLauncher.launch(speechIntent) }.onFailure {
                        viewModel.showToast("Voice recognition service is unavailable on this device.")
                    }
                }
            } else {
                runCatching { speechIntentFallbackLauncher.launch(speechIntent) }.onFailure {
                    viewModel.showToast("Voice recognition service is unavailable on this device.")
                }
            }
        } else {
            runCatching {
                viewModel.updateMicListeningState(true, "Listening ($langLabel)...", "")
                speechIntentFallbackLauncher.launch(speechIntent)
            }.onFailure {
                viewModel.updateMicListeningState(false, "", "")
                viewModel.showToast("Speech recognition is not installed on this device.")
            }
        }
    }

    var retryMediaAfterPermission by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (retryMediaAfterPermission) {
                retryMediaAfterPermission = false
                viewModel.retrySelectedMediaExtraction()
            } else {
                startLiveMicDictation()
            }
        } else {
            retryMediaAfterPermission = false
            viewModel.updateMicListeningState(false, "", "")
            viewModel.showToast("Microphone permission is needed for speech transcription.")
        }
    }

    val onToggleMicDictation: () -> Unit = {
        retryMediaAfterPermission = false
        if (studio.isMicListening) {
            finalizeMicDictation()
        } else {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMicPermission) {
                startLiveMicDictation()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val hasAnyOutput = (studio.toggleTitle && studioControls.allowTitleOutput) ||
        (!studio.selectedPlatform.skipsDescription && studio.toggleDescription && studioControls.allowDescriptionOutput) ||
        (studio.toggleHashtags && studioControls.allowHashtagsOutput) ||
        (studio.toggleKeywords && studioControls.allowKeywordsOutput) ||
        studio.togglePinnedComment ||
        (studio.togglePoll && studioControls.allowPollOutput)
    val activeView = if (studio.currentStep == StudioWizardStep.OUTPUTS) {
        StudioWizardStep.PLATFORM_ENGINE
    } else {
        studio.currentStep
    }

    val headerContextSubtitle = when (activeView) {
        StudioWizardStep.SCRIPT -> "${profile?.planName ?: "Free Plan"} • Create Project"
        StudioWizardStep.PLATFORM_ENGINE,
        StudioWizardStep.OUTPUTS -> "${profile?.planName ?: "Free Plan"} • Create Setup"
        StudioWizardStep.RESULTS -> "${profile?.planName ?: "Free Plan"} • SEO Results"
    }

    if (showFullScriptEditor) {
        FullScriptEditorScreen(
            scriptText = studio.scriptText,
            languageLabel = studio.inputLanguage,
            onScriptChange = { v ->
                viewModel.updateStudio { state ->
                    val nextSource = when {
                        state.isMicListening -> "Mic/Speech"
                        state.scriptSourceType.isNotBlank() && state.scriptSourceType != "Media/Manual" ->
                            state.scriptSourceType
                        else -> "Media/Manual"
                    }
                    state.copy(
                        scriptText = v.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS),
                        scriptSourceType = nextSource
                    )
                }
            },
            onDone = { showFullScriptEditor = false },
            onToast = { msg -> viewModel.showToast(msg) }
        )
        return
    }

    if (showChannelEditor) {
        ChannelEditorScreen(
            editingChannel = editingChannel,
            onBack = {
                showChannelEditor = false
                editingChannel = null
            },
            onSave = { existingId, name, ytUrl, fb, ig, xUrl, tg, customLinks, keywords, hashtags, snippet ->
                viewModel.saveCreatorChannel(
                    existingId = existingId,
                    name = name,
                    youtubeUrl = ytUrl,
                    facebookUrl = fb,
                    instagramUrl = ig,
                    xUrl = xUrl,
                    telegramUrl = tg,
                    customLinks = customLinks,
                    nicheKeywords = keywords,
                    commonHashtags = hashtags,
                    defaultDescriptionSnippet = snippet
                ) {
                    showChannelEditor = false
                    editingChannel = null
                }
            },
            onDelete = { id ->
                viewModel.deleteCreatorChannel(id)
                showChannelEditor = false
                editingChannel = null
            },
            onToast = { msg -> viewModel.showToast(msg) }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Steps 1, 2, and Results/Generating all render their own dedicated Soft Neumorphism headers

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
                    ContentSeoHubScreen(
                        studio = studio,
                        channels = channels,
                        isSubscribed = isAdFree,
                        userEmail = profile?.email.orEmpty(),
                        uid = profile?.id.orEmpty().ifBlank { profile?.userId.orEmpty() },
                        onOpenPlans = onOpenPlans,
                        onFetchYouTube = { url -> viewModel.fetchYouTubeLink(url) },
                        onSelectAudio = {
                            audioPickerLauncher.launch(
                                arrayOf(
                                    "audio/*",
                                    "audio/mpeg",
                                    "audio/wav",
                                    "audio/x-wav",
                                    "audio/mp4",
                                    "audio/x-m4a",
                                    "audio/aac",
                                    "audio/ogg",
                                    "application/ogg"
                                )
                            )
                        },
                        onSelectVideo = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onToggleMic = onToggleMicDictation,
                        onCancelProcessing = { viewModel.cancelMediaProcessing() },
                        onScriptChange = { v ->
                            viewModel.updateStudio { state ->
                                val nextSource = when {
                                    state.isMicListening -> "Mic/Speech"
                                    state.scriptSourceType.isNotBlank() && state.scriptSourceType != "Media/Manual" ->
                                        state.scriptSourceType
                                    else -> "Media/Manual"
                                }
                                state.copy(
                                    scriptText = v.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS),
                                    scriptSourceType = nextSource
                                )
                            }
                        },
                        onOpenFullScript = { showFullScriptEditor = true },
                        onOpenLanguagePicker = { showInputLangSheet = true },
                        onSelectChannel = { id -> viewModel.selectChannel(id) },
                        onOpenChannelManager = { showChannelManagerSheet = true },
                        onAddChannel = {
                            editingChannel = null
                            showChannelEditor = true
                        },
                        onContinue = { viewModel.continueWizardStep() },
                        onToast = { msg -> viewModel.showToast(msg) }
                    )
                }

                StudioWizardStep.PLATFORM_ENGINE,
                StudioWizardStep.OUTPUTS -> {
                    SeoPackSetupScreen(
                        studio = studio,
                        engines = engines,
                        selectedEngine = selectedEngine,
                        studioControls = studioControls,
                        isAdFree = isAdFree,
                        onBack = { viewModel.goBackWizardStep() },
                        onEditScript = { viewModel.jumpToWizardStep(StudioWizardStep.SCRIPT) },
                        onSelectPlatform = { preset -> viewModel.selectPlatform(preset) },
                        onOpenInputLang = { showInputLangSheet = true },
                        onOpenOutputLang = { showOutputLangSheet = true },
                        onToggleLanguageLocked = { viewModel.toggleLanguageLocked() },
                        onSelectEngine = { id -> viewModel.selectEngine(id) },
                        onOpenPlans = onOpenPlans,
                        onToggleTitle = { viewModel.updateStudio { it.copy(toggleTitle = !it.toggleTitle) } },
                        onToggleDescription = { viewModel.updateStudio { it.copy(toggleDescription = !it.toggleDescription) } },
                        onToggleHashtags = { viewModel.updateStudio { it.copy(toggleHashtags = !it.toggleHashtags) } },
                        onToggleKeywords = { viewModel.updateStudio { it.copy(toggleKeywords = !it.toggleKeywords) } },
                        onTogglePinnedComment = { viewModel.togglePinnedCommentOutput() },
                        onTogglePoll = { viewModel.updateStudio { it.copy(togglePoll = !it.togglePoll) } },
                        onTitleCountChange = { c -> viewModel.setTitleCount(c) },
                        onKeywordCountChange = { c -> viewModel.setKeywordCount(c) },
                        onHashtagCountChange = { c -> viewModel.setHashtagCount(c) },
                        onGenerate = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            MinesafAdManager.showRewardedForGeneration(
                                activity = activity,
                                onStatusMessage = { viewModel.showToast(it) }
                            ) {
                                viewModel.generateAssets()
                            }
                        },
                        onToast = { msg -> viewModel.showToast(msg) }
                    )
                }

                StudioWizardStep.RESULTS -> {
                    if (studio.isGenerating) {
                        GeneratingPackScreen(
                            engineName = selectedEngine.displayName,
                            stepIndex = studio.generationStepIndex,
                            progress = studio.generationProgress,
                            stageLabel = studio.generationStageLabel,
                            skipsDescription = studio.selectedPlatform.skipsDescription,
                            onBack = { viewModel.cancelGeneration() },
                            onCancel = { viewModel.cancelGeneration() }
                        )
                    } else {
                        studio.result?.let { result ->
                            val selectedChannelName = channels
                                .firstOrNull { it.id == studio.selectedChannelId }
                                ?.name
                                .orEmpty()
                            SeoPackResultsScreen(
                                result = result,
                                platform = studio.selectedPlatform,
                                channelName = selectedChannelName,
                                activeTab = studio.activeResultTab,
                                onBack = { viewModel.jumpToWizardStep(StudioWizardStep.PLATFORM_ENGINE) },
                                onSelectTab = { tab -> viewModel.setActiveResultTab(tab) },
                                onOpenLanguageSwitch = { showInstantTranslateSheet = true },
                                onOpenCopyPackSheet = { showCopyPackSheet = true },
                                onOpenSaveProjectSheet = { showSaveProjectSheet = true },
                                onOpenRefineSheet = { viewModel.openRefineChatSheet() },
                                onCopy = { label, value ->
                                    copyTextToClipboard(context, label, value)
                                    viewModel.showToast("$label copied to clipboard.")
                                },
                                onEditTitle = { idx, updated -> viewModel.updateTitleAt(idx, updated) },
                                onFavoriteTitle = { idx -> viewModel.toggleFavoriteTitle(idx) },
                                onEditDescription = { updated -> viewModel.updateDescriptionText(updated) },
                                onAddHashtag = { tag -> viewModel.addHashtag(tag) },
                                onRemoveHashtag = { tag -> viewModel.removeHashtag(tag) },
                                onAddKeyword = { kw -> viewModel.addKeyword(kw) },
                                onRemoveKeyword = { kw -> viewModel.removeKeyword(kw) },
                                onUpdatePoll = { updatedPoll -> viewModel.updateCommunityPoll(updatedPoll) },
                                onRegeneratePoll = { preferYesNo -> viewModel.regenerateCommunityPoll(preferYesNo) },
                                onEditPinnedComment = { updated -> viewModel.updatePinnedComment(updated) },
                                onRegenerateTitles = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(true, false, false, false, "Regenerate Titles", overridePoll = false)
                                    }
                                },
                                onRegenerateDescription = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(false, true, false, false, "Regenerate Description", overridePoll = false)
                                    }
                                },
                                onRegenerateHashtags = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(false, false, true, false, "Regenerate Hashtags", overridePoll = false)
                                    }
                                },
                                onRegenerateKeywords = {
                                    MinesafAdManager.showRewardedForGeneration(
                                        activity = activity,
                                        onStatusMessage = { viewModel.showToast(it) }
                                    ) {
                                        viewModel.generateAssets(false, false, false, true, "Regenerate Keywords", overridePoll = false)
                                    }
                                },
                                onRegeneratePinnedComment = { viewModel.regeneratePinnedComment() },
                                onToast = { msg -> viewModel.showToast(msg) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (studio.chatExpanded && studio.result != null && !studio.isGenerating) {
        RefineWithAiNeuSheet(
            studio = studio,
            selectedEngineName = selectedEngine.displayName,
            onSelectTarget = { target -> viewModel.updateStudio { it.copy(chatTarget = target) } },
            onPromptChange = { text -> viewModel.updateStudio { it.copy(chatPrompt = text) } },
            onQuickChipClick = { chipPrompt -> viewModel.sendChatEditCommand(chipPrompt) },
            onSend = { viewModel.sendChatEditCommand() },
            onApplyProposal = { msgId -> viewModel.applyChatProposal(msgId) },
            onCopyProposal = { text ->
                copyTextToClipboard(context, "Refined Output", text)
                viewModel.showToast("Refined text copied to clipboard.")
            },
            onRetryMessage = { msg -> viewModel.retryChatMessage(msg) },
            onDismiss = { viewModel.closeRefineChatSheet() }
        )
    }

    if (showCopyPackSheet && studio.result != null) {
        CopySeoPackSheet(
            result = studio.result!!,
            platform = studio.selectedPlatform,
            onCopyPack = { packedText ->
                copyTextToClipboard(context, "SEO Pack", packedText)
                viewModel.showToast("Selected SEO pack copied to clipboard.")
                showCopyPackSheet = false
            },
            onDismiss = { showCopyPackSheet = false }
        )
    }

    if (showSaveProjectSheet && studio.result != null) {
        val currentResult = studio.result!!
        val selectedChannelName = channels
            .firstOrNull { it.id == studio.selectedChannelId }
            ?.name
            .orEmpty()
        SaveProjectNeuSheet(
            initialProjectName = currentResult.titles.firstOrNull()
                ?.take(80)
                ?.ifBlank { "Untitled SEO Project" }
                ?: "Untitled SEO Project",
            channelName = selectedChannelName,
            platformLabel = studio.selectedPlatform.label,
            onSave = { customName ->
                viewModel.saveCurrentStudioToProjects(customName) {
                    showSaveProjectSheet = false
                    viewModel.startNewStudioSession(showToast = false)
                }
            },
            onDismiss = { showSaveProjectSheet = false }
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

    if (showChannelManagerSheet) {
        ChannelManagerSheet(
            channels = channels,
            selectedChannelId = studio.selectedChannelId,
            onSelectChannel = { id -> viewModel.selectChannel(id) },
            onEditChannel = { ch ->
                editingChannel = ch
                showChannelEditor = true
            },
            onAddChannel = {
                editingChannel = null
                showChannelEditor = true
            },
            onDismiss = { showChannelManagerSheet = false }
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
