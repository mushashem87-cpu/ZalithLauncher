package com.movtery.zalithlauncher.cloud

import android.content.Context
import kotlin.random.Random

enum class FakeFpsMode { OFF, FIXED, RANDOM }

data class FakeFpsConfig(
    val mode: FakeFpsMode = FakeFpsMode.OFF,
    val fixed: Int = 1000,
    val minimum: Int = 1200,
    val maximum: Int = 1400
)

object FakeTierManager {
    private const val PREFS = "cloud_fake_display"
    private const val KEY_MODE = "fps_mode"
    private const val KEY_FIXED = "fps_fixed"
    private const val KEY_MIN = "fps_min"
    private const val KEY_MAX = "fps_max"
    private const val KEY_TIER = "fake_tier"

    fun save(context: Context, config: FakeFpsConfig, tier: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, config.mode.name)
            .putInt(KEY_FIXED, config.fixed.coerceAtLeast(1))
            .putInt(KEY_MIN, config.minimum.coerceAtLeast(1))
            .putInt(KEY_MAX, config.maximum.coerceAtLeast(config.minimum.coerceAtLeast(1)))
            .putString(KEY_TIER, tier)
            .apply()
    }

    fun load(context: Context): Pair<FakeFpsConfig, String> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val min = p.getInt(KEY_MIN, 1200).coerceAtLeast(1)
        val max = p.getInt(KEY_MAX, 1400).coerceAtLeast(min)
        val mode = runCatching { FakeFpsMode.valueOf(p.getString(KEY_MODE, "OFF")!!) }
            .getOrDefault(FakeFpsMode.OFF)
        return FakeFpsConfig(mode, p.getInt(KEY_FIXED, 1000).coerceAtLeast(1), min, max) to
            p.getString(KEY_TIER, "Vanilla")!!
    }

    /** Display-only value. It must never be used as a frame-time or renderer input. */
    fun previewHudFps(config: FakeFpsConfig): Int = when (config.mode) {
        FakeFpsMode.OFF -> -1
        FakeFpsMode.FIXED -> config.fixed.coerceAtLeast(1)
        FakeFpsMode.RANDOM -> {
            val low = minOf(config.minimum, config.maximum).coerceAtLeast(1)
            val high = maxOf(config.minimum, config.maximum).coerceAtLeast(low)
            Random.nextLong(low.toLong(), high.toLong() + 1L).toInt()
        }
    }
}
