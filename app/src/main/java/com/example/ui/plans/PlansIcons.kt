package com.example.ui.plans

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
internal fun PlansSparkleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val main = Path().apply {
            moveTo(w * 0.44f, h * 0.08f)
            quadraticTo(w * 0.47f, h * 0.43f, w * 0.78f, h * 0.46f)
            quadraticTo(w * 0.47f, h * 0.49f, w * 0.44f, h * 0.84f)
            quadraticTo(w * 0.41f, h * 0.49f, w * 0.10f, h * 0.46f)
            quadraticTo(w * 0.41f, h * 0.43f, w * 0.44f, h * 0.08f)
            close()
        }
        drawPath(main, color = color, style = Fill)
        val mini = Path().apply {
            moveTo(w * 0.78f, h * 0.10f)
            quadraticTo(w * 0.80f, h * 0.22f, w * 0.92f, h * 0.24f)
            quadraticTo(w * 0.80f, h * 0.26f, w * 0.78f, h * 0.38f)
            quadraticTo(w * 0.76f, h * 0.26f, w * 0.64f, h * 0.24f)
            quadraticTo(w * 0.76f, h * 0.22f, w * 0.78f, h * 0.10f)
            close()
        }
        drawPath(mini, color = color, style = Fill)
    }
}

@Composable
internal fun PlansLightningIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.08f)
            lineTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.92f)
            lineTo(w * 0.82f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(bolt, color = color, style = Fill)
    }
}

@Composable
internal fun PlansLockIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        val shackle = Path().apply {
            moveTo(w * 0.30f, h * 0.45f)
            lineTo(w * 0.30f, h * 0.30f)
            cubicTo(w * 0.30f, h * 0.12f, w * 0.70f, h * 0.12f, w * 0.70f, h * 0.30f)
            lineTo(w * 0.70f, h * 0.45f)
        }
        drawPath(shackle, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.44f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke, join = StrokeJoin.Round)
        )
        drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.66f), style = Fill)
    }
}

@Composable
internal fun PlansShieldCheckIcon(
    shieldColor: Color,
    checkColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.86f, h * 0.22f)
            cubicTo(w * 0.86f, h * 0.56f, w * 0.72f, h * 0.79f, w * 0.50f, h * 0.92f)
            cubicTo(w * 0.28f, h * 0.79f, w * 0.14f, h * 0.56f, w * 0.14f, h * 0.22f)
            close()
        }
        drawPath(shield, color = shieldColor, style = Fill)
        val check = Path().apply {
            moveTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.63f)
            lineTo(w * 0.68f, h * 0.38f)
        }
        drawPath(
            check,
            color = checkColor,
            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun PlansClockAlertIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.08f
        drawArc(
            color = color,
            startAngle = 110f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.11f, h * 0.11f),
            size = Size(w * 0.70f, h * 0.70f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.46f, h * 0.27f), Offset(w * 0.46f, h * 0.48f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.46f, h * 0.48f), Offset(w * 0.60f, h * 0.56f), strokeWidth = stroke, cap = StrokeCap.Round)
        val tri = Path().apply {
            moveTo(w * 0.74f, h * 0.50f)
            lineTo(w * 0.94f, h * 0.86f)
            lineTo(w * 0.54f, h * 0.86f)
            close()
        }
        drawPath(tri, color = color, style = Fill)
        drawLine(Color(0xFFFFF6E5), Offset(w * 0.74f, h * 0.62f), Offset(w * 0.74f, h * 0.74f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFFF6E5), radius = w * 0.03f, center = Offset(w * 0.74f, h * 0.80f))
    }
}

@Composable
internal fun PlansSyncIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.10f
        drawArc(
            color = color,
            startAngle = -140f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.68f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = 40f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.68f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val topHead = Path().apply {
            moveTo(w * 0.78f, h * 0.24f)
            lineTo(w * 0.86f, h * 0.44f)
            lineTo(w * 0.65f, h * 0.42f)
        }
        drawPath(topHead, color = color, style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val botHead = Path().apply {
            moveTo(w * 0.22f, h * 0.76f)
            lineTo(w * 0.14f, h * 0.56f)
            lineTo(w * 0.35f, h * 0.58f)
        }
        drawPath(botHead, color = color, style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun PlansLinkIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.34f),
            size = Size(w * 0.42f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(width = stroke)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.46f, h * 0.34f),
            size = Size(w * 0.42f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(width = stroke)
        )
    }
}

@Composable
internal fun PlansShareBoxIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        val tray = Path().apply {
            moveTo(w * 0.20f, h * 0.48f)
            lineTo(w * 0.20f, h * 0.80f)
            cubicTo(w * 0.20f, h * 0.84f, w * 0.24f, h * 0.86f, w * 0.28f, h * 0.86f)
            lineTo(w * 0.72f, h * 0.86f)
            cubicTo(w * 0.76f, h * 0.86f, w * 0.80f, h * 0.84f, w * 0.80f, h * 0.80f)
            lineTo(w * 0.80f, h * 0.48f)
        }
        drawPath(tray, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.62f), strokeWidth = stroke, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.33f, h * 0.32f)
            lineTo(w * 0.50f, h * 0.15f)
            lineTo(w * 0.67f, h * 0.32f)
        }
        drawPath(head, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun PlansWalletIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.088f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.22f),
            size = Size(w * 0.76f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.42f),
            size = Size(w * 0.30f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = stroke)
        )
        drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.70f, h * 0.52f))
    }
}

@Composable
internal fun PlansUsersIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.088f
        drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.38f, h * 0.32f), style = Stroke(width = stroke))
        val p1 = Path().apply {
            moveTo(w * 0.14f, h * 0.78f)
            cubicTo(w * 0.14f, h * 0.56f, w * 0.62f, h * 0.56f, w * 0.62f, h * 0.78f)
        }
        drawPath(p1, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.70f, h * 0.38f), style = Stroke(width = stroke * 0.9f))
        val p2 = Path().apply {
            moveTo(w * 0.62f, h * 0.60f)
            cubicTo(w * 0.74f, h * 0.59f, w * 0.86f, h * 0.64f, w * 0.86f, h * 0.78f)
        }
        drawPath(p2, color = color, style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round))
    }
}

@Composable
internal fun PlansReportBubbleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.088f
        val bubble = Path().apply {
            moveTo(w * 0.14f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.68f)
            lineTo(w * 0.42f, h * 0.68f)
            lineTo(w * 0.22f, h * 0.85f)
            lineTo(w * 0.22f, h * 0.68f)
            lineTo(w * 0.14f, h * 0.68f)
            close()
        }
        drawPath(bubble, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.50f, h * 0.34f), Offset(w * 0.50f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.50f, h * 0.58f))
    }
}

@Composable
internal fun PlansClockIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawCircle(
            color = color,
            radius = w * 0.38f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.30f),
            end = Offset(w * 0.50f, h * 0.52f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.52f),
            end = Offset(w * 0.65f, h * 0.60f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

