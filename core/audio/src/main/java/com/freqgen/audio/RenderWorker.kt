package com.freqgen.audio

import android.media.*
import android.os.*
import com.freqgen.dsp.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.*

internal data class Update(val plan: RenderPlan, val smooth: Boolean, val revision: Long)

/** Bounded display history. The writer never waits for the UI. */
internal class Scope {
    private val buffer = FloatArray(2048)
    @Volatile private var cursor = 0L
    @Volatile var visible = false

    fun push(data: FloatArray, start: Int, count: Int) {
        if (!visible) return
        val base = cursor
        for (i in 0 until count) buffer[(base.toInt() + i) and 2047] = data[start + i]
        cursor = base + count
    }

    fun read(out: FloatArray): Boolean {
        val end = cursor
        if (out.size > 1024 || end < out.size) return false
        for (i in out.indices) out[i] = buffer[(end.toInt() - out.size + i) and 2047]
        return cursor - end <= 512
    }
}

internal class RenderWorker(
    private val attributes: AudioAttributes,
    private val updates: AtomicReference<Update>,
    private val scope: Scope,
    private val routeChanged: () -> Unit,
    private val ready: (String) -> Unit,
    private val completed: (String?) -> Unit
) : Thread("freqgen-audio") {
    @Volatile var stopping = false
    @Volatile var abort = false
    @Volatile var routeId = 0
        private set
    private val block = FloatArray(512)
    private val shorts = ShortArray(block.size)

    private fun openTrack(rate: Int, format: Int): AudioTrack {
        val mask = AudioFormat.CHANNEL_OUT_STEREO
        val minimum = AudioTrack.getMinBufferSize(rate, mask, format)
        check(minimum > 0) { "设备不支持此采样率" }
        val bytes = if (format == AudioFormat.ENCODING_PCM_FLOAT) 8 else 4
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setChannelMask(mask)
                .setEncoding(format).build())
            .setBufferSizeInBytes(max(minimum, bytes * 1024))
            .setTransferMode(AudioTrack.MODE_STREAM).build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            error("无法初始化音轨")
        }
        return track
    }

    override fun run() {
        var track: AudioTrack? = null
        var failure: String? = null
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            if (abort || stopping) return
            val first = updates.get()
            val rate = first.plan.rate
            track = try {
                openTrack(rate, AudioFormat.ENCODING_PCM_FLOAT)
            } catch (_: RuntimeException) {
                openTrack(rate, AudioFormat.ENCODING_PCM_16BIT)
            }
            if (abort || stopping) return
            val listener = AudioRouting.OnRoutingChangedListener { routing ->
                if (!abort) routing.routedDevice?.let { device ->
                    if (routeId != 0 && device.id != routeId) routeChanged()
                    routeId = device.id
                }
            }
            track.addOnRoutingChangedListener(listener, Handler(Looper.getMainLooper()))
            try {
                stream(track, first)
            } finally {
                track.removeOnRoutingChangedListener(listener)
            }
        } catch (e: Exception) {
            android.util.Log.e("FreqGen", "Audio stream failed", e)
            failure = e.message ?: "音频设备异常"
        } finally {
            try {
                track?.pause()
                track?.flush()
            } catch (e: RuntimeException) {
                android.util.Log.w("FreqGen", "Audio cleanup", e)
            } finally {
                track?.release()
                completed(failure)
            }
        }
    }

    private fun stream(track: AudioTrack, first: Update) {
        val renderer = SignalRenderer(first.plan)
        val floating = track.audioFormat == AudioFormat.ENCODING_PCM_FLOAT
        var revision = first.revision
        var written = 0L
        var fade = 0
        var lastProgress = SystemClock.elapsedRealtime()
        if (Build.VERSION.SDK_INT >= 31) track.setStartThresholdInFrames(1)
        track.play()
        while (!abort) {
            val update = updates.get()
            if (revision != update.revision && !stopping) {
                renderer.update(update.plan, update.smooth)
                revision = update.revision
            }
            val frames = renderer.render(block)
            if (frames == 0) break
            if (stopping && fade == 0) fade = frames
            val count = frames * 2
            for (i in 0 until count) {
                if (fade > 0) block[i] *= (fade - 1 - i / 2).toFloat() / fade
                if (!floating) {
                    shorts[i] = (block[i] * 32767).roundToInt().toShort()
                    block[i] = shorts[i] / 32767f
                }
            }
            var off = 0
            while (off < count && !abort) {
                val n = if (floating) track.write(block, off, count - off, AudioTrack.WRITE_NON_BLOCKING)
                else track.write(shorts, off, count - off, AudioTrack.WRITE_NON_BLOCKING)
                check(n >= 0) { "音轨写入失败 ($n)" }
                if (n == 0) {
                    check(SystemClock.elapsedRealtime() - lastProgress < 1000) { "音轨写入超时" }
                    SystemClock.sleep(2)
                    continue
                }
                lastProgress = SystemClock.elapsedRealtime()
                scope.push(block, off, n)
                if (written == 0L) ready(if (floating) "Float" else "16 bit")
                written += n / 2
                off += n
            }
            if (routeId == 0) routeId = track.routedDevice?.id ?: 0
            if (fade > 0) break
        }
        if (abort) return
        // Pre-31 devices may require a full start buffer even for a very short sweep.
        if (Build.VERSION.SDK_INT < 31 && written < track.bufferSizeInFrames) {
            block.fill(0f)
            shorts.fill(0)
            var padding = (track.bufferSizeInFrames - written).toInt() * 2
            while (!abort && padding > 0 && track.playbackHeadPosition == 0) {
                val size = min(block.size, padding)
                val n = if (floating) track.write(block, 0, size, AudioTrack.WRITE_NON_BLOCKING)
                else track.write(shorts, 0, size, AudioTrack.WRITE_NON_BLOCKING)
                check(n >= 0) { "音轨补零失败" }
                if (n == 0) break
                padding -= n
            }
        }
        val deadline = SystemClock.elapsedRealtime() + 1000
        while (!abort && (track.playbackHeadPosition.toLong() and 0xffffffffL) < written &&
            SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(2)
        check(abort || (track.playbackHeadPosition.toLong() and 0xffffffffL) >= written) {
            "音轨尾帧播放超时"
        }
    }
}
