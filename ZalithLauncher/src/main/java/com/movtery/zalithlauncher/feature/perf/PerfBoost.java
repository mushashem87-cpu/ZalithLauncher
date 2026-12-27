package com.movtery.zalithlauncher.feature.perf;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;

import com.movtery.zalithlauncher.setting.AllSettings;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * "Smooth Mode" (default ON, switch in Cloud Menu > FPS Boost).
 * Everything here is a request to Android and is wrapped in try/catch: it can never crash the game.
 *  1. highest screen refresh rate of the current resolution (90 / 120 / 144 Hz phones)
 *  2. sustained performance mode only when the user enables it in Video settings (it caps peak clocks)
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
            // Sustained mode caps clocks to delay throttling, so it lowers peak FPS:
            // only the user's own Video setting turns it on, Smooth Mode never forces it.
            setSustained(activity, window, userSustained);
            setRefreshRate(activity, window, on);
            try {
                if (on) {
                    if (!priorityCaptured) {
                        originalUiPriority = Process.getThreadPriority(Process.myTid());
                        priorityCaptured = true;
                    }
                    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY);
                } else if (priorityCaptured) {
                    Process.setThreadPriority(originalUiPriority);
                    priorityCaptured = false;
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }


    // Preserve and restore the calling (launcher UI) thread priority. This does not
    // pin CPU cores or claim to reprioritize Minecraft's separate renderer thread.
    private static int originalUiPriority;
    private static boolean priorityCaptured;
    private static final Map<Window, int[]> ORIGINAL_DISPLAY_PREFERENCES = new WeakHashMap<>();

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
                int[] original;
                synchronized (ORIGINAL_DISPLAY_PREFERENCES) {
                    original = ORIGINAL_DISPLAY_PREFERENCES.remove(window);
                }
                if (original != null) {
                    lp.preferredDisplayModeId = original[0];
                    lp.preferredRefreshRate = Float.intBitsToFloat(original[1]);
                    window.setAttributes(lp);
                }
                return;
            }
            synchronized (ORIGINAL_DISPLAY_PREFERENCES) {
                if (!ORIGINAL_DISPLAY_PREFERENCES.containsKey(window)) {
                    ORIGINAL_DISPLAY_PREFERENCES.put(window, new int[]{
                            lp.preferredDisplayModeId, Float.floatToIntBits(lp.preferredRefreshRate)
                    });
                }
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
