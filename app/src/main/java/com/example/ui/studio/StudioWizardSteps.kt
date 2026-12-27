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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.core.DeviceUtils
import com.example.core.OnDeviceVideoTranscriber
import com.example.data.ai.LocalMetadataGenerator
import com.example.data.model.AiEngineConfig
import com.example.data.model.PlatformPreset
import com.example.data.model.PolicyViolationAlert
import com.example.data.model.ScriptAnalysisResult
import com.example.data.model.StudioControlsConfig
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.components.TtsListenIconButton
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioWizardStep
import kotlin.math.roundToInt

private const val SCRIPT_MAX_CHARS = OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS

private val SkripzoMicIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SkripzoMicIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(
        fill = SolidColor(Color.Black),
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(12f, 14f)
        curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
        verticalLineTo(5f)
        curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
        curveTo(10.34f, 2f, 9f, 3.34f, 9f, 5f)
        verticalLineTo(11f)
        curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
        close()
        moveTo(17f, 11f)
        curveTo(17f, 13.76f, 14.76f, 16f, 12f, 16f)
        curveTo(9.24f, 16f, 7f, 13.76f, 7f, 11f)
        horizontalLineTo(5f)
        curveTo(5f, 14.53f, 7.61f, 17.43f, 11f, 17.92f)
        verticalLineTo(21f)
        horizontalLineTo(13f)
        verticalLineTo(17.92f)
        curveTo(16.39f, 17.43f, 19f, 14.53f, 19f, 11f)
        horizontalLineTo(17f)
        close()
    }.build()
}

private val SkripzoMicStopIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SkripzoMicStopIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(
        fill = SolidColor(Color.Black)
    ) {
        moveTo(7f, 7f)
        horizontalLineTo(17f)
        verticalLineTo(17f)
        horizontalLineTo(7f)
        close()
    }.build()
}

private val SkripzoAudioFileIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SkripzoAudioFileIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(
        fill = SolidColor(Color.Black)
    ) {
        moveTo(14f, 2f)
        horizontalLineTo(6f)
        curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
        verticalLineTo(20f)
        curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
        horizontalLineTo(18f)
        curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
        verticalLineTo(8f)
        lineTo(14f, 2f)
        close()
        moveTo(13f, 9f)
        verticalLineTo(3.5f)
        lineTo(18.5f, 9f)
        horizontalLineTo(13f)
        close()
        moveTo(11f, 13f)
        verticalLineTo(17.5f)
        curveTo(11f, 18.88f, 9.88f, 20f, 8.5f, 20f)
        curveTo(7.12f, 20f, 6f, 18.88f, 6f, 17.5f)
        curveTo(6f, 16.12f, 7.12f, 15f, 8.5f, 15f)
        curveTo(9.06f, 15f, 9.58f, 15.19f, 10f, 15.5f)
        verticalLineTo(11f)
        horizontalLineTo(15f)
        verticalLineTo(13f)
        horizontalLineTo(11f)
        close()
    }.build()
}

private enum class ScriptIntakeTab(val label: String) {
    UPLOAD_VIDEO("Media Extractor"),
    WRITE_SCRIPT("Write Script"),
    SCRIPT_CHECK("RankIQ")
}

private enum class UploadMediaSubMode {
    AUDIO_FILE,
    VIDEO_FILE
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
    uploadVideoEnabled: Boolean = true,
    scriptAnalysis: ScriptAnalysisResult? = null,
    isAnalyzingScript: Boolean = false,
    onAnalyzeScript: (String?) -> Unit = {},
    onUploadVideoClick: () -> Unit,
    onSelectAudioClick: () -> Unit = {},
    onRetryMediaExtraction: () -> Unit = {},
    onClearSelectedAudio: () -> Unit = {},
    onToggleMicDictation: () -> Unit = {},
    onOpenInputLanguagePicker: () -> Unit = {},
    onScriptChange: (String) -> Unit,
    onClearAll: () -> Unit,
    onCustomizeDefaults: () -> Unit,
    onOpenTeleprompter: () -> Unit = {},
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var intakeTab by remember { mutableStateOf(ScriptIntakeTab.UPLOAD_VIDEO) }
    var uploadSubMode by remember { mutableStateOf(UploadMediaSubMode.AUDIO_FILE) }
    val wordCount = remember(studio.scriptText) {
        studio.scriptText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val scriptReady = studio.scriptText.trim().length >= 10
    val glassInputColors = minesafGlassTextFieldColors()

    val tabs = remember(uploadVideoEnabled) {
        ScriptIntakeTab.entries.map { tab ->
            val locked = tab == ScriptIntakeTab.UPLOAD_VIDEO && !uploadVideoEnabled
            val tabLabel = if (locked) "${tab.label} 🔒" else tab.label
            MinesafTabSpec(
                key = tab.name,
                label = tabLabel,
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
            if (intakeTab == ScriptIntakeTab.SCRIPT_CHECK) {
                ScriptIntelligenceAnalyzerSubTabContent(
                    currentStudioScript = studio.scriptText,
                    analysis = scriptAnalysis,
                    isAnalyzing = isAnalyzingScript,
                    onAnalyze = onAnalyzeScript,
                    onUseAnalyzedScriptInStudio = { updatedScript ->
                        onScriptChange(updatedScript)
                        onToast("Script synced to Studio editor.")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {

                // Upload Media (Two Side-by-Side Cards: Left = Audio File | Right = Video File, up to 1 GB)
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
                                    text = "Media upload transcription is temporarily disabled by Admin. Use Write Script or Mic dictation below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    } else {
                        val isBusyExtracting = studio.isExtractingAudio || studio.isExtractingVideo
                        val activeAudio = studio.selectedAudioFile
                        val activeVideo = studio.selectedVideoFile
                        val activeMedia = activeAudio ?: activeVideo
                        val isAudioSelected = activeAudio != null
                        val isVideoSelected = activeVideo != null && activeAudio == null
                        val statusNote = (studio.audioExtractStatusNote ?: studio.videoExtractStatusNote).orEmpty().trim()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("on_device_video_capacity_card"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Two Clean Side-by-Side Upload Cards (Left: Audio File | Right: Video File)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left Card: Audio File (MP3, WAV, M4A, AAC, OGG • Up to 1 GB)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isAudioSelected || studio.isExtractingAudio) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isAudioSelected || studio.isExtractingAudio) 1.5.dp else 1.dp,
                                        color = if (isAudioSelected || studio.isExtractingAudio) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !isBusyExtracting) {
                                            uploadSubMode = UploadMediaSubMode.AUDIO_FILE
                                            onSelectAudioClick()
                                        }
                                        .testTag("select_audio_file_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = SkripzoAudioFileIcon,
                                                    contentDescription = "Audio File",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Audio File",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "MP3 • WAV • Up to 1 GB",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Right Card: Video File (MP4, MOV, MKV • Up to 1 GB)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isVideoSelected || studio.isExtractingVideo) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isVideoSelected || studio.isExtractingVideo) 1.5.dp else 1.dp,
                                        color = if (isVideoSelected || studio.isExtractingVideo) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !isBusyExtracting) {
                                            uploadSubMode = UploadMediaSubMode.VIDEO_FILE
                                            onUploadVideoClick()
                                        }
                                        .testTag("upload_video_script_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.VideoFile,
                                                    contentDescription = "Video File",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Video File",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "MP4 • MOV • Up to 1 GB",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Clean Single-Row Selected File Pill with Quick Replace & Remove (X) Controls
                            AnimatedVisibility(visible = activeMedia != null) {
                                activeMedia?.let { media ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (media.isValid && !studio.mediaExtractFailed) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                        } else if (!media.isValid) {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        },
                                        border = BorderStroke(
                                            0.75.dp,
                                            if (media.isValid && !studio.mediaExtractFailed) {
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                            } else if (!media.isValid) {
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("selected_audio_metadata_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    !media.isValid -> Icons.Outlined.ReportProblem
                                                    isAudioSelected -> SkripzoAudioFileIcon
                                                    else -> Icons.Outlined.VideoFile
                                                },
                                                contentDescription = null,
                                                tint = if (media.isValid) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = media.fileName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = "${media.extension} • ${media.durationLabel} • ${media.sizeLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    maxLines = 1
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (isAudioSelected) onSelectAudioClick() else onUploadVideoClick()
                                                },
                                                enabled = !isBusyExtracting,
                                                modifier = Modifier.testTag("replace_selected_media_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Refresh,
                                                    contentDescription = "Replace File",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = onClearSelectedAudio,
                                                enabled = !isBusyExtracting,
                                                modifier = Modifier.testTag("clear_selected_audio_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Clear,
                                                    contentDescription = "Remove File",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Honest Error + Retry Card (Never fabricates fake transcripts)
                            AnimatedVisibility(
                                visible = !isBusyExtracting && studio.mediaExtractFailed && !studio.mediaExtractError.isNullOrBlank()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("media_extract_error_card")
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
                                                imageVector = Icons.Outlined.ReportProblem,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = studio.mediaExtractError.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            if (activeMedia?.isValid == true) {
                                                Button(
                                                    onClick = onRetryMediaExtraction,
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("media_extract_retry_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Refresh,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (studio.mediaNeedsSpeechPermission) "Allow & Retry" else "Retry",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    intakeTab = ScriptIntakeTab.WRITE_SCRIPT
                                                    onToggleMicDictation()
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("media_fallback_mic_button")
                                            ) {
                                                Text("Mic", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(
                                                onClick = { intakeTab = ScriptIntakeTab.WRITE_SCRIPT },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("media_fallback_write_button")
                                            ) {
                                                Text("Write Script", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            // Brief Mint Breeze confirmation note when extraction succeeds
                            AnimatedVisibility(visible = !isBusyExtracting && !studio.mediaExtractFailed && statusNote.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("media_extract_success_note")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                            text = statusNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Flexible Script Editor Card filling remaining viewport height cleanly (Zero page scroll!)
                val isAnyScriptProcessing = studio.isExtractingAudio || studio.isExtractingVideo
                val activeScriptProcessTitle = when {
                    studio.isExtractingAudio -> "Media Audio Extraction"
                    studio.isExtractingVideo -> "Media Video Extraction"
                    else -> "Preparing Your Script"
                }
                val activeScriptProcessStage = when {
                    studio.isExtractingAudio -> studio.audioExtractStage.ifBlank {
                        "Decoding & transcribing ${studio.selectedAudioFile?.fileName ?: "audio file"}..."
                    }
                    studio.isExtractingVideo -> studio.videoExtractStage.ifBlank {
                        "Decoding & transcribing ${studio.selectedVideoFile?.fileName ?: "video file"}..."
                    }
                    else -> "Formatting chronological script..."
                }
                val activeScriptProgress = when {
                    studio.isExtractingAudio -> studio.audioExtractProgress
                    studio.isExtractingVideo -> studio.videoExtractProgress
                    else -> 0f
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (studio.isMicListening || isAnyScriptProcessing) 1.5.dp else 1.dp,
                        color = if (studio.isMicListening || isAnyScriptProcessing) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Editor Top Header Bar with Language Selector + Live Mic Voice Dictation Button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Video Script",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Surface(
                                    color = when {
                                        isAnyScriptProcessing -> MaterialTheme.colorScheme.primaryContainer
                                        scriptReady -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isAnyScriptProcessing -> "Extracting..."
                                            scriptReady -> "Ready • ${wordCount}w"
                                            else -> "Draft"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isAnyScriptProcessing -> MaterialTheme.colorScheme.primary
                                            scriptReady -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }

                                // Source Type Indicator Badge (Audio Script / Video Script / Mic/Speech / Media/Manual)
                                val activeSourceType = when {
                                    studio.isMicListening -> "Mic/Speech"
                                    studio.scriptSourceType.isNotBlank() -> studio.scriptSourceType
                                    else -> "Media/Manual"
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                    modifier = Modifier.testTag("script_source_type_badge")
                                ) {
                                    Text(
                                        text = activeSourceType,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Listen TTS + Teleprompter + Language pill + Mic Dictation Toggle Button
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (studio.scriptText.isNotBlank()) {
                                    TtsListenIconButton(
                                        utteranceKey = "create_script_editor",
                                        text = studio.scriptText,
                                        languageLabel = if (studio.inputLanguage == "Auto-Detect") studio.outputLanguage else studio.inputLanguage,
                                        isPublicSeoField = false,
                                        selfVerified = true,
                                        onBlockedByScanIq = { onToast(it.message) },
                                        onStatusMessage = onToast,
                                        contentDescription = "Listen to Script"
                                    )
                                    IconButton(
                                        onClick = onOpenTeleprompter,
                                        modifier = Modifier.testTag("script_open_teleprompter_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PictureInPictureAlt,
                                            contentDescription = "Send Script to Teleprompter",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 32.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(onClick = onOpenInputLanguagePicker)
                                        .testTag("script_mic_language_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Language,
                                            contentDescription = "Dictation Language",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (studio.inputLanguage == "Auto-Detect") "Auto Lang" else studio.inputLanguage,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (studio.isMicListening) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 34.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(enabled = !isAnyScriptProcessing, onClick = onToggleMicDictation)
                                        .testTag("write_script_mic_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (studio.isMicListening) SkripzoMicStopIcon else SkripzoMicIcon,
                                            contentDescription = if (studio.isMicListening) "Stop Mic Dictation" else "Start Mic Dictation",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (studio.isMicListening) "Stop Mic" else "Mic",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)

                        // Live Voice Dictation Listening Feedback Banner
                        AnimatedVisibility(visible = studio.isMicListening) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mic_listening_feedback_banner")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = SkripzoMicIcon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = studio.micStatusLabel.ifBlank { "Listening... Speak your script aloud" },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "Tap Stop when done",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (studio.micPartialTranscript.isNotBlank()) {
                                        Text(
                                            text = "“${studio.micPartialTranscript}”",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        val livePolicyAlerts = remember(studio.scriptText) {
                            LocalMetadataGenerator.scanScriptPolicyViolations(studio.scriptText)
                        }
                        var selectedPolicyAlert by remember { mutableStateOf<PolicyViolationAlert?>(null) }
                        var autoShownTokens by remember { mutableStateOf(setOf<String>()) }

                        LaunchedEffect(livePolicyAlerts) {
                            if (livePolicyAlerts.isEmpty()) {
                                autoShownTokens = emptySet()
                            } else {
                                val firstNew = livePolicyAlerts.firstOrNull {
                                    it.detectedToken.lowercase() !in autoShownTokens
                                }
                                if (firstNew != null) {
                                    autoShownTokens = autoShownTokens + firstNew.detectedToken.lowercase()
                                    selectedPolicyAlert = firstNew
                                }
                            }
                        }

                        // YouTube Policy & Monetization Guardrail Red-Alert Banner (Highlights risky / masked words in RED with ⚠️)
                        AnimatedVisibility(visible = livePolicyAlerts.isNotEmpty()) {
                            YouTubePolicyRedAlertBanner(
                                alerts = livePolicyAlerts,
                                onAlertClick = { alert -> selectedPolicyAlert = alert },
                                onReplaceWithSafeWord = { alert, safeWord ->
                                    val updated = studio.scriptText.replace(alert.detectedToken, safeWord, ignoreCase = true)
                                    onScriptChange(updated.take(SCRIPT_MAX_CHARS))
                                    onToast("Replaced '${alert.detectedToken}' with advertiser-safe '$safeWord'.")
                                }
                            )
                        }

                        selectedPolicyAlert?.let { alert ->
                            YouTubePolicyViolationPopupDialog(
                                alert = alert,
                                onReplaceWithAlternative = { safeWord ->
                                    val updated = studio.scriptText.replace(alert.detectedToken, safeWord, ignoreCase = true)
                                    onScriptChange(updated.take(SCRIPT_MAX_CHARS))
                                    selectedPolicyAlert = null
                                    onToast("Replaced '${alert.detectedToken}' with '$safeWord'.")
                                },
                                onDismiss = { selectedPolicyAlert = null }
                            )
                        }

                        // Script Box Content Area: Smoothly shows Mint Breeze animation during extraction,
                        // or editable script box (with chronological [MM:SS] / [HH:MM:SS] lines)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (isAnyScriptProcessing) {
                                MintBreezeScriptBoxAnimation(
                                    title = activeScriptProcessTitle,
                                    stageCaption = activeScriptProcessStage,
                                    progress = activeScriptProgress,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("script_box_extraction_animation")
                                )
                            } else {
                                OutlinedTextField(
                                    value = studio.scriptText,
                                    onValueChange = { onScriptChange(it.take(SCRIPT_MAX_CHARS)) },
                                    placeholder = {
                                        Text(
                                            text = "Upload Audio/Video (up to 1 GB), write your script, or tap Mic...",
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
                                        .fillMaxSize()
                                        .testTag("script_editor_input")
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)

                        // Integrated Editor Utility Footer (Mic / Audio / Paste / Copy / Clear + Char Counter)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                CompactPillButton(
                                    label = if (studio.isMicListening) "Stop Mic" else "Speak",
                                    icon = if (studio.isMicListening) SkripzoMicStopIcon else SkripzoMicIcon,
                                    testTag = "script_footer_mic_chip",
                                    onClick = onToggleMicDictation
                                )
                                CompactPillButton(
                                    label = "Select Audio",
                                    icon = SkripzoAudioFileIcon,
                                    testTag = "script_footer_audio_chip",
                                    onClick = {
                                        intakeTab = ScriptIntakeTab.UPLOAD_VIDEO
                                        uploadSubMode = UploadMediaSubMode.AUDIO_FILE
                                        onSelectAudioClick()
                                    }
                                )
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

                            Spacer(Modifier.width(6.dp))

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



@Composable
private fun ScriptIntelligenceAnalyzerSubTabContent(
    currentStudioScript: String,
    analysis: ScriptAnalysisResult?,
    isAnalyzing: Boolean,
    onAnalyze: (String?) -> Unit,
    onUseAnalyzedScriptInStudio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMinesafDarkTheme.current
    val glassInputColors = minesafGlassTextFieldColors()
    var analyzerInput by remember { mutableStateOf("") }
    var selectedPolicyAlertForPopup by remember { mutableStateOf<PolicyViolationAlert?>(null) }
    val effectiveScriptToScan = analyzerInput.ifBlank { currentStudioScript }
    val liveAnalyzerAlerts = remember(effectiveScriptToScan, analysis?.policyAlerts) {
        val scanned = LocalMetadataGenerator.scanScriptPolicyViolations(effectiveScriptToScan)
        if (scanned.isNotEmpty()) scanned else (analysis?.policyAlerts ?: emptyList())
    }

    selectedPolicyAlertForPopup?.let { activeAlert ->
        YouTubePolicyViolationPopupDialog(
            alert = activeAlert,
            onDismiss = { selectedPolicyAlertForPopup = null },
            onReplaceWithAlternative = { safeWord ->
                val targetSource = if (analyzerInput.isNotBlank()) analyzerInput else currentStudioScript
                val updated = targetSource.replace(
                    Regex(Regex.escape(activeAlert.detectedToken), RegexOption.IGNORE_CASE),
                    safeWord
                )
                if (analyzerInput.isNotBlank()) {
                    analyzerInput = updated
                } else {
                    onUseAnalyzedScriptInStudio(updated)
                }
                selectedPolicyAlertForPopup = null
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.testTag("script_intelligence_analyzer_pane")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MinesafSectionHeader(
                title = "RankIQ • Script Intelligence",
                subtitle = "Search intent, hook strength, clarity & estimated runtime",
                icon = Icons.Outlined.Analytics
            )

            if (liveAnalyzerAlerts.isNotEmpty()) {
                YouTubePolicyRedAlertBanner(
                    alerts = liveAnalyzerAlerts,
                    onAlertClick = { alert -> selectedPolicyAlertForPopup = alert },
                    onReplaceWithSafeWord = { alert, safeWord ->
                        val targetSource = if (analyzerInput.isNotBlank()) analyzerInput else currentStudioScript
                        val updated = targetSource.replace(
                            Regex(Regex.escape(alert.detectedToken), RegexOption.IGNORE_CASE),
                            safeWord
                        )
                        if (analyzerInput.isNotBlank()) {
                            analyzerInput = updated
                        } else {
                            onUseAnalyzedScriptInStudio(updated)
                        }
                    }
                )
            }

            if (currentStudioScript.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Studio script ready (${currentStudioScript.trim().split(Regex("\\s+")).count { it.isNotBlank() }} words)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (analyzerInput.isNotBlank() && analyzerInput.trim() != currentStudioScript.trim()) {
                            OutlinedButton(
                                onClick = { onUseAnalyzedScriptInStudio(analyzerInput.trim()) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 38.dp)
                            ) {
                                Text(
                                    text = "Sync to Studio",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = analyzerInput,
                onValueChange = { analyzerInput = it },
                placeholder = {
                    Text(
                        if (currentStudioScript.isNotBlank()) "Leave blank to analyze your current Studio script, or paste another script here..."
                        else "Paste a script here to analyze hook strength, clarity, runtime & search intent..."
                    )
                },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(14.dp),
                colors = glassInputColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("script_analyzer_input")
            )

            MinesafGradientButton(
                text = "Run RankIQ Analysis",
                leadingIcon = Icons.Outlined.Analytics,
                isLoading = isAnalyzing,
                loadingText = "Running RankIQ...",
                height = 50.dp,
                onClick = {
                    onAnalyze(analyzerInput.takeIf { it.isNotBlank() })
                },
                modifier = Modifier.testTag("analyze_script_button")
            )

            analysis?.let { res ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("script_analysis_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioAnalyzerMetricTile(
                                label = "Hook",
                                value = "${res.hookStrengthScore}/100",
                                progress = res.hookStrengthScore / 100f,
                                modifier = Modifier.weight(1f)
                            )
                            StudioAnalyzerMetricTile(
                                label = "Clarity",
                                value = "${res.clarityScore}/100",
                                progress = res.clarityScore / 100f,
                                modifier = Modifier.weight(1f)
                            )
                            StudioAnalyzerMetricTile(
                                label = "Runtime",
                                value = "${res.estimatedRuntimeSeconds}s",
                                progress = null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Search Intent: ${res.searchIntent}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        if (res.problemStatement.isNotBlank() || res.benefitStatement.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (res.problemStatement.isNotBlank()) {
                                        Text(
                                            text = "Problem: ${res.problemStatement}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (res.benefitStatement.isNotBlank()) {
                                        Text(
                                            text = "Benefit: ${res.benefitStatement}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                        if (res.psychologyScores.curiosityGap > 0) {
                            PsychologyScoresStrip(
                                scores = res.psychologyScores,
                                estimateLabel = res.estimateLabel
                            )
                        }
                        if (res.feelingArc.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Feeling Arc",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                res.feelingArc.forEach { step ->
                                    Text(
                                        text = "• $step",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        res.suggestions.forEach { tip ->
                            Text(
                                text = "• $tip",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioAnalyzerMetricTile(
    label: String,
    value: String,
    progress: Float?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.85f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

/**
 * Compact Zero-Scroll Studio Setup & Outputs Pane (YouTube Studio / Fluent 2 inspired).
 * Fits Platform, Languages, 4 AI Engines (HookIQ, CutIQ, RankIQ, ScanIQ), 4 SEO Output toggles, and 1-to-50 Hashtag Slider cleanly on screen.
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
    onOpenPlans: () -> Unit = {},
    onToggleLanguageLocked: () -> Unit = {},
    onToggleTitle: () -> Unit,
    onToggleDescription: () -> Unit,
    onToggleHashtags: () -> Unit,
    onToggleKeywords: () -> Unit,
    onTogglePoll: () -> Unit = {},
    onSelectHashtagCount: (Int) -> Unit
) {
    val enabledEngineCount = remember(engines) { engines.count { it.enabled } }
    val freeEngineCount = remember(engines) { engines.count { it.enabled && !it.requiresSubscription } }
    val paidEngineCount = remember(engines) { engines.count { it.enabled && it.requiresSubscription } }
    var lockedPromptEngine by remember { mutableStateOf<AiEngineConfig?>(null) }
    val totalSelectableOutputs = remember(studioControls) {
        listOf(
            studioControls.allowTitleOutput,
            studioControls.allowDescriptionOutput,
            studioControls.allowHashtagsOutput,
            studioControls.allowKeywordsOutput,
            studioControls.allowPollOutput
        ).count { it }.coerceAtLeast(1)
    }
    val selectedOutputCount = remember(
        studio.toggleTitle,
        studio.toggleDescription,
        studio.toggleHashtags,
        studio.toggleKeywords,
        studio.togglePoll,
        studioControls
    ) {
        listOf(
            studio.toggleTitle && studioControls.allowTitleOutput,
            studio.toggleDescription && studioControls.allowDescriptionOutput,
            studio.toggleHashtags && studioControls.allowHashtagsOutput,
            studio.toggleKeywords && studioControls.allowKeywordsOutput,
            studio.togglePoll && studioControls.allowPollOutput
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

            LanguageLockToggleRow(
                outputLanguage = studio.outputLanguage,
                languageLocked = studio.languageLocked,
                onToggleLanguageLocked = onToggleLanguageLocked
            )
        }

        // 3. AI Model 2x2 Selector Card (Sleek Fluent Tiles with Free / Paid / Auto-Unlocked Gating)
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
                    text = if (isAdFree) {
                        "All $enabledEngineCount Unlocked • Pro Active"
                    } else {
                        "$freeEngineCount Free • $paidEngineCount Paid"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isAdFree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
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
            } else if (!isAdFree && freeEngineCount == 0 && paidEngineCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenPlans() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "All 4 AI modules (HookIQ, CutIQ, RankIQ & ScanIQ) are currently set to Paid (Pro). Tap to subscribe and unlock all modules.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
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
                            val isPaidLocked = isEnabled && engine.isLockedForUser(isAdFree)
                            val isSelected = isEnabled && !isPaidLocked && engine.id == selectedEngine.id
                            val accessBadgeText = when {
                                !isEnabled -> "OFF"
                                !engine.requiresSubscription -> "FREE"
                                isAdFree -> "PRO ✓"
                                else -> "PAID"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    !isEnabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    isPaidLocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 0.75.dp,
                                    color = when {
                                        !isEnabled -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isPaidLocked -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 58.dp)
                                    .alpha(if (isEnabled) 1f else 0.65f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .semantics {
                                        contentDescription = when {
                                            !isEnabled -> "${engine.displayName}, disabled. ${engine.effectiveDisabledReason}"
                                            isPaidLocked -> "${engine.displayName}, paid module locked. Tap to view subscription upgrade."
                                            isSelected -> "${engine.displayName}, selected"
                                            else -> "${engine.displayName}, available"
                                        }
                                        stateDescription = when {
                                            !isEnabled -> "Disabled"
                                            isPaidLocked -> "Paid Subscription Required"
                                            isSelected -> "Selected"
                                            else -> "Unlocked"
                                        }
                                    }
                                    .clickable {
                                        if (isPaidLocked) {
                                            lockedPromptEngine = engine
                                        } else {
                                            onSelectEngine(engine.id)
                                        }
                                    }
                                    .testTag("engine_${engine.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        !isEnabled -> MaterialTheme.colorScheme.error
                                                        isPaidLocked -> MaterialTheme.colorScheme.secondary
                                                        else -> MaterialTheme.colorScheme.primary
                                                    }
                                                )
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
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = when {
                                                !isEnabled -> MaterialTheme.colorScheme.errorContainer
                                                isPaidLocked -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                if (isPaidLocked || !isEnabled) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Lock,
                                                        contentDescription = if (isPaidLocked) "Subscription Required" else "Disabled",
                                                        tint = if (!isEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                                Text(
                                                    text = accessBadgeText,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = when {
                                                        !isEnabled -> MaterialTheme.colorScheme.onErrorContainer
                                                        isPaidLocked -> MaterialTheme.colorScheme.onSecondaryContainer
                                                        else -> MaterialTheme.colorScheme.primary
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = when {
                                            !isEnabled -> engine.effectiveDisabledReason
                                            isPaidLocked -> "Paid Pro • Tap to unlock all 4"
                                            else -> engine.badge
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = if (isPaidLocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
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

        lockedPromptEngine?.let { lockedEngine ->
            AlertDialog(
                onDismissRequest = { lockedPromptEngine = null },
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.WorkspacePremium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = {
                    Text(
                        text = "Unlock ${lockedEngine.displayName} & All 4 Modules",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${lockedEngine.displayName} (${lockedEngine.description}) is currently configured as a Paid Pro module.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Subscribe to ANY SKRIPZO plan to automatically unlock and activate all 4 AI modules (HookIQ, CutIQ, RankIQ & ScanIQ) + 100% Ad-Free Studio.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            lockedPromptEngine = null
                            onOpenPlans()
                        },
                        modifier = Modifier.testTag("locked_module_upgrade_cta_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("View Subscription Plans", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { lockedPromptEngine = null },
                        modifier = Modifier.testTag("locked_module_upgrade_dismiss_button")
                    ) {
                        Text("Continue with Free Module")
                    }
                }
            )
        }

        // 4. SEO Outputs (# Tags, Keys, Community Poll) & Synchronized Hashtag Cap Card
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
                    text = "$selectedOutputCount/$totalSelectableOutputs Selected",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.testTag("seo_outputs_selected_counter")
                )
            }

            // Responsive 5-chip output toggle bar (3 + 2 clean grid for zero label truncation + 48dp touch targets)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                        label = if (studioControls.allowHashtagsOutput) "# Tags" else "Locked",
                        selected = studio.toggleHashtags && studioControls.allowHashtagsOutput,
                        enabled = studioControls.allowHashtagsOutput,
                        testTag = "toggle_hashtags",
                        onClick = onToggleHashtags,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutputToggleChip(
                        label = if (studioControls.allowKeywordsOutput) "Keys" else "Locked",
                        selected = studio.toggleKeywords && studioControls.allowKeywordsOutput,
                        enabled = studioControls.allowKeywordsOutput,
                        testTag = "toggle_keywords",
                        onClick = onToggleKeywords,
                        modifier = Modifier.weight(1f)
                    )
                    OutputToggleChip(
                        label = if (studioControls.allowPollOutput) "Poll" else "Locked",
                        selected = studio.togglePoll && studioControls.allowPollOutput,
                        enabled = studioControls.allowPollOutput,
                        testTag = "toggle_poll",
                        onClick = onTogglePoll,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AnimatedVisibility(visible = studio.toggleHashtags && studioControls.allowHashtagsOutput) {
                val minH = studioControls.safeCoreMinHashtags
                val maxH = studioControls.safeCoreMaxHashtags
                val safeCount = studio.hashtagCount.coerceIn(minH, maxH)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hashtag Limit ($minH–$maxH #)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$safeCount #",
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
                            steps = (maxH - minH - 1).coerceAtLeast(0),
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
                    Text(
                        text = "Outputs $safeCount clean topic hashtags (3–5 cap) to avoid tag stuffing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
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
            .minimumInteractiveComponentSize()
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

@Composable
private fun MintBreezeScriptBoxAnimation(
    title: String,
    stageCaption: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mint_script_wave_anim")
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mint_wave_1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 540),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mint_wave_2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mint_wave_3"
    )
    val bar4 by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mint_wave_4"
    )
    val bar5 by infiniteTransition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 460),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mint_wave_5"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mint_sparkle_pulse"
    )

    val waveFractions = listOf(bar1, bar2, bar3, bar4, bar5)
    val primaryMint = MaterialTheme.colorScheme.primary
    val softMintBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)

    Box(
        modifier = modifier.padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Playful Mint Breeze Floating Badge with Bouncing Sound/Script Waves
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = softMintBg,
                border = BorderStroke(1.dp, primaryMint.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = primaryMint,
                        modifier = Modifier
                            .size(16.dp)
                            .alpha(pulseAlpha)
                    )
                    Spacer(Modifier.width(2.dp))
                    waveFractions.forEachIndexed { idx, fraction ->
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height((10f + 16f * fraction).dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (idx % 2 == 0) primaryMint else primaryMint.copy(alpha = 0.65f)
                                )
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = primaryMint,
                        modifier = Modifier
                            .size(16.dp)
                            .alpha(pulseAlpha)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = stageCaption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (progress > 0.01f) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0.08f, 1f) },
                    color = primaryMint,
                    trackColor = softMintBg,
                    modifier = Modifier
                        .width(170.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
fun YouTubePolicyRedAlertBanner(
    alerts: List<PolicyViolationAlert>,
    onAlertClick: (PolicyViolationAlert) -> Unit,
    onReplaceWithSafeWord: (PolicyViolationAlert, String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return
    val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current
    val (redBgTint, redAlertColor) = com.example.ui.theme.skripzoDangerColors(isDark)
    val redBorderColor = com.example.ui.theme.skripzoDangerBorder(isDark)
    val (okBg, okFg) = com.example.ui.theme.skripzoSuccessColors(isDark)
    val okRim = com.example.ui.theme.skripzoSuccessBorder(isDark)

    Surface(
        color = redBgTint,
        border = BorderStroke(1.dp, redBorderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("youtube_policy_red_alert_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "⚠️",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "YouTube Policy Violation / Monetization Risk (${alerts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = redAlertColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Tap word for details",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = redAlertColor
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                alerts.forEach { alert ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onAlertClick(alert) }
                            .testTag("policy_risk_pill_${alert.detectedToken}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "⚠️ ${alert.detectedToken}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    alert.safeAlternatives.firstOrNull()?.let { safeAlt ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = okBg,
                            border = BorderStroke(1.dp, okRim),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onReplaceWithSafeWord(alert, safeAlt) }
                        ) {
                            Text(
                                text = "Use '$safeAlt' ✓",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = okFg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubePolicyViolationPopupDialog(
    alert: PolicyViolationAlert,
    onReplaceWithAlternative: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current
    val (dangerBg, redAlertColor) = com.example.ui.theme.skripzoDangerColors(isDark)
    val dangerRim = com.example.ui.theme.skripzoDangerBorder(isDark)
    val (okBg, okFg) = com.example.ui.theme.skripzoSuccessColors(isDark)
    val okRim = com.example.ui.theme.skripzoSuccessBorder(isDark)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.example.ui.theme.minesafGlassSheetColor(isDark),
        icon = {
            Surface(
                shape = CircleShape,
                color = dangerBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "⚠️", style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = alert.severityLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = redAlertColor
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.error
                ) {
                    Text(
                        text = "⚠️ Flagged Term: \"${alert.detectedToken}\"",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = dangerBg,
                    border = BorderStroke(1.dp, dangerRim),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Policy Category: ${alert.canonicalCategory}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = redAlertColor
                        )
                        Text(
                            text = alert.reasonExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "Safe, Advertiser-Friendly Alternatives (Tap to Replace):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    alert.safeAlternatives.forEach { safeWord ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = okBg,
                            border = BorderStroke(1.dp, okRim),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    onReplaceWithAlternative?.invoke(safeWord) ?: onDismiss()
                                }
                                .testTag("policy_safe_alt_$safeWord")
                        ) {
                            Text(
                                text = "✓ $safeWord",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = okFg,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Note: SKRIPZO's ScanIQ Engine automatically blocks '${alert.detectedToken}' from appearing in your generated Title, Description, Keywords, and Hashtags.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            val primarySafe = alert.safeAlternatives.firstOrNull()
            if (primarySafe != null && onReplaceWithAlternative != null) {
                Button(
                    onClick = { onReplaceWithAlternative(primarySafe) },
                    modifier = Modifier.testTag("policy_dialog_replace_button")
                ) {
                    Text("Replace with '$primarySafe'", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("policy_dialog_dismiss_button")
            ) {
                Text("Got It")
            }
        }
    )
}




