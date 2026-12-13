package com.movtery.zalithlauncher.feature.perf;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.os.PerformanceHintManager;
import android.os.Process;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;

import com.movtery.zalithlauncher.setting.AllSettings;

/**
 * "Smooth Mode" (default ON, switch in Cloud Menu > FPS Boost).
 * Everything here is a request to Android and is wrapped in try/catch: it can never crash the game.
 *  1. highest screen refresh rate of the current resolution (90 / 120 / 144 Hz phones)
 *  2. sustained performance mode (steady CPU/GPU clocks, less thermal stutter) when the phone supports it
 *  3. high priority for the UI thread
 *  4. unbuffered touch dispatch: camera/touch events arrive at the raw touch rate, not once per frame
 */
public final class PerfBoost {
    private PerfBoost() {
    }

    /** Applies (or removes) the window level boosts. Safe to call many times. */
    public static void apply(Activity activity) {
        try {
            Window window = activity.getWindow();
            boolean on = AllSettings.getSmoothMode().getValue();
            boolean userSustained = AllSettings.getSustainedPerformance().getValue();
            setSustained(activity, window, on || userSustained);
            setRefreshRate(activity, window, on);
            if (on) {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY);
                    pinBigCores(activity);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }


    private static Object sHintSession;

    private static void pinBigCores(Context context) {
        if (Build.VERSION.SDK_INT < 31 || sHintSession != null) return;
        try {
            PerformanceHintManager phm = context.getSystemService(PerformanceHintManager.class);
            if (phm != null) {
                sHintSession = phm.createHintSession(new int[]{Process.myTid()}, 8_333_333L);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Call for the first touch of a gesture (ACTION_DOWN). */
    public static void onTouchDown(Window window, MotionEvent event) {
        try {
            if (AllSettings.getSmoothMode().getValue()) {
                window.getDecorView().requestUnbufferedDispatch(event);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void setSustained(Context context, Window window, boolean enable) {
        try {
            if (enable) {
                PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                if (pm == null || !pm.isSustainedPerformanceModeSupported()) return;
            }
            window.setSustainedPerformanceMode(enable);
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private static void setRefreshRate(Activity activity, Window window, boolean enable) {
        try {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (!enable) {
                if (lp.preferredDisplayModeId != 0 || lp.preferredRefreshRate != 0f) {
                    lp.preferredDisplayModeId = 0;
                    lp.preferredRefreshRate = 0f;
                    window.setAttributes(lp);
                }
                return;
            }
            Display display = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? activity.getDisplay()
                    : activity.getWindowManager().getDefaultDisplay();
            if (display == null) return;
            Display.Mode current = display.getMode();
            Display.Mode best = current;
            for (Display.Mode mode : display.getSupportedModes()) {
                boolean sameSize = mode.getPhysicalWidth() == current.getPhysicalWidth()
                        && mode.getPhysicalHeight() == current.getPhysicalHeight();
                if (sameSize && mode.getRefreshRate() > best.getRefreshRate() + 0.5f) best = mode;
            }
            if (lp.preferredDisplayModeId == best.getModeId()) return;
            lp.preferredDisplayModeId = best.getModeId();
            lp.preferredRefreshRate = best.getRefreshRate();
            window.setAttributes(lp);
        } catch (Throwable ignored) {
        }
    }
}
