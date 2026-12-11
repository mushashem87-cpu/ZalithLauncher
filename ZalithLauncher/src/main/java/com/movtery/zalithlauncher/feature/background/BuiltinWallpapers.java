package com.movtery.zalithlauncher.feature.background;

import android.content.Context;
import android.content.SharedPreferences;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.utils.path.PathManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * The 15 built-in animated wallpapers (res/raw/cloud_wall_1..15.mp4):
 * 1..7 core Cloud themes + 8 anime girl themes (Crimson Rose .. Midnight Moon).
 */
public final class BuiltinWallpapers {
    private static final int[] RAW = {
            R.raw.cloud_wall_1, R.raw.cloud_wall_2, R.raw.cloud_wall_3, R.raw.cloud_wall_4,
            R.raw.cloud_wall_5, R.raw.cloud_wall_6, R.raw.cloud_wall_7,
            R.raw.cloud_wall_8, R.raw.cloud_wall_9, R.raw.cloud_wall_10, R.raw.cloud_wall_11,
            R.raw.cloud_wall_12, R.raw.cloud_wall_13, R.raw.cloud_wall_14, R.raw.cloud_wall_15
    };
    public static final String[] FILE_NAMES = {
            "Cloud 1 Crimson Glass.mp4",
            "Cloud 2 Crimson Horizon.mp4",
            "Cloud 3 Neon Grid.mp4",
            "Cloud 4 Violet Aurora.mp4",
            "Cloud 5 Ember.mp4",
            "Cloud 6 Frost.mp4",
            "Cloud 7 Toxic Rain.mp4",
            "Cloud 8 Crimson Rose.mp4",
            "Cloud 9 Frost Queen.mp4",
            "Cloud 10 Neon Cyber.mp4",
            "Cloud 11 Violet Witch.mp4",
            "Cloud 12 Ember Fox.mp4",
            "Cloud 13 Emerald Wind.mp4",
            "Cloud 14 Golden Sunset.mp4",
            "Cloud 15 Midnight Moon.mp4"
    };

    private BuiltinWallpapers() {
    }

    /** Safe to call often: copies only missing files. Never throws. */
    public static void install(Context context) {
        try {
            File dir = PathManager.DIR_BACKGROUND;
            if (!dir.exists() && !dir.mkdirs()) return;
            for (int i = 0; i < RAW.length; i++) {
                File out = new File(dir, FILE_NAMES[i]);
                long size;
                try (InputStream probe = context.getResources().openRawResource(RAW[i])) {
                    size = probe.available();
                }
                if (out.isFile() && out.length() == size) continue;
                try (InputStream in = context.getResources().openRawResource(RAW[i]);
                     OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[32 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } catch (Throwable t) {
                    //noinspection ResultOfMethodCallIgnored
                    out.delete();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Install + (first run only, no user background yet) use "Cloud 1" everywhere. */
    public static void installAndApplyDefaultOnce(Context context) {
        try {
            install(context);
            SharedPreferences sp = context.getSharedPreferences("cloud_theme", Context.MODE_PRIVATE);
            if (sp.getBoolean("default_applied", false)) return;
            boolean userHasOne = BackgroundManager.hasBackgroundImage(BackgroundType.MAIN_MENU)
                    || BackgroundManager.hasBackgroundImage(BackgroundType.CUSTOM_CONTROLS)
                    || BackgroundManager.hasBackgroundImage(BackgroundType.IN_GAME);
            if (!userHasOne && new File(PathManager.DIR_BACKGROUND, FILE_NAMES[0]).isFile()) {
                Map<BackgroundType, String> map = new EnumMap<>(BackgroundType.class);
                for (BackgroundType t : BackgroundType.values()) map.put(t, FILE_NAMES[0]);
                BackgroundManager.INSTANCE.saveProperties(map);
            }
            sp.edit().putBoolean("default_applied", true).apply();
        } catch (Throwable ignored) {
        }
    }
}
