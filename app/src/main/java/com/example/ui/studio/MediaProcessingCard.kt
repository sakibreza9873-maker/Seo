package com.example.ui.studio

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.theme.rememberSkripzoReducedMotion
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class MediaProcessingKind {
    AUDIO,
    VIDEO,
    YOUTUBE
}

/**
 * Reusable Universal Media / Audio / YouTube Processing view matching Reference Image 4.
 * Shows recessed file badge with cancel (X), glowing animated circular waveform card,
 * emerald progress bar with step count & %, 3-step checklist, and Cancel Processing link.
 */
@Composable
fun UniversalMediaProcessingView(
    sourceKind: MediaProcessingKind,
    fileLabel: String,
    sizeLabel: String,
    currentStep: Int, // 1, 2, or 3
    progress: Float, // 0f..1f
    subtitle: String = "Extracting script & preparing your content",
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberSkripzoReducedMotion()
    val clampedProgress = progress.coerceIn(0.05f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(if (reducedMotion) 0 else 280, easing = FastOutSlowInEasing),
        label = "media_progress_bar"
    )
    val percent = (animatedProgress * 100f).roundToInt().coerceIn(5, 100)
    val displayStep = currentStep.coerceIn(1, 3)

    val badgeText = buildString {
        append(fileLabel.ifBlank {
            when (sourceKind) {
                MediaProcessingKind.AUDIO -> "audio_clip"
                MediaProcessingKind.VIDEO -> "video_clip"
                MediaProcessingKind.YOUTUBE -> "YouTube link"
            }
        })
        if (sizeLabel.isNotBlank()) {
            append(" • ")
            append(sizeLabel)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Recessed File Badge Pill + circular raised X cancel button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFFE9F3EF))
                .border(1.dp, Color(0xFFD3E4DD), RoundedCornerShape(999.dp))
                .padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (sourceKind) {
                MediaProcessingKind.AUDIO -> SeoMusicIcon(
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(19.dp)
                )
                MediaProcessingKind.VIDEO -> SeoVideoIcon(
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(19.dp)
                )
                MediaProcessingKind.YOUTUBE -> SeoLinkIcon(
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(19.dp)
                )
            }

            Text(
                text = badgeText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .skripzoNeuShadow(cornerRadius = 17.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.34f)
                    .clip(CircleShape)
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .semantics { contentDescription = "Cancel media processing" }
                    .clickable(role = Role.Button, onClick = onCancel)
                    .testTag("media_processing_close_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    tint = SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 2. Hero Soft Neumorphic Processing Card
        SkripzoNeuCard(
            cornerRadius = 24.dp,
            darkBlurPx = 30f,
            darkOffsetYPx = 10f,
            darkAlpha = 0.42f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("media_processing_hero_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Animated glowing circular equalizer ring + tiny mint sparkles
                Box(
                    modifier = Modifier.size(152.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SeoSparkleIcon(
                        color = SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .size(22.dp)
                    )
                    SeoSparkleIcon(
                        color = SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 10.dp, start = 4.dp)
                            .size(20.dp)
                    )
                    GlowingWaveformOrb(
                        progress = animatedProgress,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.size(124.dp)
                    )
                }

                // Title & 1-line subtitle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Processing Your Media...",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = subtitle.ifBlank { "Extracting script & preparing your content" },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                        color = SkripzoNeuTokens.InkSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Emerald progress bar + Step / Percentage row
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFE1ECE7))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF1CC58D))
                                    )
                                )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Step $displayStep of 3",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = SkripzoNeuTokens.InkSecondary
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.EmeraldActive
                        )
                    }
                }

                // Clean recessed 3-step checklist
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF6FBF9),
                    border = BorderStroke(1.dp, Color(0xFFDCEAE4)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProcessingChecklistRow(
                            label = "Uploaded & Verified",
                            state = if (displayStep > 1) StepCheckState.DONE else StepCheckState.ACTIVE
                        )
                        ProcessingChecklistRow(
                            label = "Extracting Script...",
                            state = when {
                                displayStep > 2 -> StepCheckState.DONE
                                displayStep == 2 -> StepCheckState.ACTIVE
                                else -> StepCheckState.PENDING
                            }
                        )
                        ProcessingChecklistRow(
                            label = "Ready to Edit",
                            state = if (displayStep >= 3 && progress >= 0.99f) StepCheckState.DONE
                            else if (displayStep >= 3) StepCheckState.ACTIVE
                            else StepCheckState.PENDING
                        )
                    }
                }

                // Cancel Processing link
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onCancel)
                        .testTag("media_processing_cancel_link"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel Processing",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = SkripzoNeuTokens.InkMuted
                    )
                }
            }
        }
    }
}

private enum class StepCheckState {
    PENDING,
    ACTIVE,
    DONE
}

@Composable
private fun ProcessingChecklistRow(
    label: String,
    state: StepCheckState
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (state) {
            StepCheckState.DONE -> {
                Box(
                    modifier = Modifier.size(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Completed",
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            StepCheckState.ACTIVE -> {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.MintAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.EmeraldActive)
                    )
                }
            }
            StepCheckState.PENDING -> {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, SkripzoNeuTokens.InkMuted.copy(alpha = 0.65f), CircleShape)
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = when (state) {
                    StepCheckState.ACTIVE -> FontWeight.Bold
                    StepCheckState.DONE -> FontWeight.Medium
                    StepCheckState.PENDING -> FontWeight.Normal
                }
            ),
            color = when (state) {
                StepCheckState.ACTIVE -> SkripzoNeuTokens.EmeraldActive
                StepCheckState.DONE -> SkripzoNeuTokens.InkPrimary
                StepCheckState.PENDING -> SkripzoNeuTokens.InkMuted
            }
        )
    }
}

@Composable
private fun GlowingWaveformOrb(
    progress: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "waveform_orb")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
        anim
    }

    val barHeights = listOf(0.24f, 0.44f, 0.28f, 0.68f, 0.36f, 0.52f, 0.72f, 0.40f, 0.26f)

    Box(
        modifier = modifier
            .skripzoNeuShadow(
                cornerRadius = 62.dp,
                darkBlurPx = 28f,
                darkOffsetYPx = 8f,
                darkAlpha = 0.35f,
                lightBlurPx = 18f,
                lightOffsetPx = 5f,
                lightAlpha = 0.92f
            )
            .clip(CircleShape)
            .background(Color(0xFFF6FCFA)),
        contentAlignment = Alignment.Center
    ) {
        val emeraldActive = SkripzoNeuTokens.EmeraldActive
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeW = 4.dp.toPx()
            val inset = 8.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            // Background mint ring
            drawArc(
                color = Color(0xFF9EE0C8).copy(alpha = 0.55f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW)
            )
            // Active emerald progress sweep
            drawArc(
                color = emeraldActive,
                startAngle = -90f,
                sweepAngle = (360f * progress.coerceIn(0.08f, 1f)),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Centered glowing waveform equalizer bars
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val barCount = barHeights.size
            val barWidth = 3.6.dp.toPx()
            val gap = 4.6.dp.toPx()
            val totalW = barCount * barWidth + (barCount - 1) * gap
            val startX = centerX - totalW / 2f
            val maxBarH = size.height * 0.42f

            for (i in 0 until barCount) {
                val base = barHeights[i]
                val pulse = if (reducedMotion) 1f else (0.72f + 0.34f * ((sin(phase + i * 0.72f) + 1f) / 2f))
                val h = (maxBarH * base * pulse).coerceAtLeast(8.dp.toPx())
                val x = startX + i * (barWidth + gap)
                val barColor = if (i % 2 == 1) emeraldActive else Color(0xFF28BA8A)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, centerY - h / 2f),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
