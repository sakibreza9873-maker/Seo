package com.example.ui.notes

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
internal fun NoteBackArrowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.11f
        drawLine(color, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), s, StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.45f, h * 0.26f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.45f, h * 0.74f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NotePlayFilledIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.26f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.50f)
            lineTo(w * 0.26f, h * 0.82f)
            close()
        }
        drawPath(p, color, style = Fill)
    }
}

@Composable
internal fun NotePauseFilledIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(color, Offset(w * 0.22f, h * 0.18f), Size(w * 0.20f, h * 0.64f), CornerRadius(w * 0.06f))
        drawRoundRect(color, Offset(w * 0.58f, h * 0.18f), Size(w * 0.20f, h * 0.64f), CornerRadius(w * 0.06f))
    }
}

@Composable
internal fun NoteEyeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        val p = Path().apply {
            moveTo(w * 0.10f, h * 0.50f)
            cubicTo(w * 0.26f, h * 0.22f, w * 0.74f, h * 0.22f, w * 0.90f, h * 0.50f)
            cubicTo(w * 0.74f, h * 0.78f, w * 0.26f, h * 0.78f, w * 0.10f, h * 0.50f)
            close()
        }
        drawPath(p, color, style = Stroke(s, join = StrokeJoin.Round))
        drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(s))
        drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.50f), style = Fill)
    }
}

@Composable
internal fun NoteEyeOffIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        val p = Path().apply {
            moveTo(w * 0.10f, h * 0.50f)
            cubicTo(w * 0.26f, h * 0.24f, w * 0.74f, h * 0.24f, w * 0.90f, h * 0.50f)
            cubicTo(w * 0.74f, h * 0.76f, w * 0.26f, h * 0.76f, w * 0.10f, h * 0.50f)
            close()
        }
        drawPath(p, color, style = Stroke(s, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.82f, h * 0.18f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NotePinIcon(color: Color, filled: Boolean = false, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.082f
        val p = Path().apply {
            moveTo(w * 0.56f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.44f)
            lineTo(w * 0.72f, h * 0.50f)
            lineTo(w * 0.56f, h * 0.68f)
            lineTo(w * 0.32f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.28f)
            close()
        }
        if (filled) {
            drawPath(p, color, style = Fill)
        } else {
            drawPath(p, color, style = Stroke(s, join = StrokeJoin.Round))
        }
        drawLine(color, Offset(w * 0.44f, h * 0.56f), Offset(w * 0.18f, h * 0.82f), s * 1.1f, StrokeCap.Round)
    }
}

@Composable
internal fun NoteMoreDotsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val r = size.minDimension * 0.095f
        drawCircle(color, r, Offset(cx, size.height * 0.22f))
        drawCircle(color, r, Offset(cx, size.height * 0.50f))
        drawCircle(color, r, Offset(cx, size.height * 0.78f))
    }
}

@Composable
internal fun NotePaletteIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.08f
        val p = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            cubicTo(w * 0.80f, h * 0.12f, w * 0.92f, h * 0.36f, w * 0.86f, h * 0.56f)
            cubicTo(w * 0.82f, h * 0.68f, w * 0.68f, h * 0.64f, w * 0.62f, h * 0.72f)
            cubicTo(w * 0.56f, h * 0.80f, w * 0.64f, h * 0.88f, w * 0.48f, h * 0.88f)
            cubicTo(w * 0.22f, h * 0.88f, w * 0.10f, h * 0.68f, w * 0.12f, h * 0.44f)
            cubicTo(w * 0.14f, h * 0.22f, w * 0.30f, h * 0.12f, w * 0.50f, h * 0.12f)
            close()
        }
        drawPath(p, color, style = Stroke(s, join = StrokeJoin.Round))
        drawCircle(color, w * 0.06f, Offset(w * 0.34f, h * 0.40f))
        drawCircle(color, w * 0.06f, Offset(w * 0.50f, h * 0.28f))
        drawCircle(color, w * 0.06f, Offset(w * 0.68f, h * 0.40f))
        drawCircle(color, w * 0.06f, Offset(w * 0.34f, h * 0.62f))
    }
}

@Composable
internal fun NoteEditTypeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        val box = Path().apply {
            moveTo(w * 0.58f, h * 0.18f)
            lineTo(w * 0.22f, h * 0.18f)
            quadraticTo(w * 0.14f, h * 0.18f, w * 0.14f, h * 0.26f)
            lineTo(w * 0.14f, h * 0.78f)
            quadraticTo(w * 0.14f, h * 0.86f, w * 0.22f, h * 0.86f)
            lineTo(w * 0.74f, h * 0.86f)
            quadraticTo(w * 0.82f, h * 0.86f, w * 0.82f, h * 0.78f)
            lineTo(w * 0.82f, h * 0.46f)
        }
        drawPath(box, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.42f, h * 0.58f), Offset(w * 0.84f, h * 0.16f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteFloatWindowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        drawRoundRect(color, Offset(w * 0.10f, h * 0.18f), Size(w * 0.80f, h * 0.62f), CornerRadius(w * 0.10f), style = Stroke(s))
        drawRoundRect(color, Offset(w * 0.48f, h * 0.46f), Size(w * 0.32f, h * 0.24f), CornerRadius(w * 0.05f), style = Stroke(s))
        drawLine(color, Offset(w * 0.24f, h * 0.34f), Offset(w * 0.40f, h * 0.48f), s * 0.9f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.34f), Offset(w * 0.37f, h * 0.34f), s * 0.9f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.34f), Offset(w * 0.24f, h * 0.46f), s * 0.9f, StrokeCap.Round)
    }
}

@Composable
internal fun NoteMicIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.092f
        drawRoundRect(color, Offset(w * 0.35f, h * 0.12f), Size(w * 0.30f, h * 0.44f), CornerRadius(w * 0.15f), style = Stroke(s))
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.30f),
            size = Size(w * 0.56f, h * 0.40f),
            style = Stroke(s, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.88f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteBulletListIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.09f
        listOf(0.28f, 0.50f, 0.72f).forEach { y ->
            drawCircle(color, w * 0.055f, Offset(w * 0.18f, h * y))
            drawLine(color, Offset(w * 0.34f, h * y), Offset(w * 0.86f, h * y), s, StrokeCap.Round)
        }
    }
}

@Composable
internal fun NoteChecklistBoxIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        drawRoundRect(color, Offset(w * 0.14f, h * 0.18f), Size(w * 0.68f, h * 0.68f), CornerRadius(w * 0.12f), style = Stroke(s))
        val check = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            lineTo(w * 0.48f, h * 0.68f)
            lineTo(w * 0.86f, h * 0.24f)
        }
        drawPath(check, color, style = Stroke(s * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteUndoIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.095f
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.42f)
            lineTo(w * 0.62f, h * 0.42f)
            cubicTo(w * 0.84f, h * 0.42f, w * 0.84f, h * 0.76f, w * 0.60f, h * 0.76f)
            lineTo(w * 0.42f, h * 0.76f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val arrow = Path().apply {
            moveTo(w * 0.36f, h * 0.24f)
            lineTo(w * 0.18f, h * 0.42f)
            lineTo(w * 0.36f, h * 0.60f)
        }
        drawPath(arrow, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteRedoIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.095f
        val p = Path().apply {
            moveTo(w * 0.80f, h * 0.42f)
            lineTo(w * 0.38f, h * 0.42f)
            cubicTo(w * 0.16f, h * 0.42f, w * 0.16f, h * 0.76f, w * 0.40f, h * 0.76f)
            lineTo(w * 0.58f, h * 0.76f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val arrow = Path().apply {
            moveTo(w * 0.64f, h * 0.24f)
            lineTo(w * 0.82f, h * 0.42f)
            lineTo(w * 0.64f, h * 0.60f)
        }
        drawPath(arrow, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteCloseIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.11f
        drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteCheckIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.13f
        val p = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteChevronRightIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.12f
        val p = Path().apply {
            moveTo(w * 0.34f, h * 0.20f)
            lineTo(w * 0.68f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.80f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteChevronDownFilled(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.18f, h * 0.34f)
            lineTo(w * 0.82f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.72f)
            close()
        }
        drawPath(p, color, style = Fill)
    }
}

@Composable
internal fun NoteUploadImageIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.082f
        val p = Path().apply {
            moveTo(w * 0.84f, h * 0.46f)
            lineTo(w * 0.84f, h * 0.78f)
            quadraticTo(w * 0.84f, h * 0.86f, w * 0.76f, h * 0.86f)
            lineTo(w * 0.20f, h * 0.86f)
            quadraticTo(w * 0.12f, h * 0.86f, w * 0.12f, h * 0.78f)
            lineTo(w * 0.12f, h * 0.24f)
            quadraticTo(w * 0.12f, h * 0.16f, w * 0.20f, h * 0.16f)
            lineTo(w * 0.56f, h * 0.16f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val mountain = Path().apply {
            moveTo(w * 0.16f, h * 0.74f)
            lineTo(w * 0.38f, h * 0.50f)
            lineTo(w * 0.56f, h * 0.68f)
            lineTo(w * 0.68f, h * 0.56f)
            lineTo(w * 0.82f, h * 0.74f)
        }
        drawPath(mountain, color, style = Stroke(s * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.76f, h * 0.12f), Offset(w * 0.76f, h * 0.40f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.62f, h * 0.26f), Offset(w * 0.90f, h * 0.26f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteDocLinesIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.082f
        val body = Path().apply {
            moveTo(w * 0.22f, h * 0.12f)
            lineTo(w * 0.62f, h * 0.12f)
            lineTo(w * 0.80f, h * 0.30f)
            lineTo(w * 0.80f, h * 0.88f)
            lineTo(w * 0.22f, h * 0.88f)
            close()
        }
        drawPath(body, color, style = Stroke(s, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.34f, h * 0.44f), Offset(w * 0.68f, h * 0.44f), s * 0.85f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.60f), Offset(w * 0.68f, h * 0.60f), s * 0.85f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.74f), Offset(w * 0.56f, h * 0.74f), s * 0.85f, StrokeCap.Round)
    }
}

@Composable
internal fun NoteCardIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.082f
        drawRoundRect(color, Offset(w * 0.16f, h * 0.20f), Size(w * 0.54f, h * 0.66f), CornerRadius(w * 0.09f), style = Stroke(s))
        val back = Path().apply {
            moveTo(w * 0.70f, h * 0.28f)
            lineTo(w * 0.84f, h * 0.34f)
            lineTo(w * 0.72f, h * 0.82f)
        }
        drawPath(back, color, style = Stroke(s * 0.88f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.30f, h * 0.46f), Offset(w * 0.56f, h * 0.46f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.43f, h * 0.33f), Offset(w * 0.43f, h * 0.59f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteMonitorIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.085f
        drawRoundRect(color, Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.54f), CornerRadius(w * 0.09f), style = Stroke(s))
        drawLine(color, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.86f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, h * 0.86f), Offset(w * 0.68f, h * 0.86f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteGlobeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.082f
        drawCircle(color, w * 0.38f, Offset(w * 0.50f, h * 0.50f), style = Stroke(s))
        drawOval(color, Offset(w * 0.31f, h * 0.12f), Size(w * 0.38f, h * 0.76f), style = Stroke(s * 0.85f))
        drawLine(color, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), s * 0.85f)
    }
}

@Composable
internal fun NoteHistoryIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        drawArc(
            color = color,
            startAngle = -140f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            style = Stroke(s, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.14f, h * 0.22f), Offset(w * 0.16f, h * 0.42f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.16f, h * 0.42f), Offset(w * 0.36f, h * 0.36f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.52f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.66f, h * 0.62f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteClockIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.085f
        drawCircle(color, w * 0.35f, Offset(w * 0.50f, h * 0.54f), style = Stroke(s))
        drawLine(color, Offset(w * 0.16f, h * 0.24f), Offset(w * 0.30f, h * 0.12f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.84f, h * 0.24f), Offset(w * 0.70f, h * 0.12f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.38f), Offset(w * 0.50f, h * 0.54f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.64f, h * 0.62f), s, StrokeCap.Round)
    }
}

@Composable
internal fun NoteLockIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.086f
        drawRoundRect(color, Offset(w * 0.20f, h * 0.44f), Size(w * 0.60f, h * 0.44f), CornerRadius(w * 0.10f), style = Stroke(s))
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.40f, h * 0.48f),
            style = Stroke(s, cap = StrokeCap.Round)
        )
        drawCircle(color, w * 0.055f, Offset(w * 0.50f, h * 0.66f), style = Fill)
    }
}

@Composable
internal fun NoteTrashIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.084f
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), s, StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), s, StrokeCap.Round)
        val bin = Path().apply {
            moveTo(w * 0.24f, h * 0.26f)
            lineTo(w * 0.28f, h * 0.84f)
            lineTo(w * 0.72f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.26f)
        }
        drawPath(bin, color, style = Stroke(s, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.68f), s * 0.85f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.68f), s * 0.85f, StrokeCap.Round)
    }
}

@Composable
internal fun NoteSlidersIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        listOf(0.24f to 0.38f, 0.50f to 0.66f, 0.76f to 0.42f).forEach { (y, knobX) ->
            drawLine(color, Offset(w * 0.12f, h * y), Offset(w * 0.88f, h * y), s, StrokeCap.Round)
            drawCircle(Color.White, w * 0.095f, Offset(w * knobX, h * y), style = Fill)
            drawCircle(color, w * 0.095f, Offset(w * knobX, h * y), style = Stroke(s))
        }
    }
}

@Composable
internal fun NoteRestartIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.098f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.17f, h * 0.17f),
            size = Size(w * 0.66f, h * 0.66f),
            style = Stroke(s, cap = StrokeCap.Round)
        )
        val arrow = Path().apply {
            moveTo(w * 0.78f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.38f)
            lineTo(w * 0.56f, h * 0.36f)
        }
        drawPath(arrow, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteMirrorHIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        drawLine(color, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.84f), s, StrokeCap.Round)
        // Left arrow pointing inward/outward
        val l = Path().apply {
            moveTo(w * 0.36f, h * 0.50f)
            lineTo(w * 0.14f, h * 0.50f)
            moveTo(w * 0.24f, h * 0.38f)
            lineTo(w * 0.12f, h * 0.50f)
            lineTo(w * 0.24f, h * 0.62f)
        }
        drawPath(l, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val r = Path().apply {
            moveTo(w * 0.64f, h * 0.50f)
            lineTo(w * 0.86f, h * 0.50f)
            moveTo(w * 0.76f, h * 0.38f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.76f, h * 0.62f)
        }
        drawPath(r, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun NoteFlipVIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w * 0.088f
        drawLine(color, Offset(w * 0.50f, h * 0.14f), Offset(w * 0.50f, h * 0.86f), s, StrokeCap.Round)
        val top = Path().apply {
            moveTo(w * 0.34f, h * 0.30f)
            lineTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.66f, h * 0.30f)
        }
        drawPath(top, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val bot = Path().apply {
            moveTo(w * 0.34f, h * 0.70f)
            lineTo(w * 0.50f, h * 0.86f)
            lineTo(w * 0.66f, h * 0.70f)
        }
        drawPath(bot, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
