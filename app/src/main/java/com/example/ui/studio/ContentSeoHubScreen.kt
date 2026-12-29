package com.example.ui.studio

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.core.OnDeviceVideoTranscriber
import com.example.core.SkripzoTtsManager
import com.example.core.ToolAccessDecision
import com.example.core.ToolConfigManager
import com.example.core.ToolsAccessEntry
import com.example.data.local.CreatorChannelEntity
import com.example.ui.components.SkripzoFloatingModalBottomSheet
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.viewmodel.StudioUiState

/**
 * Primary Create (+) screen ("Content SEO Hub") matching Reference Image 1
 * and seamlessly showing the Universal Media Processing card (Image 4) during Audio / Video / YouTube fetch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentSeoHubScreen(
    studio: StudioUiState,
    channels: List<CreatorChannelEntity>,
    isSubscribed: Boolean = false,
    userEmail: String = "",
    uid: String = "",
    onOpenPlans: () -> Unit = {},
    onFetchYouTube: (String) -> Unit,
    onSelectAudio: () -> Unit,
    onSelectVideo: () -> Unit,
    onToggleMic: () -> Unit,
    onCancelProcessing: () -> Unit,
    onScriptChange: (String) -> Unit,
    onOpenFullScript: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSelectChannel: (String) -> Unit,
    onOpenChannelManager: () -> Unit,
    onAddChannel: () -> Unit,
    onContinue: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()

    val context = LocalContext.current
    var urlText by rememberSaveable { mutableStateOf(studio.youtubeUrlInput) }
    val activeKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val isThisSpeaking = isSpeaking && activeKey == "seo_hub_script"
    val featureAccess by ToolConfigManager.featureAccess.collectAsStateWithLifecycle()
    val toolConfigs by ToolConfigManager.configs.collectAsStateWithLifecycle()
    var blockedDecision by remember { mutableStateOf<ToolAccessDecision.Blocked?>(null) }

    val resolveFeatureGate: (String, String) -> ToolAccessDecision = { featureId, label ->
        // Reading featureAccess & toolConfigs ensures recomposition on live Admin updates
        @Suppress("UNUSED_EXPRESSION") featureAccess
        @Suppress("UNUSED_EXPRESSION") toolConfigs
        ToolConfigManager.evaluateFeatureAccess(
            featureId = featureId,
            fallbackTitle = label,
            isSubscribed = isSubscribed,
            userEmail = userEmail,
            uid = uid
        )
    }

    val badgeForFeature: (String) -> String? = { featureId ->
        val entry = featureAccess[featureId]
        when {
            entry != null && entry.matchesAudience(userEmail, uid) && entry.isDisabled -> "OFF"
            entry != null && entry.matchesAudience(userEmail, uid) && entry.isProOnly && !isSubscribed -> "PRO"
            else -> null
        }
    }

    val runGatedAction: (String, String, () -> Unit) -> Unit = { featureId, label, action ->
        when (val decision = resolveFeatureGate(featureId, label)) {
            is ToolAccessDecision.Allowed -> action()
            is ToolAccessDecision.Blocked -> blockedDecision = decision
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (SkripzoTtsManager.activeUtteranceKey.value == "seo_hub_script") {
                SkripzoTtsManager.stop()
            }
        }
    }

    val isProcessingMedia = studio.isExtractingAudio || studio.isExtractingVideo || studio.isFetchingYouTube
    val activeLangLabel = if (studio.inputLanguage == "Auto-Detect") "Auto Lang" else studio.inputLanguage
    val charLabel = "${studio.scriptText.length} / 120k"

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.14f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // 1. Minimal Header: Bold "Content SEO Hub" + sparkle | ONLY compact circular Settings gear icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .then(
                            if (festivalActive) {
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 13.dp, vertical = 5.dp)
                            } else Modifier
                        ),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Content SEO Hub",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("content_seo_hub_title")
                    )
                    SeoSparkleIcon(
                        color = SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .skripzoNeuShadow(cornerRadius = 20.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.42f)
                        .clip(CircleShape)
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
                        .semantics { contentDescription = "Open Channel Manager" }
                        .clickable(role = Role.Button, onClick = onOpenChannelManager)
                        .testTag("content_seo_hub_settings_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    SeoGearIcon(
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                if (isProcessingMedia) {
                    // Image 4 — Universal Animated Media / Audio / YouTube Processing Screen
                    val kind = when {
                        studio.isFetchingYouTube -> MediaProcessingKind.YOUTUBE
                        studio.isExtractingVideo -> MediaProcessingKind.VIDEO
                        else -> MediaProcessingKind.AUDIO
                    }
                    val fileName = when (kind) {
                        MediaProcessingKind.YOUTUBE -> urlText.trim().ifBlank { "YouTube Video" }
                        MediaProcessingKind.VIDEO -> studio.selectedVideoFile?.fileName.orEmpty()
                        MediaProcessingKind.AUDIO -> studio.selectedAudioFile?.fileName.orEmpty()
                    }
                    val sizeLabel = when (kind) {
                        MediaProcessingKind.YOUTUBE -> studio.youtubeSourceLabel
                        MediaProcessingKind.VIDEO -> studio.selectedVideoFile?.sizeLabel.orEmpty()
                        MediaProcessingKind.AUDIO -> studio.selectedAudioFile?.sizeLabel.orEmpty()
                    }
                    val rawProgress = when (kind) {
                        MediaProcessingKind.YOUTUBE -> studio.youtubeFetchProgress
                        MediaProcessingKind.VIDEO -> studio.videoExtractProgress
                        MediaProcessingKind.AUDIO -> studio.audioExtractProgress
                    }
                    val step = when (kind) {
                        MediaProcessingKind.YOUTUBE -> studio.youtubeFetchStep
                        MediaProcessingKind.VIDEO -> when {
                            rawProgress < 0.25f -> 1
                            rawProgress < 0.90f -> 2
                            else -> 3
                        }
                        MediaProcessingKind.AUDIO -> when {
                            rawProgress < 0.25f -> 1
                            rawProgress < 0.90f -> 2
                            else -> 3
                        }
                    }
                    val stageSubtitle = when (kind) {
                        MediaProcessingKind.YOUTUBE -> studio.youtubeFetchStage
                        MediaProcessingKind.VIDEO -> studio.videoExtractStage
                        MediaProcessingKind.AUDIO -> studio.audioExtractStage
                    }.ifBlank { "Extracting script & preparing your content" }

                    UniversalMediaProcessingView(
                        sourceKind = kind,
                        fileLabel = fileName,
                        sizeLabel = sizeLabel,
                        currentStep = step,
                        progress = rawProgress,
                        subtitle = stageSubtitle,
                        onCancel = onCancelProcessing
                    )

                    // Keep Select Channel card visible below processing hero (Image 4)
                    SelectChannelCard(
                        channels = channels,
                        selectedChannelId = studio.selectedChannelId,
                        onSelectChannel = onSelectChannel,
                        onAddChannel = onAddChannel
                    )
                } else {
                    // 2. Full-width recessed URL input bar with compact emerald "Fetch" pill inside
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFE9F3EF))
                            .border(1.dp, Color(0xFFD3E4DD), RoundedCornerShape(999.dp))
                            .padding(start = 15.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeoLinkIcon(
                            color = SkripzoNeuTokens.InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (urlText.isEmpty()) {
                                Text(
                                    text = "Paste YouTube video link here...",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = SkripzoNeuTokens.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = urlText,
                                onValueChange = { urlText = it.trim() },
                                singleLine = true,
                                textStyle = TextStyle(color = SkripzoNeuTokens.InkPrimary, fontSize = 14.sp),
                                cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("seo_hub_youtube_url_input")
                            )
                        }
                        val fetchBadge = badgeForFeature(ToolConfigManager.SEO_PASTE_LINK)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (fetchBadge == "OFF") Color(0xFF94A39D) else SkripzoNeuTokens.EmeraldActive,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 38.dp)
                                .clickable(role = Role.Button) {
                                    runGatedAction(ToolConfigManager.SEO_PASTE_LINK, "Paste Video Link") {
                                        if (urlText.isBlank()) {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                            if (clip.contains("youtube", true) || clip.contains("youtu.be", true) ||
                                                clip.contains("instagram", true) || clip.contains("facebook", true) || clip.contains("snapchat", true)
                                            ) {
                                                urlText = clip
                                                onFetchYouTube(clip)
                                            } else {
                                                onToast("Paste a video link first.")
                                            }
                                        } else {
                                            onFetchYouTube(urlText)
                                        }
                                    }
                                }
                                .testTag("seo_hub_fetch_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (fetchBadge != null) {
                                    Icon(
                                        imageVector = if (fetchBadge == "PRO") Icons.Outlined.WorkspacePremium else Icons.Outlined.Lock,
                                        contentDescription = fetchBadge,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = "Fetch",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // 3. Compact row of 3 raised pill buttons: Audio | Video | Mic
                    val audioBadge = badgeForFeature(ToolConfigManager.SEO_AUDIO_UPLOAD)
                    val videoBadge = badgeForFeature(ToolConfigManager.SEO_VIDEO_UPLOAD)
                    val micBadge = badgeForFeature(ToolConfigManager.SEO_MIC_INPUT)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HubSourcePill(
                            label = "Audio",
                            active = false,
                            badge = audioBadge,
                            testTag = "seo_hub_audio_btn",
                            onClick = { runGatedAction(ToolConfigManager.SEO_AUDIO_UPLOAD, "Audio Upload", onSelectAudio) },
                            icon = { SeoMusicIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(16.dp)) }
                        )
                        HubSourcePill(
                            label = "Video",
                            active = false,
                            badge = videoBadge,
                            testTag = "seo_hub_video_btn",
                            onClick = { runGatedAction(ToolConfigManager.SEO_VIDEO_UPLOAD, "Video Upload", onSelectVideo) },
                            icon = { SeoVideoIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(16.dp)) }
                        )
                        HubSourcePill(
                            label = if (studio.isMicListening) "Stop" else "Mic",
                            active = studio.isMicListening,
                            badge = if (studio.isMicListening) null else micBadge,
                            testTag = "seo_hub_mic_btn",
                            onClick = {
                                if (studio.isMicListening) onToggleMic()
                                else runGatedAction(ToolConfigManager.SEO_MIC_INPUT, "Voice Mic Input", onToggleMic)
                            },
                            icon = {
                                SeoMicIcon(
                                    color = if (studio.isMicListening) Color.White else SkripzoNeuTokens.EmeraldActive,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }

                    // Live Mic transcript preview strip when recording
                    if (studio.isMicListening) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEAF7F1),
                            border = BorderStroke(1.dp, SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(SkripzoNeuTokens.EmeraldActive)
                                )
                                Text(
                                    text = studio.micPartialTranscript.ifBlank {
                                        studio.micStatusLabel.ifBlank { "Listening... speak clearly" }
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = SkripzoNeuTokens.EmeraldDeep,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Honest extraction error strip if previous fetch/media failed
                    if (studio.mediaExtractFailed && !studio.mediaExtractError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SkripzoNeuTokens.WarningBg,
                            border = BorderStroke(1.dp, Color(0xFFEDD9AE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = studio.mediaExtractError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = SkripzoNeuTokens.WarningInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    // 4. Main Raised Card: "What is your video about?" + "View All →"
                    SkripzoNeuCard(
                        cornerRadius = 22.dp,
                        darkBlurPx = 28f,
                        darkOffsetYPx = 9f,
                        darkAlpha = 0.40f,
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
                                    text = "What is your video about?",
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
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Button, onClick = onOpenFullScript)
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .testTag("seo_hub_view_all_btn"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "View All",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = SkripzoNeuTokens.EmeraldActive
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = SkripzoNeuTokens.EmeraldActive,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Explain your video topic, or paste your script below",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = SkripzoNeuTokens.InkMuted
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 126.dp, max = 190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                                    .border(1.dp, Color(0xFFCFDFD9), RoundedCornerShape(12.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                if (studio.scriptText.isEmpty()) {
                                    Text(
                                        text = "In this video, we break down the top 5 smartphone camera tips for crisp night shots...",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp
                                        ),
                                        color = SkripzoNeuTokens.InkMuted
                                    )
                                }
                                BasicTextField(
                                    value = studio.scriptText,
                                    onValueChange = { onScriptChange(it.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)) },
                                    textStyle = TextStyle(
                                        color = SkripzoNeuTokens.InkPrimary,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    ),
                                    cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 102.dp)
                                        .testTag("seo_hub_script_input")
                                )
                            }

                            // Compact bottom toolbar: Paste | Auto Lang | Sound | 64 / 120k (scroll-safe on narrow/large-font devices)
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .widthIn(min = maxWidth),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CompactHubChip(
                                            label = "Paste",
                                            testTag = "seo_hub_paste_btn",
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                                if (pasted.isNotBlank()) {
                                                    onScriptChange(pasted.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS))
                                                    onToast("Script pasted from clipboard.")
                                                } else {
                                                    onToast("Clipboard is empty.")
                                                }
                                            },
                                            icon = { SeoClipboardIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(13.dp)) }
                                        )

                                        CompactHubChip(
                                            label = activeLangLabel,
                                            testTag = "seo_hub_lang_btn",
                                            onClick = onOpenLanguagePicker,
                                            icon = { SeoGlobeIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(13.dp)) }
                                        )
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CompactHubChip(
                                            label = if (isThisSpeaking) "Mute" else "Sound",
                                            testTag = "seo_hub_sound_btn",
                                            onClick = {
                                                if (studio.scriptText.isBlank()) {
                                                    onToast("Enter a script or topic first.")
                                                } else {
                                                    SkripzoTtsManager.toggleSpeak(
                                                        context = context,
                                                        utteranceKey = "seo_hub_script",
                                                        text = studio.scriptText,
                                                        languageLabel = studio.inputLanguage.takeUnless { it == "Auto-Detect" } ?: "English",
                                                        isPublicSeoField = false,
                                                        selfVerified = true,
                                                        onStatusMessage = onToast
                                                    )
                                                }
                                            },
                                            icon = { SeoSpeakerIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(13.dp)) }
                                        )

                                        Text(
                                            text = charLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = SkripzoNeuTokens.InkMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Compact "Select Channel" Card
                    SelectChannelCard(
                        channels = channels,
                        selectedChannelId = studio.selectedChannelId,
                        onSelectChannel = onSelectChannel,
                        onAddChannel = onAddChannel
                    )

                    Spacer(Modifier.height(2.dp))

                    // 6. Prominent full-width emerald CTA: "Continue →"
                    val genBadge = badgeForFeature(ToolConfigManager.SEO_GENERATE_PACK)
                    SkripzoNeuButton(
                        onClick = {
                            runGatedAction(ToolConfigManager.SEO_GENERATE_PACK, "Generate SEO Pack") {
                                if (studio.scriptText.trim().length < 10) {
                                    onToast("Enter at least 10 characters about your video to continue.")
                                } else {
                                    onContinue()
                                }
                            }
                        },
                        isAccent = genBadge != "OFF",
                        height = 52.dp,
                        cornerRadius = 15.dp,
                        modifier = Modifier.testTag("seo_hub_continue_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (genBadge != null) {
                                Icon(
                                    imageVector = if (genBadge == "PRO") Icons.Outlined.WorkspacePremium else Icons.Outlined.Lock,
                                    contentDescription = genBadge,
                                    tint = if (genBadge == "OFF") SkripzoNeuTokens.InkSecondary else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = when (genBadge) {
                                    "OFF" -> "Temporarily Unavailable"
                                    "PRO" -> "Continue with Pro"
                                    else -> "Continue"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (genBadge == "OFF") SkripzoNeuTokens.InkSecondary else Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = if (genBadge == "OFF") SkripzoNeuTokens.InkSecondary else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    com.example.ui.components.SkripzoBrandingMicroFooter(
                        text = com.example.ui.components.SKRIPZO_FOOTER_COMPACT,
                        topSpacing = 6.dp,
                        bottomPadding = 115.dp,
                        tag = "seo_hub_micro_footer"
                    )
                }
            }
        }
    }

    blockedDecision?.let { blocked ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        SkripzoFloatingModalBottomSheet(
            onDismissRequest = { blockedDecision = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (blocked.isPaidGate) SkripzoNeuTokens.MintAccentSoft else SkripzoNeuTokens.WarningBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (blocked.isPaidGate) Icons.Outlined.WorkspacePremium else Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (blocked.isPaidGate) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.WarningInk,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = if (blocked.isPaidGate) "${blocked.title} (Pro)" else blocked.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SkripzoNeuTokens.InkPrimary
                )
                Text(
                    text = blocked.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SkripzoNeuTokens.InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkripzoNeuButton(
                        onClick = { blockedDecision = null },
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f).testTag("seo_gate_dismiss_btn")
                    ) {
                        Text("Close", fontWeight = FontWeight.SemiBold, color = SkripzoNeuTokens.InkPrimary)
                    }
                    if (blocked.isPaidGate) {
                        SkripzoNeuButton(
                            onClick = {
                                blockedDecision = null
                                onOpenPlans()
                            },
                            isAccent = true,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier.weight(1f).testTag("seo_gate_upgrade_btn")
                        ) {
                            Text("View Plans", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
internal fun SelectChannelCard(
    channels: List<CreatorChannelEntity>,
    selectedChannelId: String,
    onSelectChannel: (String) -> Unit,
    onAddChannel: () -> Unit
) {
    SkripzoNeuCard(
        cornerRadius = 22.dp,
        darkBlurPx = 26f,
        darkOffsetYPx = 8f,
        darkAlpha = 0.38f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("seo_hub_select_channel_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Select Channel",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary
                )
                Text(
                    text = "AI uses channel’s links & tone",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SkripzoNeuTokens.InkMuted
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                channels.forEach { ch ->
                    val selected = ch.id == selectedChannelId
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) SkripzoNeuTokens.EmeraldActive else Color(0xFFF6FBF9),
                        border = BorderStroke(
                            1.dp,
                            if (selected) SkripzoNeuTokens.EmeraldActive else Color(0xFFCCE0D8)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clickable(role = Role.RadioButton) { onSelectChannel(ch.id) }
                            .testTag("channel_chip_${ch.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) Color.White else SkripzoNeuTokens.InkPrimary,
                                maxLines = 1
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Dashed "+ Add" chip
                val dashColor = SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.72f)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFF5FBF8))
                        .drawBehind {
                            drawRoundRect(
                                color = dashColor,
                                cornerRadius = CornerRadius(999.dp.toPx(), 999.dp.toPx()),
                                style = Stroke(
                                    width = 1.2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                )
                            )
                        }
                        .clickable(role = Role.Button, onClick = onAddChannel)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("channel_chip_add_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SkripzoNeuTokens.EmeraldActive
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubSourcePill(
    label: String,
    active: Boolean,
    badge: String? = null,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .skripzoNeuShadow(cornerRadius = 20.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.34f)
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) SkripzoNeuTokens.EmeraldActive else com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.dp, if (active) SkripzoNeuTokens.EmeraldActive else Color(0xFFDCEAE4), RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (active) Color.White else SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (badge == "PRO") SkripzoNeuTokens.MintAccentSoft else SkripzoNeuTokens.WarningBg
                ) {
                    Icon(
                        imageVector = if (badge == "PRO") Icons.Outlined.WorkspacePremium else Icons.Outlined.Lock,
                        contentDescription = badge,
                        tint = if (badge == "PRO") SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.WarningInk,
                        modifier = Modifier.padding(3.dp).size(11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactHubChip(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0xFFEBF6F1),
        border = BorderStroke(1.dp, Color(0xFFCDE3DA)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 32.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
