package com.freqgen.app

import com.freqgen.dsp.*
import org.json.JSONObject

import android.content.Context

/**
 * Typed access to persisted user settings. Keys live in [AppPrefs]; defaults and
 * the read/write shape live here so callers never touch SharedPreferences
 * directly or duplicate defaults.
 */
class AppSettings(context: Context) {
    private val prefs = AppPrefs.get(context.applicationContext)

    var themeMode: Int
        get() = prefs.getInt(AppPrefs.KEY_THEME, THEME_SYSTEM)
        set(value) = prefs.edit().putInt(AppPrefs.KEY_THEME, value).apply()

    var keepAwake: Boolean
        get() = prefs.getBoolean(AppPrefs.KEY_KEEP_AWAKE, false)
        set(value) = prefs.edit().putBoolean(AppPrefs.KEY_KEEP_AWAKE, value).apply()

    var backgroundPlay: Boolean
        get() = prefs.getBoolean(AppPrefs.KEY_BACKGROUND, false)
        set(value) = prefs.edit().putBoolean(AppPrefs.KEY_BACKGROUND, value).apply()

    var rememberParams: Boolean
        get() = prefs.getBoolean(AppPrefs.KEY_REMEMBER_PARAMS, false)
        set(value) = prefs.edit().putBoolean(AppPrefs.KEY_REMEMBER_PARAMS, value).apply()

    var waveformWindowMs: Int
        get() = prefs.getInt(AppPrefs.KEY_WAVEFORM_WINDOW, WAVEFORM_WINDOW_MS)
            .takeIf { it in WAVEFORM_WINDOW_RANGE } ?: WAVEFORM_WINDOW_MS
        set(value) = prefs.edit()
            .putInt(AppPrefs.KEY_WAVEFORM_WINDOW, value.coerceIn(WAVEFORM_WINDOW_RANGE))
            .apply()

    var spectrumLogarithmic: Boolean
        get() = prefs.getBoolean(AppPrefs.KEY_SPECTRUM_LOG, true)
        set(value) = prefs.edit().putBoolean(AppPrefs.KEY_SPECTRUM_LOG, value).apply()

    fun restoredPlan(): RenderPlan {
        if (!rememberParams) return RenderPlan()
        return try {
            val json = prefs.getString("signal_plan_v1", null)
            if (json == null) {
                val wave = if (prefs.getInt(AppPrefs.KEY_WAVE, 0) == 1) Wave.WHITE else Wave.SINE
                RenderPlan(Channel(wave, prefs.getFloat(AppPrefs.KEY_FREQ, 1000f).toDouble(),
                    prefs.getFloat(AppPrefs.KEY_LEVEL_DB, -24f).toDouble()))
            } else {
                RenderPlanJson.decode(JSONObject(json))
            }
        } catch (_: Exception) {
            RenderPlan()
        }
    }

    fun savePlan(plan: RenderPlan) {
        if (!rememberParams) return
        prefs.edit().putString("signal_plan_v1", RenderPlanJson.encode(plan).toString()).apply()
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2
    }
}
