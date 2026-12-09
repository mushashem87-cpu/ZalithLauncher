package com.movtery.zalithlauncher.feature.recorder;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * User choices for recording and the replay buffer (saved in SharedPreferences "cloud_rec").
 * Changes are applied the next time a recording / the replay buffer starts.
 */
public final class RecordingSettings {
    public static final int PRESET_CUSTOM = 0;
    public static final int PRESET_MAX_FPS = 1;
    public static final int PRESET_BALANCED = 2;
    public static final int PRESET_QUALITY = 3;
    public static final int PRESET_TIKTOK = 4;

    private static final String PREFS = "cloud_rec";

    public int preset = PRESET_BALANCED;
    /** Percent of the game window size used for the video (35-100) */
    public int scalePercent = 75;
    public int fps = 30;
    /** 0 = automatic */
    public int bitrateMbps = 0;
    /** true = 9:16 centre crop (TikTok) */
    public boolean vertical = false;

    public static RecordingSettings load(Context context) {
        RecordingSettings s = new RecordingSettings();
        try {
            SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            s.preset = sp.getInt("preset", s.preset);
            s.scalePercent = clamp(sp.getInt("scale", s.scalePercent), 35, 100);
            s.fps = sp.getInt("fps", s.fps) >= 60 ? 60 : 30;
            s.bitrateMbps = clamp(sp.getInt("bitrate", s.bitrateMbps), 0, 50);
            s.vertical = sp.getBoolean("vertical", s.vertical);
        } catch (Exception ignored) {
        }
        return s;
    }

    public void save(Context context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putInt("preset", preset)
                    .putInt("scale", scalePercent)
                    .putInt("fps", fps)
                    .putInt("bitrate", bitrateMbps)
                    .putBoolean("vertical", vertical)
                    .apply();
        } catch (Exception ignored) {
        }
    }

    /** One tap sets resolution, fps, bitrate and shape together. */
    public void applyPreset(int p) {
        preset = p;
        switch (p) {
            case PRESET_MAX_FPS: // smallest cost for the game's FPS
                scalePercent = 50; fps = 30; bitrateMbps = 6; vertical = false;
                break;
            case PRESET_QUALITY:
                scalePercent = 100; fps = 60; bitrateMbps = 20; vertical = false;
                break;
            case PRESET_TIKTOK:
                scalePercent = 100; fps = 30; bitrateMbps = 12; vertical = true;
                break;
            case PRESET_BALANCED:
            default:
                preset = PRESET_BALANCED;
                scalePercent = 75; fps = 30; bitrateMbps = 0; vertical = false;
                break;
        }
    }

    /** Width and height of the video for a given game window size (even numbers). */
    public int[] targetSize(int srcW, int srcH) {
        int w = srcW;
        int h = srcH;
        if (vertical) {
            if (w * 16L >= h * 9L) {
                w = h * 9 / 16;
            } else {
                h = w * 16 / 9;
            }
        }
        w = Math.max(2, (int) (w * (long) scalePercent / 100)) & ~1;
        h = Math.max(2, (int) (h * (long) scalePercent / 100)) & ~1;
        return new int[]{Math.max(2, w), Math.max(2, h)};
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
