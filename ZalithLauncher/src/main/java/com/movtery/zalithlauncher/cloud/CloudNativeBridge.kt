package com.movtery.zalithlauncher.cloud

import android.content.Context
import android.content.res.AssetManager

/** Optional native acceleration bridge. Every call has a Kotlin fallback. */
object CloudNativeBridge {
    @Volatile private var loaded = false

    @Synchronized
    fun loadIfAvailable(): Boolean {
        if (loaded) return true
        loaded = runCatching { System.loadLibrary("cloud_native_boost"); true }.getOrDefault(false)
        return loaded
    }

    fun add(a: Long, b: Long): Long =
        if (loadIfAvailable()) runCatching { nativeAdd(a, b) }.getOrElse { a + b } else a + b

    fun fpsCapabilityHint(): Int =
        if (loadIfAvailable()) runCatching { nativeFpsHint() }.getOrDefault(0) else 0

    /** Reads the requested asset natively when possible; Kotlin stream is the fallback. */
    fun warmAsset(context: Context, assetName: String): Boolean {
        if (assetName.isBlank() || assetName.startsWith("/") ||
            assetName.split('/').any { it == ".." || it == "." }) return false
        if (loadIfAvailable()) {
            val nativeResult = runCatching { nativeWarmAsset(context.assets, assetName) }.getOrDefault(false)
            if (nativeResult) return true
        }
        return runCatching {
            context.assets.open(assetName).use { input ->
                val buffer = ByteArray(8192)
                while (input.read(buffer) >= 0) { /* warm the asset page cache */ }
            }
            true
        }.getOrDefault(false)
    }

    fun fnv1a64(bytes: ByteArray): Long {
        if (loadIfAvailable()) return runCatching { nativeFnv1a64(bytes) }.getOrElse { fnvFallback(bytes) }
        return fnvFallback(bytes)
    }

    private fun fnvFallback(bytes: ByteArray): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        for (byte in bytes) { hash = hash xor (byte.toLong() and 0xff); hash *= 0x100000001b3L }
        return hash
    }

    // JNI names/descriptors correspond exactly to this Kotlin object and methods.
    private external fun nativeAdd(a: Long, b: Long): Long
    private external fun nativeFpsHint(): Int
    private external fun nativeWarmAsset(manager: AssetManager, assetName: String): Boolean
    private external fun nativeFnv1a64(bytes: ByteArray): Long
}
