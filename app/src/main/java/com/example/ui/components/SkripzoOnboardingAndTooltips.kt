package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private data class OnboardingStep(
    val stepLabel: String,
    val title: String,
    val subtitle: String,
    val highlightChip: String,
    val icon: ImageVector
)

private val SKRIPZO_ONBOARDING_STEPS = listOf(
    OnboardingStep(
        stepLabel = "1 of 3",
        title = "Write & Optimize Faster",
        subtitle = "Turn ideas into scripts, hooks, titles, chapters, and SEO packs in seconds with Studio & AI Tools.",
        highlightChip = "Studio • AI Tools • Auto-Save Drafts",
        icon = Icons.Outlined.AutoAwesome
    ),
    OnboardingStep(
        stepLabel = "2 of 3",
        title = "Ad-Free Full-Screen Workspace",
        subtitle = "Upgrade to Pro Plans or use Credits for a clean, distraction-free workspace built for focused creators.",
        highlightChip = "Pro Plans • Credits • Zero Ads",
        icon = Icons.Outlined.WorkspacePremium
    ),
    OnboardingStep(
        stepLabel = "3 of 3",
        title = "Publish With Confidence",
        subtitle = "Record smoothly with the floating Teleprompter, track upload streaks, and share referrals to earn rewards.",
        highlightChip = "Teleprompter • Streaks • Refer & Earn",
        icon = Icons.Outlined.Verified
    )
)

/**
 * Sleek, skippable 3-step welcome overlay shown only on first launch.
 * Styled exclusively with MaterialTheme.colorScheme and Mint Breeze neumorphic tokens.
 */
@Composable
fun SkripzoOnboardingOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentStep by remember { mutableIntStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    val step = SKRIPZO_ONBOARDING_STEPS[currentStep]
    val isLast = currentStep == SKRIPZO_ONBOARDING_STEPS.lastIndex

    val festivalActive = LocalGlobalFestivalThemeState.current.isFestivalActive
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (festivalActive) scheme.background.copy(alpha = 0.18f) else scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .testTag("skripzo_onboarding_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = scheme.surface.copy(alpha = if (festivalActive) 0.92f else 1f),
            border = BorderStroke(1.dp, scheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = scheme.primaryContainer
                    ) {
                        Text(
                            text = "WELCOME • ${step.stepLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = scheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_skip_btn")
                    ) {
                        Text(
                            text = "Skip",
                            color = scheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                SkripzoStoryIconMark(
                    modifier = Modifier.size(64.dp),
                    contentDescription = "SKRIPZO Logo"
                )

                Spacer(Modifier.height(8.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        (slideInHorizontally(tween(220)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(180)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(160)))
                    },
                    label = "onboarding_step_content"
                ) { index ->
                    val item = SKRIPZO_ONBOARDING_STEPS[index]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(scheme.primaryContainer)
                                .border(1.5.dp, scheme.primary.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = scheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = scheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, scheme.outlineVariant)
                        ) {
                            Text(
                                text = item.highlightChip,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Step indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(SKRIPZO_ONBOARDING_STEPS.size) { idx ->
                        val active = idx == currentStep
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) scheme.primary else scheme.outlineVariant)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        TextButton(
                            onClick = { currentStep-- },
                            modifier = Modifier
                                .weight(0.4f)
                                .height(50.dp)
                                .testTag("onboarding_back_btn")
                        ) {
                            Text(
                                text = "Back",
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (isLast) onFinish() else currentStep++
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(if (currentStep > 0) 0.6f else 1f)
                            .height(50.dp)
                            .testTag(if (isLast) "onboarding_get_started_btn" else "onboarding_next_btn")
                    ) {
                        Text(
                            text = if (isLast) "Get Started" else "Next",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Accessible '?' info icon opening a concise 2-line tooltip dialog for complex creator & AI tools.
 */
@Composable
fun AiToolInfoTooltipButton(
    title: String,
    tip: String,
    modifier: Modifier = Modifier,
    compactCircle: Boolean = true,
    circleSize: androidx.compose.ui.unit.Dp = 36.dp
) {
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    if (compactCircle) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .size(circleSize)
                .clip(CircleShape)
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant, CircleShape)
                .semantics { contentDescription = "About $title" }
                .clickable(role = Role.Button) { open = true }
                .testTag("tool_tooltip_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "?",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (circleSize <= 28.dp) 12.sp else 14.sp
                ),
                color = scheme.primary
            )
        }
    } else {
        IconButton(
            onClick = { open = true },
            modifier = modifier.testTag("tool_tooltip_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "About $title",
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (open) {
        Dialog(
            onDismissRequest = { open = false },
            properties = DialogProperties(usePlatformDefaultWidth = true)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_tooltip_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                        }
                        IconButton(onClick = { open = false }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close tip",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Concise 2-line tips for core AI & creator utility tools.
 */
object SkripzoToolTooltips {
    fun tipForModuleId(engineId: String): String = when (engineId) {
        "msr_hook" -> "HookIQ crafts punchy 3–5 second opening hooks to stop viewers from scrolling.\nBest result: paste your main topic or first 2 draft lines and pick your target tone."
        "msr_shorts" -> "CutIQ maps fast-paced Shorts and Reels beats with visual cut cues and timing.\nBest result: include your key takeaway or full script so beats stay under 60 seconds."
        "msr_verify" -> "ScanIQ checks titles, descriptions, and scripts for policy or demonetization risks.\nBest result: run it on your final draft before posting to catch risky terms early."
        "msr_seo" -> "RankIQ generates high-CTR titles, SEO descriptions, keywords, hashtags, and polls.\nBest result: describe your exact audience and video promise in 1–2 clear sentences."
        else -> "Enter your script or video topic below and choose your preferred language and style.\nBest result: keep the core promise specific for sharper AI output."
    }

    fun tipForUtilityTool(toolName: String): String = when (toolName) {
        "CHAPTER_IQ" -> "ChapterIQ turns your script or transcript into ready-to-paste YouTube timestamps.\nBest result: separate major sections with line breaks so chapters detect cleanly."
        "TONE_SHIFT" -> "Tone Shift rewrites your script to feel crisper, punchier, or more conversational.\nBest result: paste 1–3 paragraphs at a time for natural pacing."
        "CAPTION_SRT_CLEAN" -> "Caption Cleaner strips SRT numbering and timestamps into clean readable script text.\nBest result: paste raw .srt or auto-caption text directly from YouTube Studio."
        "SPONSOR_SAFE_CHECK" -> "Sponsor Safe Check scans drafts for phrases that can trigger brand or ad flags.\nBest result: check both your spoken hook and pinned description text."
        "AB_TITLE_SCORE" -> "Title A/B Scorer compares two titles for curiosity, clarity, and mobile truncation.\nBest result: keep each option under 60 characters with one sharp payoff."
        "HASHTAG_COUNTER" -> "Hashtag Counter tracks total tags, removes duplicates, and flags YouTube over-tagging.\nBest result: stay between 3 and 5 focused hashtags for Shorts and long videos."
        "SCRIPT_TIMER" -> "Script Timer estimates your speaking duration and word pace in real time.\nBest result: aim for ~135 words per minute for natural on-camera delivery."
        "CHAR_LINE_COUNTER" -> "Char & Line Counter checks exact limits for titles, descriptions, bios, and captions.\nBest result: keep key hooks inside the first 100 characters before '...more'."
        "TIMESTAMP_VALIDATOR" -> "Timestamp Validator verifies 00:00 starts, sorting order, and minimum 10s gaps.\nBest result: paste your full YouTube chapter block before publishing."
        "KEYWORD_DENSITY" -> "Word Density highlights overused words and strongest topic keywords in your draft.\nBest result: trim filler words and place main keywords in your opening lines."
        "TEXT_CASE_CLEANER" -> "Text Case & Cleaner formats Title Case, UPPER, lower, and removes extra spaces.\nBest result: polish copied drafts before adding them to titles or descriptions."
        else -> "Use this offline creator utility to format, check, or polish your draft locally.\nBest result: paste your latest script text — drafts auto-save automatically."
    }
}
