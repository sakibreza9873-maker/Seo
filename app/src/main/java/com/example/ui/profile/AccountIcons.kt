package com.example.ui.profile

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
internal fun NeuFolderIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.25f)
            lineTo(w * 0.40f, h * 0.25f)
            lineTo(w * 0.49f, h * 0.35f)
            lineTo(w * 0.86f, h * 0.35f)
            cubicTo(w * 0.89f, h * 0.35f, w * 0.90f, h * 0.37f, w * 0.90f, h * 0.41f)
            lineTo(w * 0.90f, h * 0.76f)
            cubicTo(w * 0.90f, h * 0.80f, w * 0.87f, h * 0.82f, w * 0.83f, h * 0.82f)
            lineTo(w * 0.17f, h * 0.82f)
            cubicTo(w * 0.13f, h * 0.82f, w * 0.10f, h * 0.80f, w * 0.10f, h * 0.76f)
            lineTo(w * 0.10f, h * 0.30f)
            cubicTo(w * 0.10f, h * 0.27f, w * 0.12f, h * 0.25f, w * 0.14f, h * 0.25f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun NeuPaletteIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.08f
        val body = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            cubicTo(w * 0.73f, h * 0.12f, w * 0.89f, h * 0.29f, w * 0.89f, h * 0.50f)
            cubicTo(w * 0.89f, h * 0.62f, w * 0.80f, h * 0.67f, w * 0.70f, h * 0.67f)
            lineTo(w * 0.61f, h * 0.67f)
            cubicTo(w * 0.56f, h * 0.67f, w * 0.53f, h * 0.71f, w * 0.55f, h * 0.75f)
            cubicTo(w * 0.57f, h * 0.79f, w * 0.56f, h * 0.88f, w * 0.47f, h * 0.88f)
            cubicTo(w * 0.26f, h * 0.88f, w * 0.11f, h * 0.71f, w * 0.11f, h * 0.50f)
            cubicTo(w * 0.11f, h * 0.29f, w * 0.28f, h * 0.12f, w * 0.50f, h * 0.12f)
            close()
        }
        drawPath(
            path = body,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.34f, h * 0.44f), style = Fill)
        drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.46f, h * 0.31f), style = Fill)
        drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.63f, h * 0.34f), style = Fill)
        drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.72f, h * 0.49f), style = Fill)
    }
}

@Composable
internal fun NeuSpeakerIcon(
    color: Color,
    muted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        val cone = Path().apply {
            moveTo(w * 0.16f, h * 0.39f)
            lineTo(w * 0.32f, h * 0.39f)
            lineTo(w * 0.52f, h * 0.22f)
            lineTo(w * 0.52f, h * 0.78f)
            lineTo(w * 0.32f, h * 0.61f)
            lineTo(w * 0.16f, h * 0.61f)
            close()
        }
        drawPath(
            path = cone,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        if (muted) {
            drawLine(
                color = color,
                start = Offset(w * 0.66f, h * 0.39f),
                end = Offset(w * 0.87f, h * 0.61f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.87f, h * 0.39f),
                end = Offset(w * 0.66f, h * 0.61f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        } else {
            drawArc(
                color = color,
                startAngle = -52f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = Offset(w * 0.52f, h * 0.33f),
                size = Size(w * 0.20f, h * 0.34f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -52f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = Offset(w * 0.58f, h * 0.21f),
                size = Size(w * 0.30f, h * 0.58f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
internal fun NeuQuestionCircleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawCircle(
            color = color,
            radius = w * 0.40f,
            center = Offset(w / 2f, h / 2f),
            style = Stroke(width = stroke)
        )
        val qPath = Path().apply {
            moveTo(w * 0.39f, h * 0.37f)
            cubicTo(w * 0.39f, h * 0.27f, w * 0.61f, h * 0.27f, w * 0.61f, h * 0.39f)
            cubicTo(w * 0.61f, h * 0.47f, w * 0.50f, h * 0.49f, w * 0.50f, h * 0.57f)
        }
        drawPath(
            path = qPath,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = color,
            radius = w * 0.052f,
            center = Offset(w * 0.50f, h * 0.70f),
            style = Fill
        )
    }
}

@Composable
internal fun NeuCopyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        val cr = CornerRadius(w * 0.12f, w * 0.12f)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.32f, h * 0.32f),
            size = Size(w * 0.54f, h * 0.56f),
            cornerRadius = cr,
            style = Stroke(width = stroke, join = StrokeJoin.Round)
        )
        val backPath = Path().apply {
            moveTo(w * 0.68f, h * 0.22f)
            lineTo(w * 0.68f, h * 0.18f)
            cubicTo(w * 0.68f, h * 0.14f, w * 0.64f, h * 0.12f, w * 0.60f, h * 0.12f)
            lineTo(w * 0.22f, h * 0.12f)
            cubicTo(w * 0.17f, h * 0.12f, w * 0.14f, h * 0.15f, w * 0.14f, h * 0.20f)
            lineTo(w * 0.14f, h * 0.60f)
            cubicTo(w * 0.14f, h * 0.64f, w * 0.17f, h * 0.68f, w * 0.22f, h * 0.68f)
            lineTo(w * 0.25f, h * 0.68f)
        }
        drawPath(
            path = backPath,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun NeuLogoutIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.095f
        val door = Path().apply {
            moveTo(w * 0.44f, h * 0.16f)
            lineTo(w * 0.23f, h * 0.16f)
            cubicTo(w * 0.17f, h * 0.16f, w * 0.14f, h * 0.20f, w * 0.14f, h * 0.26f)
            lineTo(w * 0.14f, h * 0.74f)
            cubicTo(w * 0.14f, h * 0.80f, w * 0.17f, h * 0.84f, w * 0.23f, h * 0.84f)
            lineTo(w * 0.44f, h * 0.84f)
        }
        drawPath(
            path = door,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.36f, h * 0.50f),
            end = Offset(w * 0.85f, h * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val arrow = Path().apply {
            moveTo(w * 0.67f, h * 0.31f)
            lineTo(w * 0.86f, h * 0.50f)
            lineTo(w * 0.67f, h * 0.69f)
        }
        drawPath(
            path = arrow,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun NeuEditSquareIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val pencil = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            lineTo(w * 0.22f, h * 0.62f)
            lineTo(w * 0.66f, h * 0.18f)
            cubicTo(w * 0.71f, h * 0.13f, w * 0.77f, h * 0.13f, w * 0.82f, h * 0.18f)
            cubicTo(w * 0.87f, h * 0.23f, w * 0.87f, h * 0.29f, w * 0.82f, h * 0.34f)
            lineTo(w * 0.38f, h * 0.78f)
            close()
        }
        drawPath(
            path = pencil,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.57f, h * 0.27f),
            end = Offset(w * 0.73f, h * 0.43f),
            strokeWidth = stroke * 0.85f,
            cap = StrokeCap.Round
        )
    }
}
