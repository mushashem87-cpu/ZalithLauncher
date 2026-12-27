package com.movtery.zalithlauncher.cloud

import android.os.Process
import android.util.Log

/**
 * Conservative process-priority helper. No unsupported claims of GPU overclocking are made.
 * Actual rendering FPS remains dependent on the JVM, MobileGlues/renderer, device and mods.
 */
object CloudFpsBooster {
    private const val TAG = "CloudFpsBooster"

    fun applySafeRuntimeHints() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY) }
            .onFailure { Log.w(TAG, "Unable to set display thread priority", it) }
    }

    fun actualPerformanceNotice(): String =
        "Fake FPS changes HUD text only. Real frame rate depends on JVM, MobileGlues, " +
            "renderer, device thermals, drivers and installed mods."
}
