package com.example.ui.studio

import android.app.Activity
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.core.AdPlacement
import com.example.core.CreatorDraftStore
import com.example.core.DraftSavedMicroIndicator
import com.example.core.MinesafAdManager
import com.example.core.SkripzoTtsManager
import com.example.core.rememberAutoSavedDraftState
import com.example.data.ai.StudioUtilitiesEngine
import com.example.data.ai.StudioUtilityToolId
import com.example.data.ai.ToneShiftMode
import com.example.data.model.AdsConfig
import com.example.ui.components.AiToolInfoTooltipButton
import com.example.ui.components.MinesafNativeAdCard
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.SkripzoToolTooltips
import com.example.ui.components.skripzoNeuShadow

/**
 * Full-screen dedicated workspace for all 6 core tools + 8 Batch 1 offline utility tools.
 * Hides the floating bottom navigation bar so creators get maximum typing & reading space.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenUtilityToolWorkspace(
    tool: StudioUtilityToolId,
    initialScript: String,
    initialTitleA: String,
    initialTitleB: String,
    outputLanguage: String,
    hasActiveResultBundle: Boolean,
    adsConfig: AdsConfig,
    isSubscribed: Boolean,
    activity: Activity?,
    onApplyScriptToCreate: (String) -> Unit,
    onExportActiveBundle: () -> Unit,
    onOpenPlans: () -> Unit = {},
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    val draftKey = remember(tool) { "tool_${tool.name}" }
    var scriptInput by remember(tool, initialScript) {
        val saved = CreatorDraftStore.loadDraft(context, draftKey)
        val seed = when {
            saved.isNotBlank() -> saved
            tool == StudioUtilityToolId.HASHTAG_COUNTER ||
                tool == StudioUtilityToolId.TIMESTAMP_VALIDATOR ||
                tool == StudioUtilityToolId.TEXT_CASE_CLEANER -> ""
            else -> initialScript
        }
        mutableStateOf(seed)
    }
    val draftSavedVisible = rememberAutoSavedDraftState(draftKey = draftKey, currentText = scriptInput)
    var toneMode by remember { mutableStateOf(ToneShiftMode.CRISP) }
    var stripTimestamps by remember { mutableStateOf(true) }
    var titleA by remember(initialTitleA) { mutableStateOf(initialTitleA) }
    var titleB by remember(initialTitleB) { mutableStateOf(initialTitleB) }
    var outputText by remember(tool) { mutableStateOf("") }
    var actionCount by remember(tool) { mutableIntStateOf(0) }

    val isOfflineBatchTool = remember(tool) {
        tool in setOf(
            StudioUtilityToolId.HASHTAG_COUNTER,
            StudioUtilityToolId.SCRIPT_TIMER,
            StudioUtilityToolId.CHAR_LINE_COUNTER,
            StudioUtilityToolId.SYMBOL_PACK,
            StudioUtilityToolId.TIMESTAMP_VALIDATOR,
            StudioUtilityToolId.BIO_DISCLAIMER_PACK,
            StudioUtilityToolId.KEYWORD_DENSITY,
            StudioUtilityToolId.TEXT_CASE_CLEANER,
            StudioUtilityToolId.SCRIPT_PACE_CHECKER,
            StudioUtilityToolId.HOOK_TITLE_ANALYZER,
            StudioUtilityToolId.DESC_HASHTAG_BUILDER
        )
    }

    val recordAction: () -> Unit = {
        if (!isSubscribed && adsConfig.adsEnabled && activity != null) {
            actionCount++
            if (actionCount % 3 == 0) {
                MinesafAdManager.showInterstitialIfReady(
                    activity = activity,
                    placement = AdPlacement.TOOLS_TRANSITION_INTERSTITIAL
                ) {}
            }
        }
    }

    val copyWithToast: (String, String) -> Unit = { label, text ->
        copyTextToClipboard(context, label, text)
        onToast("$label copied")
    }

    DisposableEffect(Unit) {
        onDispose { SkripzoTtsManager.stop() }
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.10f) {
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
            // Top bar: Circular Back | Title & subtitle | Clear or Copy quick action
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
                        .testTag("tool_workspace_back_btn"),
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
                        text = tool.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tool.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        DraftSavedMicroIndicator(visible = draftSavedVisible)
                    }
                }
                AiToolInfoTooltipButton(
                    title = tool.title,
                    tip = SkripzoToolTooltips.tipForUtilityTool(tool.name),
                    compactCircle = true
                )
                val canQuickCopy = outputText.isNotBlank()
                val showClearOrCopy = tool != StudioUtilityToolId.SYMBOL_PACK && tool != StudioUtilityToolId.BIO_DISCLAIMER_PACK
                if (showClearOrCopy) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.30f)
                            .clip(CircleShape)
                            .background(scheme.surface)
                            .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                            .clickable(role = Role.Button) {
                                if (canQuickCopy) {
                                    copyWithToast(tool.title, outputText)
                                    recordAction()
                                } else {
                                    scriptInput = ""
                                    outputText = ""
                                    CreatorDraftStore.clearDraft(context, draftKey)
                                    onToast("Cleared")
                                }
                            }
                            .testTag("tool_workspace_quick_action_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (canQuickCopy) Icons.Outlined.ContentCopy else Icons.Outlined.Delete,
                            contentDescription = if (canQuickCopy) "Copy result" else "Clear text",
                            tint = if (canQuickCopy) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Determine whether the main input box should fill remaining vertical space for Pro (ad-free) users
            val supportsExpandedInput = tool in setOf(
                StudioUtilityToolId.CHAPTER_IQ,
                StudioUtilityToolId.TONE_SHIFT,
                StudioUtilityToolId.CAPTION_SRT_CLEAN,
                StudioUtilityToolId.SPONSOR_SAFE_CHECK,
                StudioUtilityToolId.HASHTAG_COUNTER,
                StudioUtilityToolId.SCRIPT_TIMER,
                StudioUtilityToolId.CHAR_LINE_COUNTER,
                StudioUtilityToolId.TIMESTAMP_VALIDATOR,
                StudioUtilityToolId.KEYWORD_DENSITY,
                StudioUtilityToolId.TEXT_CASE_CLEANER,
                StudioUtilityToolId.SCRIPT_PACE_CHECKER,
                StudioUtilityToolId.HOOK_TITLE_ANALYZER
            )
            val expandProWorkspace = isSubscribed && supportsExpandedInput && outputText.isBlank()
            val bodyModifier = if (expandProWorkspace) {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            } else {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            }
            val expandedFieldMod = if (expandProWorkspace) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth()

            // Dynamic workspace body: expands full-height for Pro (ad-free) users, scrolls with Native Ad for Free users
            Column(
                modifier = bodyModifier,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (tool) {
                    StudioUtilityToolId.CHAPTER_IQ -> {
                        StudioRecessedInputCard(
                            label = "Script or Transcript",
                            value = scriptInput,
                            onValueChange = { scriptInput = it },
                            placeholder = "Paste your script to generate chapters...",
                            languageLabel = outputLanguage,
                            ttsKey = "util_chapter_input",
                            minHeight = 160.dp,
                            expandVertically = expandProWorkspace,
                            modifier = expandedFieldMod,
                            onToast = onToast
                        )
                        SkripzoNeuButton(
                            onClick = {
                                outputText = StudioUtilitiesEngine.generateChapters(scriptInput)
                                recordAction()
                            },
                            enabled = scriptInput.isNotBlank(),
                            isAccent = true,
                            height = 52.dp,
                            cornerRadius = 16.dp,
                            modifier = Modifier.testTag("run_chapteriq_button")
                        ) {
                            Text("Generate Chapters", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = scheme.onPrimary)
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
                                    color = if (selected) scheme.primaryContainer else scheme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) scheme.primary else SkripzoNeuTokens.Divider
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
                                            color = if (selected) scheme.primary else scheme.onSurfaceVariant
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
                            minHeight = 160.dp,
                            expandVertically = expandProWorkspace,
                            modifier = expandedFieldMod,
                            onToast = onToast
                        )
                        SkripzoNeuButton(
                            onClick = {
                                outputText = StudioUtilitiesEngine.shiftTone(scriptInput, toneMode, outputLanguage)
                                recordAction()
                            },
                            enabled = scriptInput.isNotBlank(),
                            isAccent = true,
                            height = 52.dp,
                            cornerRadius = 16.dp,
                            modifier = Modifier.testTag("run_toneshift_button")
                        ) {
                            Text("Apply ${toneMode.label}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = scheme.onPrimary)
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
                        SkripzoNeuCard(cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = comparison.winnerLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.primary
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TitleScoreTile("Option A", comparison.scoreA, comparison.notesA, Modifier.weight(1f))
                                    TitleScoreTile("Option B", comparison.scoreB, comparison.notesB, Modifier.weight(1f))
                                }
                                if (comparison.upgradedVariants.isNotEmpty()) {
                                    HorizontalDivider(color = SkripzoNeuTokens.Divider)
                                    comparison.upgradedVariants.forEach { variant ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(scheme.background)
                                                .clickable {
                                                    copyWithToast("Title Variant", variant)
                                                    recordAction()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(variant, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, modifier = Modifier.weight(1f))
                                            Spacer(Modifier.width(8.dp))
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy title", tint = scheme.primary, modifier = Modifier.size(16.dp))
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
                            minHeight = 160.dp,
                            expandVertically = expandProWorkspace,
                            modifier = expandedFieldMod,
                            onToast = onToast
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = scheme.surface,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Remove timestamps into clean text", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = scheme.onSurface)
                                Switch(
                                    checked = stripTimestamps,
                                    onCheckedChange = { stripTimestamps = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = scheme.onPrimary, checkedTrackColor = scheme.primary)
                                )
                            }
                        }
                        SkripzoNeuButton(
                            onClick = {
                                outputText = StudioUtilitiesEngine.cleanSrtOrCaptions(scriptInput, stripTimestamps)
                                recordAction()
                            },
                            enabled = scriptInput.isNotBlank(),
                            isAccent = true,
                            height = 52.dp,
                            cornerRadius = 16.dp,
                            modifier = Modifier.testTag("run_caption_clean_button")
                        ) {
                            Text("Clean Subtitles", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = scheme.onPrimary)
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
                            minHeight = 160.dp,
                            expandVertically = expandProWorkspace,
                            modifier = expandedFieldMod,
                            onToast = onToast
                        )
                        val audit = remember(scriptInput) {
                            if (scriptInput.isBlank()) null
                            else StudioUtilitiesEngine.runSponsorSafeAudit(scriptInput, titleA)
                        }
                        if (audit != null) {
                            SkripzoNeuCard(cornerRadius = 20.dp) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("${audit.verdict.label} (${audit.findings.size} flags)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                                    audit.findings.take(6).forEach { f ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = scheme.background,
                                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("\"${f.matchedToken}\"", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                                                Text(f.explanation, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                                if (f.safeRewrite.isNotBlank()) {
                                                    Text("Suggestion: ${f.safeRewrite}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.primary)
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
                            StudioUtilitiesEngine.buildQuickExportSummary(scriptInput, titleA.ifBlank { "SKRIPZO Draft" })
                        }
                        SkripzoNeuCard(cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (hasActiveResultBundle) "Your latest creator pack is ready to copy or share." else "A quick snapshot of your draft is ready to copy or share.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = scheme.background,
                                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(summaryText, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, modifier = Modifier.padding(12.dp))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SkripzoNeuButton(
                                        onClick = { copyWithToast("SKRIPZO Export", summaryText); recordAction() },
                                        height = 48.dp,
                                        cornerRadius = 14.dp,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Copy", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                    }
                                    SkripzoNeuButton(
                                        onClick = {
                                            if (hasActiveResultBundle) onExportActiveBundle() else copyWithToast("SKRIPZO Export", summaryText)
                                        },
                                        isAccent = true,
                                        height = 48.dp,
                                        cornerRadius = 14.dp,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.IosShare, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (hasActiveResultBundle) "Export Pack" else "Share", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                                    }
                                }
                            }
                        }
                    }

                    // Batch 1: 8 Zero-API Offline Utility Tools
                    StudioUtilityToolId.HASHTAG_COUNTER -> HashtagCounterToolView(scriptInput, { scriptInput = it }, outputLanguage, copyWithToast, recordAction, onToast, expandProWorkspace, expandedFieldMod)
                    StudioUtilityToolId.SCRIPT_TIMER -> ScriptTimerToolView(scriptInput, { scriptInput = it }, outputLanguage, onToast, expandProWorkspace, expandedFieldMod)
                    StudioUtilityToolId.CHAR_LINE_COUNTER -> CharLineCounterToolView(scriptInput, { scriptInput = it }, outputLanguage, onToast, expandProWorkspace, expandedFieldMod)
                    StudioUtilityToolId.SYMBOL_PACK -> SymbolPackToolView(copyWithToast, recordAction)
                    StudioUtilityToolId.TIMESTAMP_VALIDATOR -> TimestampValidatorToolView(scriptInput, { scriptInput = it }, outputLanguage, recordAction, onToast, expandProWorkspace, expandedFieldMod)
                    StudioUtilityToolId.BIO_DISCLAIMER_PACK -> BioDisclaimerPackToolView(copyWithToast, recordAction)
                    StudioUtilityToolId.KEYWORD_DENSITY -> KeywordDensityToolView(scriptInput, { scriptInput = it }, outputLanguage, onToast, expandProWorkspace, expandedFieldMod)
                    StudioUtilityToolId.TEXT_CASE_CLEANER -> TextCaseCleanerToolView(
                        input = scriptInput,
                        onInputChange = { scriptInput = it },
                        languageLabel = outputLanguage,
                        onTransform = { transformed ->
                            scriptInput = transformed
                            outputText = transformed
                            recordAction()
                            onToast("Text formatted")
                        },
                        onToast = onToast,
                        expandInput = expandProWorkspace,
                        inputModifier = expandedFieldMod
                    )
                    StudioUtilityToolId.SCRIPT_PACE_CHECKER -> ScriptPaceCheckerToolView(
                        input = scriptInput,
                        onInputChange = { scriptInput = it },
                        languageLabel = outputLanguage,
                        onToast = onToast,
                        expandInput = expandProWorkspace,
                        inputModifier = expandedFieldMod
                    )
                    StudioUtilityToolId.HOOK_TITLE_ANALYZER -> HookTitleAnalyzerToolView(
                        input = scriptInput,
                        onInputChange = { scriptInput = it },
                        languageLabel = outputLanguage,
                        onCopy = copyWithToast,
                        onToast = onToast
                    )
                    StudioUtilityToolId.DESC_HASHTAG_BUILDER -> DescHashtagBuilderToolView(
                        onCopy = copyWithToast,
                        onApplyToCreate = { txt ->
                            onApplyScriptToCreate(txt)
                            onClose()
                        },
                        recordAction = recordAction,
                        onToast = onToast
                    )
                }

                if (outputText.isNotBlank() && tool != StudioUtilityToolId.HASHTAG_COUNTER) {
                    SkripzoNeuCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Result", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                                StudioTtsMiniToggle("util_output_${tool.name}", outputText, outputLanguage, onToast)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.background,
                                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(outputText, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 20.sp), color = scheme.onSurface, modifier = Modifier.padding(12.dp))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SkripzoNeuButton(
                                    onClick = { copyWithToast(tool.title, outputText); recordAction() },
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Copy", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                }
                                SkripzoNeuButton(
                                    onClick = { onApplyScriptToCreate(outputText); onClose() },
                                    isAccent = true,
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Use in Create", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                                }
                            }
                        }
                    }
                }
                if (!isSubscribed && adsConfig.adsEnabled) {
                    com.example.ui.components.MinesafAdaptiveBannerAd(
                        slotKey = "utility_${tool.name.lowercase()}",
                        adsConfig = adsConfig,
                        isAdFree = isSubscribed,
                        onRemoveAdsClick = onOpenPlans
                    )
                }
                if (!expandProWorkspace) {
                    Spacer(Modifier.height(18.dp))
                } else {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
