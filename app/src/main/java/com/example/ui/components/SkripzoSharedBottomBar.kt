package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.rememberSkripzoReducedMotion

enum class SkripzoBottomTabKey(
    val route: String,
    val label: String
) {
    STUDIO("studio", "Studio"),
    CREATE("create", "Create"),
    PLANS("plans", "Plans"),
    ACCOUNT("account", "Account")
}

/**
 * Total vertical clearance recommended at the bottom of scrollable screens so content
 * glides completely above the floating capsule navigation bar.
 */
val SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE = 120.dp

/**
 * Instagram-style floating capsule bottom navigation bar synced to [MaterialTheme.colorScheme]:
 * - `16.dp` left/right margin, floating `navigationBarsPadding() + 12.dp` above the bottom edge
 * - `RoundedCornerShape(32.dp)` frosted translucent surface with crisp `1.dp` border and gentle drop shadow
 * - Soft emerald/theme-tinted oval pill indicator smoothly transitioning behind the active tab
 */
@Composable
fun SkripzoSharedBottomBar(
    tabs: List<SkripzoBottomTabKey>,
    selectedTab: SkripzoBottomTabKey,
    onSelectTab: (SkripzoBottomTabKey) -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberSkripzoReducedMotion()
) {
    val isDark = LocalMinesafDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val animMs = if (reducedMotion) 0 else 180

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(32.dp),
            color = scheme.surface.copy(alpha = if (isDark) 0.96f else 0.97f),
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = 12.dp,
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = animMs),
                        label = "shared_nav_tint_${tab.route}"
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(durationMillis = animMs),
                        label = "shared_nav_pill_${tab.route}"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .background(indicatorColor)
                            .clickable(
                                role = Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = scheme.primary),
                                onClick = { onSelectTab(tab) }
                            )
                            .testTag("nav_tab_${tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SharedNavVectorIcon(
                                tab = tab,
                                selected = isSelected,
                                tint = tint,
                                cutoutColor = if (isSelected) {
                                    scheme.primaryContainer
                                } else {
                                    scheme.surface
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = tint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedNavVectorIcon(
    tab: SkripzoBottomTabKey,
    selected: Boolean,
    tint: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.082f

        when (tab) {
            SkripzoBottomTabKey.STUDIO -> {
                val pad = w * 0.11f
                val gap = w * 0.13f
                val cell = (w - pad * 2f - gap) / 2f
                val cr = CornerRadius(w * 0.10f, w * 0.10f)
                val style = if (selected) Fill else Stroke(width = stroke, join = StrokeJoin.Round)
                drawRoundRect(tint, Offset(pad, pad), Size(cell, cell), cr, style = style)
                drawRoundRect(tint, Offset(pad + cell + gap, pad), Size(cell, cell), cr, style = style)
                drawRoundRect(tint, Offset(pad, pad + cell + gap), Size(cell, cell), cr, style = style)
                drawRoundRect(tint, Offset(pad + cell + gap, pad + cell + gap), Size(cell, cell), cr, style = style)
            }

            SkripzoBottomTabKey.CREATE -> {
                val radius = w * 0.39f
                val center = Offset(w / 2f, h / 2f)
                if (selected) {
                    drawCircle(tint, radius = radius, center = center, style = Fill)
                    val arm = w * 0.18f
                    drawLine(
                        color = cutoutColor,
                        start = Offset(center.x - arm, center.y),
                        end = Offset(center.x + arm, center.y),
                        strokeWidth = stroke * 1.15f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = cutoutColor,
                        start = Offset(center.x, center.y - arm),
                        end = Offset(center.x, center.y + arm),
                        strokeWidth = stroke * 1.15f,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawCircle(tint, radius = radius, center = center, style = Stroke(width = stroke))
                    val arm = w * 0.17f
                    drawLine(
                        color = tint,
                        start = Offset(center.x - arm, center.y),
                        end = Offset(center.x + arm, center.y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(center.x, center.y - arm),
                        end = Offset(center.x, center.y + arm),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }

            SkripzoBottomTabKey.PLANS -> {
                val tagPath = Path().apply {
                    moveTo(w * 0.14f, h * 0.14f)
                    lineTo(w * 0.49f, h * 0.14f)
                    lineTo(w * 0.87f, h * 0.52f)
                    cubicTo(w * 0.90f, h * 0.55f, w * 0.90f, h * 0.60f, w * 0.87f, h * 0.63f)
                    lineTo(w * 0.63f, h * 0.87f)
                    cubicTo(w * 0.60f, h * 0.90f, w * 0.55f, h * 0.90f, w * 0.52f, h * 0.87f)
                    lineTo(w * 0.14f, h * 0.49f)
                    close()
                }
                if (selected) {
                    drawPath(tagPath, color = tint, style = Fill)
                    drawCircle(
                        color = cutoutColor,
                        radius = w * 0.065f,
                        center = Offset(w * 0.31f, h * 0.31f)
                    )
                } else {
                    drawPath(
                        tagPath,
                        color = tint,
                        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawCircle(
                        color = tint,
                        radius = w * 0.055f,
                        center = Offset(w * 0.31f, h * 0.31f),
                        style = Fill
                    )
                }
            }

            SkripzoBottomTabKey.ACCOUNT -> {
                val headCenter = Offset(w * 0.50f, h * 0.30f)
                val headRadius = w * 0.175f
                val bodyPath = Path().apply {
                    moveTo(w * 0.18f, h * 0.84f)
                    cubicTo(
                        w * 0.18f, h * 0.61f,
                        w * 0.32f, h * 0.56f,
                        w * 0.50f, h * 0.56f
                    )
                    cubicTo(
                        w * 0.68f, h * 0.56f,
                        w * 0.82f, h * 0.61f,
                        w * 0.82f, h * 0.84f
                    )
                    if (selected) close()
                }
                if (selected) {
                    drawCircle(tint, radius = headRadius, center = headCenter, style = Fill)
                    drawPath(bodyPath, color = tint, style = Fill)
                } else {
                    drawCircle(tint, radius = headRadius, center = headCenter, style = Stroke(width = stroke))
                    drawPath(
                        bodyPath,
                        color = tint,
                        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}
