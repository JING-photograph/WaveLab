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
internal fun MainScreen(
    layout: AppLayout,
    backgroundPlay: Boolean,
    rememberParams: Boolean,
    playing: Boolean,
    onOpenSettings: () -> Unit,
    ensureNotificationPermission: () -> Unit,
) {
    val engine = remember { AudioEngine.get() }
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }

    var freq by remember { mutableStateOf(engine.getFrequency()) }
    var levelDb by remember { mutableStateOf(engine.getLevelDb()) }
    var wave by remember { mutableStateOf(engine.getWaveform()) }
    var dialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(freq, levelDb, wave, rememberParams) {
        if (!rememberParams) return@LaunchedEffect
        delay(400)
        settings.saveLastParameters(freq, levelDb, wave)
    }

    val cs = MaterialTheme.colorScheme
    Scaffold(
        containerColor = cs.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Surface(color = cs.background) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = layout.controlMaxWidth)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Button(
                            onClick = {
                                if (engine.isPlaying()) {
                                    Playback.stop(context)
                                } else {
                                    if (backgroundPlay) ensureNotificationPermission()
                                    Playback.start(context, backgroundPlay)
                                    if (!backgroundPlay && !engine.isPlaying()) {
                                        Toast.makeText(context, "音频输出初始化失败", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (playing) cs.error else cs.primary,
                                contentColor = if (playing) cs.onError else cs.onPrimary,
                            ),
                        ) {
                            Text(
                                text = if (playing) "停止" else "开始输出",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "系统默认输出 · 48 kHz / 16 bit · 双声道",
                            color = cs.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (layout.twoPane) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
                ) {
                    MainHeader(playing = playing, onOpenSettings = onOpenSettings)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            WaveformPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .padding(vertical = 4.dp),
                                playing = playing,
                                freq = freq,
                                wave = wave,
                            )
                            FrequencySection(
                                engine = engine,
                                freq = freq,
                                wave = wave,
                                onFreqChange = { freq = it },
                                onOpenDialog = { dialogOpen = true },
                            )
                        }
                        Spacer(Modifier.width(layout.columnGap))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            LevelWaveCard(
                                engine = engine,
                                levelDb = levelDb,
                                wave = wave,
                                onLevelChange = { levelDb = it },
                                onWaveChange = { wave = it },
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = layout.singleColumnMaxWidth)
                        .fillMaxSize()
                        .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MainHeader(playing = playing, onOpenSettings = onOpenSettings)
                    Spacer(Modifier.height(2.dp))
                    WaveformPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 4.dp),
                        playing = playing,
                        freq = freq,
                        wave = wave,
                    )
                    FrequencySection(
                        engine = engine,
                        freq = freq,
                        wave = wave,
                        onFreqChange = { freq = it },
                        onOpenDialog = { dialogOpen = true },
                    )
                    Spacer(Modifier.height(10.dp))
                    LevelWaveCard(
                        engine = engine,
                        levelDb = levelDb,
                        wave = wave,
                        onLevelChange = { levelDb = it },
                        onWaveChange = { wave = it },
                    )
                }
            }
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
