package com.movtery.zalithlauncher.feature.theme;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Per-card independent theme manager for ThemedHome.
 * Allows Main Background, Play Button, Version Card, Account Card, and Sidebar/Panel
 * to each use a different theme/accent color from the 15 Cloud & Anime themes.
 */
public final class CardThemeManager {
    public static final int SLOT_BG = 0;
    public static final int SLOT_PLAY = 1;
    public static final int SLOT_VERSION = 2;
    public static final int SLOT_ACCOUNT = 3;
    public static final int SLOT_SIDEBAR = 4;

    public static final String[] SLOT_NAMES = {
            "Main Background",
            "Play Button",
            "Version Card",
            "Account Card",
            "Sidebar & Panel"
    };

    private static final String KEY_MIX_ENABLED = "card_mix_enabled";
    private static final String KEY_SLOT_PREFIX = "card_slot_";

    private CardThemeManager() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(ThemeManager.PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isMixEnabled(Context c) {
        try {
            return prefs(c).getBoolean(KEY_MIX_ENABLED, false);
        } catch (Throwable t) {
            return false;
        }
    }

    public static int getSlotTheme(Context c, int slot) {
        try {
            int def = ThemeManager.getStyle(c);
            if (!isMixEnabled(c)) return def;
            int val = prefs(c).getInt(KEY_SLOT_PREFIX + slot, def);
            if (val >= 15 && val <= 22) val -= 8;
            return (val < 0 || val >= ThemeManager.NAMES.length) ? def : val;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static int getSlotAccent(Context c, int slot) {
        return ThemeManager.ACCENTS[getSlotTheme(c, slot)];
    }

    public static void setSlotTheme(Context c, int slot, int themeIndex) {
        try {
            if (themeIndex < 0 || themeIndex >= ThemeManager.NAMES.length) return;
            prefs(c).edit()
                    .putBoolean(KEY_MIX_ENABLED, true)
                    .putInt(KEY_SLOT_PREFIX + slot, themeIndex)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    public static void resetMix(Context c) {
        try {
            SharedPreferences.Editor ed = prefs(c).edit();
            ed.putBoolean(KEY_MIX_ENABLED, false);
            for (int i = 0; i < SLOT_NAMES.length; i++) ed.remove(KEY_SLOT_PREFIX + i);
            ed.apply();
        } catch (Throwable ignored) {
        }
    }
}
