package com.example.ui.components

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.rememberSkripzoReducedMotion

private val DefaultNeuShadowDark = Color(0xFF9EBAB0)
private val DefaultNeuHighlightLight = Color(0xFFF8FCFA)

/**
 * Dynamic, theme-synced Soft Neumorphism design tokens routed through [MaterialTheme.colorScheme].
 *
 * Switching between Light (Mint Breeze eye-comfort #EDF6F2 / #F8FCFA / #DCECE5 / #10231C),
 * any other theme preset, or Dark mode immediately and uniformly recolors the entire app.
 */
object SkripzoNeuTokens {
    val Canvas: Color
        @Composable get() = MaterialTheme.colorScheme.background

    val CanvasGlowCenter: Color
        @Composable get() = if (LocalMinesafDarkTheme.current) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        }

    val CanvasCornerTint: Color
        @Composable get() = if (LocalMinesafDarkTheme.current) {
            MaterialTheme.colorScheme.background
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }

    val CardSurface: Color
        @Composable get() = MaterialTheme.colorScheme.surface

    val CardSurfaceBottom: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow

    val RaisedPill: Color
        @Composable get() = if (LocalMinesafDarkTheme.current) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surface
        }

    val RecessedTrack: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainer

    val MintAccentSoft: Color
        @Composable get() = MaterialTheme.colorScheme.primaryContainer

    val MintRing: Color
        @Composable get() = MaterialTheme.colorScheme.primary.copy(
            alpha = if (LocalMinesafDarkTheme.current) 0.36f else 0.24f
        )

    val EmeraldActive: Color
        @Composable get() = MaterialTheme.colorScheme.primary

    val EmeraldDeep: Color
        @Composable get() = MaterialTheme.colorScheme.onPrimaryContainer

    val InkPrimary: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface

    val InkSecondary: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

    val InkMuted: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)

    val Divider: Color
        @Composable get() = MaterialTheme.colorScheme.outlineVariant

    val ChipBorder: Color
        @Composable get() = MaterialTheme.colorScheme.outlineVariant

    val ShadowDark: Color
        @Composable get() = if (LocalMinesafDarkTheme.current) {
            Color(0xFF000000)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
        }

    val HighlightLight: Color
        @Composable get() = if (LocalMinesafDarkTheme.current) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        }

    val Danger: Color
        @Composable get() = MaterialTheme.colorScheme.error

    val DangerSoft: Color
        @Composable get() = MaterialTheme.colorScheme.errorContainer

    val WarningBg: Color
        @Composable get() = MaterialTheme.colorScheme.tertiaryContainer

    val WarningInk: Color
        @Composable get() = MaterialTheme.colorScheme.onTertiaryContainer

    val InfoBg: Color
        @Composable get() = MaterialTheme.colorScheme.secondaryContainer

    val InfoInk: Color
        @Composable get() = MaterialTheme.colorScheme.onSecondaryContainer

    val BottomBarBg: Color
        @Composable get() = MaterialTheme.colorScheme.surface

    val NavInactive: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * Dual Soft Neumorphic shadow (subtle top-left highlight + cool bottom-right shadow).
 * Hardware/software safe across Android API 24–37+.
 */
fun Modifier.skripzoNeuShadow(
    cornerRadius: Dp,
    elevationScale: Float = 1f,
    darkBlurPx: Float = 36f,
    darkOffsetXPx: Float = 5f,
    darkOffsetYPx: Float = 13f,
    darkAlpha: Float = 0.50f,
    lightBlurPx: Float = 24f,
    lightOffsetPx: Float = 7f,
    lightAlpha: Float = 0.96f,
    shadowColor: Color = DefaultNeuShadowDark,
    highlightColor: Color = DefaultNeuHighlightLight
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val scale = elevationScale.coerceIn(0f, 1.25f)
    if (scale <= 0.01f) return@drawBehind
    drawIntoCanvas { canvas ->
        if (lightAlpha > 0.01f) {
            val lightPaint = Paint().apply {
                isAntiAlias = true
                asFrameworkPaint().apply {
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        (lightBlurPx * scale).coerceAtLeast(1f),
                        -lightOffsetPx * scale,
                        -lightOffsetPx * scale,
                        highlightColor.copy(alpha = (lightAlpha * scale).coerceIn(0f, 1f)).toArgb()
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, lightPaint)
        }

        if (darkAlpha > 0.01f) {
            val darkPaint = Paint().apply {
                isAntiAlias = true
                asFrameworkPaint().apply {
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        (darkBlurPx * scale).coerceAtLeast(1f),
                        darkOffsetXPx * scale,
                        darkOffsetYPx * scale,
                        shadowColor.copy(alpha = (darkAlpha * scale).coerceIn(0f, 1f)).toArgb()
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, darkPaint)
        }
    }
}

/**
 * Syncs system status/navigation bar icon appearance with the active light/dark theme.
 */
@Composable
fun SkripzoLightSystemBarsEffect() {
    val isAppDarkTheme = LocalMinesafDarkTheme.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, isAppDarkTheme) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = !isAppDarkTheme
            controller?.isAppearanceLightNavigationBars = !isAppDarkTheme
            onDispose {
                controller?.isAppearanceLightStatusBars = !isAppDarkTheme
                controller?.isAppearanceLightNavigationBars = !isAppDarkTheme
            }
        }
    }
}

/**
 * Eye-comfort ambient canvas that adapts automatically to Light, Dark, and Remote Festival Themes.
 */
@Composable
fun SkripzoNeuCanvasBackground(
    modifier: Modifier = Modifier,
    glowCenterYFraction: Float = 0.20f,
    content: @Composable BoxScope.() -> Unit
) {
    val festivalActive = LocalGlobalFestivalThemeState.current.isFestivalActive
    val canvasColor = SkripzoNeuTokens.Canvas
    val glowCenter = SkripzoNeuTokens.CanvasGlowCenter
    val cornerTint = SkripzoNeuTokens.CanvasCornerTint
    val bgModifier = if (festivalActive) {
        modifier
            .fillMaxSize()
            .background(Color.Transparent)
    } else {
        modifier
            .fillMaxSize()
            .background(canvasColor)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowCenter.copy(alpha = 0.56f),
                            canvasColor,
                            cornerTint.copy(alpha = 0.44f)
                        ),
                        center = Offset(size.width * 0.5f, size.height * glowCenterYFraction),
                        radius = size.maxDimension * 0.80f
                    )
                )
            }
    }
    Box(
        modifier = bgModifier,
        content = content
    )
}

/**
 * Softly extruded 24dp eye-comfort Soft Neumorphic card synced to [MaterialTheme.colorScheme].
 */
@Composable
fun SkripzoNeuCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    darkBlurPx: Float = 36f,
    darkOffsetYPx: Float = 12f,
    darkAlpha: Float = 0.42f,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val borderColor = SkripzoNeuTokens.Divider
    val shadowColor = SkripzoNeuTokens.ShadowDark
    val highlightColor = SkripzoNeuTokens.HighlightLight
    val surfaceTop = SkripzoNeuTokens.CardSurface
    val surfaceBottom = SkripzoNeuTokens.CardSurfaceBottom

    Box(
        modifier = modifier
            .skripzoNeuShadow(
                cornerRadius = cornerRadius,
                darkBlurPx = darkBlurPx,
                darkOffsetXPx = 4f,
                darkOffsetYPx = darkOffsetYPx,
                darkAlpha = if (isDark) darkAlpha * 0.90f else darkAlpha,
                lightBlurPx = 22f,
                lightOffsetPx = 6f,
                lightAlpha = if (isDark) 0.14f else 0.72f,
                shadowColor = shadowColor,
                highlightColor = highlightColor
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    colors = listOf(surfaceTop, surfaceBottom)
                )
            )
            .drawBehind {
                val r = cornerRadius.toPx()
                drawRoundRect(
                    color = borderColor.copy(alpha = if (isDark) 0.78f else 0.95f),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.dp.toPx())
                )
            },
        content = content
    )
}

/**
 * Compact circular raised Soft Neumorphic icon button with >=48dp interactive touch target
 * and 120ms press-in depression animation (reduced-motion safe).
 */
@Composable
fun SkripzoNeuCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    iconTint: Color = SkripzoNeuTokens.InkPrimary,
    showBadgeDot: Boolean = false,
    reducedMotion: Boolean = rememberSkripzoReducedMotion()
) {
    val isDark = LocalMinesafDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "neu_circle_btn_scale"
    )
    val elev by animateFloatAsState(
        targetValue = if (pressed) 0.25f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "neu_circle_btn_elev"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .semantics {
                this.contentDescription = contentDescription
            }
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .skripzoNeuShadow(
                    cornerRadius = visualSize / 2,
                    elevationScale = elev,
                    darkBlurPx = 16f,
                    darkOffsetXPx = 3f,
                    darkOffsetYPx = 5f,
                    darkAlpha = if (isDark) 0.36f else 0.42f,
                    lightBlurPx = 12f,
                    lightOffsetPx = 4f,
                    lightAlpha = if (isDark) 0.12f else 0.72f,
                    shadowColor = SkripzoNeuTokens.ShadowDark,
                    highlightColor = SkripzoNeuTokens.HighlightLight
                )
                .clip(CircleShape)
                .background(
                    if (pressed) SkripzoNeuTokens.MintAccentSoft.copy(alpha = 0.72f)
                    else SkripzoNeuTokens.CardSurface
                )
                .border(1.dp, SkripzoNeuTokens.Divider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-7).dp, y = 7.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(SkripzoNeuTokens.EmeraldActive)
                    .border(1.5.dp, SkripzoNeuTokens.CardSurface, CircleShape)
            )
        }
    }
}

/**
 * Tactile raised Soft Neumorphic button with 120ms press-in animation.
 */
@Composable
fun SkripzoNeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    cornerRadius: Dp = 16.dp,
    enabled: Boolean = true,
    isAccent: Boolean = false,
    reducedMotion: Boolean = rememberSkripzoReducedMotion(),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "neu_btn_scale"
    )
    val elev by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.30f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "neu_btn_elev"
    )
    val primary = MaterialTheme.colorScheme.primary
    val primaryEnd = primary.copy(alpha = 0.88f)
    val surfaceTop = SkripzoNeuTokens.CardSurface
    val surfaceBottom = SkripzoNeuTokens.CardSurfaceBottom
    val pressedTop = SkripzoNeuTokens.Canvas
    val borderColor = SkripzoNeuTokens.Divider

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .skripzoNeuShadow(
                cornerRadius = cornerRadius,
                elevationScale = elev,
                darkBlurPx = if (isAccent) 22f else 18f,
                darkOffsetXPx = if (isAccent) 0f else 2f,
                darkOffsetYPx = if (isAccent) 8f else 6f,
                darkAlpha = if (isAccent) 0.24f else if (isDark) 0.34f else 0.40f,
                lightBlurPx = 12f,
                lightOffsetPx = if (isAccent) 0f else 4f,
                lightAlpha = if (isAccent) 0f else if (isDark) 0.12f else 0.68f,
                shadowColor = if (isAccent) primary else SkripzoNeuTokens.ShadowDark,
                highlightColor = SkripzoNeuTokens.HighlightLight
            )
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                if (isAccent) {
                    Brush.horizontalGradient(listOf(primary, primaryEnd))
                } else {
                    Brush.verticalGradient(
                        if (pressed && enabled) listOf(pressedTop, surfaceBottom)
                        else listOf(surfaceTop, surfaceBottom)
                    )
                }
            )
            .then(
                if (!isAccent) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                }
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Soft rounded-square mint icon badge used inside Account Overview rows.
 */
@Composable
fun SkripzoNeuIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
    iconSize: Dp = 21.dp,
    backgroundColor: Color = SkripzoNeuTokens.MintAccentSoft,
    iconTint: Color = SkripzoNeuTokens.EmeraldActive
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .border(1.dp, SkripzoNeuTokens.Divider.copy(alpha = 0.70f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

data class NeuSegmentItem(
    val key: String,
    val label: String,
    val testTag: String = ""
)

/**
 * Recessed full-width pill track with a gliding raised active pill (180ms tween).
 */
@Composable
fun SkripzoNeuSegmentedBar(
    items: List<NeuSegmentItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberSkripzoReducedMotion()
) {
    val isDark = LocalMinesafDarkTheme.current
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
        label = "neu_segment_glide"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SkripzoNeuTokens.RecessedTrack)
            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
            .padding(4.dp)
    ) {
        val count = items.size.coerceAtLeast(1)
        val segmentWidth = maxWidth / count
        val offsetX = segmentWidth * animatedIndex

        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(segmentWidth)
                .fillMaxHeight()
                .skripzoNeuShadow(
                    cornerRadius = 999.dp,
                    darkBlurPx = 10f,
                    darkOffsetXPx = 2f,
                    darkOffsetYPx = 3f,
                    darkAlpha = if (isDark) 0.30f else 0.34f,
                    lightBlurPx = 8f,
                    lightOffsetPx = 2f,
                    lightAlpha = if (isDark) 0.10f else 0.68f,
                    shadowColor = SkripzoNeuTokens.ShadowDark,
                    highlightColor = SkripzoNeuTokens.HighlightLight
                )
                .clip(RoundedCornerShape(999.dp))
                .background(SkripzoNeuTokens.CardSurface)
                .border(0.75.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.key == selectedKey
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(item.key) }
                        )
                        .then(if (item.testTag.isNotBlank()) Modifier.testTag(item.testTag) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) SkripzoNeuTokens.InkPrimary else SkripzoNeuTokens.InkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
