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
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.ui.theme.LocalMinesafDarkTheme

private val SplashCanvasTop = Color(0xFFFFFFFF)
private val SplashCanvasMid = Color(0xFFFAFBFD)
private val SplashCanvasBottom = Color(0xFFF3F7FC)

private val SplashViolet = Color(0xFF7C3AED)
private val SplashBlue = Color(0xFF2563EB)
private val SplashCyan = Color(0xFF06B6D4)
private val SplashMint = Color(0xFF10B981)

private val SplashInk = Color(0xFF0F172A)
private val SplashSubtitleInk = Color(0xFF334155)
private val SplashMutedInk = Color(0xFF64748B)
private val SplashTrackColor = Color(0xFFE2E8F0)

/**
 * Clean, full-screen Minesaf AI Splash / Loading screen:
 * - Bright edge-to-edge canvas (zero black launch screen) with soft flowing corner wave accents
 * - Centered Minesaf AI logo, "Minesaf AI" title, "Video SEO Studio" subtitle,
 *   "Create • Optimize • Grow" tagline
 * - Smooth gradient progress bar with "Loading..." label centered below
 */
@Composable
fun MinesafSplashScreen(
    modifier: Modifier = Modifier,
    loadingLabel: String = "Loading..."
) {
    val isAppDarkTheme = LocalMinesafDarkTheme.current
    val view = LocalView.current

    // Keep system status/nav bar icons dark and crisp over the bright splash canvas,
    // and restore the user's active theme bar appearance immediately on exit.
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

    var targetProgress by remember { mutableFloatStateOf(0.18f) }
    LaunchedEffect(Unit) {
        targetProgress = 1f
    }

    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "splash_progress_fill"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (targetProgress > 0.5f) 1f else 0.7f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "splash_content_alpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (targetProgress > 0.5f) 1f else 0.94f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "splash_logo_scale"
    )

    val shimmerTransition = rememberInfiniteTransition(label = "splash_bar_shimmer")
    val shimmerShift by shimmerTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splash_shimmer_shift"
    )

    val brandGradientBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(SplashViolet, SplashBlue, SplashCyan, SplashMint)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashCanvasTop, SplashCanvasMid, SplashCanvasBottom)
                )
            )
            .testTag("minesaf_splash_screen")
    ) {
        // Soft Corner Wave Accents (Edge-to-Edge)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle ambient radial halo behind logo center
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SplashCyan.copy(alpha = 0.08f),
                        SplashViolet.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.5f, h * 0.42f)
            )

            // Top-Left Soft Layered Wave (Violet -> Royal Blue)
            val topLeftBack = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.72f, 0f)
                cubicTo(
                    w * 0.58f, h * 0.09f,
                    w * 0.30f, h * 0.14f,
                    0f, h * 0.22f
                )
                close()
            }
            drawPath(
                path = topLeftBack,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashViolet.copy(alpha = 0.14f),
                        SplashBlue.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.65f, h * 0.20f)
                )
            )

            val topLeftFront = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.52f, 0f)
                cubicTo(
                    w * 0.40f, h * 0.07f,
                    w * 0.20f, h * 0.09f,
                    0f, h * 0.15f
                )
                close()
            }
            drawPath(
                path = topLeftFront,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashViolet.copy(alpha = 0.18f),
                        SplashCyan.copy(alpha = 0.07f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.48f, h * 0.15f)
                )
            )

            // Top-Right Soft Flowing Wave Accent (Cyan -> Mint)
            val topRightWave = Path().apply {
                moveTo(w, 0f)
                lineTo(w * 0.44f, 0f)
                cubicTo(
                    w * 0.60f, h * 0.05f,
                    w * 0.80f, h * 0.11f,
                    w, h * 0.17f
                )
                close()
            }
            drawPath(
                path = topRightWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashCyan.copy(alpha = 0.13f),
                        SplashMint.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    start = Offset(w, 0f),
                    end = Offset(w * 0.50f, h * 0.16f)
                )
            )

            // Bottom-Right Soft Layered Wave (Blue -> Cyan -> Mint)
            val bottomRightBack = Path().apply {
                moveTo(w, h)
                lineTo(w * 0.18f, h)
                cubicTo(
                    w * 0.36f, h * 0.90f,
                    w * 0.70f, h * 0.85f,
                    w, h * 0.76f
                )
                close()
            }
            drawPath(
                path = bottomRightBack,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashMint.copy(alpha = 0.14f),
                        SplashCyan.copy(alpha = 0.10f),
                        SplashBlue.copy(alpha = 0.06f)
                    ),
                    start = Offset(w, h),
                    end = Offset(w * 0.22f, h * 0.82f)
                )
            )

            val bottomRightFront = Path().apply {
                moveTo(w, h)
                lineTo(w * 0.42f, h)
                cubicTo(
                    w * 0.58f, h * 0.93f,
                    w * 0.82f, h * 0.89f,
                    w, h * 0.83f
                )
                close()
            }
            drawPath(
                path = bottomRightFront,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashCyan.copy(alpha = 0.16f),
                        SplashMint.copy(alpha = 0.18f)
                    ),
                    start = Offset(w, h),
                    end = Offset(w * 0.44f, h * 0.88f)
                )
            )

            // Bottom-Left Soft Accent Wave (Violet -> Blue)
            val bottomLeftWave = Path().apply {
                moveTo(0f, h)
                lineTo(w * 0.56f, h)
                cubicTo(
                    w * 0.38f, h * 0.94f,
                    w * 0.18f, h * 0.88f,
                    0f, h * 0.82f
                )
                close()
            }
            drawPath(
                path = bottomLeftWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SplashViolet.copy(alpha = 0.12f),
                        SplashBlue.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    start = Offset(0f, h),
                    end = Offset(w * 0.52f, h * 0.85f)
                )
            )
        }

        // Centered Splash Brand & Progress Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(1f))

            // Minesaf AI Brand Emblem
            Image(
                painter = painterResource(id = R.drawable.ic_minesaf_logo_1795108928408),
                contentDescription = "Minesaf AI Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(146.dp)
                    .scale(logoScale)
                    .testTag("splash_logo")
            )

            Spacer(Modifier.height(14.dp))

            // "Minesaf AI" Title
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = SplashInk, fontWeight = FontWeight.ExtraBold)) {
                        append("Minesaf ")
                    }
                    withStyle(SpanStyle(brush = brandGradientBrush, fontWeight = FontWeight.ExtraBold)) {
                        append("AI")
                    }
                },
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    letterSpacing = (-0.6).sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("splash_title")
            )

            Spacer(Modifier.height(6.dp))

            // "Video SEO Studio" Subtitle
            Text(
                text = "Video SEO Studio",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                ),
                color = SplashSubtitleInk,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("splash_subtitle")
            )

            Spacer(Modifier.height(10.dp))

            // "Create • Optimize • Grow" Tagline
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.testTag("splash_tagline")
            ) {
                Text(
                    text = "Create",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    ),
                    color = SplashMutedInk
                )
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = SplashViolet.copy(alpha = 0.78f)
                )
                Text(
                    text = "Optimize",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    ),
                    color = SplashMutedInk
                )
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = SplashCyan.copy(alpha = 0.85f)
                )
                Text(
                    text = "Grow",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    ),
                    color = SplashMutedInk
                )
            }

            Spacer(Modifier.weight(1.1f))

            // Smooth Gradient Progress Bar + "Loading..." Text
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 36.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(228.dp)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SplashTrackColor)
                        .testTag("splash_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0.08f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(brandGradientBrush)
                    ) {
                        // Subtle moving luminous sheen across the gradient bar
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sheenWidth = size.width * 0.42f
                            val startX = (size.width + sheenWidth) * shimmerShift - sheenWidth
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.42f),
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    ),
                    color = SplashMutedInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("splash_loading_text")
                )
            }
        }
    }
}
