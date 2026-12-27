package com.example.ui.studio

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AdPlacement
import com.example.core.MediaExtractorEngine
import com.example.core.MediaExtractorPlatform
import com.example.core.MediaExtractorRemoteConfig
import com.example.core.MediaExtractorResult
import com.example.core.MediaExtractorStepUpdate
import com.example.core.MinesafAdManager
import com.example.data.model.AdsConfig
import com.example.ui.components.AiToolInfoTooltipButton
import com.example.ui.components.MinesafNativeAdCard
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import kotlinx.coroutines.launch

private const val TAB_RAW = "raw"
private const val TAB_CLEAN = "clean"

@Composable
fun MediaExtractorScreen(
    preferredLanguage: String,
    adsConfig: AdsConfig,
    isSubscribed: Boolean,
    activity: Activity?,
    onSendToTeleprompter: (title: String, body: String) -> Unit,
    onSaveToScriptNotes: (title: String, body: String) -> Unit,
    onOpenPlans: () -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    val remoteConfigFlow = remember(context) { MediaExtractorEngine.observeRemoteConfig(context) }
    val remoteConfig by remoteConfigFlow.collectAsStateWithLifecycle(initialValue = MediaExtractorRemoteConfig())

    var urlInput by rememberSaveable { mutableStateOf("") }
    var isExtracting by remember { mutableStateOf(false) }
    var activeStepIndex by remember { mutableIntStateOf(0) } // 1, 2, 3
    var activeStepDetail by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<MediaExtractorResult?>(null) }
    var selectedTab by rememberSaveable { mutableStateOf(TAB_CLEAN) }
    var showTimestamps by rememberSaveable { mutableStateOf(false) }
    var actionCount by remember { mutableIntStateOf(0) }

    val detectedPlatform = remember(urlInput) { MediaExtractorEngine.detectPlatform(urlInput) }

    val maybeShowInterstitial: () -> Unit = {
        if (!isSubscribed && adsConfig.adsEnabled && activity != null) {
            actionCount++
            if (actionCount % 2 == 0) {
                MinesafAdManager.showInterstitialIfReady(
                    activity = activity,
                    placement = AdPlacement.TOOLS_TRANSITION_INTERSTITIAL
                ) {}
            }
        }
    }

    val handleStepUpdate: (MediaExtractorStepUpdate) -> Unit = { update ->
        when (update) {
            MediaExtractorStepUpdate.Detecting -> {
                activeStepIndex = 1
                activeStepDetail = "Detecting video link..."
            }
            is MediaExtractorStepUpdate.Extracting -> {
                activeStepIndex = 2
                activeStepDetail = update.detail
            }
            MediaExtractorStepUpdate.Formatting -> {
                activeStepIndex = 3
                activeStepDetail = "Formatting clean script..."
            }
        }
    }

    val runUrlExtraction: () -> Unit = {
        if (!isExtracting) {
            errorMessage = null
            result = null
            isExtracting = true
            scope.launch {
                val res = MediaExtractorEngine.extractFromUrl(
                    rawUrl = urlInput,
                    preferredLanguage = preferredLanguage,
                    remoteConfig = remoteConfig,
                    onStep = handleStepUpdate
                )
                isExtracting = false
                res.onSuccess { extracted ->
                    result = extracted
                    selectedTab = TAB_CLEAN
                    onToast("Script extracted (${extracted.sourceLabel})")
                    maybeShowInterstitial()
                }.onFailure { err ->
                    errorMessage = err.message ?: "Could not extract script from this link."
                }
            }
        }
    }

    val runLocalUriExtraction: (android.net.Uri) -> Unit = { uri ->
        if (!isExtracting) {
            errorMessage = null
            result = null
            isExtracting = true
            scope.launch {
                val res = MediaExtractorEngine.extractFromLocalFile(
                    context = context,
                    uri = uri,
                    preferredLanguage = preferredLanguage,
                    remoteConfig = remoteConfig,
                    onStep = handleStepUpdate
                )
                isExtracting = false
                res.onSuccess { extracted ->
                    result = extracted
                    selectedTab = TAB_CLEAN
                    onToast("Script extracted (${extracted.sourceLabel})")
                    maybeShowInterstitial()
                }.onFailure { err ->
                    errorMessage = err.message ?: "Could not extract script from this file."
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runLocalUriExtraction(uri)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runLocalUriExtraction(uri)
    }

    val activeOutputText = remember(result, selectedTab, showTimestamps) {
        val r = result ?: return@remember ""
        if (selectedTab == TAB_CLEAN) {
            r.cleanScript
        } else {
            if (showTimestamps && r.segments.isNotEmpty()) {
                r.segments.joinToString("\n") { "[${it.formattedTimestamp()}] ${it.text}" }
            } else {
                r.rawTranscript
            }
        }
    }

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        onToast("$label copied")
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.12f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.34f)
                        .clip(CircleShape)
                        .background(scheme.surface)
                        .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                        .clickable(role = Role.Button, onClick = onClose)
                        .testTag("media_extractor_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Media Extractor",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "YouTube, Shorts, Reels & uploads",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AiToolInfoTooltipButton(
                    title = "Media Extractor",
                    tip = "Layer 1 pulls instant YouTube captions on-device. Layer 2 uses the self-hosted SKRIPZO Whisper engine for Reels & no-caption videos.\nTip: If a Reel is private, download it and use Gallery Upload below.",
                    compactCircle = true
                )
                if (urlInput.isNotBlank() || result != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.30f)
                            .clip(CircleShape)
                            .background(scheme.surface)
                            .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                            .clickable(role = Role.Button) {
                                urlInput = ""
                                result = null
                                errorMessage = null
                                onToast("Cleared")
                            }
                            .testTag("media_extractor_clear_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Clear",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Input & Platform Detection Card
                SkripzoNeuCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Paste Video Link",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (detectedPlatform != MediaExtractorPlatform.UNKNOWN) {
                                    scheme.primaryContainer
                                } else {
                                    scheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (detectedPlatform != MediaExtractorPlatform.UNKNOWN) {
                                        scheme.primary.copy(alpha = 0.4f)
                                    } else {
                                        scheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.testTag("media_extractor_platform_badge")
                            ) {
                                Text(
                                    text = detectedPlatform.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (detectedPlatform != MediaExtractorPlatform.UNKNOWN) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
                                errorMessage = null
                            },
                            placeholder = {
                                Text("https://youtube.com/shorts/... or instagram.com/reel/...")
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("media_extractor_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                    if (clip.isNotBlank()) {
                                        urlInput = clip
                                        errorMessage = null
                                        onToast("Link pasted")
                                    } else {
                                        onToast("Clipboard is empty")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Paste")
                            }
                            SkripzoNeuButton(
                                onClick = runUrlExtraction,
                                enabled = !isExtracting && detectedPlatform != MediaExtractorPlatform.UNKNOWN,
                                isAccent = true,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_extractor_run_btn")
                            ) {
                                if (isExtracting) {
                                    CircularProgressIndicator(
                                        color = scheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Extracting...", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Extract Script", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (remoteConfig.isConfigured) {
                                    "Engine: Self-Hosted Ready"
                                } else {
                                    "Engine: On-Device YouTube Captions"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (remoteConfig.isConfigured) scheme.primary else scheme.onSurfaceVariant
                            )
                            Text(
                                text = "Max 25 MB upload",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Layer 3: Local Gallery Video / Audio Upload Card
                SkripzoNeuCard(cornerRadius = 18.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Fallback: Upload Local Clip (Private Reels / Audio)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SkripzoNeuButton(
                                onClick = {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                enabled = !isExtracting,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_extractor_pick_video_btn")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pick Video", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                            }
                            SkripzoNeuButton(
                                onClick = {
                                    audioPicker.launch(arrayOf("audio/*"))
                                },
                                enabled = !isExtracting,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_extractor_pick_audio_btn")
                            ) {
                                Text("Pick Audio", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                            }
                        }
                    }
                }

                // Animated 3-Step Extraction Progress Card
                AnimatedVisibility(visible = isExtracting) {
                    SkripzoNeuCard(cornerRadius = 18.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExtractorStepRow(
                                stepNumber = 1,
                                label = "Detecting video link...",
                                active = activeStepIndex == 1,
                                completed = activeStepIndex > 1
                            )
                            ExtractorStepRow(
                                stepNumber = 2,
                                label = if (activeStepIndex == 2 && activeStepDetail.isNotBlank()) activeStepDetail else "Extracting captions / audio...",
                                active = activeStepIndex == 2,
                                completed = activeStepIndex > 2
                            )
                            ExtractorStepRow(
                                stepNumber = 3,
                                label = "Formatting clean script...",
                                active = activeStepIndex == 3,
                                completed = activeStepIndex > 3
                            )
                        }
                    }
                }

                // Error Notice
                errorMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.errorContainer,
                        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = scheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                // Extracted Output: 2 Clean Tabs (Raw Transcript | Clean Script)
                result?.let { extracted ->
                    SkripzoNeuCard(cornerRadius = 22.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Verified,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = extracted.sourceLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.primary
                                    )
                                }
                                Text(
                                    text = "${extracted.platform.label} • ${extracted.language.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }

                            SkripzoNeuSegmentedBar(
                                items = listOf(
                                    NeuSegmentItem(TAB_CLEAN, "Clean Script", "extractor_tab_clean"),
                                    NeuSegmentItem(TAB_RAW, "Raw Transcript", "extractor_tab_raw")
                                ),
                                selectedKey = selectedTab,
                                onSelect = { selectedTab = it },
                                reducedMotion = false
                            )

                            if (selectedTab == TAB_RAW && extracted.segments.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Show timestamps",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface
                                    )
                                    Switch(
                                        checked = showTimestamps,
                                        onCheckedChange = { showTimestamps = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = scheme.onPrimary,
                                            checkedTrackColor = scheme.primary
                                        )
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = Pair(selectedTab, showTimestamps),
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                label = "extractor_output_tab"
                            ) { _ ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = scheme.background,
                                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = activeOutputText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            lineHeight = 20.sp
                                        ),
                                        color = scheme.onSurface,
                                        modifier = Modifier
                                            .padding(14.dp)
                                            .testTag("media_extractor_output_text")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SkripzoNeuButton(
                                    onClick = {
                                        copyToClipboard(
                                            if (selectedTab == TAB_CLEAN) "Clean Script" else "Raw Transcript",
                                            activeOutputText
                                        )
                                    },
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("media_extractor_copy_btn")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Copy", fontWeight = FontWeight.SemiBold, color = scheme.onSurface, fontSize = 13.sp)
                                }
                                SkripzoNeuButton(
                                    onClick = {
                                        val title = "${extracted.platform.label} Script"
                                        onSendToTeleprompter(title, activeOutputText)
                                    },
                                    isAccent = true,
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("media_extractor_teleprompter_btn")
                                ) {
                                    Text("Teleprompter", fontWeight = FontWeight.Bold, color = scheme.onPrimary, fontSize = 13.sp)
                                }
                            }

                            SkripzoNeuButton(
                                onClick = {
                                    val title = "${extracted.platform.label} Extracted"
                                    onSaveToScriptNotes(title, activeOutputText)
                                },
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.testTag("media_extractor_save_notes_btn")
                            ) {
                                Text("Save to Script Notes", fontWeight = FontWeight.SemiBold, color = scheme.primary)
                            }
                        }
                    }
                }

                // Pro Full-Screen Workspace vs Free Native Ad + Remove Ads
                if (!isSubscribed && adsConfig.adsEnabled) {
                    MinesafNativeAdCard(
                        slotKey = "media_extractor",
                        adsConfig = adsConfig,
                        isAdFree = false,
                        onRemoveAdsClick = onOpenPlans
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ExtractorStepRow(
    stepNumber: Int,
    label: String,
    active: Boolean,
    completed: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            completed -> Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp)
            )
            active -> CircularProgressIndicator(
                color = scheme.primary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
            else -> Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceVariant)
            )
        }
        Text(
            text = "$stepNumber. $label",
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (active || completed) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = when {
                completed -> scheme.primary
                active -> scheme.onSurface
                else -> scheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
