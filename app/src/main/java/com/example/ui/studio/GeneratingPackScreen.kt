package com.example.ui.studio

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.theme.rememberSkripzoReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Unique "Generating Pack" Soft Neumorphism animation screen.
 * Displays a glowing 3D emerald-mint orb, pulsing waveform, concentric orbit rings,
 * and orbiting micro-tags ([Titles], [Hashtags], [Description], [Keywords]).
 * All infinite animations pause gracefully when reduced motion is enabled.
 */
@Composable
fun GeneratingPackScreen(
    engineName: String,
    stepIndex: Int,
    progress: Float,
    stageLabel: String,
    skipsDescription: Boolean = false,
    onBack: () -> Unit,
    onCancel: () -> Unit
) {
    SkripzoLightSystemBarsEffect()
    val reducedMotion = rememberSkripzoReducedMotion()
    var showHelpDialog by remember { mutableStateOf(false) }

    val safeStep = stepIndex.coerceIn(1, 3)
    val targetProgress = progress.coerceIn(0.08f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "gen_progress"
    )
    val pctText = "${(animatedProgress * 100f).roundToInt().coerceIn(1, 100)}%"

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.34f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header: circular Back | centered bold "Generating Pack" | circular Help (?)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                NeuCircleCanvasButton(
                    contentDescription = "Back",
                    onClick = onBack,
                    testTag = "generating_back_button"
                ) {
                    ResBackArrowIcon(color = SkripzoNeuTokens.InkPrimary, modifier = Modifier.size(20.dp))
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Generating Pack",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SkripzoNeuTokens.InkPrimary,
                    letterSpacing = (-0.3).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(8.dp))

                NeuCircleCanvasButton(
                    contentDescription = "Generation help",
                    onClick = { showHelpDialog = true },
                    testTag = "generating_help_button"
                ) {
                    ResHelpQuestionIcon(color = SkripzoNeuTokens.InkPrimary, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(18.dp))

            // Main Centered Soft Neumorphic Card
            SkripzoNeuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                darkBlurPx = 38f,
                darkOffsetYPx = 12f,
                darkAlpha = 0.45f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Glowing 3D Orb + Waveform + Orbit Rings + Micro-Tags
                    GeneratingOrbVisualizer(
                        reducedMotion = reducedMotion,
                        skipsDescription = skipsDescription
                    )

                    Spacer(Modifier.height(12.dp))

                    val safeEngineLabel = remember(engineName) {
                        val trimmed = engineName.trim()
                        if (trimmed.isBlank() || trimmed.contains("voxiq", ignoreCase = true)) {
                            "SKRIPZO AI"
                        } else trimmed
                    }
                    Text(
                        text = if (safeEngineLabel == "SKRIPZO AI") "SKRIPZO AI is crafting..." else "$safeEngineLabel is crafting...",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SkripzoNeuTokens.InkPrimary,
                        textAlign = TextAlign.Center,
                        letterSpacing = (-0.2).sp
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "Tailoring SEO assets to your script and channel profile.",
                        fontSize = 13.sp,
                        color = SkripzoNeuTokens.InkSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(Modifier.height(18.dp))

                    // Progress meta row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val stepText = stageLabel.ifBlank {
                            when (safeStep) {
                                1 -> "Analyzing Script & Channel"
                                2 -> "Crafting Outputs"
                                else -> "Ready to Review"
                            }
                        }
                        Text(
                            text = "Step $safeStep of 3 • $stepText",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SkripzoNeuTokens.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = pctText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SkripzoNeuTokens.EmeraldActive,
                            maxLines = 1
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    // Smooth Emerald Progress Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.RecessedTrack)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0.05f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF14C28A))
                                    )
                                )
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Clean 3-Step Checklist
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFF6FBF9))
                            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GenerationChecklistRow(
                            label = "Script & Channel Analyzed",
                            isDone = safeStep > 1,
                            isActive = safeStep == 1,
                            reducedMotion = reducedMotion
                        )
                        GenerationChecklistRow(
                            label = "Synthesizing Outputs...",
                            isDone = safeStep > 2,
                            isActive = safeStep == 2,
                            reducedMotion = reducedMotion
                        )
                        GenerationChecklistRow(
                            label = "Ready to Review",
                            isDone = safeStep >= 3 && targetProgress >= 0.99f,
                            isActive = safeStep == 3 && targetProgress < 0.99f,
                            reducedMotion = reducedMotion
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Subtle Cancel Button
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .skripzoNeuShadow(
                                cornerRadius = 999.dp,
                                darkBlurPx = 16f,
                                darkOffsetXPx = 2f,
                                darkOffsetYPx = 5f,
                                darkAlpha = 0.35f,
                                lightBlurPx = 12f,
                                lightOffsetPx = 4f,
                                lightAlpha = 0.92f
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.CardSurface)
                            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onCancel
                            )
                            .padding(horizontal = 28.dp)
                            .testTag("generating_cancel_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Tip Pill Below Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                SeoSparkleIcon(
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Tip: Use Refine with AI anytime after generation.",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SkripzoNeuTokens.InkPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = SkripzoNeuTokens.CardSurface,
            title = {
                Text(
                    "How SKRIPZO Generates Packs",
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
            },
            text = {
                Text(
                    "1. Cleans and analyzes your script plus your selected channel tone.\n" +
                        "2. Crafts high-ranking titles, hashtags, keywords, polls, and pinned comments tailored to your target platform.\n" +
                        "3. You can cancel anytime or tweak any output afterwards using Refine with AI.",
                    fontSize = 13.5.sp,
                    color = SkripzoNeuTokens.InkSecondary,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Got it", fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
                }
            }
        )
    }
}

@Composable
private fun GeneratingOrbVisualizer(
    reducedMotion: Boolean,
    skipsDescription: Boolean
) {
    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "seo_gen_orb_motion")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_phase"
        )
        value
    }

    val tags = remember(skipsDescription) {
        if (skipsDescription) {
            listOf("Titles", "Hashtags", "Keywords", "Comment")
        } else {
            listOf("Titles", "Hashtags", "Description", "Keywords")
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Generating SEO pack animation" },
        contentAlignment = Alignment.Center
    ) {
        val orbBoxSize = maxWidth.coerceIn(196.dp, 236.dp)
        val scale = orbBoxSize / 236.dp
        Box(
            modifier = Modifier.size(orbBoxSize),
            contentAlignment = Alignment.Center
        ) {
        val emeraldActive = SkripzoNeuTokens.EmeraldActive
        val mintAccentSoft = SkripzoNeuTokens.MintAccentSoft
        val mintRing = SkripzoNeuTokens.MintRing
        val emeraldDeep = SkripzoNeuTokens.EmeraldDeep
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val pulse = if (reducedMotion) 1f else 1f + 0.045f * sin(phase * 2f)

            // Soft ambient mint halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        emeraldActive.copy(alpha = 0.24f),
                        mintAccentSoft.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.48f * pulse
                ),
                radius = size.minDimension * 0.48f * pulse,
                center = Offset(cx, cy)
            )

            // Outer concentric orbit ring
            drawCircle(
                color = mintRing.copy(alpha = 0.85f),
                radius = size.minDimension * 0.42f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx())
            )
            // Inner concentric orbit ring
            drawCircle(
                color = emeraldActive.copy(alpha = 0.22f),
                radius = size.minDimension * 0.31f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Orbiting bright emerald node dots
            for (i in 0..1) {
                val a = phase + i * PI.toFloat()
                val r = size.minDimension * 0.31f
                drawCircle(
                    color = emeraldActive,
                    radius = 4.dp.toPx(),
                    center = Offset(cx + cos(a) * r, cy + sin(a) * r)
                )
            }

            // 3D Glowing Emerald-Mint Core Orb
            val orbR = size.minDimension * 0.21f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4EF0B9),
                        emeraldActive,
                        emeraldDeep
                    ),
                    center = Offset(cx - orbR * 0.28f, cy - orbR * 0.28f),
                    radius = orbR * 1.45f
                ),
                radius = orbR,
                center = Offset(cx, cy)
            )

            // Subtle top-left specular highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx - orbR * 0.32f, cy - orbR * 0.34f),
                    radius = orbR * 0.55f
                ),
                radius = orbR * 0.55f,
                center = Offset(cx - orbR * 0.32f, cy - orbR * 0.34f)
            )

            // Pulsing Waveform inside orb
            val barCount = 5
            val barW = 4.dp.toPx()
            val gap = 4.5.dp.toPx()
            val totalW = barCount * barW + (barCount - 1) * gap
            val startX = cx - totalW / 2f
            val baseHeights = listOf(0.28f, 0.52f, 0.72f, 0.48f, 0.30f)
            for (i in 0 until barCount) {
                val wave = if (reducedMotion) 1f else (0.55f + 0.55f * ((sin(phase * 3f + i * 0.85f) + 1f) / 2f))
                val barH = orbR * baseHeights[i] * wave * 1.35f
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(startX + i * (barW + gap), cy - barH / 2f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }

        // 4 Orbiting Micro-Tags
        val orbitBaseAngles = listOf(-142f, -38f, 38f, 142f)
        tags.forEachIndexed { idx, tagLabel ->
            val drift = if (reducedMotion) 0f else sin(phase + idx * 1.4f) * 6f
            val angleRad = (orbitBaseAngles[idx] + drift) * (PI / 180.0)
            val rx = 92f * scale
            val ry = 80f * scale
            val dxDp = (cos(angleRad) * rx).toFloat().dp
            val dyDp = (sin(angleRad) * ry).toFloat().dp
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = dxDp.toPx().roundToInt(),
                            y = dyDp.toPx().roundToInt()
                        )
                    }
                    .skripzoNeuShadow(
                        cornerRadius = 999.dp,
                        darkBlurPx = 12f,
                        darkOffsetXPx = 2f,
                        darkOffsetYPx = 4f,
                        darkAlpha = 0.32f,
                        lightBlurPx = 8f,
                        lightOffsetPx = 3f,
                        lightAlpha = 0.9f
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.CardSurface)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = tagLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.EmeraldActive,
                    maxLines = 1
                )
            }
        }
        }
    }
}

@Composable
private fun GenerationChecklistRow(
    label: String,
    isDone: Boolean,
    isActive: Boolean,
    reducedMotion: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isDone -> SkripzoNeuTokens.EmeraldActive
                        isActive -> SkripzoNeuTokens.MintAccentSoft
                        else -> SkripzoNeuTokens.RecessedTrack
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isDone -> SkripzoNeuTokens.EmeraldActive
                        isActive -> SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.45f)
                        else -> SkripzoNeuTokens.Divider
                    },
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                isDone -> ResCheckIcon(color = Color.White, modifier = Modifier.size(13.dp))
                isActive && !reducedMotion -> CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    color = SkripzoNeuTokens.EmeraldActive,
                    strokeWidth = 2.dp
                )
                isActive -> Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.EmeraldActive)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = if (isDone || isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = when {
                isDone || isActive -> SkripzoNeuTokens.InkPrimary
                else -> SkripzoNeuTokens.InkMuted
            }
        )
    }
}

@Composable
internal fun NeuCircleCanvasButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    visualSize: androidx.compose.ui.unit.Dp = 42.dp,
    iconContent: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .skripzoNeuShadow(
                    cornerRadius = visualSize / 2,
                    darkBlurPx = 18f,
                    darkOffsetXPx = 3f,
                    darkOffsetYPx = 6f,
                    darkAlpha = 0.48f,
                    lightBlurPx = 12f,
                    lightOffsetPx = 4f,
                    lightAlpha = 0.96f
                )
                .clip(CircleShape)
                .background(SkripzoNeuTokens.CardSurface)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            iconContent()
        }
    }
}
