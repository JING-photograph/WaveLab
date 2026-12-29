package com.freqgen.app

import android.app.Application
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

class FreqGenApplication : Application() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val iconConfigObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            IconModeManager.sync(applicationContext)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val prefs = AppPrefs.get(this)
        if (prefs.getBoolean(AppPrefs.KEY_REMEMBER_PARAMS, false)) {
            val engine = AudioEngine.get()
            engine.setFrequency(
                prefs.getFloat(AppPrefs.KEY_FREQ, engine.frequency.toFloat()).toDouble()
            )
            engine.setLevelDb(
                prefs.getFloat(AppPrefs.KEY_LEVEL_DB, engine.levelDb.toFloat()).toDouble()
            )
            engine.setWaveform(
                prefs.getInt(AppPrefs.KEY_WAVE, engine.waveform)
            )
        }
        IconModeManager.sync(this)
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
