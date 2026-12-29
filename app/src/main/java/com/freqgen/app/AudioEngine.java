package com.freqgen.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/**
 * Streams a generated signal (sine or white noise) to the system default output.
 * Single instance owned by the process; the foreground service keeps it alive.
 */
public final class AudioEngine {
    public static final int SAMPLE_RATE = 48000;
    public static final double MIN_FREQ = 10.0;
    public static final double MAX_FREQ = 20000.0;
    public static final int WAVE_SINE = 0;
    public static final int WAVE_NOISE = 1;
    public static final int SCOPE_SIZE = 16384;

    private static final AudioEngine INSTANCE = new AudioEngine();

    public static AudioEngine get() {
        return INSTANCE;
    }

    private final Object lock = new Object();
    private volatile boolean playing = false;
    private volatile double freqTarget = 1000.0;
    private volatile double gainTarget = Math.pow(10.0, -24.0 / 20.0);
    private volatile int waveform = WAVE_SINE;
    private volatile boolean scopeEnabled = false;

    private final java.util.concurrent.CopyOnWriteArrayList<PlaybackListener> listeners =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    public interface PlaybackListener {
        void onPlaybackStateChanged(boolean playing);
    }

    private final float[] scopeBuffer = new float[SCOPE_SIZE];
    private final Object scopeLock = new Object();
    private int scopePos = 0;

    private AudioTrack track;
    private Thread worker;

    private AudioEngine() {
    }

    public boolean isPlaying() {
        return playing;
    }

    public double getFrequency() {
        return freqTarget;
    }

    /** Linear gain 0..1. */
    public double getGain() {
        return gainTarget;
    }

    public double getLevelDb() {
        return 20.0 * Math.log10(Math.max(gainTarget, 1e-9));
    }

    public int getWaveform() {
        return waveform;
    }

    public void addListener(PlaybackListener listener) {
        if (listener != null) listeners.addIfAbsent(listener);
    }

    public void removeListener(PlaybackListener listener) {
        if (listener != null) listeners.remove(listener);
    }

    private void notifyListeners(boolean playing) {
        for (PlaybackListener listener : listeners) {
            try {
                listener.onPlaybackStateChanged(playing);
            } catch (Exception ignored) {
            }
        }
    }

    /** When disabled the audio thread skips all scope-buffer work. */
    public void setScopeEnabled(boolean enabled) {
        scopeEnabled = enabled;
        if (!enabled) clearScope();
    }

    /** Copies the most recent output samples (linear, post-gain) into out. */
    public void readScope(float[] out) {
        synchronized (scopeLock) {
            int n = Math.min(out.length, SCOPE_SIZE);
            int start = (scopePos - n) % SCOPE_SIZE;
            if (start < 0) start += SCOPE_SIZE;
            for (int i = 0; i < n; i++) {
                out[i] = scopeBuffer[(start + i) % SCOPE_SIZE];
            }
            for (int i = n; i < out.length; i++) out[i] = 0f;
        }
    }

    private void pushScope(float[] mono) {
        synchronized (scopeLock) {
            for (int i = 0; i < mono.length; i++) {
                scopeBuffer[scopePos] = mono[i];
                scopePos++;
                if (scopePos >= SCOPE_SIZE) scopePos = 0;
            }
        }
    }

    private void clearScope() {
        synchronized (scopeLock) {
            for (int i = 0; i < SCOPE_SIZE; i++) scopeBuffer[i] = 0f;
            scopePos = 0;
        }
    }

    public void setFrequency(double hz) {
        if (Double.isNaN(hz)) return;
        if (hz < MIN_FREQ) hz = MIN_FREQ;
        if (hz > MAX_FREQ) hz = MAX_FREQ;
        freqTarget = hz;
    }

    public void setLevelDb(double db) {
        if (db > 0.0) db = 0.0;
        if (db < -60.0) db = -60.0;
        gainTarget = Math.pow(10.0, db / 20.0);
    }

    public void setWaveform(int w) {
        if (w == WAVE_SINE || w == WAVE_NOISE) waveform = w;
    }

    /** Returns false when the audio track could not be initialised. */
    public boolean start() {
        boolean notify = false;
        synchronized (lock) {
            if (playing) return true;
            scopeEnabled = true;
            if (worker != null) {
                // A previous worker is still fading out; revive it.
                playing = true;
                notify = true;
            } else {
                AudioTrack t = createTrack();
                if (t == null) return false;
                track = t;
                playing = true;
                worker = new Thread(() -> runLoop(t), "freqgen-audio");
                worker.start();
                notify = true;
            }
        }
        if (notify) notifyListeners(true);
        return true;
    }

    public void stop() {
        Thread w;
        boolean notify = false;
        synchronized (lock) {
            if (!playing && worker == null) return;
            if (playing) {
                playing = false;
                notify = true;
            }
            w = worker;
        }
        if (notify) notifyListeners(false);
        if (w != null && w != Thread.currentThread()) {
            try {
                w.join(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static AudioTrack createTrack() {
        int min = AudioTrack.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) min = 4096;
        int bufBytes = Math.max(min, 1024 * 2 * 2 * 2);
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build())
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
        if (t.getState() != AudioTrack.STATE_INITIALIZED) {
            t.release();
            return null;
        }
        return t;
    }

    private void runLoop(AudioTrack t) {
        final int frames = 1024;
        final short[] buf = new short[frames * 2];
        final float[] mono = new float[frames];
        final double twoPi = 2.0 * Math.PI;
        final double kFreq = 1.0 - Math.exp(-1.0 / (SAMPLE_RATE * 0.02));
        final double kGain = 1.0 - Math.exp(-1.0 / (SAMPLE_RATE * 0.004));
        double phase = 0.0;
        double curFreq = freqTarget;
        double curGain = 0.0;
        long seed = System.nanoTime() | 1L;
        try {
            t.play();
            while (true) {
                boolean want = playing;
                double targetGain = want ? gainTarget : 0.0;
                double ft = freqTarget;
                int wv = waveform;
                boolean captureScope = scopeEnabled;

                for (int i = 0; i < frames; i++) {
                    curFreq += (ft - curFreq) * kFreq;
                    if (curFreq < MIN_FREQ) curFreq = MIN_FREQ;
                    phase += twoPi * curFreq / SAMPLE_RATE;
                    if (phase >= twoPi) phase -= twoPi;

                    double s;
                    if (wv == WAVE_SINE) {
                        s = Math.sin(phase);
                    } else {
                        seed = seed * 6364136223846793005L + 1442695040888963407L;
                        s = ((seed >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
                    }
                    curGain += (targetGain - curGain) * kGain;
                    double v = s * curGain;
                    if (v > 1.0) v = 1.0;
                    else if (v < -1.0) v = -1.0;
                    if (captureScope) mono[i] = (float) v;

                    short pcm = (short) Math.round(v * 32767.0);
                    int j = i * 2;
                    buf[j] = pcm;
                    buf[j + 1] = pcm;
                }
                if (captureScope) pushScope(mono);

                int off = 0;
                int total = frames * 2;
                while (off < total) {
                    int n = t.write(buf, off, total - off, AudioTrack.WRITE_BLOCKING);
                    if (n < 0) return;
                    off += n;
                }
                if (!want && curGain < 0.0002) break;
            }
        } catch (Exception ignored) {
        } finally {
            try {
                t.stop();
            } catch (Exception ignored) {
            }
            try {
                t.release();
            } catch (Exception ignored) {
            }
            boolean notify = false;
            synchronized (lock) {
                if (worker == Thread.currentThread()) {
                    worker = null;
                    track = null;
                    if (playing) {
                        playing = false;
                        notify = true;
                    }
                }
            }
            if (notify) notifyListeners(false);
            scopeEnabled = false;
            clearScope();
        }
    }
}
