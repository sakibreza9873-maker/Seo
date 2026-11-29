package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.ObsidianCyan
import com.example.ui.theme.minesafAmbientBottomGlow
import com.example.ui.theme.minesafAmbientTopGlow
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafGlassBorderBrush
import com.example.ui.theme.minesafGlassSheenBrush
import com.example.ui.theme.minesafSpecularTopHighlight

/**
 * Lightweight, GPU-friendly Obsidian Glassmorphism Canvas Backdrop.
 * Uses a single drawBehind pass with subtle ambient radial washes (zero expensive RenderEffect blur).
 */
@Composable
fun MinesafObsidianBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val baseBg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                val maxDim = size.maxDimension.coerceAtLeast(1f)
                drawRect(brush = minesafAmbientTopGlow(isDark, radius = maxDim * 0.72f))
                drawRect(
                    brush = minesafAmbientBottomGlow(
                        isDark = isDark,
                        width = size.width,
                        height = size.height,
                        radius = maxDim * 0.65f
                    )
                )
            },
        content = content
    )
}

/**
 * Luminous / Neon Glassmorphism Frosted Card:
 * Airy translucent glass surface, ultra-thin 0.65dp luminous rim highlight, soft top specular sheen,
 * and zero heavy rectangular dark box outlines.
 */
@Composable
fun MinesafCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = Color.Unspecified,
    borderWidth: Dp = 0.65.dp,
    contentPadding: Dp = 14.dp,
    contentSpacing: Dp = 12.dp,
    showTopAccentStrip: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val defaultOutline = MaterialTheme.colorScheme.outline
    val useCustomBorder = borderColor != Color.Unspecified && borderColor != defaultOutline
    val glassBorder: BorderStroke = if (useCustomBorder) {
        BorderStroke(borderWidth, borderColor.copy(alpha = if (isDark) 0.55f else 0.45f))
    } else {
        BorderStroke(
            width = borderWidth,
            brush = minesafGlassBorderBrush(isDark = isDark, highlighted = showTopAccentStrip)
        )
    }

    val lightShadowColor = Color(0x140F172A)
    val darkGlowColor = ObsidianCyan.copy(alpha = 0.14f)

    Surface(
        shape = shape,
        color = containerColor,
        border = glassBorder,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (showTopAccentStrip || !isDark) {
                    Modifier.shadow(
                        elevation = if (isDark) 3.dp else 2.dp,
                        shape = shape,
                        ambientColor = if (isDark) darkGlowColor else lightShadowColor,
                        spotColor = if (isDark) darkGlowColor else lightShadowColor,
                        clip = false
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(minesafGlassSheenBrush(isDark))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (showTopAccentStrip) 1.25.dp else 0.75.dp)
                    .background(
                        if (showTopAccentStrip) minesafBrandGradient() else minesafSpecularTopHighlight(isDark)
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
                content = content
            )
        }
    }
}

/**
 * Airy translucent frosted glass input styling — replaces harsh rectangular dark boxes on text fields.
 */
@Composable
fun minesafGlassTextFieldColors(): TextFieldColors {
    val isDark = LocalMinesafDarkTheme.current
    val container = if (isDark) Color(0x6E152036) else Color(0xB8FFFDF9)
    val focusedContainer = if (isDark) Color(0x94192844) else Color(0xE6FFFFFF)
    val unfocusedBorder = if (isDark) Color(0x24FFFFFF) else Color(0x66B8C4D8)
    val focusedBorder = MaterialTheme.colorScheme.primary
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = focusedContainer,
        unfocusedContainerColor = container,
        disabledContainerColor = container.copy(alpha = 0.5f),
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = unfocusedBorder,
        disabledBorderColor = unfocusedBorder.copy(alpha = 0.5f),
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary
    )
}

/**
 * Luminous Electric Cyan -> Indigo Glass Primary Action Button.
 */
@Composable
fun MinesafGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    loadingText: String? = null,
    leadingIcon: ImageVector? = null,
    height: Dp = 50.dp,
    cornerRadius: Dp = 14.dp
) {
    val gradient = minesafBrandGradient()
    val shape = RoundedCornerShape(cornerRadius)
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        contentPadding = PaddingValues(0.dp),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (enabled) 1f else 0.48f)
                .background(gradient, shape)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.05f))
                    ),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    if (!loadingText.isNullOrBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = loadingText,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Frosted Translucent Obsidian Icon Badge with hairline luminous ring.
 */
@Composable
fun MinesafIconBadge(
    icon: ImageVector,
    contentDescription: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp
) {
    val isDark = LocalMinesafDarkTheme.current
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(containerColor)
            .border(
                width = 1.dp,
                color = if (isDark) iconTint.copy(alpha = 0.28f) else iconTint.copy(alpha = 0.20f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Standardized Obsidian Glass Card Header.
 * Places optional step badge cleanly above the title so card titles always stay on a crisp single line
 * without awkward wrapping or horizontal clipping on any screen width.
 */
@Composable
fun MinesafSectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    stepBadge: String? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    val isDark = LocalMinesafDarkTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                MinesafIconBadge(
                    icon = icon,
                    containerColor = iconContainerColor,
                    iconTint = iconTint
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (!stepBadge.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.35f else 0.22f)
                        )
                    ) {
                        Text(
                            text = stepBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}
