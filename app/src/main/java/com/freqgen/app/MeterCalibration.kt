package com.freqgen.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.freqgen.audio.MeterInput
import com.freqgen.dsp.CalibrationReading
import org.json.JSONObject

internal data class MeterProfile(
    val reference: Double, val offset: Double, val calibratedAt: Long, val calibrator: Boolean,
)

/** A routed device ID is ephemeral. Always reconfirm external inputs on reconnect. */
internal class MeterCalibration(context: Context) {
    private val prefs = context.getSharedPreferences("meter_calibration", Context.MODE_PRIVATE)
    private var input: MeterInput? = null
    private val key get() = checkNotNull(input).run { "v1:$type:$source:$rate:$channels:$name" }
    private var serial = 0L
    @Volatile private var request = 0L
    fun requestId() = request

    var stored by mutableStateOf<MeterProfile?>(null)
        private set
    var active by mutableStateOf<MeterProfile?>(null)
        private set

    fun attach(next: MeterInput?) {
        if (input == next) return
        cancel()
        input = next
        stored = if (next == null) null else prefs.getString(key, null)?.let { text ->
            runCatching {
                val json = JSONObject(text)
                MeterProfile(
                    json.getDouble("reference"), json.getDouble("offset"),
                    json.getLong("date"), json.getBoolean("calibrator"),
                )
            }.getOrNull()
        }
        active = if (next?.builtIn == true) stored else null
    }

    fun start(): Long {
        checkNotNull(input)
        request = ++serial
        return request
    }

    fun cancel() { request = 0 }
    fun restore() { active = stored }

    fun save(reading: CalibrationReading, reference: Double, calibrator: Boolean) {
        if (request == 0L || request != reading.id || input == null) return
        val profile = MeterProfile(reference, reading.offsetFor(reference), System.currentTimeMillis(), calibrator)
        val json = JSONObject().put("reference", reference).put("offset", profile.offset)
            .put("date", profile.calibratedAt).put("calibrator", calibrator)
        prefs.edit().putString(key, json.toString()).apply()
        stored = profile
        active = profile
        cancel()
    }

    fun remove() {
        if (input != null) prefs.edit().remove(key).apply()
        stored = null
        active = null
        cancel()
    }
}
