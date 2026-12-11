package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.background.BackgroundManager;
import com.movtery.zalithlauncher.feature.background.BackgroundType;
import com.movtery.zalithlauncher.feature.background.BuiltinWallpapers;

import java.io.File;
import java.util.EnumMap;
import java.util.Map;

/**
 * The 15 Cloud Launcher themes (7 core + 8 anime girl themes).
 * A theme = one ThemeOverlay style (?attr/cl_xxx + colorAccent) + one built-in animated wallpaper.
 */
public final class ThemeManager {
    public static final String PREFS = "cloud_theme";
    public static final String KEY_STYLE = "style";
    public static final String KEY_ANIMATED = "animated";

    public static final String[] NAMES = {
            "Crimson Glass", "Crimson Horizon", "Neon Grid", "Violet Aurora", "Ember", "Frost", "Toxic Rain",
            "Crimson Rose", "Frost Queen", "Neon Cyber", "Violet Witch", "Ember Fox", "Emerald Wind", "Golden Sunset", "Midnight Moon"
    };

    public static final String[] CATEGORIES = {
            "Core", "Core", "Core", "Core", "Core", "Core", "Core",
            "Anime", "Anime", "Anime", "Anime", "Anime", "Anime", "Anime", "Anime"
    };

    public static final int[] ACCENTS = {
            0xFFB51E3A, 0xFFFF2D55, 0xFF00D9FF, 0xFF8B5CF6, 0xFFFF7A1A, 0xFF4C8DFF, 0xFF22E060,
            0xFFD9264A, 0xFF56B4FF, 0xFF00E5FF, 0xFF9D4EDD, 0xFFFF6D1F, 0xFF22D36B, 0xFFFFB732, 0xFFE0489A
    };

    private static final int[] OVERLAYS = {
            R.style.ThemeOverlay_Cloud1, R.style.ThemeOverlay_Cloud2, R.style.ThemeOverlay_Cloud3,
            R.style.ThemeOverlay_Cloud4, R.style.ThemeOverlay_Cloud5, R.style.ThemeOverlay_Cloud6,
            R.style.ThemeOverlay_Cloud7, R.style.ThemeOverlay_Cloud8, R.style.ThemeOverlay_Cloud9,
            R.style.ThemeOverlay_Cloud10, R.style.ThemeOverlay_Cloud11, R.style.ThemeOverlay_Cloud12,
            R.style.ThemeOverlay_Cloud13, R.style.ThemeOverlay_Cloud14, R.style.ThemeOverlay_Cloud15
    };

    private ThemeManager() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int getStyle(Context c) {
        try {
            int s = prefs(c).getInt(KEY_STYLE, 0);
            if (s >= 15 && s <= 22) s -= 8; // migrate old 16..23 anime girl indices
            return (s < 0 || s >= OVERLAYS.length) ? 0 : s;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static int accent(Context c) {
        return ACCENTS[getStyle(c)];
    }

    public static boolean isAnimated(Context c) {
        try {
            return prefs(c).getBoolean(KEY_ANIMATED, true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static void setAnimated(Context c, boolean animated) {
        try {
            prefs(c).edit().putBoolean(KEY_ANIMATED, animated).apply();
        } catch (Throwable ignored) {
        }
    }

    /** Call in onCreate BEFORE super.onCreate / setContentView. Never throws. */
    public static void apply(Activity activity) {
        try {
            activity.getTheme().applyStyle(OVERLAYS[getStyle(activity)], true);
        } catch (Throwable ignored) {
        }
    }

    /** Save the style, set its wallpaper (unless the user picked his own file) and rebuild the screen. */
    public static void select(Activity activity, int style) {
        try {
            if (style < 0 || style >= OVERLAYS.length) return;
            prefs(activity).edit().putInt(KEY_STYLE, style).apply();
            applyWallpaperFor(activity, style);
        } catch (Throwable ignored) {
        }
        try {
            activity.recreate();
        } catch (Throwable ignored) {
        }
    }

    public static void applyStyleSilent(Context context, int style) {
        try {
            if (style < 0 || style >= OVERLAYS.length) return;
            prefs(context).edit().putInt(KEY_STYLE, style).apply();
            applyWallpaperFor(context, style);
        } catch (Throwable ignored) {
        }
    }

    private static boolean isBuiltinName(String name) {
        for (String n : BuiltinWallpapers.FILE_NAMES) if (n.equals(name)) return true;
        return false;
    }

    private static void applyWallpaperFor(Context context, int style) {
        try {
            BuiltinWallpapers.install(context);
            boolean userOwn = false;
            for (BackgroundType t : BackgroundType.values()) {
                File f = BackgroundManager.INSTANCE.getBackgroundImage(t);
                if (f != null && !isBuiltinName(f.getName())) userOwn = true;
            }
            if (userOwn) return;
            File wall = new File(com.movtery.zalithlauncher.utils.path.PathManager.DIR_BACKGROUND, BuiltinWallpapers.FILE_NAMES[style]);
            if (!wall.isFile()) return;
            Map<BackgroundType, String> map = new EnumMap<>(BackgroundType.class);
            for (BackgroundType t : BackgroundType.values()) map.put(t, BuiltinWallpapers.FILE_NAMES[style]);
            BackgroundManager.INSTANCE.saveProperties(map);
        } catch (Throwable ignored) {
        }
    }
}
