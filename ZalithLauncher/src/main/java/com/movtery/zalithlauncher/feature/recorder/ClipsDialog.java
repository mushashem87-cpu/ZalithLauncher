package com.movtery.zalithlauncher.feature.recorder;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.appcompat.app.AlertDialog;

import com.movtery.zalithlauncher.feature.notify.ClipNotice;
import com.movtery.zalithlauncher.utils.path.PathManager;

import java.io.File;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/**
 * "My Clips": list the recordings, play one, trim it (lossless, no re-encoding) or delete it.
 * A lossless cut can only start on a keyframe, so the start snaps back to the previous keyframe (usually < 1-2 s).
 */
public class ClipsDialog {
    private final Activity activity;
    private final Handler ui = new Handler(Looper.getMainLooper());

    public ClipsDialog(Activity activity) {
        this.activity = activity;
    }

    private File recordingsDir() {
        return new File(PathManager.DIR_GAME_HOME, "recordings");
    }

    public void show() {
        File[] files = recordingsDir().listFiles((dir, name) -> name.endsWith(".mp4") && !name.startsWith("."));
        if (files == null || files.length == 0) {
            Toast.makeText(activity, "No clips yet. Record something first", Toast.LENGTH_SHORT).show();
            return;
        }
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        final File[] list = files;
        String[] labels = new String[list.length];
        for (int i = 0; i < list.length; i++) {
            labels[i] = list[i].getName() + "   " + String.format(Locale.US, "%.1f MB", list[i].length() / (1024.0 * 1024.0));
        }
        new AlertDialog.Builder(activity)
                .setTitle("My Clips")
                .setItems(labels, (d, which) -> openClip(list[which]))
                .setNegativeButton("Close", null)
                .show();
    }

    private static long durationMs(File f) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getAbsolutePath());
            String d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return d == null ? 0 : Long.parseLong(d);
        } catch (Exception e) {
            return 0;
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {
            }
        }
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%02d:%02d.%d", s / 60, s % 60, (ms % 1000) / 100);
    }

    private Button button(String text) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        return b;
    }

    private void openClip(final File file) {
        final long total = durationMs(file);
        if (total <= 0) {
            Toast.makeText(activity, "Cannot read this video", Toast.LENGTH_SHORT).show();
            return;
        }
        final int steps = (int) Math.max(1, total / 100); // 0.1 s per step

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.rgb(20, 20, 24));
        root.setPadding(16, 16, 16, 16);

        final VideoView video = new VideoView(activity);
        video.setVideoPath(file.getAbsolutePath());
        root.addView(video, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout side = new LinearLayout(activity);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(24, 0, 0, 0);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(side);
        root.addView(scroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView title = new TextView(activity);
        title.setText(file.getName());
        title.setTextColor(Color.WHITE);
        side.addView(title);

        final TextView startLabel = new TextView(activity);
        startLabel.setTextColor(Color.WHITE);
        final SeekBar startBar = new SeekBar(activity);
        startBar.setMax(steps);
        startBar.setProgress(0);
        final TextView endLabel = new TextView(activity);
        endLabel.setTextColor(Color.WHITE);
        final SeekBar endBar = new SeekBar(activity);
        endBar.setMax(steps);
        endBar.setProgress(steps);
        side.addView(startLabel);
        side.addView(startBar);
        side.addView(endLabel);
        side.addView(endBar);

        final Runnable refreshLabels = () -> {
            startLabel.setText("Start: " + fmt(startBar.getProgress() * 100L));
            endLabel.setText("End: " + fmt(endBar.getProgress() * 100L) + "   (total " + fmt(total) + ")");
        };
        refreshLabels.run();

        SeekBar.OnSeekBarChangeListener keepOrder = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    if (bar == startBar && progress >= endBar.getProgress()) startBar.setProgress(Math.max(0, endBar.getProgress() - 1));
                    if (bar == endBar && progress <= startBar.getProgress()) endBar.setProgress(Math.min(steps, startBar.getProgress() + 1));
                    if (bar == startBar) video.seekTo(startBar.getProgress() * 100);
                }
                refreshLabels.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        };
        startBar.setOnSeekBarChangeListener(keepOrder);
        endBar.setOnSeekBarChangeListener(keepOrder);

        Button play = button("Play / Pause");
        play.setOnClickListener(v -> {
            if (video.isPlaying()) video.pause();
            else video.start();
        });
        Button preview = button("Preview selected part");
        final Runnable[] watcher = new Runnable[1];
        watcher[0] = () -> {
            if (!video.isPlaying()) return;
            if (video.getCurrentPosition() >= endBar.getProgress() * 100L) {
                video.pause();
                return;
            }
            ui.postDelayed(watcher[0], 80);
        };
        preview.setOnClickListener(v -> {
            video.seekTo(startBar.getProgress() * 100);
            video.start();
            ui.removeCallbacks(watcher[0]);
            ui.postDelayed(watcher[0], 200);
        });
        Button save = button("Save trimmed copy");
        save.setOnClickListener(v -> {
            final long startUs = startBar.getProgress() * 100_000L;
            final long endUs = endBar.getProgress() * 100_000L;
            final File out = new File(file.getParentFile(), "Trim_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4");
            save.setEnabled(false);
            save.setText("Saving...");
            new Thread(() -> {
                final boolean ok = trim(file, out, startUs, endUs);
                activity.runOnUiThread(() -> {
                    save.setEnabled(true);
                    save.setText("Save trimmed copy");
                    if (ok) ClipNotice.show(activity, "Trimmed clip saved", "recordings/" + out.getName());
                    else Toast.makeText(activity, "Trim failed", Toast.LENGTH_SHORT).show();
                });
            }, "CloudTrim").start();
        });
        Button slowMo = button("Slow-Mo / Speed Copy");
        slowMo.setOnClickListener(v -> {
            String[] labels = {"0.25x Ultra Slow-Mo", "0.5x Cinematic Slow-Mo", "1.5x Fast", "2.0x Double Speed"};
            float[] speeds = {0.25f, 0.5f, 1.5f, 2.0f};
            Runnable[] runs = new Runnable[labels.length];
            for (int k = 0; k < labels.length; k++) {
                final float sp = speeds[k];
                runs[k] = () -> {
                    String baseName = file.getName().replaceAll("\\.mp4$", "");
                    File out = new File(file.getParentFile(), baseName + "_" + sp + "x.mp4");
                    long sMs = startBar.getProgress() * 100L;
                    long eMs = endBar.getProgress() * 100L;
                    Toast.makeText(activity, "Exporting " + sp + "x...", Toast.LENGTH_SHORT).show();
                    VideoEditor.exportWithSpeed(file, out, sp, sMs, eMs, (fOut, ok, msg) -> {
                        Toast.makeText(activity, ok ? ("Saved: " + fOut.getName()) : msg, Toast.LENGTH_LONG).show();
                        if (ok) ClipNotice.show(activity, "Speed clip saved", "recordings/" + fOut.getName());
                    });
                };
            }
            com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.showMoreMenu(activity, "Export Speed", labels, runs);
        });

        Button delete = button("Delete this clip");
        delete.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle("Delete clip?")
                .setMessage(file.getName())
                .setPositiveButton("Delete", (d, w) -> {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                    dialog.dismiss();
                    Toast.makeText(activity, "Clip deleted", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show());
        Button close = button("Close");
        close.setOnClickListener(v -> dialog.dismiss());
        side.addView(play);
        side.addView(preview);
        side.addView(save);
        side.addView(slowMo);
        side.addView(delete);
        side.addView(close);

        dialog.setOnDismissListener(d -> {
            ui.removeCallbacksAndMessages(null);
            try {
                video.stopPlayback();
            } catch (Exception ignored) {
            }
        });
        com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.applyThemeRecursive(root, activity);
        dialog.setContentView(root);
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            w.setLayout((int) (dm.widthPixels * 0.94f), (int) (dm.heightPixels * 0.92f));
            w.setGravity(Gravity.CENTER);
        }
        video.seekTo(1);
    }

    /** Lossless cut with MediaExtractor + MediaMuxer. Returns true when at least one sample was written. */
    static boolean trim(File src, File dst, long startUs, long endUs) {
        MediaExtractor ex = new MediaExtractor();
        MediaMuxer mux = null;
        boolean started = false;
        int written = 0;
        try {
            ex.setDataSource(src.getAbsolutePath());
            int count = ex.getTrackCount();
            int[] map = new int[count];
            int maxInput = 1 << 20;
            mux = new MediaMuxer(dst.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            for (int i = 0; i < count; i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && (mime.startsWith("video/") || mime.startsWith("audio/"))) {
                    map[i] = mux.addTrack(f);
                    ex.selectTrack(i);
                    if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxInput = Math.max(maxInput, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE));
                    }
                } else {
                    map[i] = -1;
                }
            }
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(src.getAbsolutePath());
                String rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
                if (rot != null) mux.setOrientationHint(Integer.parseInt(rot));
            } catch (Exception ignored) {
            } finally {
                try {
                    r.release();
                } catch (Exception ignored) {
                }
            }
            mux.start();
            started = true;
            ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            ByteBuffer buf = ByteBuffer.allocate(maxInput);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long base = -1;
            while (true) {
                buf.clear();
                int size = ex.readSampleData(buf, 0);
                if (size < 0) break;
                long t = ex.getSampleTime();
                if (t > endUs) break;
                int track = ex.getSampleTrackIndex();
                if (track >= 0 && map[track] >= 0) {
                    if (base < 0) base = t;
                    info.offset = 0;
                    info.size = size;
                    info.presentationTimeUs = Math.max(0, t - base);
                    info.flags = (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                            ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                    mux.writeSampleData(map[track], buf, info);
                    written++;
                }
                ex.advance();
            }
        } catch (Exception e) {
            written = 0;
        } finally {
            try {
                ex.release();
            } catch (Exception ignored) {
            }
            if (mux != null) {
                try {
                    if (started) mux.stop();
                } catch (Exception ignored) {
                }
                try {
                    mux.release();
                } catch (Exception ignored) {
                }
            }
        }
        if (written == 0) {
            //noinspection ResultOfMethodCallIgnored
            dst.delete();
            return false;
        }
        return true;
    }
}
