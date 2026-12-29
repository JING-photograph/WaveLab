@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            FreqGenApp()
        }
    }
}

private val FreqColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF00272D),
    primaryContainer = Color(0xFF00454F),
    onPrimaryContainer = Color(0xFF8FF4FF),
    secondary = Color(0xFF5CD6F0),
    onSecondary = Color(0xFF003640),
    secondaryContainer = Color(0xFF10424D),
    onSecondaryContainer = Color(0xFFB7ECF9),
    tertiary = Color(0xFF9BD0FF),
    onTertiary = Color(0xFF003353),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF0E1116),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF161B22),
    onSurfaceVariant = Color(0xFFA9B4C0),
    outline = Color(0xFF3A4350),
    outlineVariant = Color(0xFF2A313C),
    surfaceContainerLowest = Color(0xFF0A0D11),
    surfaceContainerLow = Color(0xFF12161C),
    surfaceContainer = Color(0xFF161B22),
    surfaceContainerHigh = Color(0xFF1C232C),
    surfaceContainerHighest = Color(0xFF232B36),
    error = Color(0xFFFF5252),
    onError = Color(0xFF3A0000),
    errorContainer = Color(0xFF5C1717),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
private fun FreqGenApp() {
    val engine = remember { AudioEngine.get() }
    val context = LocalContext.current

    var freq by remember { mutableStateOf(engine.getFrequency()) }
    var levelDb by remember { mutableStateOf(engine.getLevelDb()) }
    var wave by remember { mutableStateOf(engine.getWaveform()) }
    var playing by remember { mutableStateOf(engine.isPlaying()) }
    var peak by remember { mutableStateOf(engine.getPeak()) }
    var dialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            playing = engine.isPlaying()
            peak = engine.getPeak()
            delay(100)
        }
    }

    MaterialExpressiveTheme(colorScheme = FreqColors) {
        val cs = MaterialTheme.colorScheme
        Scaffold(
            containerColor = cs.background,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (playing) cs.primary else cs.onSurfaceVariant)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (playing) "正在输出" else "已停止",
                        color = if (playing) cs.primary else cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "48 kHz · 16 bit",
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = formatFreq(freq),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { dialogOpen = true }
                        .padding(vertical = 6.dp),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 50.sp,
                    lineHeight = 56.sp,
                    color = cs.onBackground,
                )
                Text(
                    text = "点击数字可直接输入 · 10 Hz ~ 20 kHz",
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
                Spacer(Modifier.height(8.dp))

                Slider(
                    value = freqToProgress(freq),
                    onValueChange = { p ->
                        engine.setFrequency(progressToFreq(p))
                        freq = engine.getFrequency()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(-100.0, -10.0, -1.0, 1.0, 10.0, 100.0).forEach { d ->
                        OutlinedButton(
                            onClick = {
                                engine.setFrequency(freq + d)
                                freq = engine.getFrequency()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stepLabel(d), fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }

                SectionLabel("预设")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(100.0, 400.0, 1000.0, 10000.0).forEach { preset ->
                        FilledTonalButton(
                            onClick = {
                                engine.setFrequency(preset)
                                freq = engine.getFrequency()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(presetLabel(preset), fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }

                SectionLabel("电平")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Slider(
                        value = levelDb.toFloat(),
                        onValueChange = { v ->
                            engine.setLevelDb(v.toDouble())
                            levelDb = engine.getLevelDb()
                        },
                        valueRange = -60f..0f,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDb(levelDb),
                        modifier = Modifier.width(96.dp),
                        textAlign = TextAlign.End,
                        fontFamily = FontFamily.Monospace,
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                SectionLabel("波形")
                val waves = listOf("正弦" to AudioEngine.WAVE_SINE, "白噪声" to AudioEngine.WAVE_NOISE)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    waves.forEachIndexed { i, (label, w) ->
                        SegmentedButton(
                            selected = wave == w,
                            onClick = {
                                wave = w
                                engine.setWaveform(w)
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = waves.size),
                        ) {
                            Text(label)
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                Button(
                    onClick = {
                        if (engine.isPlaying()) {
                            engine.stop()
                        } else {
                            engine.start()
                            if (!engine.isPlaying()) {
                                Toast.makeText(context, "音频输出初始化失败", Toast.LENGTH_SHORT).show()
                            }
                        }
                        playing = engine.isPlaying()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (playing) cs.error else cs.primary,
                        contentColor = if (playing) cs.onError else cs.onPrimary,
                    ),
                ) {
                    Text(
                        text = if (playing) "停止" else "开始输出",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = formatPeak(playing, peak),
                    color = cs.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "输出：系统默认设备 · 双声道",
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        if (dialogOpen) {
            FreqInputDialog(
                current = freq,
                onDismiss = { dialogOpen = false },
                onConfirm = { text ->
                    text.toDoubleOrNull()?.let {
                        engine.setFrequency(it)
                        freq = engine.getFrequency()
                    }
                    dialogOpen = false
                },
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun FreqInputDialog(
    current: Double,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var input by remember { mutableStateOf(String.format(Locale.US, "%.1f", current)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置频率（10 ~ 20000 Hz）") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(input) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private fun freqToProgress(hz: Double): Float {
    val p = ln(hz / AudioEngine.MIN_FREQ) / ln(AudioEngine.MAX_FREQ / AudioEngine.MIN_FREQ)
    return p.coerceIn(0.0, 1.0).toFloat()
}

private fun progressToFreq(p: Float): Double {
    val f = AudioEngine.MIN_FREQ *
        (AudioEngine.MAX_FREQ / AudioEngine.MIN_FREQ).pow(p.toDouble().coerceIn(0.0, 1.0))
    return round(f * 10.0) / 10.0
}

private fun formatFreq(hz: Double): String = String.format(Locale.US, "%.1f Hz", hz)

private fun formatDb(db: Double): String = String.format(Locale.US, "%.1f dBFS", db)

private fun formatPeak(playing: Boolean, peak: Float): String =
    if (playing && peak > 0.00001f) {
        String.format(Locale.US, "输出峰值 %.1f dBFS", 20.0 * log10(peak.toDouble()))
    } else {
        "输出峰值 -∞ dBFS"
    }

private fun stepLabel(delta: Double): String =
    if (delta > 0) "+${delta.toInt()}" else delta.toInt().toString()

private fun presetLabel(preset: Double): String = when (preset) {
    100.0 -> "100 Hz"
    400.0 -> "400 Hz"
    1000.0 -> "1 kHz"
    else -> "10 kHz"
}
