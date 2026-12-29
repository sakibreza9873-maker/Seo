package com.example.ui.splash

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.theme.rememberSkripzoReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen SKRIPZO Animated Loading / Splash Screen.
 * Routes all background, ambient glow, typography, pill, and progress bar colors strictly
 * through the active [MaterialTheme.colorScheme] so the splash screen always matches the
 * app's default or user-selected theme with zero color clash or overlap.
 */
@Composable
fun MinesafSplashScreen(
    modifier: Modifier = Modifier,
    loadingLabel: String = "Loading..."
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalMinesafDarkTheme.current
    val view = LocalView.current

    DisposableEffect(view, isDark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatusLight = controller?.isAppearanceLightStatusBars
        val prevNavLight = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !isDark
        controller?.isAppearanceLightNavigationBars = !isDark
        onDispose {
            if (prevStatusLight != null) controller?.isAppearanceLightStatusBars = prevStatusLight
            if (prevNavLight != null) controller?.isAppearanceLightNavigationBars = prevNavLight
        }
    }

    val reducedMotion = rememberSkripzoReducedMotion()
    val logoScale = remember { Animatable(if (reducedMotion) 1f else 0.78f) }
    val logoAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val textAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val progressFill = remember { Animatable(if (reducedMotion) 1f else 0.16f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        launch {
            logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)
            )
        }
        launch {
            delay(160)
            textAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            progressFill.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "skripzo_splash_ambient")
    val ambientPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_pulse"
    )
    val shimmerShift by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bar_shimmer"
    )

    val effectivePulse = if (reducedMotion) 1f else ambientPulse
    val effectiveShimmer = if (reducedMotion) 0.5f else shimmerShift

    val brandGradient = remember(scheme.primary, scheme.secondary) {
        Brush.horizontalGradient(
            colors = listOf(scheme.primary, scheme.secondary)
        )
    }

    val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (festivalActive) Modifier.background(scheme.background.copy(alpha = 0.22f))
                else Modifier.background(scheme.background)
            )
            .testTag("minesaf_splash_screen")
    ) {
        if (!festivalActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerGlowColor = if (isDark) scheme.surfaceContainerHigh else scheme.surface
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(centerGlowColor.copy(alpha = if (isDark) 0.70f else 0.85f), scheme.background),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.65f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = if (isDark) 0.20f else 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.30f, size.height * 0.34f),
                        radius = size.minDimension * 0.54f * effectivePulse
                    ),
                    radius = size.minDimension * 0.54f * effectivePulse,
                    center = Offset(size.width * 0.30f, size.height * 0.34f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.secondary.copy(alpha = if (isDark) 0.16f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.72f, size.height * 0.48f),
                        radius = size.minDimension * 0.56f * effectivePulse
                    ),
                    radius = size.minDimension * 0.56f * effectivePulse,
                    center = Offset(size.width * 0.72f, size.height * 0.48f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(1.05f))

            Box(
                modifier = Modifier
                    .size(136.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value * (if (reducedMotion) 1f else 0.985f + 0.015f * effectivePulse)
                        scaleY = logoScale.value * (if (reducedMotion) 1f else 0.985f + 0.015f * effectivePulse)
                        alpha = logoAlpha.value
                    }
                    .clip(CircleShape)
                    .background(scheme.surface.copy(alpha = if (festivalActive) 0.78f else 0.92f))
                    .border(
                        width = 1.5.dp,
                        color = scheme.primary.copy(alpha = 0.32f),
                        shape = CircleShape
                    )
                    .testTag("splash_logo"),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.skripzo_story_icon),
                    contentDescription = "SKRIPZO Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(Modifier.height(22.dp))

            Box(
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .then(
                        if (festivalActive) {
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(scheme.surface.copy(alpha = 0.80f))
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                        } else Modifier
                    )
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = scheme.onBackground, fontWeight = FontWeight.ExtraBold)) {
                            append("SKRIP")
                        }
                        withStyle(SpanStyle(brush = brandGradient, fontWeight = FontWeight.ExtraBold)) {
                            append("Z")
                        }
                        withStyle(SpanStyle(color = scheme.onBackground, fontWeight = FontWeight.ExtraBold)) {
                            append("O")
                        }
                    },
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 36.sp,
                        lineHeight = 42.sp,
                        letterSpacing = 7.sp
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(start = 7.dp)
                        .testTag("splash_title")
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .clip(RoundedCornerShape(999.dp))
                    .background(scheme.surfaceContainer)
                    .border(
                        width = 1.dp,
                        color = scheme.primary.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("splash_studio_attribution"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(scheme.primary)
                )
                Text(
                    text = "A minesaf.in Studio",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = scheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(44.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(214.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(scheme.surfaceContainerHigh)
                        .testTag("splash_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFill.value.coerceIn(0.16f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(brandGradient)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sheenWidth = size.width * 0.42f
                            val startX = (size.width + sheenWidth) * effectiveShimmer - sheenWidth
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        scheme.onPrimary.copy(alpha = 0.45f),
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
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.35.sp
                    ),
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("splash_loading_text")
                )
            }

            Spacer(Modifier.weight(1.15f))
        }
    }
}
