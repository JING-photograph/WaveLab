@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SineGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path()
        val n = 48
        for (i in 0..n) {
            val t = i / n.toFloat()
            val x = w * t
            val y = h / 2f - sin(t * 2.0 * PI).toFloat() * h * 0.30f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path, color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun NoiseGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val ys = floatArrayOf(0.1f, -0.55f, 0.45f, -0.75f, 0.65f, -0.25f, 0.85f, -0.6f, 0.3f, -0.45f, 0.15f)
        val path = Path()
        for (i in ys.indices) {
            val x = w * i / (ys.size - 1).toFloat()
            val y = h / 2f + ys[i] * h * 0.34f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path, color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun AutoThemeGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val r = size.minDimension * 0.30f
        val c = center
        drawCircle(color, radius = r, center = c, style = Stroke(width = 1.8.dp.toPx()))
        drawArc(
            color = color,
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
        )
    }
}

@Composable
fun SunGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val c = center
        val s = size.minDimension
        drawCircle(color, radius = s * 0.16f, center = c)
        val inner = s * 0.26f
        val outer = s * 0.36f
        for (i in 0 until 8) {
            val a = i * PI / 4.0
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color,
                Offset(c.x + dx * inner, c.y + dy * inner),
                Offset(c.x + dx * outer, c.y + dy * outer),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun CloseGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(18.dp)) {
        val margin = 3.dp.toPx()
        val stroke = 2.dp.toPx()
        drawLine(color, Offset(margin, margin), Offset(size.width - margin, size.height - margin),
            stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width - margin, margin), Offset(margin, size.height - margin),
            stroke, StrokeCap.Round)
    }
}

@Composable
fun MoonGlyph(cutout: Color, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val c = center
        val s = size.minDimension
        drawCircle(color, radius = s * 0.32f, center = Offset(c.x - s * 0.02f, c.y + s * 0.02f))
        drawCircle(cutout, radius = s * 0.27f, center = Offset(c.x + s * 0.16f, c.y - s * 0.12f))
    }
}

@Composable
fun ScreenGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.48f),
            cornerRadius = CornerRadius(w * 0.10f),
            style = Stroke(width = 1.9.dp.toPx()),
        )
        drawLine(
            color, Offset(w * 0.5f, h * 0.66f), Offset(w * 0.5f, h * 0.82f),
            strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round,
        )
        drawLine(
            color, Offset(w * 0.32f, h * 0.84f), Offset(w * 0.68f, h * 0.84f),
            strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BackArrowGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 2.2.dp.toPx()
        drawLine(
            color, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.82f, h * 0.50f),
            strokeWidth = stroke, cap = StrokeCap.Round,
        )
        drawLine(
            color, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.46f, h * 0.26f),
            strokeWidth = stroke, cap = StrokeCap.Round,
        )
        drawLine(
            color, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.46f, h * 0.74f),
            strokeWidth = stroke, cap = StrokeCap.Round,
        )
    }
}

@Composable
fun SettingsGearGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val path = Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            val unit = size.minDimension
            for (tooth in 0 until 8) {
                for (corner in 0 until 4) {
                    val angle = (tooth + corner * 0.25) * PI / 4
                    val radius = unit * if (corner == 1 || corner == 2) 0.46f else 0.36f
                    val x = center.x + cos(angle).toFloat() * radius
                    val y = center.y + sin(angle).toFloat() * radius
                    if (tooth == 0 && corner == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            close()
            val hole = unit * 0.14f
            addOval(androidx.compose.ui.geometry.Rect(
                center.x - hole, center.y - hole, center.x + hole, center.y + hole
            ))
        }
        drawPath(path, color)
    }
}

@Composable
fun HistoryGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val c = center
        val s = size.minDimension
        val r = s * 0.30f
        drawArc(
            color = color,
            startAngle = -50f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round),
        )
        // clock hands
        drawLine(color, c, Offset(c.x, c.y - r * 0.55f), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, c, Offset(c.x + r * 0.45f, c.y), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
fun PlayGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.32f, h * 0.20f)
            lineTo(w * 0.78f, h * 0.50f)
            lineTo(w * 0.32f, h * 0.80f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
fun StopOutputGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(24.dp)) {
        val unit = size.minDimension / 24f
        val speaker = Path().apply {
            moveTo(2 * unit, 9 * unit)
            lineTo(6 * unit, 9 * unit)
            lineTo(12 * unit, 4 * unit)
            lineTo(12 * unit, 20 * unit)
            lineTo(6 * unit, 15 * unit)
            lineTo(2 * unit, 15 * unit)
            close()
        }
        drawPath(speaker, color)
        val stroke = 2 * unit
        drawLine(color, Offset(16 * unit, 9 * unit), Offset(22 * unit, 15 * unit), stroke, StrokeCap.Round)
        drawLine(color, Offset(16 * unit, 15 * unit), Offset(22 * unit, 9 * unit), stroke, StrokeCap.Round)
    }
}

@Composable
fun RecordGlyph(recording: Boolean, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        if (recording) {
            val edge = size.minDimension * 0.20f
            drawRect(color, topLeft = Offset(edge, edge), size = Size(size.width - edge * 2, size.height - edge * 2))
        } else {
            drawCircle(color, radius = size.minDimension * 0.33f)
        }
    }
}

@Composable
fun EditGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val s = size.minDimension
        val pencil = Path().apply {
            moveTo(s * .18f, s * .82f)
            lineTo(s * .22f, s * .62f)
            lineTo(s * .70f, s * .14f)
            lineTo(s * .86f, s * .30f)
            lineTo(s * .38f, s * .78f)
            close()
        }
        drawPath(pencil, color, style = Stroke(1.7.dp.toPx(), join = StrokeJoin.Round))
    }
}

@Composable
fun ExportGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val s = size.minDimension
        val arrow = Path().apply {
            moveTo(s * .29f, s * .47f)
            lineTo(s * .50f, s * .68f)
            lineTo(s * .71f, s * .47f)
            moveTo(s * .50f, s * .68f)
            lineTo(s * .50f, s * .12f)
            moveTo(s * .14f, s * .65f)
            lineTo(s * .14f, s * .86f)
            lineTo(s * .86f, s * .86f)
            lineTo(s * .86f, s * .65f)
        }
        drawPath(arrow, color, style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun DeleteGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val s = size.minDimension
        val bin = Path().apply {
            moveTo(s * .16f, s * .27f)
            lineTo(s * .84f, s * .27f)
            moveTo(s * .38f, s * .27f)
            lineTo(s * .38f, s * .13f)
            lineTo(s * .62f, s * .13f)
            lineTo(s * .62f, s * .27f)
            moveTo(s * .27f, s * .27f)
            lineTo(s * .31f, s * .86f)
            lineTo(s * .69f, s * .86f)
            lineTo(s * .73f, s * .27f)
        }
        drawPath(bin, color, style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun MoreGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        for (position in listOf(0.2f, 0.5f, 0.8f)) {
            drawCircle(color, radius = size.minDimension * 0.08f, center = Offset(size.width * position, center.y))
        }
    }
}
