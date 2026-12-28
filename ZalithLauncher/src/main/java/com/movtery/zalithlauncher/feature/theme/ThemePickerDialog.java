package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;

/** Legacy dialog removed. Redirects directly to the full-bleed 3D ThemeRing. */
public final class ThemePickerDialog {
    private ThemePickerDialog() {}

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        ThemeRing.show(activity, () -> {});
    }
}
