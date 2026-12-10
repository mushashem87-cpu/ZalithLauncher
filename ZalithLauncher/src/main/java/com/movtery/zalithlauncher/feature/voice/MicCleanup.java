package com.movtery.zalithlauncher.feature.voice;

import android.app.Activity;
import android.content.Context;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.os.Handler;
import android.os.Looper;

import com.movtery.zalithlauncher.feature.notify.ClipNotice;
import com.movtery.zalithlauncher.setting.AllSettings;

import java.util.List;

/**
 * Voice chat microphone clean-up (switch in Cloud Menu > FPS Boost, default ON).
 * The microphone is opened by the game's OpenAL library (its recording preset cannot be changed), so this class
 * looks every 2 seconds for an active recording of this app and attaches Android's own echo canceller and
 * noise suppressor to that audio session. It never touches the audio mode or the game volume.
 * Not every phone honours these effects on every stream; headphones always remove echo completely.
 */
public final class MicCleanup {
    private static final long INTERVAL_MS = 2000;
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable TICK = MicCleanup::tick;

    private static Activity activity;
    private static boolean running;
    private static int session = -1;
    private static int idleTicks;
    private static AcousticEchoCanceler echo;
    private static NoiseSuppressor noise;

    private MicCleanup() {
    }

    public static void start(Activity a) {
        activity = a;
        if (running) return;
        running = true;
        HANDLER.postDelayed(TICK, INTERVAL_MS);
    }

    public static void stop() {
        running = false;
        HANDLER.removeCallbacks(TICK);
        release();
        activity = null;
    }

    private static void tick() {
        if (!running || activity == null) return;
        try {
            if (AllSettings.getMicCleanup().getValue()) check();
            else release();
        } catch (Throwable ignored) {
        }
        HANDLER.postDelayed(TICK, INTERVAL_MS);
    }

    private static void check() {
        AudioManager am = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        List<AudioRecordingConfiguration> list = am.getActiveRecordingConfigurations();
        int found = -1;
        for (AudioRecordingConfiguration c : list) {
            int id = c.getClientAudioSessionId();
            if (id > 0) {
                found = id;
                break;
            }
        }
        if (found < 0) {
            // the mic was closed (voice chat muted / left): free the effects after a short pause
            if (session >= 0 && ++idleTicks >= 3) release();
            return;
        }
        idleTicks = 0;
        if (found == session) return;
        release();
        session = found;
        attach(found);
    }

    private static void attach(int sessionId) {
        boolean hasEcho = false, hasNoise = false;
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echo = AcousticEchoCanceler.create(sessionId);
                if (echo != null) {
                    echo.setEnabled(true);
                    hasEcho = true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            if (NoiseSuppressor.isAvailable()) {
                noise = NoiseSuppressor.create(sessionId);
                if (noise != null) {
                    noise.setEnabled(true);
                    hasNoise = true;
                }
            }
        } catch (Throwable ignored) {
        }
        if (activity == null) return;
        if (hasEcho || hasNoise) {
            ClipNotice.show(activity, "Mic cleanup on",
                    (hasEcho ? "Echo cancel" : "No echo cancel") + " + " + (hasNoise ? "noise suppression" : "no noise suppression"));
        } else {
            ClipNotice.show(activity, "Mic cleanup not supported", "This phone has no echo canceller. Use headphones");
        }
    }

    private static void release() {
        try {
            if (echo != null) echo.release();
        } catch (Throwable ignored) {
        }
        try {
            if (noise != null) noise.release();
        } catch (Throwable ignored) {
        }
        echo = null;
        noise = null;
        session = -1;
        idleTicks = 0;
    }
}
