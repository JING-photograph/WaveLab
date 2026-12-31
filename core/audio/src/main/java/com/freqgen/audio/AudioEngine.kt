package com.freqgen.audio

import android.content.*
import android.media.*
import android.os.Handler
import android.os.Looper
import com.freqgen.dsp.*
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** All lifecycle commands run on the main looper. A worker owns its track through release. */
class AudioEngine(private val app: Context) {
    companion object {
        const val MIN_FREQ = 1.0
        const val MAX_FREQ = 20000.0
    }

    private val main = Handler(Looper.getMainLooper())
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val status = MutableStateFlow(Session(id = System.nanoTime()))
    val session = status.asStateFlow()
    private val config = MutableStateFlow(RenderPlan())
    val plan = config.asStateFlow()
    private val format = MutableStateFlow("")
    val encoding = format.asStateFlow()
    private val updates = AtomicReference(Update(config.value, false, 0))
    private var worker: RenderWorker? = null
    private var focus: AudioFocusRequest? = null
    private val scope = Scope()

    fun setScopeEnabled(enabled: Boolean) { scope.visible = enabled }
    fun readScope(out: FloatArray) = scope.read(out)

    fun configure(next: RenderPlan, smooth: Boolean = false) {
        check(Looper.myLooper() == main.looper)
        if (next.rate != config.value.rate && worker != null) return
        config.value = next
        updates.set(Update(next, smooth, updates.get().revision + 1))
    }

    private inner class Monitor(private val sessionId: Long) : AudioDeviceCallback() {
        private val noisy = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY &&
                    status.value.id == sessionId) interruptOutput("输出设备已断开")
            }
        }

        fun register() {
            app.registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            monitor = this
            manager.registerAudioDeviceCallback(this, main)
        }

        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            if (status.value.id != sessionId) return
            val id = worker?.routeId ?: return
            if (removed.any { it.isSink && it.id == id }) interruptOutput("输出设备已断开")
        }

        fun unregister() {
            app.unregisterReceiver(noisy)
            manager.unregisterAudioDeviceCallback(this)
        }
    }

    fun start(expected: Long) {
        check(Looper.myLooper() == main.looper)
        val current = status.value
        if (expected != current.id) return
        val next = current.start()
        if (next == current) return
        status.value = next
        if (next.stage == Stage.STARTING) launch(next.id)
    }

    fun stop(expected: Long) {
        check(Looper.myLooper() == main.looper)
        if (expected != status.value.id) return
        status.value = status.value.stop(expected)
        worker?.stopping = true
    }

    private fun interruptOutput(reason: String) {
        status.value = status.value.stop(status.value.id, reason)
        worker?.abort = true
    }

    private var monitor: Monitor? = null
    private fun launch(id: Long) {
        format.value = ""
        try {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener({ change ->
                    if (change < 0 && status.value.id == id) interruptOutput("已失去音频焦点")
                }, main).build()
            focus = request
            check(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                "未获得音频焦点"
            }
            Monitor(id).register()
            val task = RenderWorker(attributes, updates, scope,
                routeChanged = { if (status.value.id == id) interruptOutput("音频路由已变化") },
                ready = { label ->
                    main.post {
                        val current = status.value
                        if (current.id == id && current.stage == Stage.STARTING) {
                            format.value = label
                            status.value = current.copy(stage = Stage.PLAYING)
                        }
                    }
                },
                completed = { error -> main.post { finish(id, error) } })
            worker = task
            task.start()
        } catch (e: RuntimeException) {
            finish(id, e.message ?: "无法启动播放")
        }
    }

    private fun finish(id: Long, problem: String?) {
        if (status.value.id != id) return
        worker = null
        monitor?.unregister()
        monitor = null
        focus?.let { manager.abandonAudioFocusRequest(it) }
        focus = null
        val next = status.value.released(id, problem)
        status.value = next
        if (next.stage == Stage.STARTING) launch(next.id)
    }
}
