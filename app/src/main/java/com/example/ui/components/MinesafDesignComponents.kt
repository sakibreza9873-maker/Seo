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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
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
import com.example.ui.theme.minesafGlassSheenBrush
import com.example.ui.theme.minesafGlassSurfaceColor
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.ui.theme.rememberSkripzoReducedMotion

/**
 * Clean, distraction-free studio backdrop with soft ambient glows supporting frosted glass layers.
 */
@Composable
fun MinesafObsidianBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val themeSpec = LocalMinesafThemeSpec.current
    val festivalActive = LocalGlobalFestivalThemeState.current.isFestivalActive
    val baseBg = MaterialTheme.colorScheme.background
    val midBg = if (isDark) MaterialTheme.colorScheme.surface else baseBg
    val bgModifier = if (festivalActive) {
        modifier
            .fillMaxSize()
            .background(Color.Transparent)
    } else {
        modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(baseBg, midBg.copy(alpha = 0.92f), baseBg)
                    } else {
                        listOf(baseBg, baseBg)
                    }
                )
            )
            .drawBehind {
                val maxDim = size.maxDimension.coerceAtLeast(1f)
                if (themeSpec.ambientTopGlow != Color.Transparent) {
                    drawRect(
                        brush = minesafAmbientTopGlow(
                            isDark = isDark,
                            radius = maxDim * 0.74f,
                            tint = themeSpec.ambientTopGlow
                        )
                    )
                }
                if (themeSpec.ambientBottomGlow != Color.Transparent) {
                    drawRect(
                        brush = minesafAmbientBottomGlow(
                            isDark = isDark,
                            width = size.width,
                            height = size.height,
                            radius = maxDim * 0.68f,
                            tint = themeSpec.ambientBottomGlow
                        )
                    )
                }
            }
    }
    Box(
        modifier = bgModifier,
        content = content
    )
}

/**
 * Soft-Glass Card: translucent frosted layer, subtle specular top rim, refined 16dp corners,
 * crisp 0.85dp hairline border, and compact scannable padding.
 */
@Composable
fun MinesafCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = Color.Unspecified,
    borderWidth: Dp = 0.85.dp,
    contentPadding: Dp = 14.dp,
    contentSpacing: Dp = 8.dp,
    showTopAccentStrip: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val defaultSurface = MaterialTheme.colorScheme.surface
    val resolvedContainerColor = if (containerColor == defaultSurface) {
        minesafGlassSurfaceColor(isDark = isDark, elevated = false)
    } else {
        containerColor
    }
    val defaultOutline = MaterialTheme.colorScheme.outline
    val useCustomBorder = borderColor != Color.Unspecified && borderColor != defaultOutline
    val cardBorder: BorderStroke = if (useCustomBorder) {
        BorderStroke(borderWidth, borderColor.copy(alpha = if (isDark) 0.56f else 0.44f))
    } else {
        BorderStroke(
            width = borderWidth,
            brush = minesafGlassBorderBrush(isDark = isDark, highlighted = false)
        )
    }

    val ambientShadow = if (isDark) Color(0x28000000) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

    Surface(
        shape = shape,
        color = resolvedContainerColor,
        border = cardBorder,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = 2.5.dp,
                        shape = shape,
                        ambientColor = ambientShadow,
                        spotColor = ambientShadow,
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
    titleContent: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .background(minesafSubtleHeaderGradient(isDark))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (leading != null) {
                    leading()
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (titleContent != null) {
                        titleContent()
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = actions
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(minesafSpecularTopHighlight(isDark))
            )
        }
    }
}

/**
 * Crisp Google / YouTube Studio Underline Tab Bar with Soft-Glass frosted backdrop.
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
    val isDark = LocalMinesafDarkTheme.current
    val reducedMotion = rememberSkripzoReducedMotion()
    val useScrollableTabs = tabs.size > 4
    Surface(
        color = minesafGlassSurfaceColor(isDark = isDark, elevated = true),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .then(
                        if (useScrollableTabs) {
                            Modifier.horizontalScroll(rememberScrollState())
                        } else {
                            Modifier
                        }
                    )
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
                        animationSpec = tween(if (reducedMotion) 0 else 110),
                        label = "tab_text_${tab.key}"
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = when {
                            selected && tab.isLocked -> MaterialTheme.colorScheme.error
                            selected -> MaterialTheme.colorScheme.primary
                            else -> Color.Transparent
                        },
                        animationSpec = tween(if (reducedMotion) 0 else 110),
                        label = "tab_ind_${tab.key}"
                    )

                    Box(
                        modifier = Modifier
                            .then(
                                if (useScrollableTabs) {
                                    Modifier.widthIn(min = 88.dp).width(IntrinsicSize.Max)
                                } else {
                                    Modifier.weight(1f)
                                }
                            )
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
                            modifier = Modifier.padding(horizontal = if (useScrollableTabs) 12.dp else 4.dp)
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
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = minesafGlassSurfaceColor(isDark = isDark),
        border = BorderStroke(0.85.dp, minesafGlassBorderBrush(isDark = isDark, highlighted = false)),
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
    val isDark = LocalMinesafDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val container = if (isDark) Color.White.copy(alpha = 0.055f) else scheme.surface.copy(alpha = 0.80f)
    val focusedContainer = if (isDark) Color.White.copy(alpha = 0.095f) else scheme.surface.copy(alpha = 0.96f)
    val unfocusedBorder = if (isDark) Color.White.copy(alpha = 0.14f) else scheme.outline
    val focusedBorder = scheme.primary
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = focusedContainer,
        unfocusedContainerColor = container,
        disabledContainerColor = container.copy(alpha = 0.55f),
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = unfocusedBorder,
        disabledBorderColor = unfocusedBorder.copy(alpha = 0.5f),
        focusedLabelColor = scheme.primary,
        unfocusedLabelColor = scheme.onSurfaceVariant,
        focusedTextColor = scheme.onSurface,
        unfocusedTextColor = scheme.onSurface,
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
                .background(gradient, shape)
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.22f),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)
                        ),
                        RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
                    )
            )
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
 * Clean Tonal Glass Icon Badge (Soft Glassmorphism / M3).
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
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(containerColor)
            .border(
                width = 0.75.dp,
                color = iconTint.copy(alpha = 0.24f),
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
