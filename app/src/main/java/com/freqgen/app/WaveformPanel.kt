@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round

@Composable
internal fun WaveformPanel(
    modifier: Modifier = Modifier,
    playing: Boolean,
    freq: Double,
    wave: Int,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val engine = remember { AudioEngine.get() }
    var tick by remember { mutableIntStateOf(0) }
    var resumed by remember { mutableStateOf(true) }
    val scopeBuffer = remember { FloatArray(AudioEngine.SCOPE_SIZE) }
    val wavePath = remember { Path() }
    val startNs = remember { android.os.SystemClock.elapsedRealtimeNanos() }

    DisposableEffect(Unit) {
        val owner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> resumed = false
                else -> {}
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
        }
    }

    LaunchedEffect(playing, resumed) {
        if (!playing || !resumed) return@LaunchedEffect
        while (true) {
            delay(16)
            tick++
        }
    }

    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "实时波形",
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (playing) "L+R" else "无输出",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(cs.surfaceContainer),
        ) {
            if (tick < 0) return@Canvas
            val mid = size.height / 2f
            val grid = cs.outlineVariant.copy(alpha = 0.55f)
            drawLine(grid, Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1f)
            for (i in 1 until 8) {
                val x = size.width * i / 8f
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            if (!playing) return@Canvas

            engine.readScope(scopeBuffer)
            val gain = engine.getGain().coerceAtLeast(0.001)
            val amp = size.height * 0.42f
            val stroke = Stroke(width = 2.2.dp.toPx())

            if (wave == AudioEngine.WAVE_NOISE) {
                val count = 512
                val step = (count / 400).coerceAtLeast(1)
                wavePath.reset()
                var first = true
                var i = 0
                val base = scopeBuffer.size - count
                while (i < count) {
                    val x = size.width * i / (count - 1)
                    val v = (scopeBuffer[base + i].toDouble() / gain)
                        .coerceIn(-1.0, 1.0).toFloat()
                    val y = mid - v * amp
                    if (first) {
                        wavePath.moveTo(x, y)
                        first = false
                    } else {
                        wavePath.lineTo(x, y)
                    }
                    i += step
                }
                drawPath(wavePath, color = cs.primary, style = stroke)
                return@Canvas
            }

            val periodSamples = AudioEngine.SAMPLE_RATE / freq.coerceAtLeast(10.0)
            val periodInt = kotlin.math.ceil(periodSamples).toInt().coerceAtLeast(2)
            val cycles = ((AudioEngine.SCOPE_SIZE / periodSamples) - 1.0)
                .toInt()
                .coerceIn(1, 3)
            val window = kotlin.math.ceil(cycles * periodSamples).toInt()
            val latest = (scopeBuffer.size - window - 2).coerceAtLeast(1)
            var start = latest
            // Lock to a rising zero crossing so the periodic pattern stays in
            // phase; the scrolling offset below is driven by elapsed time, not
            // by the audio buffer timing, so frame jitter cannot move the phase.
            val searchFrom = (latest - periodInt).coerceAtLeast(1)
            for (k in latest downTo searchFrom) {
                if (scopeBuffer[k - 1] <= 0f && scopeBuffer[k] > 0f) {
                    start = k
                    break
                }
            }

            val points = 480
            val totalSamples = cycles * periodSamples
            wavePath.reset()
            for (j in 0..points) {
                val idx = start + totalSamples * j / points
                val i0 = idx.toInt().coerceIn(0, scopeBuffer.size - 2)
                val frac = (idx - i0).toFloat()
                val raw = scopeBuffer[i0] + (scopeBuffer[i0 + 1] - scopeBuffer[i0]) * frac
                val v = (raw.toDouble() / gain).coerceIn(-1.0, 1.0).toFloat()
                val x = size.width * j / points
                val y = mid - v * amp
                if (j == 0) {
                    wavePath.moveTo(x, y)
                } else {
                    wavePath.lineTo(x, y)
                }
            }
            val periodPx = size.width / cycles
            val elapsedNs = android.os.SystemClock.elapsedRealtimeNanos() - startNs
            val shift = (
                (elapsedNs / 1_000_000_000.0) *
                    waveformScrollDpPerSec(freq).dp.toPx()
                ).toFloat() % periodPx
            translate(left = -shift) {
                drawPath(wavePath, color = cs.primary, style = stroke)
            }
            translate(left = periodPx - shift) {
                drawPath(wavePath, color = cs.primary, style = stroke)
            }
        }
    }
}
