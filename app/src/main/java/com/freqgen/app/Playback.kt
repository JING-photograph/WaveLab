package com.freqgen.app

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.freqgen.audio.AudioEngine

internal val Context.engine: AudioEngine
    get() = (applicationContext as FreqGenApplication).audio

/** Only user actions can start playback. The service attaches to an existing session. */
object Playback {
    fun start(context: Context, expected: Long) {
        if (!(context.applicationContext as FreqGenApplication).sessions.canGenerate) return
        val engine = context.engine
        if (engine.session.value.id != expected) return
        engine.start(expected)
    }

    fun stop(context: Context, expected: Long = context.engine.session.value.id) {
        if (context.engine.session.value.id != expected) return
        context.engine.stop(expected)
        stopServiceOnly(context)
    }

    fun ensureService(context: Context) {
        val session = context.engine.session.value
        if (!session.active || session.pending) return
        try {
            context.startForegroundService(Intent(context, PlaybackService::class.java)
                .putExtra("session", session.id))
        } catch (e: RuntimeException) {
            context.engine.stop(session.id)
            Toast.makeText(context, "无法开启后台播放，已停止输出", Toast.LENGTH_LONG).show()
        }
    }

    fun stopServiceOnly(context: Context) {
        context.stopService(Intent(context, PlaybackService::class.java))
    }
}
