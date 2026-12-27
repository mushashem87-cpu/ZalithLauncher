/*
 * Cloud Launcher — pre-flight mod compatibility scan.
 *
 * This is an independent Cloud implementation informed by a review of the feature
 * category and public documentation in Cryogenic Launcher (created by RussoViller).
 * No Cryogenic source code, artwork, branding or mascot assets are copied here.
 * See THIRD_PARTY_NOTICES.md for project attribution and license context.
 */
package com.movtery.zalithlauncher.feature.mod.parser

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.moandjiezana.toml.Toml
import java.io.File
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Finds common mod-loader declared conflicts, duplicate mod IDs, missing required
 * dependencies and a small set of well-known renderer/shader collisions.
 *
 * All findings are advisory. This class never edits, disables, moves or deletes a mod,
 * and it never prevents the normal launch flow from continuing.
 */
object ModCompatibilityScanner {
    enum class Severity { WARNING, HIGH }

    data class Finding(
        val severity: Severity,
        val title: String,
        val detail: String
    )

    private data class Rule(
        val sourceId: String,
        val targetId: String,
        val range: String,
        val hard: Boolean,
        val mavenRange: Boolean = false
    )

    private data class Dependency(
        val sourceId: String,
        val targetId: String,
        val range: String
    )

    private data class Manifest(
        val rules: List<Rule> = emptyList(),
        val dependencies: List<Dependency> = emptyList()
    )

    private data class KnownFamily(val name: String, val members: Map<String, String>)

    private val ignoredIds = setOf(
        "minecraft", "java", "fabricloader", "fabric-loader", "quilt_loader",
        "forge", "neoforge", "fml", "javafml", "lowcodefml", "mixinextras"
    )

    // One alias means two IDs are companions rather than competing implementations.
    private val knownFamilies = listOf(
        KnownFamily("render engine", mapOf(
            "sodium" to "sodium", "embeddium" to "embeddium", "rubidium" to "rubidium",
            "magnesium" to "magnesium", "optifine" to "optifine", "optifabric" to "optifine"
        )),
        KnownFamily("shader engine", mapOf(
            "iris" to "iris", "oculus" to "oculus", "optifine" to "optifine", "optifabric" to "optifine"
        ))
    )

    /** Safe entry point for one-off callers and tests. */
    @JvmStatic
    fun scan(modInfoList: List<ModInfo>): List<Finding> = scanInternalSafely(modInfoList)

    /**
     * Cached scan for the launch path. It fingerprints the installed mod archives and
     * reuses findings while that exact set of files remains unchanged. This avoids
     * reopening every mod JAR on every game launch.
     */
    @JvmStatic
    fun scan(modInfoList: List<ModInfo>, cacheFile: File): List<Finding> {
        if (modInfoList.isEmpty()) return emptyList()
        return runCatching {
            val fingerprint = fingerprint(modInfoList)
            readCached(cacheFile, fingerprint)?.let { return it }
            val findings = scanInternalSafely(modInfoList)
            writeCached(cacheFile, fingerprint, findings)
            findings
        }.getOrElse { scanInternalSafely(modInfoList) }
    }

    private fun scanInternalSafely(modInfoList: List<ModInfo>): List<Finding> {
        if (modInfoList.isEmpty()) return emptyList()
        return runCatching { scanInternal(modInfoList) }.getOrElse { emptyList() }
    }

    private fun fingerprint(modInfoList: List<ModInfo>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        modInfoList.asSequence()
            .filter { it.file.isFile }
            .sortedBy { it.file.absolutePath }
            .forEach { mod ->
                val file = mod.file
                digest.update(file.absolutePath.toByteArray(StandardCharsets.UTF_8))
                digest.update(0)
                digest.update(file.length().toString().toByteArray(StandardCharsets.UTF_8))
                digest.update(0)
                digest.update(file.lastModified().toString().toByteArray(StandardCharsets.UTF_8))
                digest.update(0)
            }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readCached(cacheFile: File, fingerprint: String): List<Finding>? = runCatching {
        if (!cacheFile.isFile || cacheFile.length() <= 0L) return null
        val root = cacheFile.inputStream().bufferedReader(StandardCharsets.UTF_8).use {
            JsonParser.parseReader(it).asJsonObject
        }
        if (root.stringOr("fingerprint", "") != fingerprint) return null
        val rows = root.getAsJsonArray("findings") ?: return null
        rows.mapNotNull { element ->
            if (!element.isJsonObject) return@mapNotNull null
            val row = element.asJsonObject
            val severity = runCatching { Severity.valueOf(row.stringOr("severity", "WARNING")) }
                .getOrDefault(Severity.WARNING)
            Finding(severity, row.stringOr("title", "Compatibility notice"), row.stringOr("detail", ""))
        }.take(18)
    }.getOrNull()

    private fun writeCached(cacheFile: File, fingerprint: String, findings: List<Finding>) {
        runCatching {
            val parent = cacheFile.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs()) return
            val root = JsonObject().apply {
                addProperty("fingerprint", fingerprint)
                add("findings", com.google.gson.JsonArray().apply {
                    findings.forEach { finding ->
                        add(JsonObject().apply {
                            addProperty("severity", finding.severity.name)
                            addProperty("title", finding.title)
                            addProperty("detail", finding.detail)
                        })
                    }
                })
            }
            val temp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            OutputStreamWriter(temp.outputStream(), StandardCharsets.UTF_8).use { writer ->
                writer.write(root.toString())
                writer.flush()
            }
            if (!temp.renameTo(cacheFile)) {
                cacheFile.writeText(root.toString(), StandardCharsets.UTF_8)
                //noinspection ResultOfMethodCallIgnored
                temp.delete()
            }
        }
    }

    private fun scanInternal(mods: List<ModInfo>): List<Finding> {
        val findings = mutableListOf<Finding>()
        val normalized = mods.filter { it.file.isFile && it.id.isNotBlank() }
            .distinctBy { it.file.absolutePath }
        if (normalized.isEmpty()) return emptyList()

        // A single installed mod can still be missing a required dependency, so do not
        // short-circuit until after its manifest has been inspected.
        val byId = normalized.groupBy { it.id.trim().lowercase(Locale.ROOT) }
        byId.filterKeys { it !in ignoredIds }.forEach { (id, duplicates) ->
            if (duplicates.size > 1) {
                findings += Finding(
                    Severity.HIGH,
                    "Duplicate mod installed",
                    "${id} is present in more than one JAR: ${duplicates.joinToString { it.file.name }}. Keep one copy after checking which version your pack requires."
                )
            }
        }

        knownFamilies.forEach { family ->
            val present = normalized.mapNotNull { mod ->
                val id = mod.id.trim().lowercase(Locale.ROOT)
                family.members[id]?.let { alias -> alias to mod }
            }.distinctBy { it.second.file.absolutePath }
            val implementations = present.map { it.first }.distinct()
            if (implementations.size > 1) {
                val files = present.joinToString { "${it.second.name} (${it.second.file.name})" }
                findings += Finding(
                    Severity.HIGH,
                    "Possible ${family.name} collision",
                    "Multiple ${family.name} implementations are installed: $files. These mods can replace the same game subsystem; verify that your exact loader and versions support this combination."
                )
            }
        }

        val manifests = normalized.associate { mod -> mod.file.absolutePath to readManifest(mod) }
        val seenRules = HashSet<String>()
        normalized.forEach { source ->
            val sourceId = source.id.trim().lowercase(Locale.ROOT)
            val manifest = manifests[source.file.absolutePath] ?: return@forEach

            manifest.rules.forEach ruleLoop@ { rule ->
                if (rule.targetId in ignoredIds || rule.targetId == sourceId) return@ruleLoop
                val targets = byId[rule.targetId].orEmpty().filter { target ->
                    target.file != source.file && versionMatches(target.version, rule.range, rule.mavenRange)
                }
                targets.forEach { target ->
                    val key = listOf(source.file.name, target.file.name, rule.targetId, rule.hard.toString()).sorted().joinToString("|")
                    if (seenRules.add(key)) {
                        findings += Finding(
                            if (rule.hard) Severity.HIGH else Severity.WARNING,
                            if (rule.hard) "Declared mod incompatibility" else "Declared mod warning",
                            "${source.name} declares ${if (rule.hard) "an incompatibility" else "a conflict warning"} with ${target.name} (${target.version}). The rule came from the mod's own metadata; launch is still allowed."
                        )
                    }
                }
            }

            manifest.dependencies.forEach dependencyLoop@ { dependency ->
                val targetId = dependency.targetId
                if (targetId in ignoredIds || targetId == sourceId) return@dependencyLoop
                val installed = byId[targetId].orEmpty().any { target ->
                    versionMatches(target.version, dependency.range, dependency.range.startsWith("[") || dependency.range.startsWith("("))
                }
                if (!installed) {
                    val key = "missing|$sourceId|$targetId"
                    if (seenRules.add(key)) {
                        findings += Finding(
                            Severity.HIGH,
                            "Required dependency not detected",
                            "${source.name} declares a required dependency on '$targetId' (${dependency.range}), but no matching installed mod was found."
                        )
                    }
                }
            }
        }

        return findings.distinctBy { it.title + "|" + it.detail }.take(18)
    }

    private fun readManifest(mod: ModInfo): Manifest {
        val file = mod.file
        return runCatching {
            ZipFile(file).use { zip ->
                val fabric = zip.getEntry("fabric.mod.json")
                if (fabric != null) {
                    val json = zip.getInputStream(fabric).bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
                    return@use readFabric(mod.id, json)
                }
                val quilt = zip.getEntry("quilt.mod.json")
                if (quilt != null) {
                    val json = zip.getInputStream(quilt).bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
                    return@use readQuilt(mod.id, json)
                }
                val forge = zip.getEntry("META-INF/neoforge.mods.toml") ?: zip.getEntry("META-INF/mods.toml")
                if (forge != null) {
                    val text = zip.getInputStream(forge).bufferedReader().use { it.readText() }
                    return@use readForge(mod.id, text)
                }
                Manifest()
            }
        }.getOrDefault(Manifest())
    }

    private fun readFabric(defaultId: String, json: JsonObject): Manifest {
        val source = json.stringOr("id", defaultId).lowercase(Locale.ROOT)
        val rules = mutableListOf<Rule>()
        readStringRules(json.get("breaks"), source, hard = true, into = rules)
        readStringRules(json.get("conflicts"), source, hard = false, into = rules)
        val dependencies = json.getAsJsonObject("depends")?.entrySet()?.mapNotNull { (id, range) ->
            if (id.lowercase(Locale.ROOT) in ignoredIds) null
            else Dependency(source, id.lowercase(Locale.ROOT), rangeAsString(range))
        }.orEmpty()
        return Manifest(rules, dependencies)
    }

    private fun readQuilt(defaultId: String, root: JsonObject): Manifest {
        val loader = root.getAsJsonObject("quilt_loader") ?: return Manifest()
        val source = loader.stringOr("id", defaultId).substringAfter(':').lowercase(Locale.ROOT)
        val rules = mutableListOf<Rule>()
        readQuiltRules(loader.get("breaks"), source, rules)
        val dependencies = loader.getAsJsonArray("depends")?.mapNotNull { element ->
            if (!element.isJsonObject) return@mapNotNull null
            val entry = element.asJsonObject
            if (entry.get("optional")?.asBoolean == true) return@mapNotNull null
            val id = entry.stringOr("id", "").substringAfter(':').lowercase(Locale.ROOT)
            if (id.isBlank() || id in ignoredIds) null
            else Dependency(source, id, rangeAsString(entry.get("versions")))
        }.orEmpty()
        return Manifest(rules, dependencies)
    }

    private fun readForge(sourceId: String, content: String): Manifest {
        val root = Toml().read(content).toMap()
        val dependencies = root["dependencies"] as? Map<*, *> ?: return Manifest()
        val rules = mutableListOf<Rule>()
        val required = mutableListOf<Dependency>()
        dependencies.values.forEach { value ->
            (value as? List<*>)?.forEach dependencyEntry@ { row ->
                val entry = row as? Map<*, *> ?: return@dependencyEntry
                val target = (entry["modId"] as? String)?.lowercase(Locale.ROOT) ?: return@dependencyEntry
                if (target in ignoredIds) return@dependencyEntry
                val range = entry["versionRange"] as? String ?: "*"
                when ((entry["type"] as? String)?.lowercase(Locale.ROOT)) {
                    "required" -> required += Dependency(sourceId.lowercase(Locale.ROOT), target, range)
                    "incompatible" -> rules += Rule(sourceId.lowercase(Locale.ROOT), target, range, hard = true, mavenRange = true)
                    "discouraged" -> rules += Rule(sourceId.lowercase(Locale.ROOT), target, range, hard = false, mavenRange = true)
                    else -> if (entry["mandatory"] == true) required += Dependency(sourceId.lowercase(Locale.ROOT), target, range)
                }
            }
        }
        return Manifest(rules, required)
    }

    private fun readStringRules(element: JsonElement?, source: String, hard: Boolean, into: MutableList<Rule>) {
        val obj = element?.takeIf { it.isJsonObject }?.asJsonObject ?: return
        obj.entrySet().forEach { (target, value) ->
            into += Rule(source, target.lowercase(Locale.ROOT), rangeAsString(value), hard)
        }
    }

    private fun readQuiltRules(element: JsonElement?, source: String, into: MutableList<Rule>) {
        val list = when {
            element == null -> emptyList()
            element.isJsonArray -> element.asJsonArray.toList()
            else -> listOf(element)
        }
        list.forEach rowEntry@ { row ->
            when {
                row.isJsonPrimitive -> {
                    val id = row.asString.substringAfter(':').lowercase(Locale.ROOT)
                    if (id.isNotBlank()) into += Rule(source, id, "*", hard = true)
                }
                row.isJsonObject -> {
                    val obj = row.asJsonObject
                    val id = obj.stringOr("id", "").substringAfter(':').lowercase(Locale.ROOT)
                    if (id.isNotBlank()) into += Rule(source, id, rangeAsString(obj.get("versions")), hard = true)
                }
            }
        }
    }

    private fun rangeAsString(value: JsonElement?): String = when {
        value == null || value.isJsonNull -> "*"
        value.isJsonArray -> value.asJsonArray.joinToString("||") { runCatching { it.asString }.getOrDefault("*") }
        value.isJsonPrimitive -> runCatching { value.asString }.getOrDefault("*")
        else -> "*"
    }

    private fun JsonObject.stringOr(key: String, fallback: String): String =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive }?.asString }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback

    private fun versionMatches(version: String, rawRange: String, maven: Boolean): Boolean {
        val range = rawRange.trim()
        if (range.isBlank() || range == "*") return true
        if (version.isBlank() || version.contains("\${")) return false
        return runCatching {
            if (maven) mavenRangeMatches(version, range)
            else range.split("||").any { alternative -> semverRangeMatches(version, alternative.trim()) }
        }.getOrDefault(false)
    }

    private fun semverRangeMatches(version: String, range: String): Boolean {
        if (range.isBlank() || range == "*") return true
        return range.split(Regex("\\s+")).filter { it.isNotBlank() }.all { token ->
            when {
                token.startsWith(">=") -> compareVersion(version, token.drop(2)) >= 0
                token.startsWith("<=") -> compareVersion(version, token.drop(2)) <= 0
                token.startsWith(">") -> compareVersion(version, token.drop(1)) > 0
                token.startsWith("<") -> compareVersion(version, token.drop(1)) < 0
                token.startsWith("=") -> compareVersion(version, token.drop(1)) == 0
                token.startsWith("~") -> {
                    val base = token.drop(1)
                    val parts = versionNumbers(base)
                    val upper = if (parts.size > 1) "${parts[0]}.${parts[1] + 1}" else "${(parts.firstOrNull() ?: 0) + 1}"
                    compareVersion(version, base) >= 0 && compareVersion(version, upper) < 0
                }
                token.startsWith("^") -> {
                    val base = token.drop(1)
                    val major = versionNumbers(base).firstOrNull() ?: 0
                    compareVersion(version, base) >= 0 && compareVersion(version, "${major + 1}") < 0
                }
                token.endsWith(".x", true) || token.endsWith(".*") -> {
                    val prefix = token.dropLast(2)
                    version == prefix || version.startsWith("$prefix.")
                }
                else -> compareVersion(version, token) == 0
            }
        }
    }

    private fun mavenRangeMatches(version: String, range: String): Boolean {
        if (!range.startsWith("[") && !range.startsWith("(")) return compareVersion(version, range) >= 0
        if (!(range.endsWith("]") || range.endsWith(")")) || range.length < 2) return false
        val bounds = range.substring(1, range.length - 1).split(',', limit = 2)
        if (bounds.size == 1) return compareVersion(version, bounds[0].trim()) == 0
        val lower = bounds[0].trim()
        val upper = bounds[1].trim()
        val lowerOk = lower.isBlank() || compareVersion(version, lower).let { if (range.first() == '[') it >= 0 else it > 0 }
        val upperOk = upper.isBlank() || compareVersion(version, upper).let { if (range.last() == ']') it <= 0 else it < 0 }
        return lowerOk && upperOk
    }

    private fun versionNumbers(value: String): List<Int> =
        Regex("\\d+").findAll(value.substringBefore('-').substringBefore('+')).mapNotNull { it.value.toIntOrNull() }.toList()

    private fun compareVersion(left: String, right: String): Int {
        val a = Regex("\\d+|[A-Za-z]+").findAll(left.substringBefore('+')).map { it.value }.toList()
        val b = Regex("\\d+|[A-Za-z]+").findAll(right.substringBefore('+')).map { it.value }.toList()
        for (index in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrNull(index) ?: "0"
            val y = b.getOrNull(index) ?: "0"
            val nx = x.toIntOrNull()
            val ny = y.toIntOrNull()
            val result = if (nx != null && ny != null) nx.compareTo(ny) else x.lowercase(Locale.ROOT).compareTo(y.lowercase(Locale.ROOT))
            if (result != 0) return result
        }
        return 0
    }
}
