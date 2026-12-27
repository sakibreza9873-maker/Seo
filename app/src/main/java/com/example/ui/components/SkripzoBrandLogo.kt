package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

private val SkripzoMintCore = Color(0xFF0F9D6E)
private val SkripzoCyanCore = Color(0xFF0EA5E9)

/**
 * Official SKRIPZO geometric brand mark backed by the user-uploaded raster logo drawable.
 * Automatically updates Header, Splash, Auth, Stories, Offline Screen, and Wordmark lockup.
 */
@Composable
fun SkripzoIconMark(
    modifier: Modifier = Modifier,
    showSquircleBase: Boolean = true,
    contentDescription: String? = "SKRIPZO Logo"
) {
    val styledModifier = if (showSquircleBase) {
        modifier
            .clip(RoundedCornerShape(percent = 24))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(percent = 24)
            )
    } else {
        modifier
    }

    Image(
        painter = painterResource(id = R.drawable.skripzo_brand_logo),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = styledModifier
    )
}

/**
 * Circular icon specifically for the Story / Stories section (avatar ring & story viewer header).
 * Uses ContentScale.Fit inside a clean circular light surface so the full circular geometric icon
 * renders crisply with zero edge clipping.
 */
@Composable
fun SkripzoStoryIconMark(
    modifier: Modifier = Modifier,
    contentDescription: String? = "SKRIPZO Story Icon"
) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(Color(0xFFF5F8FE))
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = androidx.compose.foundation.shape.CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.skripzo_story_icon),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Horizontal "[Icon Mark] SKRIPZO" geometric wordmark lockup for headers, splash & footers.
 */
@Composable
fun SkripzoWordmarkLockup(
    modifier: Modifier = Modifier,
    iconSize: Dp = 32.dp,
    fontSize: TextUnit = 20.sp,
    subtitle: String? = null,
    inkColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val accentBrush = remember {
        Brush.horizontalGradient(listOf(SkripzoMintCore, SkripzoCyanCore))
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SkripzoIconMark(
            modifier = Modifier.size(iconSize),
            contentDescription = "SKRIPZO Icon"
        )
        Column {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = inkColor, fontWeight = FontWeight.ExtraBold)) {
                        append("SKRIP")
                    }
                    withStyle(SpanStyle(brush = accentBrush, fontWeight = FontWeight.ExtraBold)) {
                        append("ZO")
                    }
                },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = fontSize,
                    letterSpacing = (-0.6).sp
                ),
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
    }
}
