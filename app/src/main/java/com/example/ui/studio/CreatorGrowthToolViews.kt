package com.example.ui.studio

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.ai.CreatorGrowthToolsEngine
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens

@Composable
internal fun ScriptPaceCheckerToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onToast: (String) -> Unit,
    expandInput: Boolean = false,
    inputModifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var langMode by remember { mutableStateOf("Auto") }
    val result = remember(input, langMode) {
        CreatorGrowthToolsEngine.analyzeScriptPace(input, langMode)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("Auto", "Hindi", "English").forEach { mode ->
            val selected = langMode == mode
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) scheme.primary else scheme.surface,
                border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                modifier = Modifier
                    .clickable(role = Role.Tab) { langMode = mode }
                    .testTag("pace_lang_${mode.lowercase()}")
            ) {
                Text(
                    text = mode,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (selected) scheme.onPrimary else scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }

    StudioRecessedInputCard(
        label = "Paste Script (Hindi or English)",
        value = input,
        onValueChange = onInputChange,
        placeholder = "Paste your speaking script here to measure exact duration, WPM pace, and Shorts/Reels fit...",
        languageLabel = languageLabel,
        ttsKey = "util_pace_input",
        minHeight = if (expandInput) 180.dp else 130.dp,
        expandVertically = expandInput,
        modifier = inputModifier,
        onToast = onToast
    )

    SkripzoNeuCard(cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Speaking Duration",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SkripzoNeuTokens.MintAccentSoft
                ) {
                    Text(
                        text = result.languageDetected,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaceStatPill("Slow", CreatorGrowthToolsEngine.formatDuration(result.slowSeconds), Modifier.weight(1f))
                PaceStatPill("Normal", CreatorGrowthToolsEngine.formatDuration(result.normalSeconds), Modifier.weight(1f), highlighted = true)
                PaceStatPill("Fast", CreatorGrowthToolsEngine.formatDuration(result.fastSeconds), Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${result.wordCount} words • ${result.sentenceCount} sentences",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurfaceVariant
                )
                Text(
                    text = result.readabilityLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.primary
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = scheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = result.formatFit,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onPrimaryContainer
                    )
                    Text(
                        text = result.tip,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PaceStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) scheme.primaryContainer.copy(alpha = 0.85f) else scheme.background,
        border = BorderStroke(1.dp, if (highlighted) scheme.primary.copy(alpha = 0.45f) else SkripzoNeuTokens.Divider),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                color = if (highlighted) scheme.primary else scheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun HookTitleAnalyzerToolView(
    input: String,
    onInputChange: (String) -> Unit,
    languageLabel: String,
    onCopy: (String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val result = remember(input) { CreatorGrowthToolsEngine.analyzeHookOrTitle(input) }

    StudioRecessedInputCard(
        label = "Enter Title or Opening Hook",
        value = input,
        onValueChange = onInputChange,
        placeholder = "e.g., Stop Making These 3 Editing Mistakes That Kill Retention",
        languageLabel = languageLabel,
        ttsKey = "util_hook_analyzer_input",
        singleLine = false,
        minHeight = 96.dp,
        onToast = onToast
    )

    SkripzoNeuCard(cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hook Strength",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = result.gradeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${result.overallScore}/100",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = when {
                        result.overallScore >= 75 -> SkripzoNeuTokens.EmeraldActive
                        result.overallScore >= 50 -> scheme.primary
                        else -> scheme.error
                    }
                )
            }

            LinearProgressIndicator(
                progress = { (result.overallScore / 100f).coerceIn(0f, 1f) },
                color = when {
                    result.overallScore >= 75 -> SkripzoNeuTokens.EmeraldActive
                    result.overallScore >= 50 -> scheme.primary
                    else -> scheme.error
                },
                trackColor = scheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaceStatPill("Chars", "${result.charCount}/60", Modifier.weight(1f))
                PaceStatPill("Curiosity", "${result.curiosityScore}%", Modifier.weight(1f))
                PaceStatPill("Power Words", "${result.matchedPowerWords.size}", Modifier.weight(1f))
            }

            if (result.mobilePreview.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.background,
                    border = BorderStroke(1.dp, if (result.isTruncatedOnMobile) scheme.error.copy(alpha = 0.45f) else SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (result.isTruncatedOnMobile) "Mobile Preview (Truncated)" else "Mobile Preview (Fits Cleanly)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (result.isTruncatedOnMobile) scheme.error else SkripzoNeuTokens.EmeraldActive
                        )
                        Text(
                            text = result.mobilePreview,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface
                        )
                    }
                }
            }

            if (result.matchedPowerWords.isNotEmpty()) {
                Text(
                    text = "Detected triggers: ${result.matchedPowerWords.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SkripzoNeuTokens.EmeraldActive
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Improvements",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                result.suggestions.forEach { tip ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.padding(top = 2.dp).size(14.dp)
                        )
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (input.isNotBlank()) {
                SkripzoNeuButton(
                    onClick = { onCopy("Hook Title", input.trim()) },
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Title / Hook", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                }
            }
        }
    }
}

@Composable
internal fun DescHashtagBuilderToolView(
    onCopy: (String, String) -> Unit,
    onApplyToCreate: (String) -> Unit,
    recordAction: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val prefs = remember(context) { context.getSharedPreferences("skripzo_desc_builder", Context.MODE_PRIVATE) }

    var preset by remember { mutableStateOf(CreatorGrowthToolsEngine.DescPlatformPreset.YOUTUBE) }
    var summary by remember { mutableStateOf(prefs.getString("summary", "").orEmpty()) }
    var ctaText by remember { mutableStateOf(prefs.getString("cta", CreatorGrowthToolsEngine.CTA_PRESETS.first()).orEmpty()) }
    var hashtags by remember { mutableStateOf(prefs.getString("hashtags", "").orEmpty()) }
    var ytLink by remember { mutableStateOf(prefs.getString("yt", "").orEmpty()) }
    var igLink by remember { mutableStateOf(prefs.getString("ig", "").orEmpty()) }
    var bizEmail by remember { mutableStateOf(prefs.getString("email", "").orEmpty()) }
    var includeDisclaimer by remember { mutableStateOf(prefs.getBoolean("disclaimer", true)) }

    val builtOutput = remember(summary, ctaText, hashtags, ytLink, igLink, bizEmail, preset, includeDisclaimer) {
        CreatorGrowthToolsEngine.buildDescriptionAndTags(
            hookSummary = summary,
            ctaText = ctaText,
            rawHashtags = hashtags,
            instagramUrl = igLink,
            youtubeUrl = ytLink,
            businessEmail = bizEmail,
            preset = preset,
            includeDisclaimer = includeDisclaimer
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CreatorGrowthToolsEngine.DescPlatformPreset.entries.forEach { item ->
            val selected = preset == item
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) scheme.primary else scheme.surface,
                border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                modifier = Modifier
                    .clickable(role = Role.Tab) { preset = item }
                    .testTag("desc_preset_${item.name.lowercase()}")
            ) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
                    color = if (selected) scheme.onPrimary else scheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                )
            }
        }
    }

    OutlinedTextField(
        value = summary,
        onValueChange = { summary = it },
        label = { Text("Video Hook / Summary") },
        placeholder = { Text("What will viewers learn or enjoy in this video?") },
        shape = RoundedCornerShape(14.dp),
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("CTA Presets", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CreatorGrowthToolsEngine.CTA_PRESETS.forEachIndexed { idx, p ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (ctaText == p) SkripzoNeuTokens.MintAccentSoft else scheme.surface,
                    border = BorderStroke(1.dp, if (ctaText == p) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider),
                    modifier = Modifier.clickable(role = Role.Button) { ctaText = p }
                ) {
                    Text(
                        text = listOf("Subscribe", "Comment Keyword", "Save & Share", "Next Video")[idx],
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (ctaText == p) SkripzoNeuTokens.EmeraldActive else scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = hashtags,
        onValueChange = { hashtags = it },
        label = { Text("Hashtags / Keywords (max ${preset.maxHashtags})") },
        placeholder = { Text("creator youtube seo editing growth") },
        shape = RoundedCornerShape(14.dp),
        maxLines = 2,
        modifier = Modifier.fillMaxWidth()
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = ytLink,
            onValueChange = { ytLink = it },
            label = { Text("YouTube Link") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = igLink,
            onValueChange = { igLink = it },
            label = { Text("Instagram Link") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
        )
    }

    OutlinedTextField(
        value = bizEmail,
        onValueChange = { bizEmail = it },
        label = { Text("Business / Sponsor Email (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { includeDisclaimer = !includeDisclaimer }
    ) {
        Checkbox(
            checked = includeDisclaimer,
            onCheckedChange = { includeDisclaimer = it },
            colors = CheckboxDefaults.colors(checkedColor = SkripzoNeuTokens.EmeraldActive)
        )
        Text("Include educational disclaimer line", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
    }

    SkripzoNeuCard(cornerRadius = 20.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Preview", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                Text(
                    text = "Save Preset",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            prefs.edit()
                                .putString("summary", summary)
                                .putString("cta", ctaText)
                                .putString("hashtags", hashtags)
                                .putString("yt", ytLink)
                                .putString("ig", igLink)
                                .putString("email", bizEmail)
                                .putBoolean("disclaimer", includeDisclaimer)
                                .apply()
                            onToast("Template saved for next upload")
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.background)
                    .padding(12.dp)
            ) {
                Text(
                    text = builtOutput,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                    color = scheme.onSurface,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkripzoNeuButton(
                    onClick = {
                        onCopy("Description & Hashtags", builtOutput)
                        recordAction()
                    },
                    isAccent = true,
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Copy Ready Pack", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                }
                SkripzoNeuButton(
                    onClick = {
                        onApplyToCreate(builtOutput)
                    },
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Use in Create", fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                }
            }
        }
    }
}
