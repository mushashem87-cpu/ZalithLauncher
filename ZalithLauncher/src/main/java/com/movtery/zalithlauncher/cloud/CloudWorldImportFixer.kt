package com.movtery.zalithlauncher.cloud

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

object CloudWorldImportFixer {
    // Defensive limits for untrusted world archives (including ZIP-bomb protection).
    private const val MAX_ARCHIVE_BYTES = 512L * 1024L * 1024L
    private const val MAX_EXTRACTED_BYTES = 1024L * 1024L * 1024L
    private const val MAX_ENTRIES = 100_000

    data class ImportResult(val directory: File, val levelDat: File)
    data class WorldRepairReport(
        val repaired: List<String>,
        val alreadyValid: List<String>,
        val skipped: List<String>
    ) {
        fun asText(): String = buildString {
            appendLine("World scan report")
            appendLine("Repaired: ${repaired.size}")
            repaired.forEach { appendLine("  + $it") }
            appendLine("Already valid: ${alreadyValid.size}")
            alreadyValid.forEach { appendLine("  = $it") }
            appendLine("Skipped: ${skipped.size}")
            skipped.forEach { appendLine("  ! $it") }
        }
    }

    /**
     * Imports a world ZIP without trusting entry paths. Finds level.dat at any depth.
     * Destination is the supplied Minecraft saves directory.
     */
    fun importZip(zip: File, savesDir: File): ImportResult {
        require(zip.isFile) { "World archive does not exist" }
        require(zip.length() in 1L..MAX_ARCHIVE_BYTES) { "World archive is empty or exceeds 512 MB" }
        require(savesDir.exists() || savesDir.mkdirs()) { "Cannot create saves directory" }
        val canonicalRoot = savesDir.canonicalFile
        val staging = File(canonicalRoot, ".cloud-import-${System.nanoTime()}")
        require(staging.mkdirs()) { "Cannot create staging directory" }

        try {
            ZipFile(zip).use { archive ->
                val entries = archive.entries()
                val seen = HashSet<String>()
                var entryCount = 0
                var extractedBytes = 0L
                val buffer = ByteArray(32 * 1024)
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) { "World archive contains too many entries" }

                    val normalized = entry.name.replace('\\', '/')
                    require(normalized.isNotBlank() && !normalized.startsWith("/") &&
                        !Regex("^[A-Za-z]:").containsMatchIn(normalized)) {
                        "Absolute or empty ZIP path rejected"
                    }
                    val parts = normalized.split('/').filter { it.isNotEmpty() }
                    require(parts.isNotEmpty() && parts.none { it == "." || it == ".." }) {
                        "ZIP traversal rejected"
                    }
                    val relative = parts.joinToString("/")
                    require(seen.add(relative)) { "Duplicate ZIP entry rejected: $relative" }

                    val out = File(staging, parts.joinToString(File.separator)).canonicalFile
                    require(out.toPath().startsWith(staging.canonicalFile.toPath())) { "ZIP Slip rejected" }
                    if (entry.isDirectory) {
                        require(out.isDirectory || out.mkdirs()) { "Cannot create directory" }
                    } else {
                        require(entry.size <= MAX_EXTRACTED_BYTES) { "ZIP entry is too large" }
                        out.parentFile?.let { require(it.isDirectory || it.mkdirs()) { "Cannot create directory" } }
                        require(!out.exists()) { "ZIP entry would overwrite another entry" }
                        archive.getInputStream(entry).use { input ->
                            FileOutputStream(out).use { output ->
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    if (count == 0) continue
                                    extractedBytes += count
                                    require(extractedBytes <= MAX_EXTRACTED_BYTES) {
                                        "Expanded world archive exceeds 1 GB"
                                    }
                                    output.write(buffer, 0, count)
                                }
                                output.fd.sync()
                            }
                        }
                    }
                }
            }

            val levels = staging.walkTopDown().filter {
                it.isFile && it.name.equals("level.dat", ignoreCase = true) && it.length() > 0L
            }.take(2).toList()
            require(levels.size == 1) {
                if (levels.isEmpty()) "No level.dat found in archive"
                else "Archive contains multiple worlds; import one world ZIP at a time"
            }
            val level = levels.single()
            val worldRoot = level.parentFile ?: error("Invalid level.dat location")
            val baseName = if (worldRoot == staging) {
                zip.nameWithoutExtension.ifBlank { "Imported World" }
            } else {
                worldRoot.name.ifBlank { "Imported World" }
            }
            val destination = uniqueDirectory(canonicalRoot, baseName)
            worldRoot.copyRecursively(destination, overwrite = false)
            val copiedLevel = File(destination, level.relativeTo(worldRoot).path)
            require(copiedLevel.isFile && copiedLevel.length() > 0L) {
                "Imported world is missing a valid level.dat"
            }
            return ImportResult(destination, copiedLevel)
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Backwards-compatible listing of world folders with a level.dat somewhere below. */
    fun repairExistingWorlds(savesDir: File): List<File> =
        quickRepairReport(savesDir).let { report ->
            (report.repaired + report.alreadyValid).map { File(savesDir, it) }
        }

    /** Fast scan plus conservative repair of worlds nested one directory too deep. */
    fun quickRepairReport(savesDir: File): WorldRepairReport {
        if (!savesDir.isDirectory) return WorldRepairReport(emptyList(), emptyList(), listOf("saves/ directory missing"))
        val repaired = mutableListOf<String>()
        val valid = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        savesDir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".cloud-import-") }?.forEach { world ->
            val rootLevel = File(world, "level.dat")
            if (rootLevel.isFile && rootLevel.length() > 0L) {
                valid += world.name
                return@forEach
            }
            val candidates = world.walkTopDown().filter { it.isFile && it.name.equals("level.dat", true) && it.length() > 0L }.toList()
            if (candidates.size != 1) {
                skipped += "${world.name}: ${if (candidates.isEmpty()) "level.dat missing" else "multiple nested level.dat files"}"
                return@forEach
            }
            val nestedRoot = candidates.single().parentFile ?: run {
                skipped += "${world.name}: invalid level.dat parent"; return@forEach
            }
            if (nestedRoot == world) { skipped += "${world.name}: unreadable level.dat"; return@forEach }
            val children = nestedRoot.listFiles()
            if (children.isNullOrEmpty() || children.any { File(world, it.name).exists() }) {
                skipped += "${world.name}: flattening would overwrite existing files"
                return@forEach
            }
            val moved = mutableListOf<Pair<File, File>>()
            var success = true
            for (child in children) {
                val target = File(world, child.name)
                if (target.exists() || !child.renameTo(target)) {
                    success = false
                    break
                }
                moved += child to target
            }
            if (success && rootLevel.isFile) {
                runCatching { nestedRoot.delete() }
                repaired += world.name
            } else {
                // Roll back already moved children so a failed repair never leaves a half-flattened world.
                moved.asReversed().forEach { (source, target) ->
                    if (target.exists() && !source.exists()) target.renameTo(source)
                }
                skipped += "${world.name}: repair could not be completed safely"
            }
        }
        return WorldRepairReport(repaired, valid, skipped)
    }

    private fun uniqueDirectory(parent: File, requested: String): File {
        val safe = requested.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "World" }
        var candidate = File(parent, safe)
        var suffix = 2
        while (candidate.exists()) candidate = File(parent, "$safe ($suffix)").also { suffix++ }
        return candidate
    }
}
