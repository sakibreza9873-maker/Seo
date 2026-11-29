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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import kotlin.math.roundToInt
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiEngineConfig
import com.example.data.model.PlatformPreset
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafGlassBorderBrush
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioWizardStep

/**
 * Interactive 4-step horizontal stepper tab bar (1 Script -> 2 Setup -> 3 Outputs -> 4 Results).
 * Completed/unlocked steps are tappable so creators can jump back to edit anytime.
 */
@Composable
fun StudioStepIndicatorBar(
    currentStep: StudioWizardStep,
    highestUnlockedStep: StudioWizardStep,
    hasResultOrGenerating: Boolean,
    onSelectStep: (StudioWizardStep) -> Unit
) {
    val brandGradient = minesafBrandGradient()
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        color = if (isDark) Color(0x990D1424) else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioWizardStep.entries.forEachIndexed { idx, step ->
                    val isCurrent = step == currentStep
                    val isCompleted = step.stepIndex < currentStep.stepIndex ||
                        (step.stepIndex < highestUnlockedStep.stepIndex) ||
                        (step == StudioWizardStep.RESULTS && hasResultOrGenerating && !isCurrent)
                    val isAccessible = step.stepIndex <= highestUnlockedStep.stepIndex &&
                        (step != StudioWizardStep.RESULTS || hasResultOrGenerating)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = isAccessible) { onSelectStep(step) }
                            .padding(vertical = 4.dp)
                            .testTag("wizard_step_${step.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isCurrent) {
                                        Modifier.background(brandGradient)
                                    } else if (isCompleted) {
                                        Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                                    } else {
                                        Modifier
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCompleted && !isCurrent) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "${step.shortTitle} completed",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = step.numberLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = step.shortTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isAccessible -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (idx < StudioWizardStep.entries.lastIndex) {
                        val connectorFilled = step.stepIndex < highestUnlockedStep.stepIndex
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .then(
                                    if (connectorFilled) {
                                        Modifier.background(brandGradient)
                                    } else {
                                        Modifier.background(MaterialTheme.colorScheme.outline)
                                    }
                                )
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
}

private enum class ScriptIntakeTab(val label: String) {
    PASTE_LINK("Paste Link"),
    UPLOAD_VIDEO("Upload Video"),
    WRITE_SCRIPT("Write Script")
}

/**
 * Step 1: Smart Script Intake (Video Link, Upload Video -> Extract Spoken Script, or Script Editor).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptStepContent(
    studio: StudioUiState,
    pasteLinkEnabled: Boolean = true,
    pasteLinkLockMessage: String = "Paste Link script extraction is currently locked by Admin. Use Write / Paste Script or Upload Video below to continue.",
    onVideoLinkChange: (String) -> Unit,
    onExtractLink: () -> Unit,
    onUploadVideoClick: () -> Unit,
    onScriptChange: (String) -> Unit,
    onClearAll: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var intakeTab by remember { mutableStateOf(ScriptIntakeTab.PASTE_LINK) }
    val wordCount = remember(studio.scriptText) {
        studio.scriptText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val scriptReady = studio.scriptText.trim().length >= 10

    val glassInputColors = minesafGlassTextFieldColors()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MinesafSectionHeader(
            title = "Smart Script Intake",
            subtitle = "Paste a link, upload a clip, or write your video script",
            icon = Icons.Outlined.Description,
            stepBadge = "Step 1 of 4",
            trailing = {
                Surface(
                    color = if (scriptReady) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "$wordCount w • ${studio.scriptText.length} c",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (scriptReady) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        )

        // Clean Borderless Translucent 3-Tab Intake Switcher [ Paste Link | Upload Video | Write Script ]
        val isDarkIntake = LocalMinesafDarkTheme.current
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDarkIntake) 0.72f else 0.85f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ScriptIntakeTab.entries.forEach { tab ->
                    val selected = intakeTab == tab
                    val isLockedTab = tab == ScriptIntakeTab.PASTE_LINK && !pasteLinkEnabled
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            if (isLockedTab) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { intakeTab = tab }
                            .testTag("intake_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isLockedTab) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Locked",
                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    selected -> Color.White
                                    isLockedTab -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (intakeTab == ScriptIntakeTab.PASTE_LINK) {
            if (!pasteLinkEnabled) {
                // Admin-Locked State for Paste Link (keeps Write Script & Upload Video 1 tap away)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_link_locked_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = "Locked by Admin",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Paste Link Locked",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.error
                                    ) {
                                        Text(
                                            text = "LOCKED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = pasteLinkLockMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { intakeTab = ScriptIntakeTab.WRITE_SCRIPT },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("locked_switch_write_script_button")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Write / Paste Script", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    intakeTab = ScriptIntakeTab.UPLOAD_VIDEO
                                    onUploadVideoClick()
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("locked_switch_upload_video_button")
                            ) {
                                Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Video", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            } else {
                // Active Link Extractor Row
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
                                "YouTube, Shorts, or Instagram Reels link...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassInputColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_link_input")
                    )
                    Button(
                        onClick = onExtractLink,
                        enabled = !studio.isExtractingLink,
                        shape = RoundedCornerShape(14.dp),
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
                            Text("Extract")
                        }
                    }
                }

                // Clean Fallback Card when a link is restricted, private, or has no transcript
                AnimatedVisibility(visible = studio.linkExtractFailed && !studio.linkExtractFeedback.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_extract_fallback_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp)
                                )
                                Text(
                                    text = studio.linkExtractFeedback.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { intakeTab = ScriptIntakeTab.WRITE_SCRIPT },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("fallback_write_script_button")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Write / Paste Script", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        intakeTab = ScriptIntakeTab.UPLOAD_VIDEO
                                        onUploadVideoClick()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("fallback_upload_video_button")
                                ) {
                                    Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Upload Video", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Extraction Success Feedback Strip
                AnimatedVisibility(visible = !studio.linkExtractFailed && !studio.linkExtractFeedback.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_extract_success_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = studio.linkExtractFeedback.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        if (intakeTab == ScriptIntakeTab.UPLOAD_VIDEO) {
            // Upload Video -> Extract Spoken Script (Zero-Permission Photo Picker)
            OutlinedButton(
                onClick = onUploadVideoClick,
                enabled = !studio.isExtractingVideo,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("upload_video_script_button")
            ) {
                Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (studio.isExtractingVideo) "Extracting Spoken Script..." else "Upload Video → Extract Spoken Script",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            AnimatedVisibility(visible = studio.isExtractingVideo) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { studio.videoExtractProgress.coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Text(
                        text = "Temporary in-memory transcription only — clip is never stored.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Translucent Frosted Script Editor
        OutlinedTextField(
            value = studio.scriptText,
            onValueChange = onScriptChange,
            placeholder = { Text("Paste your video script, outline, or main talking points here (min 10 characters)...") },
            minLines = 6,
            maxLines = 10,
            shape = RoundedCornerShape(16.dp),
            colors = glassInputColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("script_editor_input")
        )

        // Compact Action Pills: Paste, Copy, Clear
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactPillButton(
                label = "Paste",
                icon = Icons.Outlined.ContentPaste,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (pasted.isNotBlank()) {
                        onScriptChange(pasted)
                        onToast("Script pasted.")
                    }
                }
            )
            CompactPillButton(
                label = "Copy",
                icon = Icons.Outlined.ContentCopy,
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
                onClick = onClearAll
            )
        }

        if (!scriptReady) {
            Text(
                text = "Add at least 10 characters of script or extract from a video, then tap Continue below.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Step 2: Platform Preset, Input/Output Language & Custom AI Model (MSR SEO / HOOK / Shorts / Verify).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupStepContent(
    studio: StudioUiState,
    engines: List<AiEngineConfig>,
    selectedEngine: AiEngineConfig,
    onEditScriptClick: () -> Unit,
    onSelectPlatform: (PlatformPreset) -> Unit,
    onOpenInputLang: () -> Unit,
    onOpenOutputLang: () -> Unit,
    onSelectEngine: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Compact tappable Script Preview Pill (jump back to Step 1 anytime)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onEditScriptClick)
                .testTag("wizard_edit_script_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Script Ready (${studio.scriptText.trim().length} chars)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = studio.scriptText.trim().replace("\n", " "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit Script",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MinesafSectionHeader(
                title = "Platform, Language & Engine",
                subtitle = "Tailor output tone, language, and MSR speed/quality",
                icon = Icons.Outlined.Memory,
                stepBadge = "Step 2 of 4"
            )

            Text(
                text = "Platform Preset",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlatformPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = studio.selectedPlatform == preset,
                        onClick = { onSelectPlatform(preset) },
                        label = { Text(preset.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("platform_${preset.name.lowercase()}")
                    )
                }
            }

            // Side-by-side Language Selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LanguageBoxSelector(
                    label = "Input Language",
                    value = studio.inputLanguage,
                    onClick = onOpenInputLang,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_language_selector")
                )
                LanguageBoxSelector(
                    label = "Output Language",
                    value = studio.outputLanguage,
                    onClick = onOpenOutputLang,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("output_language_selector")
                )
            }

            // Custom Admin-Configured AI Model Selector (2x2 Compact Bento Grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI Model",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val enabledCount = engines.count { it.enabled }
                Text(
                    text = "$enabledCount/${engines.size} Active • On-Device SEO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (engines.none { it.enabled }) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                engineRows.forEach { rowEngines ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowEngines.forEach { engine ->
                            val isDarkCard = LocalMinesafDarkTheme.current
                            val isEnabled = engine.enabled
                            val isSelected = isEnabled && engine.id == selectedEngine.id
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    !isEnabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkCard) 0.85f else 0.95f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                },
                                border = if (!isEnabled) {
                                    BorderStroke(0.65.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.38f))
                                } else {
                                    BorderStroke(
                                        width = if (isSelected) 1.15.dp else 0.65.dp,
                                        brush = minesafGlassBorderBrush(isDark = isDarkCard, highlighted = isSelected)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 114.dp)
                                    .alpha(if (isEnabled) 1f else 0.68f)
                                    .clip(RoundedCornerShape(14.dp))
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
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    // Full-width single-line model name row so MSR SEO / HOOK / Shorts / Verify never truncate
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isEnabled) Color(0xFF34D399) else Color(0xFFF87171)
                                                )
                                        )
                                        Text(
                                            text = engine.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                !isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Visible,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    // Status & Mode Badges Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isEnabled) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                            ) {
                                                Text(
                                                    text = if (isSelected) "Active" else "Ready",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.errorContainer
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Lock,
                                                        contentDescription = "Disabled model",
                                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = "Disabled",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = when {
                                                !isEnabled -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                                isSelected -> MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            }
                                        ) {
                                            Text(
                                                text = if (isEnabled) engine.badge else "Offline",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onErrorContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = if (isEnabled) engine.description else engine.effectiveDisabledReason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                        maxLines = 2,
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
    }
}

/**
 * Step 3: Selective SEO Output Toggles, Interactive 1-50 Hashtag Slider & Pre-Flight Summary.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OutputsStepContent(
    studio: StudioUiState,
    selectedEngine: AiEngineConfig,
    isAdFree: Boolean = false,
    rewardedAdEnabled: Boolean = true,
    onToggleTitle: () -> Unit,
    onToggleDescription: () -> Unit,
    onToggleHashtags: () -> Unit,
    onToggleKeywords: () -> Unit,
    onSelectHashtagCount: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MinesafSectionHeader(
                title = "Generate Only What You Need",
                subtitle = "Toggle individual on-device SEO assets & hashtag count",
                icon = Icons.Outlined.Tune,
                stepBadge = "Step 3 of 4"
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = studio.toggleTitle,
                    onClick = onToggleTitle,
                    label = { Text("Title") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("toggle_title")
                )
                FilterChip(
                    selected = studio.toggleDescription,
                    onClick = onToggleDescription,
                    label = { Text("Description") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("toggle_description")
                )
                FilterChip(
                    selected = studio.toggleHashtags,
                    onClick = onToggleHashtags,
                    label = { Text("Hashtags") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("toggle_hashtags")
                )
                FilterChip(
                    selected = studio.toggleKeywords,
                    onClick = onToggleKeywords,
                    label = { Text("Keywords / Tags") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("toggle_keywords")
                )
            }

            // Interactive 1-to-50 Hashtag Slider (smooth single-control replacement for multi-button chips)
            AnimatedVisibility(visible = studio.toggleHashtags) {
                val safeCount = studio.hashtagCount.coerceIn(1, 50)
                val isDarkSlider = LocalMinesafDarkTheme.current
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDarkSlider) 0.68f else 0.80f),
                    border = BorderStroke(0.65.dp, minesafGlassBorderBrush(isDark = isDarkSlider, highlighted = false)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Hashtag Count",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "$safeCount / 50",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                        .testTag("hashtag_slider_value_badge")
                                )
                            }
                        }

                        Slider(
                            value = safeCount.toFloat(),
                            onValueChange = { raw ->
                                val stepped = raw.roundToInt().coerceIn(1, 50)
                                if (stepped != studio.hashtagCount) {
                                    onSelectHashtagCount(stepped)
                                }
                            },
                            valueRange = 1f..50f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hashtag_count_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "1",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Topic & Platform Aligned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = "50",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Compact Pre-Flight Generation Summary Strip (borderless translucent glass)
        val isDarkSummary = LocalMinesafDarkTheme.current
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDarkSummary) 0.65f else 0.78f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Ready to Generate",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${studio.selectedPlatform.label} • ${studio.outputLanguage} • ${selectedEngine.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        isAdFree -> "Ad-Free Pro Active • Runs locally on-device with ${selectedEngine.displayName} with zero ads."
                        rewardedAdEnabled -> "Free Tier • Watch a short ad to generate unlimited local SEO packs, or upgrade in Plans for 100% Ad-Free."
                        else -> "Runs locally on-device with ${selectedEngine.displayName} (no text API key required)."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Sticky Wizard Navigation Footer Bar for Steps 1, 2, and 3 ("Back" + "Continue" / "Generate Assets").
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
    val isDark = LocalMinesafDarkTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) Color(0xB8080D18) else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
            .navigationBarsPadding()
            .padding(bottom = 58.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(minesafSpecularTopHighlight(isDark))
        )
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
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wizard_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("Back", style = MaterialTheme.typography.labelLarge)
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
                StudioWizardStep.PLATFORM_ENGINE -> {
                    MinesafGradientButton(
                        text = if (selectedEngine.enabled) "Continue to Outputs" else "All Models Disabled",
                        leadingIcon = if (selectedEngine.enabled) Icons.AutoMirrored.Outlined.ArrowForward else Icons.Outlined.Lock,
                        enabled = selectedEngine.enabled,
                        height = 48.dp,
                        onClick = onContinueOrGenerate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wizard_continue_button")
                    )
                }
                StudioWizardStep.OUTPUTS -> {
                    MinesafGradientButton(
                        text = when {
                            !selectedEngine.enabled -> "Selected Model Disabled"
                            isAdFree -> "Generate SEO Assets (Ad-Free)"
                            rewardedAdEnabled -> "Watch Ad & Generate SEO"
                            else -> "Generate SEO Assets"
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

/**
 * Clean Generation Progress Card shown on Step 4 while AI assets are being generated.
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
                modifier = Modifier.size(26.dp),
                strokeWidth = 2.8.dp,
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
                    .height(22.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.70f)
                    .height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }

        Text(
            text = "Once ready, the Local SEO Refinement Bar will open automatically so you can tune any section.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.72f else 0.85f),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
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
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.72f else 0.85f),
        border = BorderStroke(0.65.dp, minesafGlassBorderBrush(isDark)),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
