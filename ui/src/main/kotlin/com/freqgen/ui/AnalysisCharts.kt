package com.freqgen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import com.freqgen.dsp.WaveformEnvelope
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
fun WaveformTrace(envelope: WaveformEnvelope?, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth()) {
        val height = size.height
        val baseline = height / 2f
        for (i in 0..5) {
            val x = size.width * i / 5f
            drawLine(grid, Offset(x, 0f), Offset(x, height), strokeWidth = 1.dp.toPx())
        }
        drawLine(grid, Offset(0f, baseline), Offset(size.width, baseline))
        if (envelope == null) return@Canvas
        val count = envelope.min.size
        if (count == 0 || envelope.max.size != count) return@Canvas
        val first = envelope.validFrom.coerceIn(0, count)
        if (first >= count) return@Canvas
        val columnWidth = size.width / count
        val stroke = maxOf(columnWidth, 1.5.dp.toPx())
        for (i in first until count) {
            val min = envelope.min[i].coerceIn(-1f, 1f)
            val max = envelope.max[i].coerceIn(-1f, 1f)
            val x = (i + 0.5f) * columnWidth
            val top = (1f - max) * 0.5f * height
            val bottom = (1f - min) * 0.5f * height
            drawLine(tint, Offset(x, top), Offset(x, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

/** Linear FFT bins in dBFS, displayed on a logarithmic or linear frequency axis. */
@Composable
fun SpectrumTrace(
    levels: FloatArray?,
    binHz: Float,
    logarithmic: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Trace(levels, binHz, logarithmic, modifier)
}

private const val spectrumMinHz = 20f
private const val spectrumMaxHz = 20_000f
private val spectrumLogTicks = listOf(20f to "20", 1000f to "1k", 20_000f to "20k")
private val spectrumLinearTicks = listOf(
    0f to "0",
    5000f to "5k",
    10_000f to "10k",
    15_000f to "15k",
    20_000f to "20k",
)

private fun spectrumTicks(logarithmic: Boolean) = if (logarithmic) spectrumLogTicks else spectrumLinearTicks

private fun spectrumPosition(hz: Float, logarithmic: Boolean): Float =
    if (logarithmic) {
        ln(hz / spectrumMinHz) / ln(spectrumMaxHz / spectrumMinHz)
    } else {
        hz / spectrumMaxHz
    }

@Composable
fun SpectrumFrequencyAxis(logarithmic: Boolean = true) {
    val ticks = spectrumTicks(logarithmic)
    Layout(
        content = {
            ticks.forEach { (_, label) ->
                Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val labels = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val height = labels.maxOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            labels.forEachIndexed { index, label ->
                val tick = (spectrumPosition(ticks[index].first, logarithmic) * width).roundToInt()
                val left = (tick - label.width / 2).coerceIn(0, width - label.width)
                label.place(left, 0)
            }
        }
    }
}

@Composable
private fun Trace(values: FloatArray?, binHz: Float, logarithmic: Boolean, modifier: Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val ticks = spectrumTicks(logarithmic)
    val minHz = if (logarithmic) spectrumMinHz else 0f
    Canvas(modifier.fillMaxWidth()) {
        val baseline = size.height
        drawLine(grid, Offset(0f, baseline), Offset(size.width, baseline))
        ticks.forEach { (hz, _) ->
            val x = spectrumPosition(hz, logarithmic) * size.width
            if (x > 0f && x < size.width) drawLine(grid, Offset(x, 0f), Offset(x, baseline))
        }
        if (values == null || values.size < 2) return@Canvas
        var previous: Offset? = null
        for (index in values.indices) {
            val frequency = index * binHz
            if (frequency < minHz || frequency > spectrumMaxHz) continue
            val x = spectrumPosition(frequency, logarithmic)
            val y = -values[index].coerceIn(-100f, 0f) / 100f
            val point = Offset(x * size.width, y * size.height)
            previous?.let { drawLine(tint, it, point, strokeWidth = 1.5.dp.toPx()) }
            previous = point
        }
    }
}
