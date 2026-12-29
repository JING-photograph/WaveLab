package com.freqgen.app

import android.content.Context
import android.content.Intent

/** Helpers that route playback through the foreground service or the Activity process. */
object Playback {
    fun start(context: Context, background: Boolean) {
        if (background) {
            val intent = Intent(context, PlaybackService::class.java)
                .setAction(PlaybackService.ACTION_START)
            context.startForegroundService(intent)
        } else {
            AudioEngine.get().start()
        }
    }

    fun stop(context: Context) {
        AudioEngine.get().stop()
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    /** If audio is already playing, make sure the foreground service owns it. */
    fun ensureService(context: Context) {
        if (AudioEngine.get().isPlaying) {
            context.startForegroundService(
                Intent(context, PlaybackService::class.java)
                    .setAction(PlaybackService.ACTION_START)
            )
        }
    }

    /** Remove the notification without touching playback. */
    fun stopServiceOnly(context: Context) {
        context.stopService(Intent(context, PlaybackService::class.java))
    }
}
