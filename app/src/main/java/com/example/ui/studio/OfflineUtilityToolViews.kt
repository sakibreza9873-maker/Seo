package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.OfflineUtilityToolsEngine
import com.example.data.ai.TextCaseMode
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HashtagCounterToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onCopy: (String, String) -> Unit,
    onActionPerformed: () -> Unit,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val result = remember(input) { OfflineUtilityToolsEngine.cleanAndCountHashtags(input) }
    val scheme = MaterialTheme.colorScheme

    StudioRecessedInputCard(
        label = "Paste Hashtags (spaces, commas, or new lines)",
        value = input,
        onValueChange = onInputChange,
        placeholder = "#youtube #shorts #seo youtube #creator ...",
        languageLabel = languageLabel,
        ttsKey = "util_hashtag_counter",
        minHeight = 160.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OfflineMetricTile(
            label = "Unique Tags",
            value = "${result.totalCount} / 30",
            isAlert = result.overLimit,
            modifier = Modifier.weight(1f)
        )
        OfflineMetricTile(
            label = "Duplicates Removed",
            value = "${result.removedDuplicates}",
            isAlert = false,
            modifier = Modifier.weight(1f)
        )
    }

    if (result.totalCount > 0) {
        SkripzoNeuCard(cornerRadius = 20.dp) {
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
                        text = if (result.overLimit) "Over 30-tag limit" else "Ready for YouTube & IG",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (result.overLimit) scheme.error else scheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (result.overLimit) scheme.errorContainer else scheme.primaryContainer
                    ) {
                        Text(
                            text = if (result.overLimit) "Trim ${result.totalCount - 30}" else "Safe",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (result.overLimit) scheme.onErrorContainer else scheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.background,
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = result.formattedSpace,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                        color = scheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkripzoNeuButton(
                        onClick = {
                            onCopy("Hashtags", result.formattedSpace)
                            onActionPerformed()
                        },
                        isAccent = true,
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hashtag_copy_space_btn")
                    ) {
                        Text("Copy #Tags", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                    }
                    SkripzoNeuButton(
                        onClick = {
                            onCopy("Hashtags (Comma)", result.formattedComma)
                            onActionPerformed()
                        },
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy Comma", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScriptTimerToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val result = remember(input) { OfflineUtilityToolsEngine.calculateScriptTimer(input) }
    val scheme = MaterialTheme.colorScheme

    StudioRecessedInputCard(
        label = "Paste Your Script",
        value = input,
        onValueChange = onInputChange,
        placeholder = "Write or paste your narration script to estimate length...",
        languageLabel = languageLabel,
        ttsKey = "util_script_timer",
        minHeight = 164.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (result.fitsShorts) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(1.dp, if (result.fitsShorts) scheme.primary.copy(alpha = 0.4f) else SkripzoNeuTokens.Divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.formatBadge,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (result.fitsShorts) scheme.primary else scheme.onSurface
                )
                Text(
                    text = "${result.wordCount} words • ${result.charCount} chars",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Text(
                text = OfflineUtilityToolsEngine.formatDurationMmSs(result.normalSeconds),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = scheme.primary
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OfflineMetricTile(
            label = "Slow (110 wpm)",
            value = OfflineUtilityToolsEngine.formatDurationMmSs(result.slowSeconds),
            isAlert = false,
            modifier = Modifier.weight(1f)
        )
        OfflineMetricTile(
            label = "Normal (140)",
            value = OfflineUtilityToolsEngine.formatDurationMmSs(result.normalSeconds),
            isAlert = false,
            modifier = Modifier.weight(1f)
        )
        OfflineMetricTile(
            label = "Fast (175)",
            value = OfflineUtilityToolsEngine.formatDurationMmSs(result.fastSeconds),
            isAlert = false,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun CharLineCounterToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val result = remember(input) { OfflineUtilityToolsEngine.countCharsAndLines(input) }

    StudioRecessedInputCard(
        label = "Type or Paste Text",
        value = input,
        onValueChange = onInputChange,
        placeholder = "Check exact character, word, line, and platform limits...",
        languageLabel = languageLabel,
        ttsKey = "util_char_line_counter",
        minHeight = 164.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OfflineMetricTile("Chars", "${result.charCount}", false, Modifier.weight(1f))
        OfflineMetricTile("Words", "${result.wordCount}", false, Modifier.weight(1f))
        OfflineMetricTile("Lines", "${result.lineCount}", false, Modifier.weight(1f))
        OfflineMetricTile("No Space", "${result.charNoSpaces}", false, Modifier.weight(1f))
    }

    SkripzoNeuCard(cornerRadius = 20.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlatformLimitBar("YouTube Title", result.charCount, 100, result.ytTitleProgress, result.ytTitleExceeded)
            PlatformLimitBar("Instagram Bio", result.charCount, 150, result.igBioProgress, result.igBioExceeded)
            PlatformLimitBar("YouTube Description", result.charCount, 5000, result.ytDescProgress, result.ytDescExceeded)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SymbolPackToolView(
    onCopy: (String, String) -> Unit,
    onActionPerformed: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    OfflineUtilityToolsEngine.CREATOR_SYMBOL_CATEGORIES.forEach { category ->
        SkripzoNeuCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    category.symbols.forEach { symbol ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = scheme.background,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    onCopy("Symbol", symbol)
                                    onActionPerformed()
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = symbol,
                                    fontSize = if (symbol.length > 3) 13.sp else 18.sp,
                                    color = scheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimestampValidatorToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onActionPerformed: () -> Unit,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val validation = remember(input) { OfflineUtilityToolsEngine.validateTimestamps(input) }
    val scheme = MaterialTheme.colorScheme

    StudioRecessedInputCard(
        label = "Paste YouTube Chapters",
        value = input,
        onValueChange = onInputChange,
        placeholder = "00:00 Intro\n00:35 Setup\n01:20 Key Tips\n03:00 Final Wrap",
        languageLabel = languageLabel,
        ttsKey = "util_timestamp_check",
        minHeight = 164.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            validation.checks.isEmpty() -> scheme.surface
            validation.allPassed -> scheme.primaryContainer
            else -> scheme.errorContainer
        },
        border = BorderStroke(
            1.dp,
            when {
                validation.checks.isEmpty() -> SkripzoNeuTokens.Divider
                validation.allPassed -> scheme.primary.copy(alpha = 0.4f)
                else -> scheme.error.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (validation.allPassed) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                contentDescription = null,
                tint = when {
                    validation.checks.isEmpty() -> scheme.onSurfaceVariant
                    validation.allPassed -> scheme.primary
                    else -> scheme.error
                },
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = validation.summary,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (validation.checks.isNotEmpty()) {
        SkripzoNeuCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RuleChip("00:00 Start", validation.startsAtZero, Modifier.weight(1f))
                    RuleChip("3+ Chaps", validation.meetsMinCount, Modifier.weight(1f))
                    RuleChip("Ascending", validation.strictlyAscending, Modifier.weight(1f))
                    RuleChip("10s Gap", validation.meetsMinGap, Modifier.weight(1f))
                }
                HorizontalDivider(color = SkripzoNeuTokens.Divider)
                validation.checks.forEach { check ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (check.isValid) scheme.primaryContainer.copy(alpha = 0.45f) else scheme.errorContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text(
                                text = "L${check.lineNumber}: ${check.rawLine}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Text(
                                text = check.issue ?: "Valid chapter",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (check.isValid) scheme.primary else scheme.error
                            )
                        }
                    }
                }
            }
        }
        SkripzoNeuButton(
            onClick = { onActionPerformed() },
            height = 48.dp,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Re-check Chapters", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
        }
    }
}

@Composable
internal fun BioDisclaimerPackToolView(
    onCopy: (String, String) -> Unit,
    onActionPerformed: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    OfflineUtilityToolsEngine.OFFLINE_TEMPLATES.forEach { template ->
        SkripzoNeuCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface
                        )
                        Text(
                            text = template.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = scheme.primaryContainer,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) {
                                onCopy(template.title, template.body)
                                onActionPerformed()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy template",
                                tint = scheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Copy",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = scheme.primary
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.background,
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = template.body,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun KeywordDensityToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val result = remember(input) { OfflineUtilityToolsEngine.analyzeKeywordDensity(input) }
    val scheme = MaterialTheme.colorScheme

    StudioRecessedInputCard(
        label = "Paste Script or Description",
        value = input,
        onValueChange = onInputChange,
        placeholder = "Paste your text to find top repeated keywords and density %...",
        languageLabel = languageLabel,
        ttsKey = "util_keyword_density",
        minHeight = 160.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OfflineMetricTile("Total Words", "${result.totalWords}", false, Modifier.weight(1f))
        OfflineMetricTile("Key Words", "${result.analyzedWords}", false, Modifier.weight(1f))
        OfflineMetricTile("Unique", "${result.uniqueWords}", false, Modifier.weight(1f))
    }

    if (result.topWords.isNotEmpty()) {
        SkripzoNeuCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Top Repeated Keywords",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                result.topWords.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.word,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Text(
                                text = "${item.count}x • ${item.densityPercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (item.densityPercent.toFloat() / 12f).coerceIn(0.05f, 1f) },
                            color = scheme.primary,
                            trackColor = scheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TextCaseCleanerToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onTransform: (String) -> Unit,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    StudioRecessedInputCard(
        label = "Text to Convert or Clean",
        value = input,
        onValueChange = onInputChange,
        placeholder = "Paste messy text, extra blank lines, or hidden symbols...",
        languageLabel = languageLabel,
        ttsKey = "util_text_case",
        minHeight = 164.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextCaseMode.entries.forEach { mode ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (mode == TextCaseMode.CLEAN) scheme.primary else scheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (mode == TextCaseMode.CLEAN) scheme.primary else SkripzoNeuTokens.Divider
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(enabled = input.isNotBlank(), role = Role.Button) {
                        val transformed = OfflineUtilityToolsEngine.transformTextCaseAndClean(input, mode)
                        onTransform(transformed)
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = if (mode == TextCaseMode.CLEAN) scheme.onPrimary else scheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineMetricTile(
    label: String,
    value: String,
    isAlert: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isAlert) scheme.errorContainer else scheme.surface,
        border = BorderStroke(1.dp, if (isAlert) scheme.error.copy(alpha = 0.4f) else SkripzoNeuTokens.Divider),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isAlert) scheme.error else scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlatformLimitBar(
    label: String,
    current: Int,
    limit: Int,
    progress: Float,
    exceeded: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface
            )
            Text(
                text = "$current / $limit",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (exceeded) scheme.error else scheme.primary
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = if (exceeded) scheme.error else scheme.primary,
            trackColor = if (exceeded) scheme.errorContainer else scheme.primaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun RuleChip(label: String, passed: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (passed) scheme.primaryContainer else scheme.errorContainer,
        modifier = modifier
    ) {
        Text(
            text = if (passed) "✓ $label" else "✗ $label",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = if (passed) scheme.primary else scheme.error,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        )
    }
}
