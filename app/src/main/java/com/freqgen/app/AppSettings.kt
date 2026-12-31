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

    fun restoredPlan(): RenderPlan {
        if (!rememberParams) return RenderPlan()
        return try {
            val json = prefs.getString("signal_plan_v1", null)
            if (json == null) {
                val wave = if (prefs.getInt(AppPrefs.KEY_WAVE, 0) == 1) Wave.WHITE else Wave.SINE
                RenderPlan(Channel(wave, prefs.getFloat(AppPrefs.KEY_FREQ, 1000f).toDouble(),
                    prefs.getFloat(AppPrefs.KEY_LEVEL_DB, -24f).toDouble()))
            } else {
                val data = JSONObject(json)
                val plan = RenderPlan(decode(data.getJSONObject("left")), decode(data.getJSONObject("right")),
                    Route.valueOf(data.getString("route")), data.getDouble("offset"), data.getInt("rate"),
                    if (data.has("baseRight")) data.getBoolean("baseRight") else null)
                // Older builds persisted the removed mute toggle; never restore a dead channel.
                plan.copy(left = plan.left.copy(muted = false), right = plan.right.copy(muted = false))
            }
        } catch (_: Exception) {
            RenderPlan()
        }
    }

    fun savePlan(plan: RenderPlan) {
        if (!rememberParams) return
        val data = JSONObject().put("left", encode(plan.left)).put("right", encode(plan.right))
            .put("route", plan.route.name).put("offset", plan.offset).put("rate", plan.rate)
        plan.linkedFromRight?.let { data.put("baseRight", it) }
        prefs.edit().putString("signal_plan_v1", data.toString()).apply()
    }

    private fun encode(c: Channel): JSONObject = with(c.sweep) {
        JSONObject().put("wave", c.wave.name).put("hz", c.hz).put("db", c.db)
            .put("phase", c.phase).put("duty", c.duty).put("falling", c.falling)
            .put("muted", c.muted).put("inverted", c.inverted).put("seed", c.seed)
            .put("start", start).put("end", end).put("ms", ms).put("log", logarithmic)
            .put("direction", direction.name).put("repeats", repeats).put("gap", gapMs)
    }

    private fun decode(data: JSONObject) = with(data) {
        Channel(Wave.valueOf(getString("wave")), getDouble("hz"), getDouble("db"),
            getDouble("phase"), getDouble("duty"), getBoolean("falling"),
            getBoolean("muted"), getBoolean("inverted"), getLong("seed"),
            Sweep(getDouble("start"), getDouble("end"), getLong("ms"), getBoolean("log"),
                Direction.valueOf(getString("direction")), getInt("repeats"), getLong("gap")))
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2
    }
}
