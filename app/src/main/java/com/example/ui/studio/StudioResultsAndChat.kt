package com.example.ui.studio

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkripzoTtsManager
import com.example.data.model.ChatEditMessage
import com.example.data.model.CommunityPollDraft
import com.example.data.model.EditTarget
import com.example.data.model.PolicyViolationAlert
import com.example.data.model.PreferenceAction
import com.example.data.model.ScanIqPopupAction
import com.example.data.model.ScanIqVerificationResult
import com.example.data.model.StudioGenerationResult
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.components.TtsCompactControlStrip
import com.example.ui.components.TtsListenIconButton
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafGlassSurfaceColor
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.viewmodel.StudioUiState

private val RESULT_TABS = listOf(
    EditTarget.TITLE,
    EditTarget.DESCRIPTION,
    EditTarget.HASHTAGS,
    EditTarget.KEYWORDS,
    EditTarget.POLL
)

/**
 * Viewport-Optimized Google / YouTube Studio Tabbed Results Pane.
 * Single unified action bar + crisp underline tabs + focused content viewport (zero long scrolling).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioResultsSection(
    result: StudioGenerationResult,
    activeTab: EditTarget,
    isTranslating: Boolean,
    onEditSetup: () -> Unit,
    onNewProject: () -> Unit,
    onSelectTab: (EditTarget) -> Unit,
    onOpenLanguageSwitch: () -> Unit,
    onCopy: (String, String) -> Unit,
    onEditTitle: (Int, String) -> Unit,
    onFavoriteTitle: (Int) -> Unit,
    onEditDescription: (String) -> Unit,
    onRemoveHashtag: (String) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onSaveToProjects: () -> Unit,
    onRegenerateTitles: () -> Unit,
    onRegenerateDescription: () -> Unit,
    onRegenerateHashtags: () -> Unit,
    onRegenerateKeywords: () -> Unit,
    onUpdatePoll: (CommunityPollDraft) -> Unit = {},
    onRegeneratePoll: (Boolean?) -> Unit = {},
    activeScanIqPopup: ScanIqVerificationResult? = null,
    editedTitleIndices: Set<Int> = emptySet(),
    onOpenScanIqPopup: () -> Unit = {},
    onDismissScanIqPopup: () -> Unit = {},
    onScanIqAction: (ScanIqPopupAction) -> Unit = {},
    onOpenTrendsUrl: (String) -> Unit = {},
    onUnlockAgencyPackAd: () -> Unit = {},
    onOpenPlans: () -> Unit = {},
    onTrackPreferenceAction: (PreferenceAction) -> Unit = {},
    onResetStyleMemory: () -> Unit = {},
    onExportBundleJson: () -> Unit = {},
    onToast: (String) -> Unit = {}
) {
    val isSelfVerifiedScanIq = result.scanIqResult?.selfVerified == true
    var editingTitleIndex by remember { mutableStateOf<Int?>(null) }
    var editingTitleDraft by remember { mutableStateOf("") }
    var editingDescriptionDialog by remember { mutableStateOf(false) }
    var editingDescDraft by remember { mutableStateOf("") }
    var editingPollDialog by remember { mutableStateOf(false) }
    var editingPollQuestion by remember { mutableStateOf("") }
    var editingPollOptionsText by remember { mutableStateOf("") }
    var editingPollIncludeOther by remember { mutableStateOf(true) }
    var newKeywordInput by remember { mutableStateOf("") }
    var activePolicyAlertPopup by remember { mutableStateOf<PolicyViolationAlert?>(null) }

    val resolvedTab = if (activeTab in RESULT_TABS) activeTab else EditTarget.TITLE
    val tabs = remember(result.titles.size, result.hashtags.size, result.keywords.size, result.communityPoll) {
        RESULT_TABS.map { tab ->
            val suffix = when (tab) {
                EditTarget.TITLE -> if (result.titles.isNotEmpty()) " (${result.titles.size})" else ""
                EditTarget.HASHTAGS -> if (result.hashtags.isNotEmpty()) " (${result.hashtags.size})" else ""
                EditTarget.KEYWORDS -> if (result.keywords.isNotEmpty()) " (${result.keywords.size})" else ""
                EditTarget.POLL -> if (result.communityPoll != null && result.communityPoll.options.isNotEmpty()) {
                    " (${result.communityPoll.options.size})"
                } else ""
                else -> ""
            }
            MinesafTabSpec(
                key = tab.name,
                label = "${tab.shortLabel}$suffix",
                testTag = "results_tab_${tab.shortLabel.lowercase().replace("# ", "hash_").replace(" ", "_")}"
            )
        }
    }

    val isDark = LocalMinesafDarkTheme.current
    val ttsMuted by SkripzoTtsManager.isMuted.collectAsStateWithLifecycle()
    val ttsSpeechRate by SkripzoTtsManager.speechRate.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Sleek Frosted Glass Results Control Strip (Score + Language + Global Mute/Speed + Actions)
        Surface(
            color = minesafGlassSurfaceColor(isDark = isDark, elevated = true),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = "SEO Score",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${result.qualityAlignmentScore}% SEO",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !isTranslating, onClick = onOpenLanguageSwitch)
                                .testTag("instant_language_switch_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isTranslating) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Translate,
                                        contentDescription = "Switch Language",
                                        modifier = Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = result.outputLanguage,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Compact 1-tap Global Sound / Mute (Band) toggle + Speed cycle pill
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (ttsMuted) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                0.75.dp,
                                if (ttsMuted) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { SkripzoTtsManager.toggleMute(onToast) }
                                .testTag("results_global_mute_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (ttsMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                                    contentDescription = if (ttsMuted) "Sound Muted (Band)" else "Mute Sound (Band)",
                                    tint = if (ttsMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (ttsMuted) "Muted" else "Sound",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = if (ttsMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val next = SkripzoTtsManager.cycleSpeechRate()
                                    onToast("Voice speed: ${next}x")
                                }
                                .testTag("results_tts_speed_pill")
                        ) {
                            Text(
                                text = "${ttsSpeechRate}x",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onEditSetup,
                            modifier = Modifier.testTag("results_edit_inputs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Edit Setup",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onNewProject,
                            modifier = Modifier.testTag("results_new_project_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "New Project",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Copy Full Pack + Save Project inline strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (result.scanIqResult?.canDirectCopyExport == false) {
                                onOpenScanIqPopup()
                                return@OutlinedButton
                            }
                            val fullPack = buildString {
                                if (result.titles.isNotEmpty()) {
                                    appendLine("TITLES:")
                                    result.titles.forEachIndexed { idx, t -> appendLine("${idx + 1}. $t") }
                                    appendLine()
                                }
                                if (result.description.isNotBlank()) {
                                    appendLine("DESCRIPTION:")
                                    appendLine(result.description)
                                    appendLine()
                                }
                                if (result.hashtags.isNotEmpty()) {
                                    appendLine("HASHTAGS:")
                                    appendLine(result.hashtags.joinToString(" "))
                                    appendLine()
                                }
                                if (result.keywords.isNotEmpty()) {
                                    appendLine("KEYWORDS:")
                                    appendLine(result.keywords.joinToString(", "))
                                    appendLine()
                                }
                                result.communityPoll?.let { poll ->
                                    appendLine("COMMUNITY POLL:")
                                    appendLine(poll.toFormattedCopyText())
                                }
                            }.trim()
                            onCopy("Full SEO Pack", fullPack)
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_full_seo_pack_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Copy Pack", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    Button(
                        onClick = onSaveToProjects,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_to_projects_button")
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save Project", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(minesafSpecularTopHighlight(isDark))
        )

        // YouTube Policy & Monetization Guardrail Alert Strip
        if (result.policyAlerts.isNotEmpty()) {
            val (dangerBg, dangerFg) = com.example.ui.theme.skripzoDangerColors(isDark)
            val dangerRim = com.example.ui.theme.skripzoDangerBorder(isDark)
            Surface(
                color = dangerBg,
                border = BorderStroke(1.dp, dangerRim),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("results_policy_guardrail_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚠️ Policy Guardrail:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = dangerFg
                    )
                    result.policyAlerts.forEach { alert ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { activePolicyAlertPopup = alert }
                        ) {
                            Text(
                                text = "⚠️ ${alert.detectedToken}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "Blocked from output • Tap tag for safe alternatives",
                        style = MaterialTheme.typography.labelSmall,
                        color = dangerFg
                    )
                }
            }
        }

        activePolicyAlertPopup?.let { alert ->
            YouTubePolicyViolationPopupDialog(
                alert = alert,
                onReplaceWithAlternative = null,
                onDismiss = { activePolicyAlertPopup = null }
            )
        }

        activeScanIqPopup?.let { scanResult ->
            ScanIqVerificationPopupDialog(
                verificationResult = scanResult,
                onAction = onScanIqAction,
                onDismiss = onDismissScanIqPopup
            )
        }

        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            RankIqContextSummaryBar(
                result = result,
                onOpenTrendsUrl = onOpenTrendsUrl,
                onOpenScanIqPopup = onOpenScanIqPopup,
                onResetStyleMemory = onResetStyleMemory,
                onExportBundleJson = onExportBundleJson
            )
        }

        // 2. Crisp Google / YouTube Underline Output Tabs
        MinesafUnderlineTabBar(
            tabs = tabs,
            selectedKey = resolvedTab.name,
            onSelect = { key ->
                RESULT_TABS.firstOrNull { it.name == key }?.let(onSelectTab)
            }
        )

        // 3. Focused Active Tab Viewport (cleanly sized to remaining screen height)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (resolvedTab) {
                EditTarget.TITLE -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "SEO Title (${result.titles.size})",
                            subtitle = "Best Recommended Title + {title} #keyword paired format",
                            icon = Icons.Outlined.Title,
                            trailing = {
                                IconButton(
                                    onClick = onRegenerateTitles,
                                    modifier = Modifier.testTag("regen_titles_button")
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Titles")
                                }
                            }
                        )
                        if (result.titles.isEmpty()) {
                            EmptyResultSectionBanner(
                                label = "Titles not generated in this pack yet.",
                                buttonLabel = "Generate Titles",
                                onAction = onRegenerateTitles
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                result.titles.forEachIndexed { idx, title ->
                                    val isBestRec = idx == result.bestRecommendedTitleIndex
                                    val isFav = result.favoriteTitleIndex == idx
                                    val pairedForm = result.pairedTitlesWithHashtag.getOrNull(idx) ?: title
                                    val scoreDetail = result.titleScores.firstOrNull { it.title == title }
                                        ?: result.titleScores.getOrNull(idx)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isFav || isBestRec) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        },
                                        border = if (isFav || isBestRec) {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                        } else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isBestRec || scoreDetail != null) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (isBestRec) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = MaterialTheme.colorScheme.primary
                                                        ) {
                                                            Text(
                                                                text = "★ Best Recommended Title",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    if (scoreDetail != null) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = MaterialTheme.colorScheme.secondaryContainer
                                                        ) {
                                                            val slotLabel = scoreDetail.slot.replace('_', ' ')
                                                                .replaceFirstChar { it.uppercase() }
                                                            Text(
                                                                text = "$slotLabel • ${(scoreDetail.score * 100).toInt()}%",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isBestRec) FontWeight.Bold else FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${title.length} chars • {title} #keyword ready",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (title.length > 85) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    TtsListenIconButton(
                                                        utteranceKey = "seo_title_$idx",
                                                        text = title,
                                                        languageLabel = result.outputLanguage,
                                                        isPublicSeoField = true,
                                                        selfVerified = isSelfVerifiedScanIq,
                                                        onBlockedByScanIq = { verdict ->
                                                            onToast(verdict.message)
                                                            onOpenScanIqPopup()
                                                        },
                                                        onStatusMessage = onToast,
                                                        contentDescription = "Listen to Title"
                                                    )
                                                    IconButton(onClick = { onFavoriteTitle(idx) }) {
                                                        Icon(
                                                            if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                            contentDescription = "Favorite Title",
                                                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            editingTitleIndex = idx
                                                            editingTitleDraft = title
                                                        }
                                                    ) {
                                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Title", modifier = Modifier.size(17.dp))
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            onTrackPreferenceAction(
                                                                if (idx in editedTitleIndices) PreferenceAction.EDIT_COPY_TITLE
                                                                else PreferenceAction.COPY_TITLE
                                                            )
                                                            onCopy("Title", pairedForm)
                                                        }
                                                    ) {
                                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Title", modifier = Modifier.size(17.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                HookAndCutExtrasSection(
                                    hookIqHooks = result.hookIqOpeningHooks,
                                    cutIqBeats = result.cutIqShortsBeats,
                                    onCopy = onCopy
                                )

                                AgencyPackAnglesCard(
                                    unlocked = result.agencyPackUnlocked,
                                    angles = result.agencyPackAngles,
                                    agencyBundle = result.agencyPackBundle,
                                    onCopy = onCopy,
                                    onUnlockViaAd = onUnlockAgencyPackAd,
                                    onOpenPlans = onOpenPlans,
                                    onExportBundleJson = onExportBundleJson
                                )
                            }
                        }
                    }
                }

                EditTarget.DESCRIPTION -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "SEO Description",
                            subtitle = "5-Part Branded & Search-Optimized (No keyword stuffing)",
                            icon = Icons.Outlined.TextFields,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TtsListenIconButton(
                                        utteranceKey = "seo_description",
                                        text = result.description,
                                        languageLabel = result.outputLanguage,
                                        isPublicSeoField = true,
                                        selfVerified = isSelfVerifiedScanIq,
                                        onBlockedByScanIq = { verdict ->
                                            onToast(verdict.message)
                                            onOpenScanIqPopup()
                                        },
                                        onStatusMessage = onToast,
                                        contentDescription = "Listen to Description"
                                    )
                                    IconButton(
                                        onClick = {
                                            editingDescDraft = result.description
                                            editingDescriptionDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Description", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            onTrackPreferenceAction(PreferenceAction.COPY_DESC)
                                            onCopy("Description", result.description)
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Description", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = onRegenerateDescription
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Description", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )
                        if (result.description.isBlank()) {
                            EmptyResultSectionBanner(
                                label = "Description not generated in this pack yet.",
                                buttonLabel = "Generate Description",
                                onAction = onRegenerateDescription
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                Text(
                                    text = result.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                }

                EditTarget.HASHTAGS -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "SEO Hashtags (${result.hashtags.size})",
                            subtitle = "Broad, niche & topic-specific (3–5 #)",
                            icon = Icons.Outlined.Tag,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TtsListenIconButton(
                                        utteranceKey = "seo_hashtags",
                                        text = result.hashtags.joinToString(", "),
                                        languageLabel = result.outputLanguage,
                                        isPublicSeoField = true,
                                        selfVerified = isSelfVerifiedScanIq,
                                        onBlockedByScanIq = { verdict ->
                                            onToast(verdict.message)
                                            onOpenScanIqPopup()
                                        },
                                        onStatusMessage = onToast,
                                        contentDescription = "Listen to Hashtags"
                                    )
                                    TextButton(onClick = { onCopy("Hashtags", result.hashtags.joinToString(" ")) }) {
                                        Text("Copy All")
                                    }
                                    IconButton(onClick = onRegenerateHashtags) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Hashtags", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )
                        if (result.hashtags.isEmpty()) {
                            EmptyResultSectionBanner(
                                label = "Hashtags not generated in this pack yet.",
                                buttonLabel = "Generate Hashtags",
                                onAction = onRegenerateHashtags
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                result.hashtags.forEach { tag ->
                                    InputChip(
                                        selected = true,
                                        onClick = { onCopy("Hashtag", tag) },
                                        label = { Text(text = tag, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remove $tag",
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onRemoveHashtag(tag) }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                EditTarget.POLL -> {
                    val poll = result.communityPoll
                    val isScanSafeForExport = result.scanIqResult?.canDirectCopyExport != false
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 10.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "Community Poll",
                            subtitle = if (poll == null) {
                                "Script-grounded audience poll (2–4 choices + Other)"
                            } else {
                                val modeLabel = if (poll.pollType == "yes_no") "Yes / No Poll" else "${poll.options.size}-Option Poll"
                                "$modeLabel • ${poll.language}"
                            },
                            icon = Icons.Outlined.Analytics,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (poll != null) {
                                        TtsListenIconButton(
                                            utteranceKey = "seo_community_poll",
                                            text = poll.toFormattedCopyText(),
                                            languageLabel = poll.language,
                                            isPublicSeoField = true,
                                            selfVerified = isSelfVerifiedScanIq,
                                            onBlockedByScanIq = { verdict ->
                                                onToast(verdict.message)
                                                onOpenScanIqPopup()
                                            },
                                            onStatusMessage = onToast,
                                            contentDescription = "Listen to Community Poll"
                                        )
                                        IconButton(
                                            onClick = {
                                                editingPollQuestion = poll.question
                                                editingPollOptionsText = poll.options.joinToString("\n")
                                                editingPollIncludeOther = poll.includeOtherReplySlot
                                                editingPollDialog = true
                                            },
                                            modifier = Modifier.testTag("edit_community_poll_button")
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Community Poll", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                if (!isScanSafeForExport) {
                                                    onOpenScanIqPopup()
                                                } else {
                                                    onCopy("Community Poll", poll.toFormattedCopyText())
                                                }
                                            },
                                            modifier = Modifier.testTag("header_copy_poll_button")
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Community Poll", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRegeneratePoll(null) },
                                        modifier = Modifier.testTag("regen_community_poll_button")
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Community Poll", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )

                        if (poll == null) {
                            EmptyResultSectionBanner(
                                label = "Community Poll was not included in this pack yet.",
                                buttonLabel = "Generate Community Poll",
                                onAction = { onRegeneratePoll(null) }
                            )
                        } else {
                            // ScanIQ pre-export check pill
                            val isDarkTheme = LocalMinesafDarkTheme.current
                            val (okBg, okFg) = com.example.ui.theme.skripzoSuccessColors(isDarkTheme)
                            val okRim = com.example.ui.theme.skripzoSuccessBorder(isDarkTheme)
                            val (errBg, errFg) = com.example.ui.theme.skripzoDangerColors(isDarkTheme)
                            val errRim = com.example.ui.theme.skripzoDangerBorder(isDarkTheme)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isScanSafeForExport) okBg else errBg,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (isScanSafeForExport) okRim else errRim
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenScanIqPopup() }
                                    .testTag("poll_scaniq_check_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isScanSafeForExport) Icons.Outlined.Verified else Icons.Outlined.Shield,
                                        contentDescription = "ScanIQ Poll Check",
                                        tint = if (isScanSafeForExport) okFg else errFg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isScanSafeForExport) {
                                            "ScanIQ Pre-Export Check Passed • Ready to copy & post"
                                        } else {
                                            "ScanIQ Pre-Export Review Needed • Tap to verify before copying"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isScanSafeForExport) okFg else errFg,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Quick format controls: Choice (2-4) | Yes / No | + Other Slot
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val isChoice = poll.pollType != "yes_no"
                                val isYesNo = poll.pollType == "yes_no"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isChoice) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isChoice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onRegeneratePoll(false) }
                                        .testTag("poll_mode_choice_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                        Text(
                                            text = if (isChoice) "✓ Choice (2–4)" else "Choice (2–4)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isChoice) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isChoice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isYesNo) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isYesNo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(0.88f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onRegeneratePoll(true) }
                                        .testTag("poll_mode_yesno_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                        Text(
                                            text = if (isYesNo) "✓ Yes / No" else "Yes / No",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isYesNo) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isYesNo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (poll.includeOtherReplySlot) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (poll.includeOtherReplySlot) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onUpdatePoll(poll.copy(includeOtherReplySlot = !poll.includeOtherReplySlot))
                                        }
                                        .testTag("poll_toggle_other_slot")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                        Text(
                                            text = if (poll.includeOtherReplySlot) "✓ Other Slot" else "+ Other Slot",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (poll.includeOtherReplySlot) FontWeight.Bold else FontWeight.Medium,
                                            color = if (poll.includeOtherReplySlot) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Poll Question",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = poll.question,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.testTag("community_poll_question_text")
                                        )
                                    }
                                }

                                poll.options.forEachIndexed { idx, opt ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (!isScanSafeForExport) onOpenScanIqPopup()
                                                else onCopy("Poll Option ${idx + 1}", opt)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Text(
                                                text = opt,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                if (poll.includeOtherReplySlot) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                                text = poll.otherReplySlotLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (!isScanSafeForExport) {
                                        onOpenScanIqPopup()
                                    } else {
                                        onCopy("Community Poll", poll.toFormattedCopyText())
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_community_poll_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isScanSafeForExport) "Copy Community Poll" else "Review ScanIQ Before Copy",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                EditTarget.KEYWORDS,
                EditTarget.COMMENT,
                EditTarget.SCRIPT -> {
                    val usedChars = remember(result.keywords) { result.keywords.joinToString(", ").length }
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "SEO Keywords (${result.keywords.size})",
                            subtitle = "$usedChars / 500 chars • ${result.estimateLabel}",
                            icon = Icons.Outlined.Tag,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TtsListenIconButton(
                                        utteranceKey = "seo_keywords",
                                        text = result.keywords.joinToString(", "),
                                        languageLabel = result.outputLanguage,
                                        isPublicSeoField = true,
                                        selfVerified = isSelfVerifiedScanIq,
                                        onBlockedByScanIq = { verdict ->
                                            onToast(verdict.message)
                                            onOpenScanIqPopup()
                                        },
                                        onStatusMessage = onToast,
                                        contentDescription = "Listen to Keywords"
                                    )
                                    TextButton(onClick = { onCopy("Keywords", result.keywords.joinToString(", ")) }) {
                                        Text("Copy All")
                                    }
                                    IconButton(onClick = onRegenerateKeywords) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Keywords", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )

                        LinearProgressIndicator(
                            progress = { (usedChars / 500f).coerceIn(0f, 1f) },
                            color = if (usedChars > 480) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )

                        if (result.keywords.isEmpty()) {
                            EmptyResultSectionBanner(
                                label = "Keywords not generated in this pack yet.",
                                buttonLabel = "Generate Keywords",
                                onAction = onRegenerateKeywords
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (result.keywordCategoryGroups.isNotEmpty()) {
                                    result.keywordCategoryGroups.forEach { group ->
                                        Text(
                                            text = group.categoryTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            group.items.forEach { kw ->
                                                InputChip(
                                                    selected = false,
                                                    onClick = { onCopy("Keyword", kw) },
                                                    label = { Text(text = kw, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                    trailingIcon = {
                                                        Icon(
                                                            Icons.Outlined.Close,
                                                            contentDescription = "Remove $kw",
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .clickable { onRemoveKeyword(kw) }
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        result.keywords.forEach { kw ->
                                            InputChip(
                                                selected = false,
                                                onClick = { onCopy("Keyword", kw) },
                                                label = { Text(text = kw, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.Outlined.Close,
                                                        contentDescription = "Remove $kw",
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable { onRemoveKeyword(kw) }
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newKeywordInput,
                                onValueChange = { newKeywordInput = it },
                                placeholder = { Text("Add custom search keyword...") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = minesafGlassTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (newKeywordInput.isNotBlank()) {
                                        onAddKeyword(newKeywordInput)
                                        newKeywordInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add Keyword", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    editingTitleIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingTitleIndex = null },
            title = { Text("Edit Title") },
            text = {
                OutlinedTextField(
                    value = editingTitleDraft,
                    onValueChange = { editingTitleDraft = it },
                    label = { Text("Title (${editingTitleDraft.length} chars)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onEditTitle(idx, editingTitleDraft.trim())
                    editingTitleIndex = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingTitleIndex = null }) { Text("Cancel") }
            }
        )
    }

    if (editingDescriptionDialog) {
        AlertDialog(
            onDismissRequest = { editingDescriptionDialog = false },
            title = { Text("Edit Description") },
            text = {
                OutlinedTextField(
                    value = editingDescDraft,
                    onValueChange = { editingDescDraft = it },
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onEditDescription(editingDescDraft.trim())
                    editingDescriptionDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingDescriptionDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (editingPollDialog) {
        val activePoll = result.communityPoll
        if (activePoll != null) {
            AlertDialog(
                onDismissRequest = { editingPollDialog = false },
                title = { Text("Edit Community Poll") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = editingPollQuestion,
                            onValueChange = { editingPollQuestion = it },
                            label = { Text("Poll Question") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editingPollOptionsText,
                            onValueChange = { editingPollOptionsText = it },
                            label = { Text("Options (1 per line, 2–4)") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Include \"Other / Reply below\" slot",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = editingPollIncludeOther,
                                onCheckedChange = { editingPollIncludeOther = it }
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val parsedOpts = editingPollOptionsText
                            .lines()
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .take(4)
                        val safeOpts = if (parsedOpts.size >= 2) parsedOpts else activePoll.options
                        val safeQuestion = editingPollQuestion.trim().ifBlank { activePoll.question }
                        val inferredType = if (safeOpts.size == 2 && safeOpts.any { it.startsWith("Yes", ignoreCase = true) || it.startsWith("Haan", ignoreCase = true) }) {
                            "yes_no"
                        } else {
                            "choice"
                        }
                        onUpdatePoll(
                            activePoll.copy(
                                question = safeQuestion,
                                options = safeOpts,
                                pollType = inferredType,
                                includeOtherReplySlot = editingPollIncludeOther
                            )
                        )
                        editingPollDialog = false
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { editingPollDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun EmptyResultSectionBanner(
    label: String,
    buttonLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(buttonLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * 1. Collapsed Floating Dock directly above the docked bottom navigation bar.
 * Slim 1-line dark floating bar ("Refine with AI... ▲") so it never blocks results or overlaps toasts.
 */
@Composable
fun RefineWithAiFloatingDock(
    activeScope: EditTarget,
    onOpenSheet: () -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val dockShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = dockShape,
            color = if (isDark) Color(0xFF131C2E) else Color(0xFF0F172A),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.55f else 0.40f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .shadow(
                    elevation = if (isDark) 4.dp else 6.dp,
                    shape = dockShape,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                )
                .clip(dockShape)
                .clickable(onClick = onOpenSheet)
                .testTag("chat_expand_toggle")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(minesafBrandGradient()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Refine with AI... ▲",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = activeScope.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primaryContainer.let {
                                if (isDark) Color(0xFF5EEAD4) else Color.White
                            },
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ExpandLess,
                        contentDescription = "Open Refine with AI Drawer",
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * 2. Expanded "Minesaf AI Chat" Modal Bottom Sheet Drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefineWithAiBottomSheet(
    studio: StudioUiState,
    onSelectTarget: (EditTarget) -> Unit,
    onPromptChange: (String) -> Unit,
    onQuickChipClick: (String) -> Unit,
    onSend: () -> Unit,
    onApplyProposal: (String) -> Unit,
    onRetryMessage: (ChatEditMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val isDark = LocalMinesafDarkTheme.current

    val quickActions = remember(studio.chatTarget) {
        when (studio.chatTarget) {
            EditTarget.SCRIPT -> listOf("Check Hook Strength", "Recheck Keywords", "Fix Pacing", "Policy Safe Check")
            EditTarget.POLL -> listOf("Yes / No Poll", "3–4 Choice Options", "Shorter Question", "Toggle Other Slot")
            else -> listOf("Shorter & Punchier", "Keyword First", "Add Curiosity", "Check CTR Score")
        }
    }

    val threadBg = if (isDark) Color(0xFF0B0F17) else Color(0xFFF8FAFC)
    val dynamicPlaceholder = if (studio.chatTarget == EditTarget.SCRIPT) {
        "Ask about your script..."
    } else {
        "Ask AI to edit ${studio.chatTarget.shortLabel}..."
    }

    LaunchedEffect(studio.chatMessages.size) {
        if (studio.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(studio.chatMessages.lastIndex)
        }
    }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: "SKRIPZO Chat" + Green "On-Device" Badge + Close (✕) Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(minesafBrandGradient()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "SKRIPZO Chat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val (badgeBg, badgeFg) = com.example.ui.theme.skripzoSuccessColors(isDark)
                    Surface(
                        color = badgeBg,
                        border = BorderStroke(0.75.dp, com.example.ui.theme.skripzoSuccessBorder(isDark)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "On-Device",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close AI Chat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Target Scope Bar with 6 tabs: Title | Desc | # Tags | Keys | Poll | Script
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    EditTarget.entries.forEach { target ->
                        val selected = studio.chatTarget == target
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onSelectTarget(target) }
                                .testTag("chat_target_${target.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = target.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Chat Thread Container
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = threadBg,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 170.dp, max = 270.dp),
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(studio.chatMessages, key = { it.id }) { msg ->
                        ChatDrawerMessageRow(
                            message = msg,
                            isDark = isDark,
                            isProcessing = studio.isChatProcessing,
                            onApply = { onApplyProposal(msg.id) },
                            onRetry = { onRetryMessage(msg) }
                        )
                    }
                }
            }

            // Clean 2x2 Quick-Action Chip Grid (Zero Text Truncation)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                quickActions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { chip ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !studio.isChatProcessing) { onQuickChipClick(chip) }
                                    .testTag("chat_quick_${chip.lowercase().replace(" ", "_").replace("&", "and")}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Pill-Shaped Input Bar + Circular Accent Send Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = studio.chatPrompt,
                    onValueChange = onPromptChange,
                    placeholder = {
                        Text(
                            text = dynamicPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = minesafGlassTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_chat_prompt_input")
                )

                val canSend = studio.chatPrompt.isNotBlank() && !studio.isChatProcessing
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                minesafBrandGradient()
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            }
                        )
                        .clickable(enabled = canSend, onClick = onSend)
                        .testTag("gemini_chat_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (studio.isChatProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send AI Prompt",
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_AI_DISCLAIMER,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "legacy_refine_ai_disclaimer_footer"
            )
        }
    }
}

@Composable
private fun ChatDrawerMessageRow(
    message: ChatEditMessage,
    isDark: Boolean,
    isProcessing: Boolean,
    onApply: () -> Unit,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        if (message.fromUser) {
            Surface(
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "You • ${message.target.shortLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        } else {
            val hasPreview = message.previewBody.isNotBlank() || message.proposedItems.isNotEmpty()
            val (okBg, okFg) = com.example.ui.theme.skripzoSuccessColors(isDark)
            val okRim = com.example.ui.theme.skripzoSuccessBorder(isDark)
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(0.94f)
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SKRIPZO • ${message.target.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (message.applied) {
                            Text(
                                text = "✓ Applied",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = okFg
                            )
                        }
                    }

                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (hasPreview) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = okBg,
                            border = BorderStroke(0.85.dp, okRim),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (message.previewHeadline.isNotBlank()) {
                                    Text(
                                        text = message.previewHeadline,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = okFg
                                    )
                                }
                                if (message.previewBody.isNotBlank()) {
                                    Text(
                                        text = message.previewBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onApply,
                                        enabled = !message.applied && message.proposedItems.isNotEmpty() && !isProcessing,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
                                            disabledContentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(0.92f)
                                            .height(48.dp)
                                            .testTag("chat_apply_button_${message.id}")
                                    ) {
                                        Text(
                                            text = if (message.applied) "✓ Applied" else "✓ Apply",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onRetry,
                                        enabled = !isProcessing,
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(1.08f)
                                            .height(48.dp)
                                            .testTag("chat_retry_button_${message.id}")
                                    ) {
                                        Text(
                                            text = "↻ Retry / Recheck",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
