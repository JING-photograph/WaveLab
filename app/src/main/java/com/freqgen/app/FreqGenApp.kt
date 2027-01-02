@file:OptIn(ExperimentalMaterial3Api::class)

package com.freqgen.app

import androidx.compose.runtime.collectAsState
import com.freqgen.ui.rememberAppLayout
import com.freqgen.ui.FreqGenTheme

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
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.freqgen.ui.WaveDestination
import com.freqgen.ui.WaveRootLayout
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

private enum class AppScreen { Main, Settings, Licenses, Analyzer, Recordings, RecordingPlayback }

@Composable
internal fun FreqGenApp() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val view = LocalView.current
    val settings = remember { AppSettings(context) }

    var themeMode by remember { mutableStateOf(settings.themeMode) }
    var keepAwake by remember { mutableStateOf(settings.keepAwake) }
    var backgroundPlay by remember { mutableStateOf(settings.backgroundPlay) }
    var rememberParams by remember { mutableStateOf(settings.rememberParams) }
    var waveformWindowMs by remember { mutableStateOf(settings.waveformWindowMs) }
    var spectrumLogarithmic by remember { mutableStateOf(settings.spectrumLogarithmic) }
    var screen by rememberSaveable { mutableStateOf(AppScreen.Main) }
    var recordingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var recordingTitle by rememberSaveable { mutableStateOf<String?>(null) }
    val layout = rememberAppLayout()

    val session by context.engine.session.collectAsState()
    val enginePlaying = session.active

    BackHandler(enabled = screen != AppScreen.Main) {
        screen = when (screen) {
            AppScreen.Licenses -> AppScreen.Settings
            AppScreen.Recordings -> AppScreen.Analyzer
            AppScreen.RecordingPlayback -> AppScreen.Recordings
            else -> AppScreen.Main
        }
    }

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

    LaunchedEffect(dark, screen) {
        if (Build.VERSION.SDK_INT >= 29) {
            activity?.window?.isNavigationBarContrastEnforced = screen == AppScreen.Licenses
        }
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

    val pageState = rememberSaveableStateHolder()
    val outputAction: @Composable RowScope.() -> Unit = {
        val displayedSession = session
        RemoteOutputAction(displayedSession) { Playback.stop(context, displayedSession.id) }
    }
    FreqGenTheme(dark) {
        WaveRootLayout(
            updateAvailable = UpdateManager.badge,
            selected = when (screen) {
                AppScreen.Main -> WaveDestination.Generator
                AppScreen.Analyzer -> WaveDestination.Analyzer
                AppScreen.Settings -> WaveDestination.Settings
                AppScreen.Licenses, AppScreen.Recordings, AppScreen.RecordingPlayback -> null
            },
            onSelect = { destination ->
                screen = when (destination) {
                    WaveDestination.Generator -> AppScreen.Main
                    WaveDestination.Analyzer -> AppScreen.Analyzer
                    WaveDestination.Settings -> AppScreen.Settings
                }
            },
        ) {
            pageState.SaveableStateProvider(screen.name) {
                when (screen) {
                    AppScreen.Main -> MainScreen(
                        layout = layout,
                        backgroundPlay = backgroundPlay,

                        ensureNotificationPermission = { ensureNotificationPermission() },
                    )
                    AppScreen.Settings -> SettingsScreen(
                        layout = layout,
                        keepAwake = keepAwake,
                        onKeepAwakeChange = { enabled ->
                            keepAwake = enabled
                            settings.keepAwake = enabled
                        },
                        rememberParams = rememberParams,
                        onRememberParamsChange = { enabled ->
                            rememberParams = enabled
                            settings.rememberParams = enabled
                            if (enabled) settings.savePlan(context.engine.plan.value)
                        },
                        backgroundPlay = backgroundPlay,
                        onBackgroundPlayChange = { enabled ->
                            backgroundPlay = enabled
                            settings.backgroundPlay = enabled
                            if (enabled) {
                                Playback.ensureService(context)
                                ensureNotificationPermission()
                            } else {
                                Playback.stopServiceOnly(context)
                            }
                        },
                        waveformWindowMs = waveformWindowMs,
                        onWaveformWindowChange = { milliseconds ->
                            waveformWindowMs = milliseconds
                            settings.waveformWindowMs = milliseconds
                        },
                        spectrumLogarithmic = spectrumLogarithmic,
                        onSpectrumLogChange = { logarithmic ->
                            spectrumLogarithmic = logarithmic
                            settings.spectrumLogarithmic = logarithmic
                        },
                        theme = themeMode,
                        onThemeChange = { mode ->
                            themeMode = mode
                            settings.themeMode = mode
                        },
                        onOpenLicenses = { screen = AppScreen.Licenses },
                        actions = outputAction,
                    )
                    AppScreen.Licenses -> LicensesScreen(
                        layout = layout,
                        onBack = { screen = AppScreen.Settings },
                        actions = outputAction,
                    )
                    AppScreen.Analyzer -> AnalyzerScreen(
                        layout = layout,
                        onOpenRecordings = { screen = AppScreen.Recordings },
                        waveformWindowMs = waveformWindowMs,
                        spectrumLogarithmic = spectrumLogarithmic,
                        actions = outputAction,
                    )
                    AppScreen.Recordings -> RecordingsScreen(
                        layout = layout,
                        onBack = { screen = AppScreen.Analyzer },
                        onPreview = { file, title ->
                            recordingPath = file.path
                            recordingTitle = title
                            screen = AppScreen.RecordingPlayback
                        },
                    )
                    AppScreen.RecordingPlayback -> recordingPath?.let { path ->
                        RecordingPlaybackScreen(
                            layout = layout,
                            file = java.io.File(path),
                            title = recordingTitle ?: java.io.File(path).nameWithoutExtension,
                            onBack = { screen = AppScreen.Recordings },
                            waveformWindowMs = waveformWindowMs,
                            spectrumLogarithmic = spectrumLogarithmic,
                        )
                    }
                }
            }
        }
        UpdateHost(
            idle = (screen == AppScreen.Main || screen == AppScreen.Settings) &&
                (session.stage == com.freqgen.audio.Stage.IDLE || session.stage == com.freqgen.audio.Stage.FAILED),
            settingsVisible = screen == AppScreen.Settings,
            openSettings = { screen = AppScreen.Settings },
        )
    }
}
