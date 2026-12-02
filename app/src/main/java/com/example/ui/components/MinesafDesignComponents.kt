package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.LocalMinesafThemeSpec
import com.example.ui.theme.minesafAmbientBottomGlow
import com.example.ui.theme.minesafAmbientTopGlow
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafGlassBorderBrush

/**
 * Clean, distraction-free studio backdrop inspired by Google Workspace & YouTube Studio.
 */
@Composable
fun MinesafObsidianBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val themeSpec = LocalMinesafThemeSpec.current
    val baseBg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                if (isDark) {
                    val maxDim = size.maxDimension.coerceAtLeast(1f)
                    drawRect(
                        brush = minesafAmbientTopGlow(
                            isDark = true,
                            radius = maxDim * 0.65f,
                            tint = themeSpec.ambientTopGlow
                        )
                    )
                    drawRect(
                        brush = minesafAmbientBottomGlow(
                            isDark = true,
                            width = size.width,
                            height = size.height,
                            radius = maxDim * 0.60f,
                            tint = themeSpec.ambientBottomGlow
                        )
                    )
                }
            },
        content = content
    )
}

/**
 * Crisp Google / Microsoft Fluent 2 Card:
 * Elevated pure surface, refined 16dp corners, clean 1dp neutral hairline border,
 * whisper-soft ambient depth, zero noisy pink tint or clutter.
 */
@Composable
fun MinesafCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    contentPadding: Dp = 14.dp,
    contentSpacing: Dp = 10.dp,
    showTopAccentStrip: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val defaultOutline = MaterialTheme.colorScheme.outline
    val useCustomBorder = borderColor != Color.Unspecified && borderColor != defaultOutline
    val cardBorder: BorderStroke = if (useCustomBorder) {
        BorderStroke(borderWidth, borderColor.copy(alpha = if (isDark) 0.6f else 0.45f))
    } else {
        BorderStroke(
            width = borderWidth,
            brush = minesafGlassBorderBrush(isDark = isDark, highlighted = false)
        )
    }

    val neutralShadow = if (isDark) Color(0x33000000) else Color(0x0D0F172A)

    Surface(
        shape = shape,
        color = containerColor,
        border = cardBorder,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 1.dp else 1.5.dp,
                shape = shape,
                ambientColor = neutralShadow,
                spotColor = neutralShadow,
                clip = false
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showTopAccentStrip) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(minesafBrandGradient())
                )
            }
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
 * Crisp YouTube Studio / Google Workspace slim top app bar.
 */
@Composable
fun MinesafStudioTopBar(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (leading != null) {
                    leading()
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = actions
                )
            }
            HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

/**
 * Crisp Google / YouTube Studio Underline Tab Bar.
 * Zero heavy filled boxes — clean active ink, sleek 2.5dp bottom indicator bar, 44-48dp hit target.
 */
data class MinesafTabSpec(
    val key: String,
    val label: String,
    val testTag: String? = null,
    val isLocked: Boolean = false
)

@Composable
fun MinesafUnderlineTabBar(
    tabs: List<MinesafTabSpec>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.key == selectedKey
                    val textColor by animateColorAsState(
                        targetValue = when {
                            selected && tab.isLocked -> MaterialTheme.colorScheme.error
                            selected -> MaterialTheme.colorScheme.onSurface
                            tab.isLocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(110),
                        label = "tab_text_${tab.key}"
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = when {
                            selected && tab.isLocked -> MaterialTheme.colorScheme.error
                            selected -> MaterialTheme.colorScheme.primary
                            else -> Color.Transparent
                        },
                        animationSpec = tween(110),
                        label = "tab_ind_${tab.key}"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = MaterialTheme.colorScheme.primary),
                                onClick = { onSelect(tab.key) }
                            )
                            .then(if (tab.testTag != null) Modifier.testTag(tab.testTag) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.76f)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(indicatorColor)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

/**
 * Crisp Fluent / YouTube Analytics 3-column inline KPI bar in a single clean elevated surface.
 */
data class MinesafKpiItem(
    val label: String,
    val value: String,
    val caption: String? = null,
    val highlight: Boolean = false
)

@Composable
fun MinesafKpiStrip(
    items: List<MinesafKpiItem>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (item.highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!item.caption.isNullOrBlank()) {
                        Text(
                            text = item.caption,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (idx < items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(0.75.dp)
                            .height(34.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                }
            }
        }
    }
}

/**
 * Crisp Google / Fluent 2 input field colors.
 */
@Composable
fun minesafGlassTextFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    val container = scheme.surfaceVariant.copy(alpha = 0.65f)
    val focusedContainer = scheme.surface
    val unfocusedBorder = scheme.outline
    val focusedBorder = scheme.primary
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = focusedContainer,
        unfocusedContainerColor = container,
        disabledContainerColor = container.copy(alpha = 0.6f),
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = unfocusedBorder,
        disabledBorderColor = unfocusedBorder.copy(alpha = 0.5f),
        focusedLabelColor = scheme.primary,
        unfocusedLabelColor = scheme.onSurfaceVariant,
        cursorColor = scheme.primary
    )
}

/**
 * Authoritative Primary Action Button (YouTube / Fluent 2 crisp filled button).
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
    height: Dp = 48.dp,
    cornerRadius: Dp = 12.dp
) {
    val gradient = minesafBrandGradient()
    val contentColor = MaterialTheme.colorScheme.onPrimary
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
                .alpha(if (enabled) 1f else 0.45f)
                .background(gradient, shape),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    if (!loadingText.isNullOrBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = loadingText,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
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
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean Tonal Icon Badge (Material 3 / Fluent 2).
 */
@Composable
fun MinesafIconBadge(
    icon: ImageVector,
    contentDescription: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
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
 * Crisp Section Header with clean hierarchy and optional trailing badge or action.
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
                    iconTint = iconTint,
                    size = 34.dp,
                    iconSize = 18.dp
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (!stepBadge.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = stepBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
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
