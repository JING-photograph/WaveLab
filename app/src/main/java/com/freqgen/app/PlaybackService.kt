package com.freqgen.app

import android.app.*
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.IBinder
import com.freqgen.audio.Stage
import kotlinx.coroutines.*

class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watch: Job? = null
    private var attached: Long? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel("playback", "输出状态", NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra("session", 0) ?: 0
        val state = engine.session.value
        if (intent?.action == "stop") {
            if (id == state.id) engine.stop(id)
            if (attached == null || id == attached) stopSelf()
            return START_NOT_STICKY
        }
        if (!AppSettings(this).backgroundPlay || id != state.id || !state.active) {
            if (attached == null || !state.active) stopSelf()
            return START_NOT_STICKY
        }
        watch?.cancel()
        watch = scope.launch {
            engine.session.collect { current ->
                if (!current.active) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else if (current.stage != Stage.STOPPING && current.id != attached) {
                    try {
                        startForeground(1, notification(current.id))
                        attached = current.id
                    } catch (e: RuntimeException) {
                        android.util.Log.e("FreqGen", "Foreground service unavailable", e)
                        engine.stop(current.id)
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(id: Long): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val stop = Intent(this, PlaybackService::class.java).setAction("stop")
            .putExtra("session", id)
        val action = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_pause),
            "停止", PendingIntent.getService(this, id.toInt(), stop, flags)
        ).build()
        return Notification.Builder(this, "playback")
            .setSmallIcon(R.drawable.ic_stat_wave)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("正在输出信号")
            .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
            .setOngoing(true)
            .addAction(action)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
