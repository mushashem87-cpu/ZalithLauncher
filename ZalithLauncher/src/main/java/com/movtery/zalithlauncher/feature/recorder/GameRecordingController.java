package com.movtery.zalithlauncher.feature.recorder;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.movtery.zalithlauncher.utils.path.PathManager;

import org.lwjgl.glfw.CallbackBridge;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Connects the recording buttons in the in-game menu with {@link GameRecorder}:
 * - Start / Stop Recording (saves to an MP4 after a confirmation dialog)
 * - Replay Buffer ON / OFF and "Save Last 30s" (Instant Replay)
 */
public class GameRecordingController {
    private static final String TEXT_START = "Start Recording";
    private static final String TEXT_STOP = "Stop Recording";
    private static final String TEXT_REPLAY_OFF = "Replay Buffer: OFF";
    private static final String TEXT_REPLAY_ON = "Replay Buffer: ON";
    private static final String TEXT_SAVE_REPLAY = "Save Last 30s";
    private static final int RECORD_FPS = 30;
    private static final int REPLAY_SECONDS = 30;

    private final Activity activity;
    private final TextView recordButton;
    private final TextView replayToggleButton;
    private final TextView replaySaveButton;
    private final Supplier<View> surfaceSupplier;
    private final Runnable closeMenu;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private GameRecorder recorder;
    private GameRecorder replay;
    private long startedAt;
    private AlertDialog dialog;
    private File pendingFile;
    private boolean stopping = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (recorder == null) return;
            long sec = (System.currentTimeMillis() - startedAt) / 1000;
            recordButton.setText(TEXT_STOP + "  " + formatTime(sec));
            ui.postDelayed(this, 1000);
        }
    };

    public GameRecordingController(Activity activity, TextView recordButton, TextView replayToggleButton,
                                   TextView replaySaveButton, Supplier<View> surfaceSupplier, Runnable closeMenu) {
        this.activity = activity;
        this.recordButton = recordButton;
        this.replayToggleButton = replayToggleButton;
        this.replaySaveButton = replaySaveButton;
        this.surfaceSupplier = surfaceSupplier;
        this.closeMenu = closeMenu;
        this.recordButton.setText(TEXT_START);
        this.replayToggleButton.setText(TEXT_REPLAY_OFF);
        this.replaySaveButton.setText(TEXT_SAVE_REPLAY);
    }

    private File recordingsDir() {
        return new File(PathManager.DIR_GAME_HOME, "recordings");
    }

    private int[] sourceSize(View src) {
        int w = CallbackBridge.windowWidth;
        int h = CallbackBridge.windowHeight;
        if (w < 2 || h < 2) {
            w = src.getWidth();
            h = src.getHeight();
        }
        return new int[]{w, h};
    }

    // ---------------------------------------------------------------- normal recording

    public void toggle() {
        if (stopping || pendingFile != null) return;
        if (replay != null) {
            toast("Turn off Replay Buffer first");
            return;
        }
        if (recorder != null) stopRecording();
        else startRecording();
    }

    private void startRecording() {
        View src = surfaceSupplier.get();
        if (src == null) {
            toast("Game surface is not ready yet");
            return;
        }
        int[] size = sourceSize(src);
        File tmp = new File(recordingsDir(), ".recording_tmp.mp4");
        try {
            GameRecorder r = new GameRecorder(src, tmp, size[0], size[1], RECORD_FPS);
            r.start();
            recorder = r;
            startedAt = System.currentTimeMillis();
            recordButton.setText(TEXT_STOP + "  00:00");
            ui.postDelayed(tick, 1000);
            toast("Recording started (" + r.getEncodedWidth() + "x" + r.getEncodedHeight() + ")");
            if (closeMenu != null) closeMenu.run();
        } catch (Exception e) {
            recorder = null;
            toast("Failed to start recording: " + e.getMessage());
        }
    }

    private void stopRecording() {
        if (recorder == null) return;
        stopping = true;
        ui.removeCallbacks(tick);
        recordButton.setText("Finishing video...");
        final GameRecorder r = recorder;
        r.stop((file, durationMs, ok) -> {
            recorder = null;
            stopping = false;
            recordButton.setText(TEXT_START);
            if (!ok || file == null || !file.exists() || file.length() == 0) {
                if (file != null) file.delete();
                toast("No frames were recorded, please try again");
                return;
            }
            askToSave(file, durationMs);
        });
    }

    private void askToSave(File file, long durationMs) {
        pendingFile = file;
        double mb = file.length() / (1024.0 * 1024.0);
        String msg = "Duration: " + formatTime(durationMs / 1000)
                + "\nSize: " + String.format(Locale.US, "%.1f", mb) + " MB";
        dialog = new AlertDialog.Builder(activity)
                .setTitle("Save video?")
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton("Save", (d, which) -> {
                    File saved = finalizeFile(file, "Cloud_");
                    pendingFile = null;
                    if (saved != null) toast("Saved: recordings/" + saved.getName());
                    else toast("Could not save the video");
                })
                .setNegativeButton("Delete", (d, which) -> {
                    file.delete();
                    pendingFile = null;
                    toast("Video deleted");
                })
                .show();
    }

    private File finalizeFile(File tmp, String prefix) {
        String name = prefix + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        File dest = new File(tmp.getParentFile(), name);
        return tmp.renameTo(dest) ? dest : null;
    }

    // ---------------------------------------------------------------- instant replay

    public void toggleReplayBuffer() {
        if (recorder != null || stopping || pendingFile != null) {
            toast("Stop the recording first");
            return;
        }
        if (replay == null) {
            View src = surfaceSupplier.get();
            if (src == null) {
                toast("Game surface is not ready yet");
                return;
            }
            int[] size = sourceSize(src);
            try {
                GameRecorder r = GameRecorder.forReplay(src, size[0], size[1], RECORD_FPS, REPLAY_SECONDS * 1000L);
                r.start();
                replay = r;
                replayToggleButton.setText(TEXT_REPLAY_ON);
                toast("Replay Buffer is ON (last " + REPLAY_SECONDS + "s)");
                if (closeMenu != null) closeMenu.run();
            } catch (Exception e) {
                replay = null;
                toast("Failed to start Replay Buffer: " + e.getMessage());
            }
        } else {
            replay.stop(null);
            replay = null;
            replayToggleButton.setText(TEXT_REPLAY_OFF);
            toast("Replay Buffer is OFF");
        }
    }

    public void saveReplay() {
        if (replay == null) {
            toast("Turn on Replay Buffer first");
            return;
        }
        String name = "Replay_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        File out = new File(recordingsDir(), name);
        replay.saveReplay(out, (file, ok) -> {
            if (ok) toast("Saved replay: recordings/" + file.getName());
            else toast("Nothing to save yet, play a few more seconds");
        });
        if (closeMenu != null) closeMenu.run();
    }

    // ---------------------------------------------------------------- lifecycle

    /**
     * Call from Activity.onDestroy: never lose a video.
     */
    public void release() {
        ui.removeCallbacks(tick);
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        if (pendingFile != null) {
            finalizeFile(pendingFile, "Cloud_");
            pendingFile = null;
        }
        if (recorder != null) {
            recorder.stop((file, durationMs, ok) -> {
                if (file == null) return;
                if (ok && file.exists() && file.length() > 0) finalizeFile(file, "Cloud_");
                else file.delete();
            });
            recorder = null;
        }
        if (replay != null) {
            replay.stop(null);
            replay = null;
        }
    }

    private void toast(String text) {
        Toast.makeText(activity, text, Toast.LENGTH_SHORT).show();
    }

    private static String formatTime(long totalSec) {
        long m = totalSec / 60;
        long s = totalSec % 60;
        return String.format(Locale.US, "%02d:%02d", m, s);
    }
}
