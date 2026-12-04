package com.example.ui.studio

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.OnDeviceVideoTranscriber
import com.example.data.model.AiEngineConfig
import com.example.data.model.PlatformPreset
import com.example.data.model.StudioControlsConfig
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioWizardStep
import kotlin.math.roundToInt

private const val SCRIPT_MAX_CHARS = 5000

private enum class ScriptIntakeTab(val label: String) {
    PASTE_LINK("Paste Link"),
    UPLOAD_VIDEO("Upload Video"),
    WRITE_SCRIPT("Write Script")
}

/**
 * Viewport-Optimized Zero-Scroll Smart Script Intake (Google / YouTube Studio inspired).
 * The script editor dynamically fills available screen height so there is zero page scrolling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptStepContent(
    studio: StudioUiState,
    selectedEngine: AiEngineConfig,
    pasteLinkEnabled: Boolean = true,
    uploadVideoEnabled: Boolean = true,
    pasteLinkLockMessage: String = "Paste Link script extraction is currently locked by Admin. Use Write Script or Upload Video below to continue.",
    onVideoLinkChange: (String) -> Unit,
    onExtractLink: () -> Unit,
    onUploadVideoClick: () -> Unit,
    onScriptChange: (String) -> Unit,
    onClearAll: () -> Unit,
    onCustomizeDefaults: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var intakeTab by remember { mutableStateOf(ScriptIntakeTab.PASTE_LINK) }
    val wordCount = remember(studio.scriptText) {
        studio.scriptText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val scriptReady = studio.scriptText.trim().length >= 10
    val glassInputColors = minesafGlassTextFieldColors()

    val tabs = remember(pasteLinkEnabled, uploadVideoEnabled) {
        ScriptIntakeTab.entries.map { tab ->
            val locked = (tab == ScriptIntakeTab.PASTE_LINK && !pasteLinkEnabled) ||
                (tab == ScriptIntakeTab.UPLOAD_VIDEO && !uploadVideoEnabled)
            MinesafTabSpec(
                key = tab.name,
                label = if (locked) "${tab.label} 🔒" else tab.label,
                testTag = "intake_tab_${tab.name.lowercase()}",
                isLocked = locked
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Crisp Google / YouTube Underline Tab Bar
        MinesafUnderlineTabBar(
            tabs = tabs,
            selectedKey = intakeTab.name,
            onSelect = { key ->
                ScriptIntakeTab.entries.firstOrNull { it.name == key }?.let { intakeTab = it }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Mode 1: Paste Link inline extractor
            if (intakeTab == ScriptIntakeTab.PASTE_LINK) {
                if (!pasteLinkEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paste_link_locked_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Locked by Admin",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = pasteLinkLockMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { intakeTab = ScriptIntakeTab.WRITE_SCRIPT },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("locked_switch_write_script_button")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Write Script", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        intakeTab = ScriptIntakeTab.UPLOAD_VIDEO
                                        onUploadVideoClick()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("locked_switch_upload_video_button")
                                ) {
                                    Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Upload Video", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = studio.videoLinkInput,
                            onValueChange = onVideoLinkChange,
                            placeholder = {
                                Text(
                                    text = "Paste YouTube, Shorts, or Reels link...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = glassInputColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_link_input")
                        )
                        Button(
                            onClick = onExtractLink,
                            enabled = !studio.isExtractingLink,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("extract_link_button")
                        ) {
                            if (studio.isExtractingLink) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text("Extract", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    AnimatedVisibility(visible = studio.linkExtractFailed && !studio.linkExtractFeedback.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("link_extract_fallback_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = studio.linkExtractFeedback.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { intakeTab = ScriptIntakeTab.WRITE_SCRIPT },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(36.dp)
                                            .testTag("fallback_write_script_button")
                                    ) {
                                        Text("Write Script", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            intakeTab = ScriptIntakeTab.UPLOAD_VIDEO
                                            onUploadVideoClick()
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(36.dp)
                                            .testTag("fallback_upload_video_button")
                                    ) {
                                        Text("Upload Video", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = !studio.linkExtractFailed && !studio.linkExtractFeedback.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("link_extract_success_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = studio.linkExtractFeedback.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Mode 2: Upload Video inline bar
            if (intakeTab == ScriptIntakeTab.UPLOAD_VIDEO) {
                if (!uploadVideoEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Upload Video transcription is temporarily disabled by Admin. Use Write Script below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else {
                    val deviceCapacity = remember(context) {
                        OnDeviceVideoTranscriber.assessDeviceCapacity(context)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("on_device_video_capacity_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // 100% On-Device header + dynamic phone tier pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhoneAndroid,
                                            contentDescription = "On-Device",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "100% On-Device • Offline",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = "${deviceCapacity.tierLabel} (${deviceCapacity.totalRamGb} GB RAM)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Clear 3-metric device safe limits row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Max ${deviceCapacity.maxDurationMinutes} min",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Per video",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "${studio.videosExtractedThisSession}/${deviceCapacity.safeBatchVideos} videos",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Safe session",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "≤ ${deviceCapacity.maxFileSizeMb} MB",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Max file",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onUploadVideoClick,
                                enabled = !studio.isExtractingVideo,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("upload_video_script_button")
                            ) {
                                Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (studio.isExtractingVideo) "Extracting On-Device..." else "Pick Video & Extract Script (On-Device)",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            AnimatedVisibility(visible = studio.isExtractingVideo) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (studio.videoExtractStage.isNotBlank()) {
                                        Text(
                                            text = studio.videoExtractStage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { studio.videoExtractProgress.coerceIn(0.08f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                            }

                            if (!studio.isExtractingVideo) {
                                val helperNote = if (studio.videosExtractedThisSession >= deviceCapacity.safeBatchVideos) {
                                    "Safe session count reached (${deviceCapacity.safeBatchVideos} videos). Keep extra clips short (${deviceCapacity.recommendedRangeLabel}) for smooth performance."
                                } else {
                                    "Smoothly handles up to ${deviceCapacity.safeBatchVideos} videos (${deviceCapacity.recommendedRangeLabel} ideal) directly on your phone — no server or API needed."
                                }
                                Text(
                                    text = helperNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Flexible Script Editor Card filling remaining viewport height cleanly (Zero page scroll!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Editor Top Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Video Script / Talking Points",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = if (scriptReady) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (scriptReady) "Ready • ${wordCount}w" else "Draft",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (scriptReady) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)

                    // Multi-line Editor expands dynamically to available space
                    OutlinedTextField(
                        value = studio.scriptText,
                        onValueChange = { onScriptChange(it.take(SCRIPT_MAX_CHARS)) },
                        placeholder = {
                            Text(
                                text = "Paste or write your video script, outline, or main talking points here...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        shape = RoundedCornerShape(0.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("script_editor_input")
                    )

                    HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)

                    // Integrated Editor Utility Footer (Paste / Copy / Clear + Char Counter)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactPillButton(
                                label = "Paste",
                                icon = Icons.Outlined.ContentPaste,
                                testTag = "script_paste_chip",
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (pasted.isNotBlank()) {
                                        onScriptChange(pasted.take(SCRIPT_MAX_CHARS))
                                        onToast("Script pasted.")
                                    }
                                }
                            )
                            CompactPillButton(
                                label = "Copy",
                                icon = Icons.Outlined.ContentCopy,
                                testTag = "script_copy_chip",
                                onClick = {
                                    if (studio.scriptText.isNotBlank()) {
                                        copyTextToClipboard(context, "Script", studio.scriptText)
                                        onToast("Script copied.")
                                    }
                                }
                            )
                            CompactPillButton(
                                label = "Clear",
                                icon = Icons.Outlined.Clear,
                                testTag = "script_clear_chip",
                                onClick = onClearAll
                            )
                        }

                        Text(
                            text = "${studio.scriptText.length}/$SCRIPT_MAX_CHARS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (studio.scriptText.length >= SCRIPT_MAX_CHARS) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("script_char_counter")
                        )
                    }
                }
            }

            // Sleek 1-Line Active Preset Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = scriptReady, onClick = onCustomizeDefaults)
                    .testTag("studio_defaults_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${studio.selectedPlatform.label} • ${studio.outputLanguage} • ${selectedEngine.displayName} • ${studio.hashtagCount} Tags",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (scriptReady) {
                        Text(
                            text = "Setup ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact Zero-Scroll Studio Setup & Outputs Pane (YouTube Studio / Fluent 2 inspired).
 * Fits Platform, Languages, 4 MSR AI Models, 4 SEO Output toggles, and 1-to-50 Hashtag Slider cleanly on screen.
 */
@Composable
fun SetupAndOutputsContent(
    studio: StudioUiState,
    engines: List<AiEngineConfig>,
    selectedEngine: AiEngineConfig,
    studioControls: StudioControlsConfig = StudioControlsConfig(),
    isAdFree: Boolean = false,
    rewardedAdEnabled: Boolean = true,
    onEditScriptClick: () -> Unit,
    onSelectPlatform: (PlatformPreset) -> Unit,
    onOpenInputLang: () -> Unit,
    onOpenOutputLang: () -> Unit,
    onSelectEngine: (String) -> Unit,
    onToggleTitle: () -> Unit,
    onToggleDescription: () -> Unit,
    onToggleHashtags: () -> Unit,
    onToggleKeywords: () -> Unit,
    onSelectHashtagCount: (Int) -> Unit
) {
    val enabledEngineCount = remember(engines) { engines.count { it.enabled } }
    val selectedOutputCount = remember(
        studio.toggleTitle,
        studio.toggleDescription,
        studio.toggleHashtags,
        studio.toggleKeywords,
        studioControls
    ) {
        listOf(
            studio.toggleTitle && studioControls.allowTitleOutput,
            studio.toggleDescription && studioControls.allowDescriptionOutput,
            studio.toggleHashtags && studioControls.allowHashtagsOutput,
            studio.toggleKeywords && studioControls.allowKeywordsOutput
        ).count { it }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Sleek 1-Line Script Ready Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onEditScriptClick)
                .testTag("wizard_edit_script_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Script (${studio.scriptText.trim().length}c)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "• ${studio.scriptText.trim().replace("\n", " ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit Script",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // 2. Platform & Language Card (Ultra-Compact)
        MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Platform & Language",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = studio.selectedPlatform.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = studio.selectedPlatform == preset,
                        onClick = { onSelectPlatform(preset) },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("platform_${preset.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LanguageBoxSelector(
                    label = "Input",
                    value = studio.inputLanguage,
                    onClick = onOpenInputLang,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_language_selector")
                )
                LanguageBoxSelector(
                    label = "Output",
                    value = studio.outputLanguage,
                    onClick = onOpenOutputLang,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("output_language_selector")
                )
            }
        }

        // 3. AI Model 2x2 Selector Card (Sleek Fluent Tiles)
        MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI Model",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$enabledEngineCount/${engines.size} Active",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (engines.none { it.enabled }) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "All AI models are currently disabled by Admin. Please check back shortly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            val engineRows = remember(engines) { engines.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                engineRows.forEach { rowEngines ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowEngines.forEach { engine ->
                            val isEnabled = engine.enabled
                            val isSelected = isEnabled && engine.id == selectedEngine.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    !isEnabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 0.75.dp,
                                    color = when {
                                        !isEnabled -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .alpha(if (isEnabled) 1f else 0.65f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .semantics {
                                        contentDescription = if (isEnabled) {
                                            "${engine.displayName}, ${if (isSelected) "selected" else "available"}"
                                        } else {
                                            "${engine.displayName}, disabled. ${engine.effectiveDisabledReason}"
                                        }
                                        stateDescription = if (isEnabled) {
                                            if (isSelected) "Selected" else "Enabled"
                                        } else {
                                            "Disabled"
                                        }
                                    }
                                    .clickable { onSelectEngine(engine.id) }
                                    .testTag("engine_${engine.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isEnabled) Color(0xFF059669) else Color(0xFFDC2626))
                                        )
                                        Text(
                                            text = engine.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!isEnabled) {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = "Disabled",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isEnabled) engine.badge else engine.effectiveDisabledReason,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowEngines.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 4. SEO Outputs & 1-to-50 Hashtag Slider Card (Single Compact Card)
        MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SEO Outputs & Hashtags",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$selectedOutputCount/4 Selected",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            // Sleek single-row 4-chip output toggle bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutputToggleChip(
                    label = if (studioControls.allowTitleOutput) "Title" else "Locked",
                    selected = studio.toggleTitle && studioControls.allowTitleOutput,
                    enabled = studioControls.allowTitleOutput,
                    testTag = "toggle_title",
                    onClick = onToggleTitle,
                    modifier = Modifier.weight(1f)
                )
                OutputToggleChip(
                    label = if (studioControls.allowDescriptionOutput) "Desc" else "Locked",
                    selected = studio.toggleDescription && studioControls.allowDescriptionOutput,
                    enabled = studioControls.allowDescriptionOutput,
                    testTag = "toggle_description",
                    onClick = onToggleDescription,
                    modifier = Modifier.weight(1f)
                )
                OutputToggleChip(
                    label = if (studioControls.allowHashtagsOutput) "Tags" else "Locked",
                    selected = studio.toggleHashtags && studioControls.allowHashtagsOutput,
                    enabled = studioControls.allowHashtagsOutput,
                    testTag = "toggle_hashtags",
                    onClick = onToggleHashtags,
                    modifier = Modifier.weight(1f)
                )
                OutputToggleChip(
                    label = if (studioControls.allowKeywordsOutput) "Keys" else "Locked",
                    selected = studio.toggleKeywords && studioControls.allowKeywordsOutput,
                    enabled = studioControls.allowKeywordsOutput,
                    testTag = "toggle_keywords",
                    onClick = onToggleKeywords,
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(visible = studio.toggleHashtags && studioControls.allowHashtagsOutput) {
                val minH = studioControls.safeMinHashtags
                val maxH = studioControls.safeMaxHashtags
                val safeCount = studio.hashtagCount.coerceIn(minH, maxH)
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hashtag Count ($minH–$maxH)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$safeCount Tags",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                                    .testTag("hashtag_slider_value_badge")
                            )
                        }
                    }
                    if (maxH > minH) {
                        Slider(
                            value = safeCount.toFloat(),
                            onValueChange = { raw ->
                                val stepped = raw.roundToInt().coerceIn(minH, maxH)
                                if (stepped != studio.hashtagCount) {
                                    onSelectHashtagCount(stepped)
                                }
                            },
                            valueRange = minH.toFloat()..maxH.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hashtag_count_slider")
                        )
                    }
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
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 1.25.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .heightIn(min = 42.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean Docked Contextual Action Bar sitting directly above the docked Bottom Navigation Bar.
 */
@Composable
fun StudioWizardBottomBar(
    currentStep: StudioWizardStep,
    canContinueStep1: Boolean,
    hasAnyOutputSelected: Boolean,
    selectedEngine: AiEngineConfig,
    isGenerating: Boolean,
    isAdFree: Boolean = false,
    rewardedAdEnabled: Boolean = true,
    onBack: () -> Unit,
    onContinueOrGenerate: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentStep != StudioWizardStep.SCRIPT) {
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("wizard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Back", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }

                when (currentStep) {
                    StudioWizardStep.SCRIPT -> {
                        MinesafGradientButton(
                            text = "Continue to Setup",
                            leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                            enabled = true,
                            height = 48.dp,
                            onClick = onContinueOrGenerate,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (canContinueStep1) 1f else 0.72f)
                                .testTag("wizard_continue_button")
                        )
                    }
                    StudioWizardStep.PLATFORM_ENGINE,
                    StudioWizardStep.OUTPUTS -> {
                        MinesafGradientButton(
                            text = when {
                                !selectedEngine.enabled -> "Model Disabled"
                                isAdFree -> "Generate SEO Pack"
                                rewardedAdEnabled -> "Watch Ad & Generate"
                                else -> "Generate SEO Pack"
                            },
                            leadingIcon = Icons.Outlined.AutoAwesome,
                            enabled = selectedEngine.enabled && hasAnyOutputSelected && !isGenerating,
                            isLoading = isGenerating,
                            loadingText = "Generating...",
                            height = 48.dp,
                            onClick = onContinueOrGenerate,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("generate_assets_button")
                        )
                    }
                    StudioWizardStep.RESULTS -> Unit
                }
            }
        }
    }
}

/**
 * Clean Generation Progress Card shown while on-device SEO assets are being prepared.
 */
@Composable
fun StudioGenerationProgressCard(
    engineName: String,
    stageLabel: String
) {
    val transition = rememberInfiniteTransition(label = "gen_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "gen_shimmer_alpha"
    )
    MinesafCard(showTopAccentStrip = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.6.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Generating with $engineName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stageLabel.ifBlank { "Analyzing script topic, N-grams & search intent locally..." },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
        )

        Column(
            modifier = Modifier.alpha(alpha),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(20.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.70f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }

        Text(
            text = "Once ready, tap 'Refine with AI... ▲' at the bottom anytime to polish outputs or audit your script.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactPillButton(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LanguageBoxSelector(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(7.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
