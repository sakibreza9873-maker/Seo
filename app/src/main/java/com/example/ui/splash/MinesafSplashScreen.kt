package com.example.ui.splash

import android.app.Activity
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.ui.theme.LocalMinesafDarkTheme
import kotlin.math.roundToInt

// Exact soft blush & crimson splash palette matching the Minesaf AI launch reference
private val SplashCanvasCenter = Color(0xFFFFF8F9)
private val SplashCanvasBase = Color(0xFFFEEDF0)
private val SplashSoftSection = Color(0xFFFEE5E9)
private val SplashHighlight = Color(0xFFFCE4E8)

private val SplashCrimsonDeep = Color(0xFFD91426)
private val SplashPrimaryRed = Color(0xFFF32F3E)
private val SplashCoralRose = Color(0xFFFF5582)
private val SplashBlushPetal = Color(0xFFF7BAC4)

private val SplashAiViolet = Color(0xFF6D28D9)
private val SplashAiBlue = Color(0xFF2563EB)
private val SplashAiCyan = Color(0xFF06B6D4)

private val SplashPrimaryInk = Color(0xFF171827)
private val SplashSecondaryInk = Color(0xFF45485C)
private val SplashTrackColor = Color(0xFFF9D8DF)

/**
 * Full-screen Minesaf AI Splash / Loading screen matching the soft blush & crimson reference:
 * - Soft blush-rose canvas (#FFF8F9 -> #FEEDF0) with crimson & translucent rose corner waves
 * - Subtle top-right & bottom-left blush circles + delicate curved pink-red hairline arcs
 * - Centered cloud+play+sparkle emblem (blended seamlessly with zero white card box)
 * - Bold "Minesaf AI" title, gradient divider with centered play triangle, "Video SEO Studio" subtitle
 * - "Create • Optimize • Grow" tagline with vivid red (#F32F3E) dots
 * - Smooth crimson-to-rose-pink progress bar with "Loading..." centered below
 */
@Composable
fun MinesafSplashScreen(
    modifier: Modifier = Modifier,
    loadingLabel: String = "Loading..."
) {
    val isAppDarkTheme = LocalMinesafDarkTheme.current
    val view = LocalView.current

    // Keep system status/nav bar icons dark and crisp over the light blush splash canvas,
    // restoring the user's active theme appearance on exit.
    if (!view.isInEditMode) {
        DisposableEffect(view, isAppDarkTheme) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = true
            controller?.isAppearanceLightNavigationBars = true
            onDispose {
                controller?.isAppearanceLightStatusBars = !isAppDarkTheme
                controller?.isAppearanceLightNavigationBars = !isAppDarkTheme
            }
        }
    }

    var targetProgress by remember { mutableFloatStateOf(0.24f) }
    LaunchedEffect(Unit) {
        targetProgress = 1f
    }

    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "splash_progress_fill"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (targetProgress > 0.5f) 1f else 0.78f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "splash_content_alpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (targetProgress > 0.5f) 1f else 0.95f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "splash_logo_scale"
    )

    val shimmerTransition = rememberInfiniteTransition(label = "splash_bar_shimmer")
    val shimmerShift by shimmerTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splash_shimmer_shift"
    )

    val aiGradientBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(SplashAiViolet, SplashAiBlue, SplashAiCyan)
        )
    }
    val progressBarBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(SplashCrimsonDeep, SplashPrimaryRed, SplashCoralRose)
        )
    }

    val logoBitmap: ImageBitmap = ImageBitmap.imageResource(id = R.drawable.ic_minesaf_logo_1795108928408)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashCanvasBase, SplashCanvasCenter, SplashCanvasBase)
                )
            )
            .testTag("minesaf_splash_screen")
    ) {
        // Edge-to-Edge Layered Crimson & Blush Corner Waves + Hairline Arcs + Soft Circles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft diagonal blush sweep on the lower right side
            val sideBlushSweep = Path().apply {
                moveTo(w, h * 0.42f)
                cubicTo(
                    w * 0.90f, h * 0.64f,
                    w * 0.72f, h * 0.84f,
                    w * 0.44f, h
                )
                lineTo(w, h)
                close()
            }
            drawPath(
                path = sideBlushSweep,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashSoftSection.copy(alpha = 0.65f),
                        SplashHighlight.copy(alpha = 0.85f)
                    ),
                    start = Offset(w, h * 0.45f),
                    end = Offset(w * 0.55f, h)
                )
            )

            // Top-right soft blush circle peeking from right edge
            drawCircle(
                color = SplashBlushPetal.copy(alpha = 0.46f),
                radius = w * 0.13f,
                center = Offset(w * 0.96f, h * 0.132f)
            )

            // Bottom-left soft blush circle peeking from left edge
            drawCircle(
                color = SplashBlushPetal.copy(alpha = 0.34f),
                radius = w * 0.125f,
                center = Offset(w * 0.045f, h * 0.892f)
            )

            // TOP-LEFT LAYER 1: Translucent soft blush-rose wave
            val topLeftSoftWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.54f, 0f)
                cubicTo(
                    w * 0.40f, h * 0.07f,
                    w * 0.22f, h * 0.145f,
                    0f, h * 0.195f
                )
                close()
            }
            drawPath(
                path = topLeftSoftWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashPrimaryRed.copy(alpha = 0.36f),
                        SplashBlushPetal.copy(alpha = 0.52f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.50f, h * 0.18f)
                )
            )

            // TOP-LEFT LAYER 2: Vivid crimson-red ribbon wave
            val topLeftPrimaryWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.47f, 0f)
                cubicTo(
                    w * 0.34f, h * 0.068f,
                    w * 0.14f, h * 0.095f,
                    0f, h * 0.138f
                )
                close()
            }
            drawPath(
                path = topLeftPrimaryWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashPrimaryRed,
                        SplashCoralRose.copy(alpha = 0.88f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.46f, h * 0.12f)
                )
            )

            // TOP-LEFT LAYER 3: Deep crimson inner crest
            val topLeftDeepWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.32f, 0f)
                cubicTo(
                    w * 0.22f, h * 0.062f,
                    w * 0.10f, h * 0.088f,
                    0f, h * 0.132f
                )
                close()
            }
            drawPath(
                path = topLeftDeepWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashCrimsonDeep,
                        SplashPrimaryRed
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.30f, h * 0.12f)
                )
            )

            // TOP-LEFT DELICATE HAIRLINE ARC
            val topLeftHairline = Path().apply {
                moveTo(0f, h * 0.204f)
                cubicTo(
                    w * 0.18f, h * 0.190f,
                    w * 0.32f, h * 0.088f,
                    w * 0.44f, 0f
                )
            }
            drawPath(
                path = topLeftHairline,
                color = SplashPrimaryRed.copy(alpha = 0.52f),
                style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
            )

            // BOTTOM-RIGHT LAYER 1: Soft translucent pink-red outer swell
            val bottomRightSoftWave = Path().apply {
                moveTo(w, h)
                lineTo(w * 0.14f, h)
                cubicTo(
                    w * 0.36f, h * 0.945f,
                    w * 0.72f, h * 0.895f,
                    w, h * 0.725f
                )
                close()
            }
            drawPath(
                path = bottomRightSoftWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashBlushPetal.copy(alpha = 0.58f),
                        SplashPrimaryRed.copy(alpha = 0.34f)
                    ),
                    start = Offset(w * 0.16f, h),
                    end = Offset(w, h * 0.74f)
                )
            )

            // BOTTOM-RIGHT LAYER 2: Vivid red-coral flowing ribbon
            val bottomRightPrimaryWave = Path().apply {
                moveTo(w, h)
                lineTo(w * 0.19f, h)
                cubicTo(
                    w * 0.42f, h * 0.962f,
                    w * 0.74f, h * 0.892f,
                    w, h * 0.832f
                )
                close()
            }
            drawPath(
                path = bottomRightPrimaryWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashCoralRose.copy(alpha = 0.85f),
                        SplashPrimaryRed,
                        SplashCrimsonDeep
                    ),
                    start = Offset(w * 0.20f, h),
                    end = Offset(w, h * 0.84f)
                )
            )

            // BOTTOM-RIGHT LAYER 3: Deep crimson foreground curve
            val bottomRightDeepWave = Path().apply {
                moveTo(w, h)
                lineTo(w * 0.42f, h)
                cubicTo(
                    w * 0.62f, h * 0.942f,
                    w * 0.84f, h * 0.902f,
                    w, h * 0.872f
                )
                close()
            }
            drawPath(
                path = bottomRightDeepWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashPrimaryRed,
                        SplashCrimsonDeep
                    ),
                    start = Offset(w * 0.44f, h),
                    end = Offset(w, h * 0.88f)
                )
            )

            // BOTTOM-LEFT TO BOTTOM-RIGHT DELICATE HAIRLINE ARC
            val bottomHairline = Path().apply {
                moveTo(0f, h * 0.985f)
                cubicTo(
                    w * 0.16f, h * 0.915f,
                    w * 0.40f, h * 0.922f,
                    w * 0.66f, h
                )
            }
            drawPath(
                path = bottomHairline,
                color = SplashPrimaryRed.copy(alpha = 0.36f),
                style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Centered Splash Brand & Progress Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(1.05f))

            // Minesaf AI Cloud + Play + Sparkle Emblem (cropped top 64% blended seamlessly via Multiply)
            Canvas(
                modifier = Modifier
                    .width(214.dp)
                    .height(142.dp)
                    .scale(logoScale)
                    .testTag("splash_logo")
            ) {
                val srcWidth = logoBitmap.width
                val srcHeight = (logoBitmap.height * 0.64f).roundToInt().coerceAtLeast(1)
                val aspect = srcWidth.toFloat() / srcHeight.toFloat()
                val targetW: Int
                val targetH: Int
                if (size.width / size.height > aspect) {
                    targetH = size.height.roundToInt()
                    targetW = (targetH * aspect).roundToInt()
                } else {
                    targetW = size.width.roundToInt()
                    targetH = (targetW / aspect).roundToInt()
                }
                val offsetX = ((size.width - targetW) / 2f).roundToInt()
                val offsetY = ((size.height - targetH) / 2f).roundToInt()

                drawImage(
                    image = logoBitmap,
                    srcOffset = IntOffset(0, 0),
                    srcSize = IntSize(srcWidth, srcHeight),
                    dstOffset = IntOffset(offsetX, offsetY),
                    dstSize = IntSize(targetW, targetH),
                    blendMode = BlendMode.Multiply
                )
            }

            Spacer(Modifier.height(14.dp))

            // Bold "Minesaf AI" Title
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = SplashPrimaryInk, fontWeight = FontWeight.ExtraBold)) {
                        append("Minesaf ")
                    }
                    withStyle(SpanStyle(brush = aiGradientBrush, fontWeight = FontWeight.ExtraBold)) {
                        append("AI")
                    }
                },
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-0.8).sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("splash_title")
            )

            Spacer(Modifier.height(10.dp))

            // Signature Gradient Horizontal Rule with Centered Play Triangle Accent
            Row(
                modifier = Modifier.width(230.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.2.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    SplashAiViolet.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
                Spacer(Modifier.width(12.dp))
                Canvas(modifier = Modifier.size(13.dp)) {
                    val tri = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.10f)
                        lineTo(size.width * 0.90f, size.height * 0.50f)
                        lineTo(size.width * 0.16f, size.height * 0.90f)
                        close()
                    }
                    drawPath(
                        path = tri,
                        brush = Brush.linearGradient(
                            colors = listOf(SplashAiViolet, SplashAiBlue, SplashAiCyan),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.2.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    SplashAiViolet.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            Spacer(Modifier.height(12.dp))

            // "Video SEO Studio" Subtitle with refined wide tracking
            Text(
                text = "Video SEO Studio",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.6.sp
                ),
                color = SplashSecondaryInk,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("splash_subtitle")
            )

            Spacer(Modifier.height(34.dp))

            // "Create • Optimize • Grow" Tagline with vivid #F32F3E dots
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.testTag("splash_tagline")
            ) {
                Text(
                    text = "Create",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.3.sp
                    ),
                    color = SplashSecondaryInk
                )
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = SplashPrimaryRed
                )
                Text(
                    text = "Optimize",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.3.sp
                    ),
                    color = SplashSecondaryInk
                )
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = SplashPrimaryRed
                )
                Text(
                    text = "Grow",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.3.sp
                    ),
                    color = SplashSecondaryInk
                )
            }

            Spacer(Modifier.height(40.dp))

            // Rounded Crimson-to-Rose Progress Bar + "Loading..." Text
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(214.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SplashTrackColor)
                        .testTag("splash_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0.14f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(progressBarBrush)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sheenWidth = size.width * 0.42f
                            val startX = (size.width + sheenWidth) * shimmerShift - sheenWidth
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.38f),
                                        Color.Transparent
                                    ),
                                    startX = startX,
                                    endX = startX + sheenWidth
                                )
                            )
                        }
                    }
                }

                Text(
                    text = loadingLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.3.sp
                    ),
                    color = SplashSecondaryInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("splash_loading_text")
                )
            }

            Spacer(Modifier.weight(1.15f))
        }
    }
}
