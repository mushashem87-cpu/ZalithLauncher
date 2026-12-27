package com.movtery.zalithlauncher.cloud

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import java.io.File

/** A theme media item discovered in assets/cloud/themes. */
data class CloudThemeAsset(
    val name: String,
    val assetPath: String,
    val extension: String,
    val isVideo: Boolean
)

/**
 * Reads the single canonical theme-assets directory and returns supported files
 * in case-insensitive alphabetical order by filename. APK assets are immutable;
 * invalid extracted cache copies are removed automatically.
 */
object CloudThemeManager {
    const val ASSET_DIRECTORY = "cloud/themes"
    private val supportedExtensions = setOf("png", "jpg", "jpeg", "webp", "mp4")
    private const val MAX_VIDEO_DURATION_MS = 90_000L

    fun load(context: Context): List<CloudThemeAsset> {
        val names = context.assets.list(ASSET_DIRECTORY).orEmpty()
        val result = mutableListOf<CloudThemeAsset>()
        for (name in names.sortedWith(String.CASE_INSENSITIVE_ORDER)) {
            val extension = name.substringAfterLast('.', "").lowercase()
            if (extension !in supportedExtensions) continue
            val path = "$ASSET_DIRECTORY/$name"
            if (name.contains('/') || name == "." || name == "..") continue
            val cacheFile = materialize(context, path) ?: continue
            val valid = if (extension == "mp4") validateVideo(cacheFile) else validateImage(cacheFile)
            if (!valid) {
                cacheFile.delete()
                continue
            }
            result += CloudThemeAsset(name, path, extension, extension == "mp4")
        }
        return result.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    private fun materialize(context: Context, assetPath: String): File? {
        val cacheRoot = File(context.cacheDir, "cloud-themes").apply { mkdirs() }
        val target = File(cacheRoot, assetPath.substringAfterLast('/'))
        return try {
            context.assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            target.takeIf { it.isFile && it.length() > 0L }
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    private fun validateImage(file: File): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth > 0 && options.outHeight > 0
    }

    private fun validateVideo(file: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: return false
            duration in 1L..MAX_VIDEO_DURATION_MS
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }
}
