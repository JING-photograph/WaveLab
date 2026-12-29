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
internal fun MainHeader(playing: Boolean, onOpenSettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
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
        Surface(
            onClick = onOpenSettings,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = cs.surfaceContainerHigh,
            contentColor = cs.onSurfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) { SettingsGearGlyph() }
        }
    }
}

@Composable
internal fun FrequencySection(
    engine: AudioEngine,
    freq: Double,
    wave: Int,
    onFreqChange: (Double) -> Unit,
    onOpenDialog: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    if (wave == AudioEngine.WAVE_NOISE) {
        Text(
            text = "白噪声",
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            fontSize = 44.sp,
            lineHeight = 48.sp,
            color = cs.onBackground,
        )
        Text(
            text = "白噪声覆盖全频段，频率控制已隐藏",
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    } else {
        Text(
            text = formatFreq(freq),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenDialog() },
            textAlign = TextAlign.Center,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 44.sp,
            lineHeight = 48.sp,
            color = cs.onBackground,
        )
        Text(
            text = "点按数字输入频率 · 10 Hz ~ 20 kHz",
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
        Slider(
            value = freqToProgress(freq),
            onValueChange = { p ->
                engine.setFrequency(progressToFreq(p))
                onFreqChange(engine.getFrequency())
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(100.0, 400.0, 1000.0, 10000.0).forEach { preset ->
                OutlinedButton(
                    onClick = {
                        engine.setFrequency(preset)
                        onFreqChange(engine.getFrequency())
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    contentPadding = PaddingValues(0.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = cs.onSurfaceVariant,
                    ),
                ) {
                    Text(
                        presetLabel(preset),
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LevelWaveCard(
    engine: AudioEngine,
    levelDb: Double,
    wave: Int,
    onLevelChange: (Double) -> Unit,
    onWaveChange: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Slider(
                    value = levelDb.toFloat(),
                    onValueChange = { v ->
                        engine.setLevelDb(v.toDouble())
                        onLevelChange(engine.getLevelDb())
                    },
                    valueRange = -60f..0f,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = formatDb(levelDb),
                    modifier = Modifier.width(88.dp),
                    textAlign = TextAlign.End,
                    fontFamily = FontFamily.Monospace,
                    color = cs.onSurface,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(4.dp))
            FlClashSegmented(
                options = listOf("正弦", "白噪声"),
                selectedIndex = if (wave == AudioEngine.WAVE_NOISE) 1 else 0,
                onSelect = { index ->
                    val w = if (index == 1) AudioEngine.WAVE_NOISE else AudioEngine.WAVE_SINE
                    engine.setWaveform(w)
                    onWaveChange(w)
                },
                modifier = Modifier.fillMaxWidth(),
                itemHeight = 52.dp,
                iconContent = { index, _ ->
                    if (index == 0) SineGlyph() else NoiseGlyph()
                },
            )
        }
    }
}

