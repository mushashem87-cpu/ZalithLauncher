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
 * The 8 Cloud Launcher themes:
 *   Core (4):        Sung Jin-Woo, Gojo Satoru, Ryomen Sukuna, Killua Zoldyck
 *   Anime Girls (4): Raiden Shogun, Makima, 2B, Boa Hancock
 */
public final class ThemeManager {
    public static final String PREFS = "cloud_theme";
    public static final String KEY_STYLE = "style";
    public static final String KEY_ANIMATED = "animated";

    public static final String[] NAMES = {
            "Sung Jin-Woo", "Gojo Satoru", "Ryomen Sukuna", "Killua Zoldyck",
            "Raiden Shogun", "Makima", "2B", "Boa Hancock"
    };

    public static final String[] CATEGORIES = {
            "Core", "Core", "Core", "Core",
            "Anime", "Anime", "Anime", "Anime"
    };

    public static final int[] ACCENTS = {
            0xFF7C3AED, 0xFF6366F1, 0xFFDC2626, 0xFF06B6D4,
            0xFF9333EA, 0xFFE11D48, 0xFFCBD5E1, 0xFFF43F5E
    };

    private static final int[] OVERLAYS = {
            R.style.ThemeOverlay_Cloud1, R.style.ThemeOverlay_Cloud3,
            R.style.ThemeOverlay_Cloud2, R.style.ThemeOverlay_Cloud4,
            R.style.ThemeOverlay_Cloud8, R.style.ThemeOverlay_Cloud9,
            R.style.ThemeOverlay_Cloud10, R.style.ThemeOverlay_Cloud11
    };

    // The theme catalog was reordered without moving the user's existing artwork files.
    // Logical #2 (Gojo) still uses physical theme folder/file #3; logical #3 (Sukuna) uses #2.
    private static final int[] PHYSICAL_THEME_NUMBERS = {1, 3, 2, 4, 5, 6, 7, 8};
    private static final String KEY_ORDER_MIGRATED = "theme_order_jinwoo_gojo_sukuna_v2";
    private static volatile int sCachedStyle = -1;

    private ThemeManager() {
    }

    public static int assetNumberForStyle(int style) {
        if (style < 0 || style >= PHYSICAL_THEME_NUMBERS.length) return 1;
        return PHYSICAL_THEME_NUMBERS[style];
    }

    private static int migrateLegacyIndex(int style) {
        if (style == 1) return 2;
        if (style == 2) return 1;
        return style;
    }

    private static void ensureThemeOrderMigration(Context context) {
        try {
            SharedPreferences sp = prefs(context);
            if (sp.getBoolean(KEY_ORDER_MIGRATED, false)) return;
            SharedPreferences.Editor edit = sp.edit();
            if (sp.contains(KEY_STYLE)) {
                edit.putInt(KEY_STYLE, migrateLegacyIndex(sp.getInt(KEY_STYLE, 0)));
            }
            for (int slot = 0; slot < CardThemeManager.SLOT_NAMES.length; slot++) {
                String key = "card_slot_" + slot;
                if (sp.contains(key)) edit.putInt(key, migrateLegacyIndex(sp.getInt(key, 0)));
            }
            edit.putBoolean(KEY_ORDER_MIGRATED, true).apply();
        } catch (Throwable ignored) {
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Fast, zero-disk-JSON lookup so the saved theme applies immediately on frame 1. */
    public static int getSavedStyleFast(Context c) {
        int cached = sCachedStyle;
        if (cached >= 0 && cached < OVERLAYS.length) return cached;
        try {
            ensureThemeOrderMigration(c);
            int s = prefs(c).getInt(KEY_STYLE, 0);
            if (s < 0 || s >= OVERLAYS.length) s = 0;
            sCachedStyle = s;
            return s;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static int getStyle(Context c) {
        return getSavedStyleFast(c);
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
            ThemeCardArt.refreshAnimations(c);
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
            if (!ThemePackageManager.isInstalled(activity, style)) {
                ThemeStoreDialog.show(activity, style);
                return;
            }
            ensureThemeOrderMigration(activity);
            sCachedStyle = style;
            prefs(activity).edit().putInt(KEY_STYLE, style).apply();
            ThemeCardArt.preloadThemeAsync(activity.getApplicationContext(), style);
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
            ensureThemeOrderMigration(context);
            sCachedStyle = style;
            prefs(context).edit().putInt(KEY_STYLE, style).apply();
            ThemeCardArt.preloadThemeAsync(context.getApplicationContext(), style);
            applyWallpaperFor(context, style);
        } catch (Throwable ignored) {
        }
    }

    private static void applyWallpaperFor(Context context, int style) {
        try {
            File wall = ThemePackageManager.getMainWallpaperFile(context, style);
            if (wall == null || !wall.isFile()) return;
            for (BackgroundType type : BackgroundType.values()) {
                File current = BackgroundManager.INSTANCE.getBackgroundImage(type);
                if (current != null && !current.getName().startsWith("Cloud Theme ")) return;
            }
            Map<BackgroundType, String> map = new EnumMap<>(BackgroundType.class);
            for (BackgroundType t : BackgroundType.values()) map.put(t, wall.getName());
            BackgroundManager.INSTANCE.saveProperties(map);
        } catch (Throwable ignored) {
        }
    }
}
