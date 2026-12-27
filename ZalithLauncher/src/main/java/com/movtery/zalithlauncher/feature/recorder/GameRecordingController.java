package com.movtery.zalithlauncher.feature.recorder;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.notify.ClipNotice;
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
    /** The buffer always keeps the last 60 s; the chosen length only decides how much is SAVED (look-back). */
    private static final int BUFFER_SECONDS = 60;
    private static final String PREFS = "cloud_replay";
    private static final String KEY_LENGTH = "length_sec";

    private final Activity activity;
    private final TextView recordButton;
    private final TextView replayToggleButton;
    private final TextView replaySaveButton;
    private final TextView[] lengthButtons;
    private static final int[] LENGTHS = {15, 30, 60};
    private int replayLengthSec = 30;
    private final View menuRoot;
    private RecordingSettings settings;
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
            setRecordText(TEXT_STOP + "  " + formatTime(sec));
            ui.postDelayed(this, 1000);
        }
    };

    public GameRecordingController(Activity activity, View menuRoot,
                                   Supplier<View> surfaceSupplier, Runnable closeMenu) {
        this.activity = activity;
        this.menuRoot = menuRoot;
        this.recordButton = menuRoot.findViewById(R.id.toggle_recording);
        this.replayToggleButton = menuRoot.findViewById(R.id.toggle_replay_buffer);
        this.replaySaveButton = menuRoot.findViewById(R.id.save_replay);
        this.lengthButtons = new TextView[]{
                menuRoot.findViewById(R.id.replay_len_15),
                menuRoot.findViewById(R.id.replay_len_30),
                menuRoot.findViewById(R.id.replay_len_60)};
        this.surfaceSupplier = surfaceSupplier;
        this.closeMenu = closeMenu;
        setRecordText(TEXT_START);
        setToggleText(TEXT_REPLAY_OFF);
        try {
            SharedPreferences sp = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
            int saved = sp.getInt(KEY_LENGTH, 30);
            if (saved == 15 || saved == 30 || saved == 60) replayLengthSec = saved;
        } catch (Exception ignored) {
        }
        for (int i = 0; i < lengthButtons.length; i++) {
            final int sec = LENGTHS[i];
            lengthButtons[i].setOnClickListener(v -> setReplayLength(sec));
        }
        this.recordButton.setOnClickListener(v -> toggle());
        this.replayToggleButton.setOnClickListener(v -> toggleReplayBuffer());
        this.replaySaveButton.setOnClickListener(v -> saveReplay());
        applyLengthUi();
        initRecSettingsPanel();
    }

    // ---------------------------------------------------------------- quick buttons (gear menu)

    private TextView quickRecord, quickToggle, quickClip;

    /** The gear menu holds the quick action buttons; their labels follow the real state. */
    public void attachQuickButtons(TextView rec, TextView toggle, TextView clip) {
        quickRecord = rec;
        quickToggle = toggle;
        quickClip = clip;
        if (rec != null) rec.setText(recordButton.getText());
        if (toggle != null) toggle.setText(replayToggleButton.getText());
        if (clip != null) clip.setText(replaySaveButton.getText());
    }

    private void setRecordText(CharSequence text) {
        com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.setRecordingActive(recorder != null || replay != null);
        recordButton.setText(text);
        if (quickRecord != null) quickRecord.setText(text);
    }

    private void setToggleText(CharSequence text) {
        com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.setRecordingActive(recorder != null || replay != null);
        replayToggleButton.setText(text);
        if (quickToggle != null) quickToggle.setText(text);
    }

    private void setClipText(CharSequence text) {
        replaySaveButton.setText(text);
        if (quickClip != null) quickClip.setText(text);
    }

    // ---------------------------------------------------------------- recording settings panel

    private static final int[] PRESET_IDS = {R.id.rec_preset_1, R.id.rec_preset_2, R.id.rec_preset_3, R.id.rec_preset_4};
    private static final int[] PRESET_VALUES = {RecordingSettings.PRESET_MAX_FPS, RecordingSettings.PRESET_BALANCED,
            RecordingSettings.PRESET_QUALITY, RecordingSettings.PRESET_TIKTOK};
    private static final int[] FPS_IDS = {R.id.rec_fps_30, R.id.rec_fps_60};
    private static final int[] FPS_VALUES = {30, 60};
    private static final int[] SCALE_IDS = {R.id.rec_scale_35, R.id.rec_scale_50, R.id.rec_scale_75, R.id.rec_scale_100};
    private static final int[] SCALE_VALUES = {35, 50, 75, 100};
    private static final int[] BR_IDS = {R.id.rec_br_0, R.id.rec_br_6, R.id.rec_br_12, R.id.rec_br_20};
    private static final int[] BR_VALUES = {0, 6, 12, 20};
    private static final int[] SHAPE_IDS = {R.id.rec_shape_land, R.id.rec_shape_vert};
    private static final int[] SHAPE_VALUES = {0, 1};

    private void initRecSettingsPanel() {
        settings = RecordingSettings.load(activity);
        bindChoices(PRESET_IDS, PRESET_VALUES, value -> settings.applyPreset(value));
        bindChoices(FPS_IDS, FPS_VALUES, value -> {
            settings.fps = value;
            settings.preset = RecordingSettings.PRESET_CUSTOM;
        });
        bindChoices(SCALE_IDS, SCALE_VALUES, value -> {
            settings.scalePercent = value;
            settings.preset = RecordingSettings.PRESET_CUSTOM;
        });
        bindChoices(BR_IDS, BR_VALUES, value -> {
            settings.bitrateMbps = value;
            settings.preset = RecordingSettings.PRESET_CUSTOM;
        });
        bindChoices(SHAPE_IDS, SHAPE_VALUES, value -> {
            settings.vertical = value == 1;
            settings.preset = RecordingSettings.PRESET_CUSTOM;
        });
        refreshRecChoices();
    }

    private interface IntChoice {
        void pick(int value);
    }

    private void bindChoices(int[] ids, int[] values, IntChoice onPick) {
        for (int i = 0; i < ids.length; i++) {
            final int value = values[i];
            menuRoot.findViewById(ids[i]).setOnClickListener(v -> {
                onPick.pick(value);
                settings.save(activity);
                refreshRecChoices();
                toast("Saved. Applies to the next recording / replay start");
            });
        }
    }

    private void highlight(int[] ids, int[] values, int current) {
        for (int i = 0; i < ids.length; i++) {
            TextView tv = menuRoot.findViewById(ids[i]);
            boolean selected = values[i] == current;
            tv.setAlpha(selected ? 1f : 0.5f);
            tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void refreshRecChoices() {
        highlight(PRESET_IDS, PRESET_VALUES, settings.preset);
        highlight(FPS_IDS, FPS_VALUES, settings.fps);
        highlight(SCALE_IDS, SCALE_VALUES, settings.scalePercent);
        highlight(BR_IDS, BR_VALUES, settings.bitrateMbps);
        highlight(SHAPE_IDS, SHAPE_VALUES, settings.vertical ? 1 : 0);
    }

    /** Builds a recorder for the current settings; size follows the game window. */
    private GameRecorder buildRecorder(View src, File out, long replayWindowMs) {
        settings = RecordingSettings.load(activity);
        int[] window = sourceSize(src);
        int[] size = settings.targetSize(window[0], window[1]);
        GameRecorder r = replayWindowMs > 0
                ? GameRecorder.forReplay(src, size[0], size[1], settings.fps, replayWindowMs)
                : new GameRecorder(src, out, size[0], size[1], settings.fps);
        r.setBitrate(settings.bitrateMbps * 1_000_000);
        r.setVerticalCrop(settings.vertical);
        r.setZeroCopyEnabled(settings.zeroCopy);
        r.setAudioCaptureEnabled(settings.recordAudio);
        r.setPreferHevc(settings.preset == RecordingSettings.PRESET_QUALITY);
        return r;
    }

    private static String lengthLabel(int sec) {
        return sec >= 60 ? "1 min" : sec + "s";
    }

    private void applyLengthUi() {
        setClipText("Save Last " + lengthLabel(replayLengthSec));
        for (int i = 0; i < lengthButtons.length; i++) {
            boolean selected = LENGTHS[i] == replayLengthSec;
            lengthButtons[i].setAlpha(selected ? 1f : 0.5f);
            lengthButtons[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void setReplayLength(int sec) {
        replayLengthSec = sec;
        try {
            activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit().putInt(KEY_LENGTH, sec).apply();
        } catch (Exception ignored) {
        }
        applyLengthUi();
        toast("Replay length: " + lengthLabel(sec));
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
        settings = RecordingSettings.load(activity);
        if (settings.recordAudio && androidx.core.app.ActivityCompat.checkSelfPermission(activity, android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(
                    activity, new String[]{android.Manifest.permission.RECORD_AUDIO}, 7732);
            toast("Allow microphone permission, then start recording again");
            return;
        }
        View src = surfaceSupplier.get();
        if (src == null) {
            toast("Game surface is not ready yet");
            return;
        }
        File tmp = new File(recordingsDir(), ".recording_tmp.mp4");
        try {
            GameRecorder r = buildRecorder(src, tmp, 0);
            r.start();
            recorder = r;
            startedAt = System.currentTimeMillis();
            setRecordText(TEXT_STOP + "  00:00");
            ui.postDelayed(tick, 1000);
            ClipNotice.show(activity, "Recording started", r.getEncodedWidth() + "x" + r.getEncodedHeight());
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
        setRecordText("Finishing video...");
        final GameRecorder r = recorder;
        r.stop((file, durationMs, ok) -> {
            recorder = null;
            stopping = false;
            setRecordText(TEXT_START);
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
                    if (saved != null) ClipNotice.show(activity, "Video saved", "recordings/" + saved.getName());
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
            try {
                GameRecorder r = buildRecorder(src, null, BUFFER_SECONDS * 1000L);
                r.start();
                replay = r;
                setToggleText(TEXT_REPLAY_ON);
                ClipNotice.show(activity, "Replay Buffer is ON", "Save Clip keeps the last " + lengthLabel(replayLengthSec));
                if (closeMenu != null) closeMenu.run();
            } catch (Exception e) {
                replay = null;
                toast("Failed to start Replay Buffer: " + e.getMessage());
            }
        } else {
            replay.stop(null);
            replay = null;
            setToggleText(TEXT_REPLAY_OFF);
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
        final long wantedMs = replayLengthSec * 1000L;
        replay.saveReplay(out, wantedMs, (file, ok, durationMs) -> {
            if (ok) {
                // If less than the chosen length exists, the real (shorter) length is shown
                long sec = Math.max(1, Math.round(Math.min(durationMs, wantedMs + 2000L) / 1000.0));
                ClipNotice.show(activity, "Clip saved (" + sec + "s)", "recordings/" + file.getName());
            } else toast("Nothing to save yet, play a few more seconds");
        });
        if (closeMenu != null) closeMenu.run();
    }

    // ---------------------------------------------------------------- lifecycle

    /**
     * Call from Activity.onDestroy: never lose a video.
     */

    // ---------------------------------------------------------------- auto-highlight (totem / kill)
    private volatile boolean autoHighlightOn = false;
    private Thread autoHighlightThread;
    private long lastHighlightSavedMs = 0L;
    private TextView quickAutoHighlightBtn;

    public void attachAutoHighlightButton(TextView btn) {
        this.quickAutoHighlightBtn = btn;
        updateAutoHighlightButton();
    }

    private void updateAutoHighlightButton() {
        if (quickAutoHighlightBtn != null) {
            ui.post(() -> {
                if (quickAutoHighlightBtn != null) {
                    quickAutoHighlightBtn.setText(autoHighlightOn ? "Auto-Highlight: ON" : "Auto-Highlight: OFF");
                }
            });
        }
    }

    public void toggleAutoHighlight() {
        autoHighlightOn = !autoHighlightOn;
        if (autoHighlightOn) {
            if (replay == null) {
                toggleReplayBuffer();
            }
            if (replay == null) {
                autoHighlightOn = false;
                updateAutoHighlightButton();
                return;
            }
            startAutoHighlightWatcher();
            toast("Auto-Highlight ON (Totem / Kill -> last 20s)");
        } else {
            stopAutoHighlightWatcher();
            toast("Auto-Highlight OFF");
        }
        updateAutoHighlightButton();
    }

    private void startAutoHighlightWatcher() {
        stopAutoHighlightWatcher();
        autoHighlightThread = new Thread(() -> {
            java.io.File logFile = new java.io.File(com.movtery.zalithlauncher.utils.path.PathManager.DIR_GAME_HOME, "latestlog.txt");
            long pointer = logFile.exists() ? logFile.length() : 0L;
            String username = "";
            try {
                net.kdt.pojavlaunch.value.MinecraftAccount acc = com.movtery.zalithlauncher.feature.accounts.AccountsManager.INSTANCE.getCurrentAccount();
                if (acc != null && acc.username != null) username = acc.username.toLowerCase(Locale.US);
            } catch (Throwable ignored) {}

            while (autoHighlightOn && !Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(500);
                    if (!logFile.exists()) continue;
                    long len = logFile.length();
                    if (len < pointer) pointer = 0L;
                    if (len > pointer) {
                        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(logFile, "r")) {
                            raf.seek(pointer);
                            String line;
                            while ((line = raf.readLine()) != null) {
                                String lower = line.toLowerCase(Locale.US);
                                boolean isTotem = lower.contains("totem of undying")
                                        || lower.contains("popped a totem")
                                        || lower.contains("used a totem");
                                boolean isKill = !username.isEmpty() && (
                                        lower.contains("was slain by " + username)
                                        || lower.contains("was killed by " + username)
                                        || lower.contains("was shot by " + username)
                                        || lower.contains("was blown up by " + username)
                                        || lower.contains("eliminated by " + username)
                                        || lower.contains(username + " killed ")
                                        || lower.contains(username + " defeated "));
                                if (isTotem || isKill) {
                                    long now = System.currentTimeMillis();
                                    // Smart anti-spam: 25s cooldown + 2.5s debounce so multiple totems in the same fight merge into 1 clip
                                    if (now - lastHighlightSavedMs >= 25_000L) {
                                        lastHighlightSavedMs = now;
                                        final String reason = isTotem ? "Totem Pop" : "Kill";
                                        ui.removeCallbacksAndMessages("auto_hl_token");
                                        ui.postAtTime(() -> saveAutoHighlight20s(reason),
                                                "auto_hl_token",
                                                android.os.SystemClock.uptimeMillis() + 2500L);
                                    }
                                }
                            }
                            pointer = raf.getFilePointer();
                        }
                    }
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Throwable ignored) {
                }
            }
        }, "Cloud-AutoHighlight");
        autoHighlightThread.setDaemon(true);
        autoHighlightThread.start();
    }

    private void stopAutoHighlightWatcher() {
        autoHighlightOn = false;
        ui.removeCallbacksAndMessages("auto_hl_token");
        if (autoHighlightThread != null) {
            autoHighlightThread.interrupt();
            autoHighlightThread = null;
        }
    }

    private void saveAutoHighlight20s(String reason) {
        if (replay == null || !autoHighlightOn) return;
        String name = "Highlight_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        File out = new File(recordingsDir(), name);
        replay.saveReplay(out, 20_000L, (file, ok, durationMs) -> {
            if (ok) {
                long sec = Math.max(1, Math.round(Math.min(durationMs, 22_000L) / 1000.0));
                ClipNotice.show(activity, reason + " Highlight (" + sec + "s)", "recordings/" + file.getName());
            }
        });
    }

    public void release() {
        stopAutoHighlightWatcher();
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
