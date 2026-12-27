package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import com.example.ui.theme.rememberSkripzoReducedMotion
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ActiveFestivalThemeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Provides the active Remote Festival Theme state down the entire Compose hierarchy so
 * every screen can switch its root container to transparent when a festival background is live.
 */
val LocalGlobalFestivalThemeState = compositionLocalOf { ActiveFestivalThemeState() }

/**
 * Single root background wrapper shared across ALL tabs and sub-screens of SKRIPZO.
 * Renders the default Mint Breeze • Light canvas + subtle radial glow underneath, then smoothly
 * fades in the locally cached festival WebP at the configured opacity (15%–100%).
 */
@Composable
fun GlobalThemeBackground(
    themeState: ActiveFestivalThemeState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = rememberSkripzoReducedMotion()

    val cachedBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = themeState.isFestivalActive,
        key2 = themeState.localImagePath
    ) {
        value = if (themeState.isFestivalActive && !themeState.localImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(themeState.localImagePath)
                    if (!file.exists() || file.length() == 0L) null
                    else {
                        val metrics = context.resources.displayMetrics
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                        var sample = 1
                        while ((bounds.outWidth / sample) > metrics.widthPixels * 2 &&
                            (bounds.outHeight / sample) > metrics.heightPixels * 2
                        ) {
                            sample *= 2
                        }
                        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else {
            null
        }
    }

    val isVisualActive = themeState.isFestivalActive && cachedBitmap != null
    val effectiveState = if (isVisualActive) themeState else themeState.copy(isFestivalActive = false)
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isVisualActive) themeState.opacity.coerceIn(0.15f, 1.0f) else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 250),
        label = "festival_theme_bg_fade"
    )

    CompositionLocalProvider(LocalGlobalFestivalThemeState provides effectiveState) {
        val bgCanvas = SkripzoNeuTokens.Canvas
        val bgGlowCenter = SkripzoNeuTokens.CanvasGlowCenter
        val bgCornerTint = SkripzoNeuTokens.CanvasCornerTint
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(bgCanvas)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                bgGlowCenter.copy(alpha = 0.56f),
                                bgCanvas,
                                bgCornerTint.copy(alpha = 0.44f)
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.20f),
                            radius = size.maxDimension * 0.80f
                        )
                    )
                }
        ) {
            cachedBitmap?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = animatedAlpha }
                )
            }
            content()
        }
    }
}

/**
 * One-time branded greeting popup shown per `festival_id` in the Mint Breeze • Light Soft
 * Neumorphism style.
 */
@Composable
fun FestivalGreetingPopupDialog(
    title: String,
    message: String,
    onContinue: () -> Unit
) {
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val scheme = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Special Edition",
                            tint = scheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = scheme.primaryContainer,
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "SKRIPZO • Special Edition",
                        color = scheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        textAlign = TextAlign.Center
                    )
                }

                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Text(
                    text = "Powered by SKRIPZO • minesaf.in",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
