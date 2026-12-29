package com.example.ui.studio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.theme.rememberSkripzoReducedMotion

/**
 * Rounded soft-mint icon badge used across Studio cards, rows, and utility tiles.
 */
@Composable
fun StudioToolIconBadge(
    iconKind: StudioToolIconKind,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    iconSize: Dp = 22.dp,
    tint: Color = SkripzoNeuTokens.EmeraldActive,
    backgroundColor: Color = SkripzoNeuTokens.MintAccentSoft
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        StudioToolVectorIcon(
            kind = iconKind,
            color = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Compact side-by-side Workspace card used on the "All" tab (Reference Image 2).
 */
@Composable
fun StudioWorkspaceCard(
    tool: StudioToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    reducedMotion: Boolean = rememberSkripzoReducedMotion()
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "studio_ws_card_scale"
    )

    SkripzoNeuCard(
        cornerRadius = 22.dp,
        darkBlurPx = 28f,
        darkOffsetYPx = 9f,
        darkAlpha = 0.40f,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("studio_workspace_card_${tool.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                StudioToolIconBadge(
                    iconKind = tool.iconKind,
                    size = 42.dp,
                    cornerRadius = 12.dp,
                    iconSize = 21.dp
                )
                if (isLocked) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                            color = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.shortSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Full-width Workspace tool card with soft-mint "Open ->" / "Launch ->" pill (Reference Image 4).
 */
@Composable
fun StudioWorkspaceListCard(
    tool: StudioToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    reducedMotion: Boolean = rememberSkripzoReducedMotion()
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "studio_ws_row_scale"
    )

    SkripzoNeuCard(
        cornerRadius = 22.dp,
        darkBlurPx = 28f,
        darkOffsetYPx = 9f,
        darkAlpha = 0.40f,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("studio_workspace_row_${tool.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            StudioToolIconBadge(
                iconKind = tool.iconKind,
                size = 46.dp,
                cornerRadius = 13.dp,
                iconSize = 23.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.workspaceSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = SkripzoNeuTokens.MintAccentSoft,
                border = BorderStroke(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isLocked) "Paused" else tool.actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (isLocked) SkripzoNeuTokens.InkSecondary else SkripzoNeuTokens.EmeraldActive
                    )
                    if (!isLocked) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable single row inside a grouped Soft Neumorphic card (AI Studio & Recent Drafts).
 */
@Composable
fun StudioListRow(
    title: String,
    subtitle: String,
    iconKind: StudioToolIconKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    showDividerBelow: Boolean = false,
    testTagName: String = ""
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 13.dp)
                .then(if (testTagName.isNotBlank()) Modifier.testTag(testTagName) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioToolIconBadge(
                iconKind = iconKind,
                size = 44.dp,
                cornerRadius = 13.dp,
                iconSize = 22.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.8.sp),
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!trailingBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SkripzoNeuTokens.MintAccentSoft
                ) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = SkripzoNeuTokens.InkMuted.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
        if (showDividerBelow) {
            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                thickness = 1.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

/**
 * Uniform 2-column Fast Utility tile matching Reference Image 3 verbatim.
 */
@Composable
fun StudioUtilityTile(
    tool: StudioToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    reducedMotion: Boolean = rememberSkripzoReducedMotion()
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 120),
        label = "studio_util_tile_scale"
    )

    SkripzoNeuCard(
        cornerRadius = 22.dp,
        darkBlurPx = 28f,
        darkOffsetYPx = 9f,
        darkAlpha = 0.40f,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("studio_utility_tile_${tool.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                StudioToolIconBadge(
                    iconKind = tool.iconKind,
                    size = 42.dp,
                    cornerRadius = 12.dp,
                    iconSize = 21.dp
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLocked) MaterialTheme.colorScheme.surfaceVariant else SkripzoNeuTokens.MintAccentSoft
                ) {
                    Text(
                        text = if (isLocked) "Paused" else tool.tag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = SkripzoNeuTokens.InkSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.shortSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact header circular raised notification bell with subtle unread emerald dot.
 */
@Composable
fun StudioBellIconButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag("studio_hub_notifications_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .skripzoNeuShadow(
                    cornerRadius = 19.dp,
                    darkBlurPx = 14f,
                    darkOffsetXPx = 2f,
                    darkOffsetYPx = 5f,
                    darkAlpha = 0.44f
                )
                .clip(CircleShape)
                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            StudioBellVector(
                color = SkripzoNeuTokens.InkSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(SkripzoNeuTokens.EmeraldActive)
                    .border(1.5.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
            )
        }
    }
}

@Composable
internal fun StudioStarVector(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.62f, h * 0.36f)
            lineTo(w * 0.93f, h * 0.38f)
            lineTo(w * 0.70f, h * 0.59f)
            lineTo(w * 0.77f, h * 0.89f)
            lineTo(w * 0.50f, h * 0.73f)
            lineTo(w * 0.23f, h * 0.89f)
            lineTo(w * 0.30f, h * 0.59f)
            lineTo(w * 0.07f, h * 0.38f)
            lineTo(w * 0.38f, h * 0.36f)
            close()
        }
        drawPath(path, color = color, style = Fill)
    }
}

@Composable
private fun StudioBellVector(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.082f
        val bell = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            cubicTo(w * 0.30f, h * 0.14f, w * 0.22f, h * 0.30f, w * 0.22f, h * 0.50f)
            lineTo(w * 0.22f, h * 0.64f)
            lineTo(w * 0.14f, h * 0.74f)
            lineTo(w * 0.86f, h * 0.74f)
            lineTo(w * 0.78f, h * 0.64f)
            lineTo(w * 0.78f, h * 0.50f)
            cubicTo(w * 0.78f, h * 0.30f, w * 0.70f, h * 0.14f, w * 0.50f, h * 0.14f)
            close()
        }
        drawPath(bell, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.40f, h * 0.70f),
            size = Size(w * 0.20f, h * 0.18f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

/**
 * Clean monochrome emerald Canvas icons matching all 4 attached reference images without adding
 * material-icons-extended APK bloat.
 */
@Composable
fun StudioToolVectorIcon(
    kind: StudioToolIconKind,
    color: Color,
    modifier: Modifier = Modifier
) {
    val mintSoft = SkripzoNeuTokens.MintAccentSoft
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        val stroke = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            StudioToolIconKind.SCRIPT_NOTES -> {
                val doc = Path().apply {
                    moveTo(w * 0.24f, h * 0.12f)
                    lineTo(w * 0.62f, h * 0.12f)
                    lineTo(w * 0.78f, h * 0.28f)
                    lineTo(w * 0.78f, h * 0.88f)
                    lineTo(w * 0.24f, h * 0.88f)
                    close()
                }
                drawPath(doc, color = color, style = stroke)
                val fold = Path().apply {
                    moveTo(w * 0.60f, h * 0.12f)
                    lineTo(w * 0.60f, h * 0.30f)
                    lineTo(w * 0.78f, h * 0.30f)
                }
                drawPath(fold, color = color, style = stroke)
                drawLine(color, Offset(w * 0.36f, h * 0.48f), Offset(w * 0.64f, h * 0.48f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.36f, h * 0.62f), Offset(w * 0.64f, h * 0.62f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.36f, h * 0.74f), Offset(w * 0.54f, h * 0.74f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.TELEPROMPTER -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.72f, h * 0.50f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.82f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.34f, h * 0.82f), Offset(w * 0.66f, h * 0.82f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.VOXIQ -> {
                val bars = listOf(0.22f to 0.22f, 0.33f to 0.42f, 0.44f to 0.64f, 0.55f to 0.38f, 0.66f to 0.56f, 0.77f to 0.28f)
                bars.forEach { (x, len) ->
                    val half = len / 2f
                    drawLine(
                        color = color,
                        start = Offset(w * x, h * (0.50f - half)),
                        end = Offset(w * x, h * (0.50f + half)),
                        strokeWidth = s * 0.95f,
                        cap = StrokeCap.Round
                    )
                }
            }

            StudioToolIconKind.RANKIQ, StudioToolIconKind.TITLELAB -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.18f, h * 0.52f),
                    size = Size(w * 0.15f, h * 0.32f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.425f, h * 0.28f),
                    size = Size(w * 0.15f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.67f, h * 0.40f),
                    size = Size(w * 0.15f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                    style = stroke
                )
            }

            StudioToolIconKind.HOOKIQ -> {
                val bolt = Path().apply {
                    moveTo(w * 0.58f, h * 0.10f)
                    lineTo(w * 0.22f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.90f)
                    lineTo(w * 0.78f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(bolt, color = color, style = stroke)
            }

            StudioToolIconKind.CUTIQ -> {
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.28f, h * 0.30f), style = stroke)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.28f, h * 0.70f), style = stroke)
                drawLine(color, Offset(w * 0.38f, h * 0.36f), Offset(w * 0.82f, h * 0.74f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.38f, h * 0.64f), Offset(w * 0.82f, h * 0.26f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.SCANIQ, StudioToolIconKind.SPONSOR_SAFE -> {
                val shield = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.82f, h * 0.24f)
                    cubicTo(w * 0.82f, h * 0.56f, w * 0.70f, h * 0.76f, w * 0.50f, h * 0.88f)
                    cubicTo(w * 0.30f, h * 0.76f, w * 0.18f, h * 0.56f, w * 0.18f, h * 0.24f)
                    close()
                }
                drawPath(shield, color = color, style = stroke)
                val check = Path().apply {
                    moveTo(w * 0.36f, h * 0.50f)
                    lineTo(w * 0.46f, h * 0.61f)
                    lineTo(w * 0.66f, h * 0.39f)
                }
                drawPath(check, color = color, style = stroke)
            }

            StudioToolIconKind.CHAPTERIQ -> {
                val pts = listOf(
                    Offset(w * 0.20f, h * 0.54f),
                    Offset(w * 0.40f, h * 0.30f),
                    Offset(w * 0.60f, h * 0.48f),
                    Offset(w * 0.80f, h * 0.24f)
                )
                for (i in 0 until pts.size - 1) {
                    drawLine(color, pts[i], pts[i + 1], strokeWidth = s * 0.88f, cap = StrokeCap.Round)
                }
                pts.forEach { pt ->
                    drawCircle(color = mintSoft, radius = w * 0.085f, center = pt)
                    drawCircle(color = color, radius = w * 0.068f, center = pt, style = Stroke(width = s * 0.85f))
                }
                drawLine(color, Offset(w * 0.16f, h * 0.76f), Offset(w * 0.84f, h * 0.76f), strokeWidth = s * 0.82f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.66f), Offset(w * 0.50f, h * 0.84f), strokeWidth = s * 0.82f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.TONESHIFT -> {
                val rows = listOf(0.28f to 0.38f, 0.50f to 0.64f, 0.72f to 0.44f)
                rows.forEach { (y, knobX) ->
                    drawLine(color, Offset(w * 0.16f, h * y), Offset(w * 0.84f, h * y), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                    drawCircle(color = mintSoft, radius = w * 0.095f, center = Offset(w * knobX, h * y))
                    drawCircle(color = color, radius = w * 0.085f, center = Offset(w * knobX, h * y), style = Stroke(width = s * 0.85f))
                }
            }

            StudioToolIconKind.CAPTION_CLEAN -> {
                val bubble = Path().apply {
                    moveTo(w * 0.16f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.68f)
                    lineTo(w * 0.44f, h * 0.68f)
                    lineTo(w * 0.26f, h * 0.84f)
                    lineTo(w * 0.26f, h * 0.68f)
                    lineTo(w * 0.16f, h * 0.68f)
                    close()
                }
                drawPath(bubble, color = color, style = stroke)
                drawLine(color, Offset(w * 0.30f, h * 0.38f), Offset(w * 0.70f, h * 0.38f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.30f, h * 0.53f), Offset(w * 0.58f, h * 0.53f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.EXPORT_PACK -> {
                val top = Path().apply {
                    moveTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.82f, h * 0.32f)
                    lineTo(w * 0.50f, h * 0.50f)
                    lineTo(w * 0.18f, h * 0.32f)
                    close()
                }
                drawPath(top, color = color, style = stroke)
                val outer = Path().apply {
                    moveTo(w * 0.18f, h * 0.32f)
                    lineTo(w * 0.18f, h * 0.68f)
                    lineTo(w * 0.50f, h * 0.86f)
                    lineTo(w * 0.82f, h * 0.68f)
                    lineTo(w * 0.82f, h * 0.32f)
                }
                drawPath(outer, color = color, style = stroke)
                drawLine(color, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.86f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.HASHTAG_COUNTER -> {
                drawLine(color, Offset(w * 0.36f, h * 0.16f), Offset(w * 0.28f, h * 0.84f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.72f, h * 0.16f), Offset(w * 0.64f, h * 0.84f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.16f, h * 0.38f), Offset(w * 0.84f, h * 0.38f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.14f, h * 0.64f), Offset(w * 0.82f, h * 0.64f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.SCRIPT_TIMER -> {
                drawCircle(color, radius = w * 0.32f, center = Offset(w * 0.50f, h * 0.56f), style = stroke)
                drawLine(color, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.14f), Offset(w * 0.50f, h * 0.24f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.56f), Offset(w * 0.50f, h * 0.38f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.56f), Offset(w * 0.64f, h * 0.62f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.CHAR_LINE_COUNTER -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.14f, h * 0.22f),
                    size = Size(w * 0.72f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.28f, h * 0.40f), Offset(w * 0.72f, h * 0.40f), strokeWidth = s * 0.9f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.28f, h * 0.58f), Offset(w * 0.54f, h * 0.58f), strokeWidth = s * 0.9f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.SYMBOL_PACK -> {
                val star = Path().apply {
                    moveTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.60f, h * 0.38f)
                    lineTo(w * 0.86f, h * 0.40f)
                    lineTo(w * 0.66f, h * 0.57f)
                    lineTo(w * 0.72f, h * 0.82f)
                    lineTo(w * 0.50f, h * 0.68f)
                    lineTo(w * 0.28f, h * 0.82f)
                    lineTo(w * 0.34f, h * 0.57f)
                    lineTo(w * 0.14f, h * 0.40f)
                    lineTo(w * 0.40f, h * 0.38f)
                    close()
                }
                drawPath(star, color = color, style = stroke)
            }

            StudioToolIconKind.TIMESTAMP_VALIDATOR -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.14f, h * 0.16f),
                    size = Size(w * 0.72f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.30f, h * 0.36f), Offset(w * 0.70f, h * 0.36f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                val check = Path().apply {
                    moveTo(w * 0.32f, h * 0.60f)
                    lineTo(w * 0.44f, h * 0.70f)
                    lineTo(w * 0.68f, h * 0.50f)
                }
                drawPath(check, color = color, style = stroke)
            }

            StudioToolIconKind.BIO_DISCLAIMER_PACK -> {
                val doc = Path().apply {
                    moveTo(w * 0.22f, h * 0.12f)
                    lineTo(w * 0.78f, h * 0.12f)
                    lineTo(w * 0.78f, h * 0.88f)
                    lineTo(w * 0.22f, h * 0.88f)
                    close()
                }
                drawPath(doc, color = color, style = stroke)
                drawLine(color, Offset(w * 0.35f, h * 0.32f), Offset(w * 0.65f, h * 0.32f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.35f, h * 0.48f), Offset(w * 0.65f, h * 0.48f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.35f, h * 0.64f), Offset(w * 0.56f, h * 0.64f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.KEYWORD_DENSITY -> {
                drawCircle(color, radius = w * 0.24f, center = Offset(w * 0.44f, h * 0.44f), style = stroke)
                drawLine(color, Offset(w * 0.62f, h * 0.62f), Offset(w * 0.84f, h * 0.84f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.34f, h * 0.44f), Offset(w * 0.54f, h * 0.44f), strokeWidth = s * 0.8f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.44f, h * 0.34f), Offset(w * 0.44f, h * 0.54f), strokeWidth = s * 0.8f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.TEXT_CASE_CLEANER -> {
                val aPath = Path().apply {
                    moveTo(w * 0.16f, h * 0.78f)
                    lineTo(w * 0.36f, h * 0.24f)
                    lineTo(w * 0.56f, h * 0.78f)
                }
                drawPath(aPath, color = color, style = stroke)
                drawLine(color, Offset(w * 0.24f, h * 0.58f), Offset(w * 0.48f, h * 0.58f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.73f, h * 0.65f), style = stroke)
                drawLine(color, Offset(w * 0.86f, h * 0.52f), Offset(w * 0.86f, h * 0.78f), strokeWidth = s * 0.9f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.UPLOAD_REMINDER -> {
                drawCircle(color, radius = w * 0.30f, center = Offset(w * 0.50f, h * 0.56f), style = stroke)
                drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.34f, h * 0.14f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.66f, h * 0.14f), strokeWidth = s, cap = StrokeCap.Round)
                val check = Path().apply {
                    moveTo(w * 0.37f, h * 0.56f)
                    lineTo(w * 0.46f, h * 0.65f)
                    lineTo(w * 0.64f, h * 0.47f)
                }
                drawPath(check, color = color, style = stroke)
            }

            StudioToolIconKind.FEED_PREVIEW -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.22f, h * 0.12f),
                    size = Size(w * 0.56f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.30f, h * 0.24f),
                    size = Size(w * 0.40f, h * 0.26f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.30f, h * 0.62f), Offset(w * 0.68f, h * 0.62f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.30f, h * 0.73f), Offset(w * 0.54f, h * 0.73f), strokeWidth = s * 0.85f, cap = StrokeCap.Round)
            }

            StudioToolIconKind.SCRIPT_PACE_CHECKER -> {
                drawCircle(color, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.54f), style = stroke)
                drawLine(color, Offset(w * 0.40f, h * 0.14f), Offset(w * 0.60f, h * 0.14f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.50f, h * 0.34f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.66f, h * 0.58f), strokeWidth = s, cap = StrokeCap.Round)
            }

            StudioToolIconKind.HOOK_TITLE_ANALYZER -> {
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.14f)
                    lineTo(w * 0.24f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.86f)
                    lineTo(w * 0.76f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(bolt, color = color, style = stroke)
            }

            StudioToolIconKind.DESC_HASHTAG_BUILDER -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.28f, h * 0.36f), Offset(w * 0.72f, h * 0.36f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.28f, h * 0.52f), Offset(w * 0.62f, h * 0.52f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.28f, h * 0.68f), Offset(w * 0.50f, h * 0.68f), strokeWidth = s, cap = StrokeCap.Round)
            }
        }
    }
}
