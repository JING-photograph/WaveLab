package com.freqgen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GeneratorWaveform(playing: Boolean, samples: FloatArray, frame: Int, height: Dp) {
    val path = remember { Path() }
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(height).semantics {
        contentDescription = if (playing) "左右声道数字波形，自动缩放" else "波形预览"
    }.clip(AppShapes.panel).background(colors.surfaceContainer)) {
        @Suppress("UNUSED_VARIABLE") val refresh = frame
        for (channel in 0 until (if (playing) 2 else 1)) {
            val mid = size.height * (if (playing) 0.25f + channel * 0.5f else 0.5f)
            drawLine(colors.outlineVariant, Offset(0f, mid), Offset(size.width, mid))
            var peak = 0.00001f
            for (v in samples) peak = maxOf(peak, abs(v))
            path.reset()
            for (i in 0 until 512) {
                val x = size.width * i / 511
                val y = mid - samples[i * 2 + channel] / peak * size.height * (if (playing) 0.21f else 0.32f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, if (channel == 0) colors.primary else colors.tertiary,
                style = Stroke(width = 1.4.dp.toPx()))
        }
    }
}
