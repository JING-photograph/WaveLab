package com.freqgen.app

import com.freqgen.audio.AudioEngine
import com.freqgen.audio.AudioSessionCoordinator
import com.freqgen.audio.Stage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

import android.app.Application
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

class FreqGenApplication : Application() {
    val audio by lazy { AudioEngine(this) }
    internal val sessions = AudioSessionCoordinator()
    internal val recordings by lazy { RecordingRepository(this) }
    internal val presets by lazy { SignalPresetRepository(filesDir) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val iconConfigObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            IconModeManager.sync(applicationContext)
        }
    }

    override fun onCreate() {
        super.onCreate()
        UpdateManager.initialize(this)
        val settings = AppSettings(this)
        audio.configure(settings.restoredPlan())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            audio.session.collect { state ->
                if (state.stage == Stage.STARTING && settings.backgroundPlay) Playback.ensureService(this@FreqGenApplication)
            }
        }
        scope.launch {
            audio.plan.collectLatest { plan ->
                delay(250)
                settings.savePlan(plan)
            }
        }
        try {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor("key_ux_icon_config"),
                false,
                iconConfigObserver,
            )
        } catch (e: Exception) {
            // Non-ColorOS systems simply won't emit this setting.
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        IconModeManager.sync(this)
    }
}
