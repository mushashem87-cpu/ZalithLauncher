package com.movtery.zalithlauncher.feature.background;

import android.content.Context;

/** Character wallpapers are now delivered only as user-downloaded Cloud theme packages. */
public final class BuiltinWallpapers {
    public static final String[] FILE_NAMES = new String[0];
    private BuiltinWallpapers() {}
    public static String getFileNameForStyle(int styleIndex) {
        String[] ids = com.movtery.zalithlauncher.feature.theme.ThemePackageManager.idsForThemes();
        if (styleIndex < 0 || styleIndex >= ids.length) return "";
        return "Cloud Theme " + ids[styleIndex] + ".mp4";
    }
    /** Kept as a compatibility no-op for older call sites. */
    public static void install(Context context) {}
    public static void installAndApplyDefaultOnce(Context context) {}
}
