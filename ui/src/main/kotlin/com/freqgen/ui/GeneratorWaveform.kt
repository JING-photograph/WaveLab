package com.freqgen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GeneratorWaveform(playing: Boolean, samples: FloatArray, frame: Int, height: Dp) {
    val path = remember { Path() }
    val colors = MaterialTheme.colorScheme
    val channels = listOf("L" to colors.primary, "R" to colors.tertiary)
    Row(
        Modifier.fillMaxWidth().height(height)
            .clearAndSetSemantics {
                contentDescription = if (playing) {
                    "上方左声道，下方右声道，数字波形自动缩放"
                } else {
                    "上方左声道，下方右声道，均为零电平"
                }
            }
            .clip(AppShapes.panel)
            .background(colors.surfaceContainer),
    ) {
        Column(Modifier.fillMaxHeight().padding(start = 8.dp, end = 6.dp)) {
            for ((label, color) in channels) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Text(label, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
        Canvas(Modifier.weight(1f).fillMaxHeight()) {
            @Suppress("UNUSED_VARIABLE") val refresh = frame
            var peak = 0.00001f
            if (playing) {
                for (v in samples) peak = maxOf(peak, abs(v))
            }
            for (channel in 0..1) {
                val mid = size.height * (0.25f + channel * 0.5f)
                val start = Offset(0f, mid)
                val end = Offset(size.width, mid)
                val traceColor = channels[channel].second
                if (!playing) {
                    drawLine(traceColor, start, end, strokeWidth = 1.4.dp.toPx())
                    continue
                }
                drawLine(colors.outlineVariant, start, end)
                path.reset()
                for (i in 0 until 512) {
                    val x = size.width * i / 511
                    val y = mid - samples[i * 2 + channel] / peak * size.height * 0.21f
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, traceColor, style = Stroke(width = 1.4.dp.toPx()))
            }
        }
    }
}
