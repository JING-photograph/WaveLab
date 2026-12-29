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
import androidx.compose.foundation.layout.BoxWithConstraints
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        IconModeManager.sync(this)
        setContent {
            FreqGenApp()
        }
    }

    override fun onResume() {
        super.onResume()
        IconModeManager.sync(this)
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        val prefs = getSharedPreferences(AppPrefs.NAME, MODE_PRIVATE)
        if (!prefs.getBoolean(AppPrefs.KEY_BACKGROUND, false)) {
            AudioEngine.get().stop()
            stopService(Intent(this, PlaybackService::class.java))
        }
    }
}

private val DarkColors = darkColorScheme(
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

private val LightColors = lightColorScheme(
    primary = Color(0xFF00687A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB3EBF7),
    onPrimaryContainer = Color(0xFF001F26),
    secondary = Color(0xFF4A727C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE7F0),
    onSecondaryContainer = Color(0xFF051F26),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF14181D),
    surface = Color(0xFFF6F8FA),
    onSurface = Color(0xFF14181D),
    surfaceVariant = Color(0xFFE3E8EE),
    onSurfaceVariant = Color(0xFF48525C),
    outline = Color(0xFF7A8691),
    outlineVariant = Color(0xFFC5CDD6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4F7),
    surfaceContainer = Color(0xFFEAEFF3),
    surfaceContainerHigh = Color(0xFFE4EAEF),
    surfaceContainerHighest = Color(0xFFDDE4EA),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
private fun FreqGenApp() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val view = LocalView.current
    val prefs = remember { AppPrefs.get(context) }

    var themeMode by remember { mutableStateOf(prefs.getInt(AppPrefs.KEY_THEME, 0)) }
    var keepAwake by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_KEEP_AWAKE, false)) }
    var backgroundPlay by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_BACKGROUND, false)) }
    var rememberParams by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_REMEMBER_PARAMS, false)) }
    var screen by rememberSaveable { mutableStateOf("main") }

    val engine = remember { AudioEngine.get() }
    var enginePlaying by remember { mutableStateOf(engine.isPlaying()) }
    DisposableEffect(engine) {
        val listener = AudioEngine.PlaybackListener { playing ->
            view.post { enginePlaying = playing }
        }
        engine.addListener(listener)
        onDispose { engine.removeListener(listener) }
    }

    BackHandler(enabled = screen == "settings") { screen = "main" }

    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    LaunchedEffect(dark) {
        val transparent = android.graphics.Color.TRANSPARENT
        activity?.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(transparent)
            else SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = if (dark) SystemBarStyle.dark(transparent)
            else SystemBarStyle.light(transparent, transparent),
        )
    }

    DisposableEffect(keepAwake, enginePlaying) {
        view.keepScreenOn = keepAwake && enginePlaying
        onDispose { view.keepScreenOn = false }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    MaterialExpressiveTheme(colorScheme = if (dark) DarkColors else LightColors) {
        if (screen == "settings") {
            SettingsScreen(
                keepAwake = keepAwake,
                onKeepAwakeChange = { enabled ->
                    keepAwake = enabled
                    prefs.edit().putBoolean(AppPrefs.KEY_KEEP_AWAKE, enabled).apply()
                },
                rememberParams = rememberParams,
                onRememberParamsChange = { enabled ->
                    rememberParams = enabled
                    prefs.edit().putBoolean(AppPrefs.KEY_REMEMBER_PARAMS, enabled).apply()
                },
                backgroundPlay = backgroundPlay,
                onBackgroundPlayChange = { enabled ->
                    backgroundPlay = enabled
                    prefs.edit().putBoolean(AppPrefs.KEY_BACKGROUND, enabled).apply()
                    if (enabled) {
                        Playback.ensureService(context)
                        ensureNotificationPermission()
                    } else {
                        Playback.stopServiceOnly(context)
                    }
                },
                theme = themeMode,
                onThemeChange = { mode ->
                    themeMode = mode
                    prefs.edit().putInt(AppPrefs.KEY_THEME, mode).apply()
                },
                onBack = { screen = "main" },
            )
        } else {
            MainScreen(
                backgroundPlay = backgroundPlay,
                rememberParams = rememberParams,
                playing = enginePlaying,
                onOpenSettings = { screen = "settings" },
                ensureNotificationPermission = { ensureNotificationPermission() },
            )
        }
    }
}

@Composable
private fun MainScreen(
    backgroundPlay: Boolean,
    rememberParams: Boolean,
    playing: Boolean,
    onOpenSettings: () -> Unit,
    ensureNotificationPermission: () -> Unit,
) {
    val engine = remember { AudioEngine.get() }
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }

    var freq by remember { mutableStateOf(engine.getFrequency()) }
    var levelDb by remember { mutableStateOf(engine.getLevelDb()) }
    var wave by remember { mutableStateOf(engine.getWaveform()) }
    var dialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(freq, levelDb, wave, rememberParams) {
        if (!rememberParams) return@LaunchedEffect
        delay(400)
        prefs.edit()
            .putFloat(AppPrefs.KEY_FREQ, freq.toFloat())
            .putFloat(AppPrefs.KEY_LEVEL_DB, levelDb.toFloat())
            .putInt(AppPrefs.KEY_WAVE, wave)
            .apply()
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
                            .widthIn(max = 480.dp)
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val wide = maxWidth >= 600.dp && maxWidth > maxHeight
            if (wide) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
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
                        Spacer(Modifier.width(24.dp))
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
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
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

@Composable
private fun WaveformPanel(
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

    DisposableEffect(Unit) {
        val owner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    engine.setScopeEnabled(true)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    resumed = false
                    engine.setScopeEnabled(false)
                }
                else -> {}
            }
        }
        owner?.lifecycle?.addObserver(observer)
        engine.setScopeEnabled(true)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            engine.setScopeEnabled(false)
        }
    }

    LaunchedEffect(playing, resumed) {
        if (!playing || !resumed) return@LaunchedEffect
        while (true) {
            delay(33)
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

            val count = if (wave == AudioEngine.WAVE_NOISE) {
                512
            } else {
                (AudioEngine.SAMPLE_RATE / freq.coerceAtLeast(10.0) * 3.0)
                    .toInt()
                    .coerceIn(128, AudioEngine.SCOPE_SIZE)
            }
            engine.readScope(scopeBuffer)
            val gain = engine.getGain().coerceAtLeast(0.001)
            val amp = size.height * 0.42f
            val step = (count / 400).coerceAtLeast(1)
            wavePath.reset()
            var first = true
            var i = 0
            val base = scopeBuffer.size - count
            while (i < count) {
                val x = size.width * i / (count - 1).coerceAtLeast(1)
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
            drawPath(wavePath, color = cs.primary, style = Stroke(width = 2.2.dp.toPx()))
        }
    }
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
        title = { Text("设置频率") },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = { Text("范围 10 ~ 20000 Hz") },
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(-100.0, -10.0, 10.0, 100.0).forEach { d ->
                        FilledTonalButton(
                            onClick = {
                                val base = input.toDoubleOrNull() ?: current
                                val f = (base + d).coerceIn(
                                    AudioEngine.MIN_FREQ,
                                    AudioEngine.MAX_FREQ,
                                )
                                input = String.format(Locale.US, "%.1f", f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(stepLabel(d), fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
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

private fun stepLabel(delta: Double): String =
    if (delta > 0) "+${delta.toInt()}" else "\u2212${-delta.toInt()}"

private fun presetLabel(preset: Double): String = when (preset) {
    100.0 -> "100 Hz"
    400.0 -> "400 Hz"
    1000.0 -> "1 kHz"
    else -> "10 kHz"
}

@Composable
private fun MainHeader(playing: Boolean, onOpenSettings: () -> Unit) {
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
private fun FrequencySection(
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
private fun LevelWaveCard(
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

