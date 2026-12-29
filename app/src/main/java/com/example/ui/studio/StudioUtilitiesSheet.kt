package com.example.ui.studio

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkripzoTtsManager
import com.example.data.ai.StudioUtilitiesEngine
import com.example.data.ai.StudioUtilityToolId
import com.example.data.ai.ToneShiftMode
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudioUtilityToolBottomSheet(
    tool: StudioUtilityToolId,
    initialScript: String,
    initialTitleA: String,
    initialTitleB: String,
    outputLanguage: String,
    hasActiveResultBundle: Boolean,
    onApplyScriptToCreate: (String) -> Unit,
    onExportActiveBundle: () -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var scriptInput by remember(tool, initialScript) { mutableStateOf(initialScript) }
    var toneMode by remember { mutableStateOf(ToneShiftMode.CRISP) }
    var stripTimestamps by remember { mutableStateOf(true) }
    var titleA by remember(initialTitleA) { mutableStateOf(initialTitleA) }
    var titleB by remember(initialTitleB) { mutableStateOf(initialTitleB) }
    var outputText by remember(tool) { mutableStateOf("") }

    // Ensure TTS playback stops cleanly when sheet closes
    DisposableEffect(Unit) {
        onDispose {
            SkripzoTtsManager.stop()
        }
    }

    val iconKind = remember(tool) {
        STUDIO_TOOLS.firstOrNull { (it.target as? StudioToolTarget.UtilitySheet)?.toolId == tool }?.iconKind
            ?: StudioToolIconKind.CHAPTERIQ
    }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("studio_utility_sheet_${tool.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header: mint icon badge + title/subtitle + raised close X
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioToolIconBadge(
                        iconKind = iconKind,
                        size = 44.dp,
                        cornerRadius = 13.dp,
                        iconSize = 22.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = tool.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = tool.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = SkripzoNeuTokens.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .testTag("utility_sheet_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .skripzoNeuShadow(cornerRadius = 18.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.42f)
                            .clip(CircleShape)
                            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            when (tool) {
                StudioUtilityToolId.CHAPTER_IQ -> {
                    StudioRecessedInputCard(
                        label = "Script or Transcript",
                        value = scriptInput,
                        onValueChange = { scriptInput = it },
                        placeholder = "Paste your script to generate chapters...",
                        languageLabel = outputLanguage,
                        ttsKey = "util_chapter_input",
                        minHeight = 124.dp,
                        onToast = onToast
                    )
                    SkripzoNeuButton(
                        onClick = { outputText = StudioUtilitiesEngine.generateChapters(scriptInput) },
                        enabled = scriptInput.isNotBlank(),
                        isAccent = true,
                        height = 52.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier.testTag("run_chapteriq_button")
                    ) {
                        Text("Generate Chapters", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    }
                }

                StudioUtilityToolId.TONE_SHIFT -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToneShiftMode.entries.forEach { mode ->
                            val selected = toneMode == mode
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) SkripzoNeuTokens.MintAccentSoft else Color.White,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Tab) { toneMode = mode }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary
                                    )
                                }
                            }
                        }
                    }
                    StudioRecessedInputCard(
                        label = "Draft Script",
                        value = scriptInput,
                        onValueChange = { scriptInput = it },
                        placeholder = "Paste your draft to rewrite tone...",
                        languageLabel = outputLanguage,
                        ttsKey = "util_tone_input",
                        minHeight = 120.dp,
                        onToast = onToast
                    )
                    SkripzoNeuButton(
                        onClick = { outputText = StudioUtilitiesEngine.shiftTone(scriptInput, toneMode, outputLanguage) },
                        enabled = scriptInput.isNotBlank(),
                        isAccent = true,
                        height = 52.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier.testTag("run_toneshift_button")
                    ) {
                        Text("Apply ${toneMode.label}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    }
                }

                StudioUtilityToolId.TITLE_LAB -> {
                    StudioRecessedInputCard(
                        label = "Title Option A",
                        value = titleA,
                        onValueChange = { titleA = it },
                        placeholder = "Enter first title...",
                        languageLabel = outputLanguage,
                        ttsKey = "util_title_a",
                        singleLine = true,
                        minHeight = 48.dp,
                        onToast = onToast
                    )
                    StudioRecessedInputCard(
                        label = "Title Option B",
                        value = titleB,
                        onValueChange = { titleB = it },
                        placeholder = "Enter second title...",
                        languageLabel = outputLanguage,
                        ttsKey = "util_title_b",
                        singleLine = true,
                        minHeight = 48.dp,
                        onToast = onToast
                    )
                    val comparison = remember(titleA, titleB, scriptInput) {
                        StudioUtilitiesEngine.analyzeTitleLab(titleA, titleB, scriptInput)
                    }
                    SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 7f, darkAlpha = 0.36f) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = comparison.winnerLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SkripzoNeuTokens.EmeraldActive
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TitleScoreTile("Option A", comparison.scoreA, comparison.notesA, Modifier.weight(1f))
                                TitleScoreTile("Option B", comparison.scoreB, comparison.notesB, Modifier.weight(1f))
                            }
                            if (comparison.upgradedVariants.isNotEmpty()) {
                                HorizontalDivider(color = SkripzoNeuTokens.Divider)
                                Text(
                                    text = "More Title Ideas",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SkripzoNeuTokens.InkPrimary
                                )
                                comparison.upgradedVariants.forEach { variant ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFF3FAF7))
                                            .clickable {
                                                copyTextToClipboard(context, "Title Variant", variant)
                                                onToast("Title idea copied")
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = variant,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                            color = SkripzoNeuTokens.InkPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy title",
                                            tint = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                StudioUtilityToolId.CAPTION_SRT_CLEAN -> {
                    StudioRecessedInputCard(
                        label = "Subtitles or Transcript",
                        value = scriptInput,
                        onValueChange = { scriptInput = it },
                        placeholder = "Paste raw subtitles or timestamps...",
                        languageLabel = outputLanguage,
                        ttsKey = "util_caption_input",
                        minHeight = 120.dp,
                        onToast = onToast
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF1F8F5),
                        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Remove timestamps into clean text",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = SkripzoNeuTokens.InkPrimary
                            )
                            Switch(
                                checked = stripTimestamps,
                                onCheckedChange = { stripTimestamps = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = SkripzoNeuTokens.EmeraldActive
                                )
                            )
                        }
                    }
                    SkripzoNeuButton(
                        onClick = { outputText = StudioUtilitiesEngine.cleanSrtOrCaptions(scriptInput, stripTimestamps) },
                        enabled = scriptInput.isNotBlank(),
                        isAccent = true,
                        height = 52.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier.testTag("run_caption_clean_button")
                    ) {
                        Text("Clean Subtitles", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    }
                }

                StudioUtilityToolId.SPONSOR_SAFE_CHECK -> {
                    StudioRecessedInputCard(
                        label = "Script or Sponsor Read",
                        value = scriptInput,
                        onValueChange = { scriptInput = it },
                        placeholder = "Paste your script to check ad safety...",
                        languageLabel = outputLanguage,
                        ttsKey = "util_sponsor_input",
                        minHeight = 120.dp,
                        onToast = onToast
                    )
                    val audit = remember(scriptInput) {
                        if (scriptInput.isBlank()) null
                        else StudioUtilitiesEngine.runSponsorSafeAudit(scriptInput, titleA)
                    }
                    if (audit != null) {
                        SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 7f, darkAlpha = 0.36f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StudioToolVectorIcon(
                                        kind = StudioToolIconKind.SPONSOR_SAFE,
                                        color = SkripzoNeuTokens.EmeraldActive,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "${audit.verdict.label} (${audit.findings.size} flag${if (audit.findings.size == 1) "" else "s"})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = SkripzoNeuTokens.InkPrimary
                                    )
                                }
                                Text(
                                    text = "Automated pre-publish safety check for guidance only.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = SkripzoNeuTokens.InkMuted
                                )
                                audit.findings.take(4).forEach { f ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF3FAF7),
                                        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "\"${f.matchedToken}\"",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = SkripzoNeuTokens.InkPrimary
                                            )
                                            Text(
                                                text = f.explanation,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                                color = SkripzoNeuTokens.InkSecondary
                                            )
                                            if (f.safeRewrite.isNotBlank()) {
                                                Text(
                                                    text = "Suggestion: ${f.safeRewrite}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = SkripzoNeuTokens.EmeraldActive
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StudioUtilityToolId.EXPORT_BUNDLE -> {
                    val summaryText = remember(scriptInput, titleA) {
                        StudioUtilitiesEngine.buildQuickExportSummary(
                            scriptText = scriptInput,
                            contextTopic = titleA.ifBlank { "SKRIPZO Draft" }
                        )
                    }
                    SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 7f, darkAlpha = 0.36f) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (hasActiveResultBundle) {
                                    "Your latest creator pack is ready to copy or share."
                                } else {
                                    "A quick snapshot of your draft is ready to copy or share."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = SkripzoNeuTokens.InkSecondary
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF3FAF7),
                                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = summaryText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                    color = SkripzoNeuTokens.InkPrimary,
                                    maxLines = 10,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SkripzoNeuButton(
                                    onClick = {
                                        copyTextToClipboard(context, "SKRIPZO Export", summaryText)
                                        onToast("Export copied")
                                    },
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = SkripzoNeuTokens.InkPrimary, modifier = Modifier.size(16.dp))
                                        Text("Copy", fontWeight = FontWeight.SemiBold, color = SkripzoNeuTokens.InkPrimary)
                                    }
                                }
                                SkripzoNeuButton(
                                    onClick = {
                                        if (hasActiveResultBundle) {
                                            onExportActiveBundle()
                                        } else {
                                            copyTextToClipboard(context, "SKRIPZO Export", summaryText)
                                            onToast("Pack copied")
                                        }
                                    },
                                    isAccent = true,
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Outlined.IosShare, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text(if (hasActiveResultBundle) "Export Pack" else "Share", fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            if (outputText.isNotBlank()) {
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 7f, darkAlpha = 0.36f) {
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
                                text = "Result",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SkripzoNeuTokens.InkPrimary
                            )
                            StudioTtsMiniToggle(
                                utteranceKey = "util_output_${tool.name}",
                                text = outputText,
                                languageLabel = outputLanguage,
                                onToast = onToast
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF3FAF7),
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = outputText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SkripzoNeuButton(
                                onClick = {
                                    copyTextToClipboard(context, tool.title, outputText)
                                    onToast("${tool.title} copied")
                                },
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = SkripzoNeuTokens.InkPrimary, modifier = Modifier.size(16.dp))
                                    Text("Copy", fontWeight = FontWeight.SemiBold, color = SkripzoNeuTokens.InkPrimary)
                                }
                            }
                            SkripzoNeuButton(
                                onClick = {
                                    onApplyScriptToCreate(outputText)
                                    onDismiss()
                                },
                                isAccent = true,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Use in Create", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "studio_utility_micro_footer"
            )
        }
    }
}

@Composable
internal fun TitleScoreTile(
    label: String,
    score: Int,
    notes: List<String>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF3FAF7),
        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$label: $score/100",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = SkripzoNeuTokens.InkPrimary
            )
            notes.take(3).forEach { n ->
                Text(
                    text = "• $n",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = SkripzoNeuTokens.InkSecondary
                )
            }
        }
    }
}

@Composable
internal fun StudioRecessedInputCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    languageLabel: String,
    ttsKey: String,
    singleLine: Boolean = false,
    minHeight: androidx.compose.ui.unit.Dp = 160.dp,
    expandVertically: Boolean = false,
    modifier: Modifier = Modifier,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (festivalActive) {
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        } else Modifier
                    )
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Inline Paste button
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SkripzoNeuTokens.MintAccentSoft,
                    modifier = Modifier
                        .clickable(role = Role.Button) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) {
                                onValueChange(clip)
                                onToast("Pasted from clipboard")
                            } else {
                                onToast("Clipboard is empty")
                            }
                        }
                ) {
                    Text(
                        text = "Paste",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                StudioTtsMiniToggle(
                    utteranceKey = ttsKey,
                    text = value,
                    languageLabel = languageLabel,
                    onToast = onToast
                )
            }
        }
        val boxModifier = if (expandVertically && !singleLine) {
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = minHeight)
        } else {
            Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
        }
        Box(
            modifier = boxModifier
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            val fieldScroll = androidx.compose.foundation.rememberScrollState()
            if (expandVertically && !singleLine) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(fieldScroll)
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = SkripzoNeuTokens.InkMuted
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = false,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = SkripzoNeuTokens.InkPrimary
                        ),
                        cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = minHeight)
                    )
                }
            } else {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                        color = SkripzoNeuTokens.InkMuted
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = SkripzoNeuTokens.InkPrimary
                    ),
                    cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
internal fun StudioTtsMiniToggle(
    utteranceKey: String,
    text: String,
    languageLabel: String,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val activeKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val isMuted by SkripzoTtsManager.isMuted.collectAsStateWithLifecycle()
    val isThisPlaying = isSpeaking && activeKey == utteranceKey

    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isThisPlaying) SkripzoNeuTokens.EmeraldActive else Color.White,
            border = BorderStroke(1.dp, if (isThisPlaying) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider),
            modifier = Modifier
                .clickable(role = Role.Button) {
                    if (text.isBlank()) {
                        onToast("Add text first to listen")
                    } else {
                        SkripzoTtsManager.toggleSpeak(
                            context = context,
                            utteranceKey = utteranceKey,
                            text = text,
                            languageLabel = languageLabel,
                            isPublicSeoField = false,
                            onStatusMessage = onToast
                        )
                    }
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (isThisPlaying) Icons.Outlined.Stop else Icons.Outlined.VolumeUp,
                    contentDescription = if (isThisPlaying) "Stop" else "Listen",
                    tint = if (isThisPlaying) Color.White else SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isThisPlaying) "Stop" else "Listen",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (isThisPlaying) Color.White else SkripzoNeuTokens.InkPrimary
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = if (isMuted) SkripzoNeuTokens.DangerSoft else Color.White,
            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(28.dp)
                .clickable(role = Role.Button) {
                    SkripzoTtsManager.setMuted(!isMuted)
                    onToast(if (!isMuted) "Voice muted" else "Voice unmuted")
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    tint = if (isMuted) SkripzoNeuTokens.Danger else SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
