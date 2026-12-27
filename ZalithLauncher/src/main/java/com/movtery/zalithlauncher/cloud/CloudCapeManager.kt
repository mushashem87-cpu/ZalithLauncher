package com.movtery.zalithlauncher.cloud

import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import org.json.JSONArray
import java.io.File

data class CloudCape(
    val id: String,
    val title: String,
    val image: String,
    val video: String?,
    val accent: String,
    val cachedImage: File,
    val cachedVideo: File?,
    val videoDurationMs: Long?
)

data class CapeValidationReport(
    val capes: List<CloudCape>,
    val removedFiles: List<String>,
    val errors: List<String>
)

object CloudCapeManager {
    private const val CATALOG = "cloud/capes/capes_catalog.json"
    const val MAX_VIDEO_DURATION_MS = 90_000L

    /** Compatibility entry point: returns only entries whose media passed validation. */
    fun load(context: Context): List<CloudCape> = scanAndPrune(context).capes

    /** Assets are immutable inside an APK; invalid materialized cache copies are deleted. */
    fun scanAndPrune(context: Context): CapeValidationReport {
        val removed = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val valid = mutableListOf<CloudCape>()
        val root = File(context.cacheDir, "cloud-capes").apply { mkdirs() }
        val array = JSONArray(context.assets.open(CATALOG).bufferedReader().use { it.readText() })

        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val id = item.optString("id")
            val imagePath = item.optString("image")
            val videoPath = item.optString("video").takeIf { it.isNotBlank() && it != "null" }
            var imageFile: File? = null
            var videoFile: File? = null
            var duration: Long? = null
            try {
                require(id.isNotBlank() && safeAssetPath(imagePath)) { "Invalid cape/image path" }
                imageFile = materialize(context, imagePath, root)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Corrupt PNG: $imagePath" }

                if (videoPath != null) {
                    require(safeAssetPath(videoPath) && videoPath.endsWith(".mp4", true)) {
                        "Invalid MP4 path: $videoPath"
                    }
                    videoFile = materialize(context, videoPath, root)
                    val measuredDuration = readDuration(videoFile)
                    duration = measuredDuration
                    require(measuredDuration in 1L..MAX_VIDEO_DURATION_MS) {
                        "MP4 duration invalid or exceeds 90 seconds: $videoPath ($measuredDuration ms)"
                    }
                }
                valid += CloudCape(
                    id, item.optString("title", id), imagePath, videoPath,
                    item.optString("accent", "#A52A45"), imageFile, videoFile, duration
                )
            } catch (failure: Throwable) {
                imageFile?.let { if (it.exists() && it.delete()) removed += it.name }
                videoFile?.let { if (it.exists() && it.delete()) removed += it.name }
                errors += "$id: ${failure.message ?: "invalid media"}"
            }
        }

        // Remove orphaned managed cache files, including remnants from previous scans.
        val referenced = valid.flatMap { listOfNotNull(it.cachedImage, it.cachedVideo) }.map { it.canonicalFile }.toSet()
        root.listFiles()?.filter { it.isFile && it.canonicalFile !in referenced }?.forEach {
            if (it.delete()) removed += it.name
        }
        return CapeValidationReport(valid, removed.distinct(), errors)
    }

    private fun safeAssetPath(path: String): Boolean =
        path.isNotBlank() && !path.startsWith('/') && path.split('/').none { it == ".." || it == "." }

    private fun materialize(context: Context, assetPath: String, directory: File): File {
        val target = File(directory, assetPath.substringAfterLast('/'))
        val temporary = File(directory, target.name + ".tmp")
        context.assets.open(assetPath).use { input -> temporary.outputStream().use { output -> input.copyTo(output) } }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        require(target.isFile && target.length() > 0L) { "Empty or unreadable asset: $assetPath" }
        return target
    }

    private fun readDuration(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: error("Cannot read MP4 duration")
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun isDarkTheme(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun themedSurface(context: Context): Int =
        if (isDarkTheme(context)) 0xFF21151A.toInt() else 0xFFFFF7F8.toInt()
}
