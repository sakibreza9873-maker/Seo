package com.example.ui.studio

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
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun ResBackArrowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        drawLine(color, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.44f, h * 0.26f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.44f, h * 0.74f)
        }
        drawPath(head, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ResSaveFloppyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val body = Path().apply {
            moveTo(w * 0.18f, h * 0.14f)
            lineTo(w * 0.70f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.86f)
            lineTo(w * 0.18f, h * 0.86f)
            close()
        }
        drawPath(body, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.32f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            style = Stroke(width = stroke * 0.85f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.54f),
            size = Size(w * 0.42f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = Stroke(width = stroke * 0.85f)
        )
    }
}

@Composable
internal fun ResBoltIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.10f)
            lineTo(w * 0.22f, h * 0.55f)
            lineTo(w * 0.50f, h * 0.55f)
            lineTo(w * 0.42f, h * 0.90f)
            lineTo(w * 0.78f, h * 0.45f)
            lineTo(w * 0.50f, h * 0.45f)
            close()
        }
        drawPath(bolt, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ResTagIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val tag = Path().apply {
            moveTo(w * 0.14f, h * 0.18f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.86f, h * 0.54f)
            lineTo(w * 0.54f, h * 0.86f)
            lineTo(w * 0.18f, h * 0.50f)
            lineTo(w * 0.18f, h * 0.22f)
            close()
        }
        drawPath(tag, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawCircle(color = color, radius = w * 0.07f, center = Offset(w * 0.34f, h * 0.34f), style = Fill)
    }
}

@Composable
internal fun ResRefreshIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.125f
        drawArc(
            color = color,
            startAngle = -35f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(w * 0.17f, h * 0.17f),
            size = Size(w * 0.66f, h * 0.66f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val arrow = Path().apply {
            moveTo(w * 0.80f, h * 0.15f)
            lineTo(w * 0.82f, h * 0.39f)
            lineTo(w * 0.58f, h * 0.36f)
        }
        drawPath(arrow, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ResStarIcon(color: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.44f
        val innerR = size.minDimension * 0.20f
        val path = Path()
        val points = 5
        for (i in 0 until points * 2) {
            val angle = (-PI / 2.0) + i * (PI / points)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) {
            drawPath(path, color = color, style = Fill)
        } else {
            drawPath(path, color = color, style = Stroke(width = size.minDimension * 0.085f, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun ResTitleBadgeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.08f, h * 0.20f),
            size = Size(w * 0.84f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = stroke)
        )
        // Minimal 'T' glyph inside box
        drawLine(color, Offset(w * 0.28f, h * 0.40f), Offset(w * 0.72f, h * 0.40f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.40f), Offset(w * 0.50f, h * 0.64f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResDocIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = Stroke(width = stroke)
        )
        drawLine(color, Offset(w * 0.32f, h * 0.34f), Offset(w * 0.68f, h * 0.34f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, h * 0.52f), Offset(w * 0.68f, h * 0.52f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, h * 0.68f), Offset(w * 0.54f, h * 0.68f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResHashIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.105f
        drawLine(color, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.28f, h * 0.86f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.14f), Offset(w * 0.62f, h * 0.86f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.14f, h * 0.36f), Offset(w * 0.86f, h * 0.36f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.12f, h * 0.64f), Offset(w * 0.84f, h * 0.64f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResPollBarsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawLine(color, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.20f, h * 0.46f), Size(w * 0.16f, h * 0.38f), CornerRadius(w * 0.04f))
        drawRoundRect(color, Offset(w * 0.42f, h * 0.20f), Size(w * 0.16f, h * 0.64f), CornerRadius(w * 0.04f))
        drawRoundRect(color, Offset(w * 0.64f, h * 0.36f), Size(w * 0.16f, h * 0.48f), CornerRadius(w * 0.04f))
    }
}

@Composable
internal fun ResCommentBubbleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        val bubble = Path().apply {
            moveTo(w * 0.20f, h * 0.18f)
            lineTo(w * 0.80f, h * 0.18f)
            quadraticTo(w * 0.88f, h * 0.18f, w * 0.88f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.64f)
            quadraticTo(w * 0.88f, h * 0.72f, w * 0.78f, h * 0.72f)
            lineTo(w * 0.42f, h * 0.72f)
            lineTo(w * 0.22f, h * 0.88f)
            lineTo(w * 0.24f, h * 0.72f)
            lineTo(w * 0.20f, h * 0.72f)
            quadraticTo(w * 0.12f, h * 0.72f, w * 0.12f, h * 0.64f)
            lineTo(w * 0.12f, h * 0.28f)
            quadraticTo(w * 0.12f, h * 0.18f, w * 0.20f, h * 0.18f)
            close()
        }
        drawPath(bubble, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.30f, h * 0.40f), Offset(w * 0.70f, h * 0.40f), strokeWidth = stroke * 0.85f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.30f, h * 0.56f), Offset(w * 0.56f, h * 0.56f), strokeWidth = stroke * 0.85f, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResSendPlaneIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val plane = Path().apply {
            moveTo(w * 0.12f, h * 0.48f)
            lineTo(w * 0.90f, h * 0.14f)
            lineTo(w * 0.66f, h * 0.88f)
            lineTo(w * 0.46f, h * 0.58f)
            close()
        }
        drawPath(plane, color = color, style = Fill)
    }
}

@Composable
internal fun ResEditOutlineIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val pencil = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.60f)
            lineTo(w * 0.68f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.32f)
            lineTo(w * 0.40f, h * 0.76f)
            close()
        }
        drawPath(pencil, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ResCheckIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.14f
        val check = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(check, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ResCloseIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResHelpQuestionIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.088f
        drawCircle(color, radius = w * 0.40f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = stroke))
        val q = Path().apply {
            moveTo(w * 0.37f, h * 0.36f)
            cubicTo(w * 0.37f, h * 0.22f, w * 0.64f, h * 0.22f, w * 0.63f, h * 0.38f)
            cubicTo(w * 0.63f, h * 0.48f, w * 0.50f, h * 0.50f, w * 0.50f, h * 0.58f)
        }
        drawPath(q, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.50f, h * 0.72f), style = Fill)
    }
}

@Composable
internal fun ResMuteSpeakerIcon(color: Color, modifier: Modifier = Modifier) {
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
        drawLine(color, Offset(w * 0.64f, h * 0.38f), Offset(w * 0.86f, h * 0.62f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.86f, h * 0.38f), Offset(w * 0.64f, h * 0.62f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResUpTriangleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val tri = Path().apply {
            moveTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.86f, h * 0.80f)
            lineTo(w * 0.14f, h * 0.80f)
            close()
        }
        drawPath(tri, color = color, style = Fill)
    }
}

@Composable
internal fun ResPlusIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.13f
        drawLine(color, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
internal fun ResExpandArrowsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        // Diagonal line between bottom-left and top-right
        drawLine(color, Offset(w * 0.22f, h * 0.78f), Offset(w * 0.78f, h * 0.22f), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-right arrowhead
        val topRight = Path().apply {
            moveTo(w * 0.52f, h * 0.22f)
            lineTo(w * 0.78f, h * 0.22f)
            lineTo(w * 0.78f, h * 0.48f)
        }
        drawPath(topRight, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Bottom-left arrowhead
        val bottomLeft = Path().apply {
            moveTo(w * 0.48f, h * 0.78f)
            lineTo(w * 0.22f, h * 0.78f)
            lineTo(w * 0.22f, h * 0.52f)
        }
        drawPath(bottomLeft, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ResCollapseArrowsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        // Top-right inward arrow
        drawLine(color, Offset(w * 0.84f, h * 0.16f), Offset(w * 0.56f, h * 0.44f), strokeWidth = stroke, cap = StrokeCap.Round)
        val trHead = Path().apply {
            moveTo(w * 0.56f, h * 0.20f)
            lineTo(w * 0.56f, h * 0.44f)
            lineTo(w * 0.80f, h * 0.44f)
        }
        drawPath(trHead, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Bottom-left inward arrow
        drawLine(color, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.44f, h * 0.56f), strokeWidth = stroke, cap = StrokeCap.Round)
        val blHead = Path().apply {
            moveTo(w * 0.44f, h * 0.80f)
            lineTo(w * 0.44f, h * 0.56f)
            lineTo(w * 0.20f, h * 0.56f)
        }
        drawPath(blHead, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

