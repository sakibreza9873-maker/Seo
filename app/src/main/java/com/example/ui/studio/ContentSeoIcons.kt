package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun SeoSparkleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val main = Path().apply {
            moveTo(w * 0.45f, h * 0.08f)
            quadraticTo(w * 0.48f, h * 0.42f, w * 0.80f, h * 0.46f)
            quadraticTo(w * 0.48f, h * 0.50f, w * 0.45f, h * 0.86f)
            quadraticTo(w * 0.42f, h * 0.50f, w * 0.10f, h * 0.46f)
            quadraticTo(w * 0.42f, h * 0.42f, w * 0.45f, h * 0.08f)
            close()
        }
        drawPath(main, color = color, style = Fill)
        val dot = Path().apply {
            moveTo(w * 0.80f, h * 0.08f)
            quadraticTo(w * 0.82f, h * 0.20f, w * 0.94f, h * 0.22f)
            quadraticTo(w * 0.82f, h * 0.24f, w * 0.80f, h * 0.36f)
            quadraticTo(w * 0.78f, h * 0.24f, w * 0.66f, h * 0.22f)
            quadraticTo(w * 0.78f, h * 0.20f, w * 0.80f, h * 0.08f)
            close()
        }
        drawPath(dot, color = color.copy(alpha = 0.75f), style = Fill)
    }
}

@Composable
internal fun SeoGearIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.40f
        val innerR = size.minDimension * 0.29f
        val stroke = size.minDimension * 0.085f
        val path = Path()
        val teeth = 8
        val step = (2.0 * PI) / (teeth * 2)
        for (i in 0 until teeth * 2) {
            val angle = i * step
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawCircle(color = color, radius = size.minDimension * 0.14f, center = Offset(cx, cy), style = Stroke(width = stroke))
    }
}

@Composable
internal fun SeoLinkIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.10f
        val left = Path().apply {
            moveTo(w * 0.45f, h * 0.30f)
            lineTo(w * 0.33f, h * 0.42f)
            cubicTo(w * 0.18f, h * 0.57f, w * 0.35f, h * 0.78f, w * 0.50f, h * 0.63f)
            lineTo(w * 0.60f, h * 0.53f)
        }
        drawPath(left, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        val right = Path().apply {
            moveTo(w * 0.55f, h * 0.70f)
            lineTo(w * 0.67f, h * 0.58f)
            cubicTo(w * 0.82f, h * 0.43f, w * 0.65f, h * 0.22f, w * 0.50f, h * 0.37f)
            lineTo(w * 0.40f, h * 0.47f)
        }
        drawPath(right, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

@Composable
internal fun SeoMusicIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawLine(color, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.36f, h * 0.72f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.78f, h * 0.16f), Offset(w * 0.78f, h * 0.66f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.78f, h * 0.16f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.26f, h * 0.74f), style = Stroke(width = stroke))
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.68f, h * 0.68f), style = Stroke(width = stroke))
    }
}

@Composable
internal fun SeoVideoIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.24f),
            size = Size(w * 0.54f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke)
        )
        val lens = Path().apply {
            moveTo(w * 0.64f, h * 0.42f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.64f, h * 0.58f)
            close()
        }
        drawPath(lens, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

@Composable
internal fun SeoMicIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.34f, h * 0.12f),
            size = Size(w * 0.32f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(width = stroke)
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.34f),
            size = Size(w * 0.60f, h * 0.36f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.88f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
internal fun SeoClipboardIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.20f),
            size = Size(w * 0.64f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = Stroke(width = stroke)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.34f, h * 0.10f),
            size = Size(w * 0.32f, h * 0.18f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = stroke)
        )
    }
}

@Composable
internal fun SeoGlobeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawCircle(color, radius = w * 0.38f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = stroke))
        drawOval(
            color = color,
            topLeft = Offset(w * 0.32f, h * 0.12f),
            size = Size(w * 0.36f, h * 0.76f),
            style = Stroke(width = stroke * 0.85f)
        )
        drawLine(color, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = stroke * 0.85f)
    }
}

@Composable
internal fun SeoSpeakerIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val body = Path().apply {
            moveTo(w * 0.14f, h * 0.38f)
            lineTo(w * 0.32f, h * 0.38f)
            lineTo(w * 0.52f, h * 0.20f)
            lineTo(w * 0.52f, h * 0.80f)
            lineTo(w * 0.32f, h * 0.62f)
            lineTo(w * 0.14f, h * 0.62f)
            close()
        }
        drawPath(body, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.46f, h * 0.32f),
            size = Size(w * 0.26f, h * 0.36f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.54f, h * 0.20f),
            size = Size(w * 0.36f, h * 0.60f),
            style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round)
        )
    }
}

@Composable
internal fun SeoCopyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.54f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
            style = Stroke(width = stroke)
        )
        val back = Path().apply {
            moveTo(w * 0.22f, h * 0.30f)
            lineTo(w * 0.16f, h * 0.30f)
            lineTo(w * 0.16f, h * 0.86f)
            lineTo(w * 0.68f, h * 0.86f)
            lineTo(w * 0.68f, h * 0.78f)
        }
        drawPath(back, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun SeoTrashIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.088f
        drawLine(color, Offset(w * 0.18f, h * 0.24f), Offset(w * 0.82f, h * 0.24f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = stroke)
        )
        drawLine(color, Offset(w * 0.42f, h * 0.40f), Offset(w * 0.42f, h * 0.72f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.40f), Offset(w * 0.58f, h * 0.72f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
    }
}

@Composable
internal fun SeoEditPencilIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.10f
        val p = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.62f)
            lineTo(w * 0.70f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.30f)
            lineTo(w * 0.38f, h * 0.76f)
            close()
        }
        drawPath(p, color = color, style = Fill)
        drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.28f, h * 0.78f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
internal fun SocialYouTubeBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFFFF0000)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
            val w = size.width
            val h = size.height
            val play = Path().apply {
                moveTo(w * 0.24f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.50f)
                lineTo(w * 0.24f, h * 0.86f)
                close()
            }
            drawPath(play, color = Color.White, style = Fill)
        }
    }
}

@Composable
internal fun SocialFacebookBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xFF1877F2)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "f", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
internal fun SocialInstagramBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(1f, 1f),
                size = Size(size.width - 2f, size.height - 2f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawCircle(Color.White, radius = size.minDimension * 0.20f, style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(Color.White, radius = size.minDimension * 0.08f, center = Offset(size.width * 0.74f, size.height * 0.26f))
        }
    }
}

@Composable
internal fun SocialXBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF0F1419)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "𝕏", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun SocialTelegramBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xFF229ED9)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(13.dp)) {
            val w = size.width
            val h = size.height
            val plane = Path().apply {
                moveTo(w * 0.06f, h * 0.48f)
                lineTo(w * 0.92f, h * 0.14f)
                lineTo(w * 0.72f, h * 0.88f)
                lineTo(w * 0.44f, h * 0.62f)
                close()
            }
            drawPath(plane, color = Color.White, style = Fill)
        }
    }
}
