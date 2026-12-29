package com.freqgen.app

import android.app.Application

class FreqGenApplication : Application() {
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
    }
}
