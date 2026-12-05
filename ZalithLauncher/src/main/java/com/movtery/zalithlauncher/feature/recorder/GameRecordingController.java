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
 * Connects the "Start / Stop recording" button in the in-game menu
 * with {@link GameRecorder}.
 */
public class GameRecordingController {
    private static final String TEXT_START = "Start Recording";
    private static final String TEXT_STOP = "Stop Recording";
    private static final int RECORD_FPS = 30;

    private final Activity activity;
    private final TextView button;
    private final Supplier<View> surfaceSupplier;
    private final Runnable closeMenu;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private GameRecorder recorder;
    private long startedAt;
    private AlertDialog dialog;
    private File pendingFile;
    private boolean stopping = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (recorder == null) return;
            long sec = (System.currentTimeMillis() - startedAt) / 1000;
            button.setText(TEXT_STOP + "  " + formatTime(sec));
            ui.postDelayed(this, 1000);
        }
    };

    public GameRecordingController(Activity activity, TextView button, Supplier<View> surfaceSupplier, Runnable closeMenu) {
        this.activity = activity;
        this.button = button;
        this.surfaceSupplier = surfaceSupplier;
        this.closeMenu = closeMenu;
        this.button.setText(TEXT_START);
    }

    public void toggle() {
        if (stopping || pendingFile != null) return;
        if (recorder != null) stopRecording();
        else startRecording();
    }

    private void startRecording() {
        View src = surfaceSupplier.get();
        if (src == null) {
            toast("Game surface is not ready yet");
            return;
        }
        int w = CallbackBridge.windowWidth;
        int h = CallbackBridge.windowHeight;
        if (w < 2 || h < 2) {
            w = src.getWidth();
            h = src.getHeight();
        }
        File dir = new File(PathManager.DIR_GAME_HOME, "recordings");
        File tmp = new File(dir, ".recording_tmp.mp4");
        try {
            GameRecorder r = new GameRecorder(src, tmp, w, h, RECORD_FPS);
            r.start();
            recorder = r;
            startedAt = System.currentTimeMillis();
            button.setText(TEXT_STOP + "  00:00");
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
        button.setText("Finishing video...");
        final GameRecorder r = recorder;
        r.stop((file, durationMs, ok) -> {
            recorder = null;
            stopping = false;
            button.setText(TEXT_START);
            if (!ok || !file.exists() || file.length() == 0) {
                file.delete();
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
                    File saved = finalizeFile(file);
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

    private File finalizeFile(File tmp) {
        String name = "Cloud_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        File dest = new File(tmp.getParentFile(), name);
        return tmp.renameTo(dest) ? dest : null;
    }

    /**
     * Call from Activity.onDestroy: never lose a video.
     */
    public void release() {
        ui.removeCallbacks(tick);
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        if (pendingFile != null) {
            finalizeFile(pendingFile);
            pendingFile = null;
        }
        if (recorder != null) {
            recorder.stop((file, durationMs, ok) -> {
                if (ok && file.exists() && file.length() > 0) finalizeFile(file);
                else file.delete();
            });
            recorder = null;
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
