package com.movtery.zalithlauncher.feature.fpsboost;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * "FPS Boost": rewrites the speed-related lines of Minecraft's options.txt before the game starts.
 *
 * - Only keys that already exist in options.txt are changed (so versions with different option formats stay safe).
 * - The ORIGINAL values of the changed keys are saved once in options.txt.cloud_backup,
 *   so "Off" can put exactly those values back without touching anything else the player changed.
 * - Minecraft rewrites options.txt when it closes, so changes only take effect on the NEXT launch.
 */
public final class FpsBoost {
    public static final int OFF = 0;
    public static final int BATTERY = 1;
    public static final int BALANCED = 2;
    public static final int MAX_FPS = 3;

    private static final String BACKUP_NAME = "options.txt.cloud_backup";

    private FpsBoost() {
    }

    /** Called once per game launch, BEFORE the game starts. Never throws. */
    public static void applyForLaunch(File gameDir, int preset) {
        try {
            File options = new File(gameDir, "options.txt");
            File backup = new File(gameDir, BACKUP_NAME);
            if (preset == OFF) {
                if (backup.exists()) restore(options, backup);
                restoreAuxiliaryConfig(gameDir, "sodium-options.json");
                restoreAuxiliaryConfig(gameDir, "immediatelyfast.json");
                return;
            }
            if (!options.exists()) return; // needs one earlier launch so the game has written its options
            apply(options, backup, preset);
        } catch (Exception ignored) {
        }
    }

    private static Map<String, String> presetValues(int preset) {
        // value kinds: plain numbers/bools are written as is; special keys are adapted to the file's own style
        Map<String, String> m = new LinkedHashMap<>();
        switch (preset) {
            case BATTERY:
                m.put("renderDistance", "6");
                m.put("simulationDistance", "5");
                m.put("graphicsMode", "0");
                m.put("fancyGraphics", "false");
                m.put("particles", "2");
                m.put("renderClouds", "off");
                m.put("biomeBlendRadius", "0");
                m.put("entityDistanceScaling", "0.5");
                m.put("enableVsync", "true");
                m.put("maxFps", "60");
                m.put("ambientOcclusion", "off");
                m.put("mipmapLevels", "0");
                m.put("entityShadows", "false");
                m.put("showAutosaveIndicator", "false");
                m.put("improvedTransparency", "false");
                m.put("cutoutLeaves", "false");
                break;
            case MAX_FPS:
                m.put("renderDistance", "4");
                m.put("simulationDistance", "4");
                m.put("graphicsMode", "0");
                m.put("fancyGraphics", "false");
                m.put("particles", "2");
                m.put("renderClouds", "off");
                m.put("biomeBlendRadius", "0");
                m.put("entityDistanceScaling", "0.5");
                m.put("enableVsync", "false");
                m.put("maxFps", "260");
                m.put("ambientOcclusion", "off");
                m.put("mipmapLevels", "0");
                m.put("entityShadows", "false");
                m.put("showAutosaveIndicator", "false");
                m.put("improvedTransparency", "false");
                m.put("cutoutLeaves", "false");
                break;
            case BALANCED:
            default:
                m.put("renderDistance", "8");
                m.put("simulationDistance", "6");
                m.put("graphicsMode", "0");
                m.put("fancyGraphics", "false");
                m.put("particles", "1");
                m.put("renderClouds", "fast");
                m.put("biomeBlendRadius", "1");
                m.put("entityDistanceScaling", "0.75");
                m.put("enableVsync", "false");
                m.put("maxFps", "120");
                m.put("ambientOcclusion", "off");
                m.put("mipmapLevels", "2");
                m.put("entityShadows", "false");
                m.put("showAutosaveIndicator", "false");
                m.put("improvedTransparency", "false");
                m.put("cutoutLeaves", "false");
                break;
        }
        return m;
    }

    private static List<String> readLines(File f) throws IOException {
        return new ArrayList<>(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8));
    }

    private static void writeLines(File f, List<String> lines) throws IOException {
        Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
    }

    private static String keyOf(String line) {
        int i = line.indexOf(':');
        return i < 0 ? null : line.substring(0, i);
    }

    private static String valueOf(String line) {
        int i = line.indexOf(':');
        return i < 0 ? "" : line.substring(i + 1);
    }

    /** Converts our neutral value to the style this options.txt already uses for that key. */
    private static String adapt(String key, String wanted, String existing) {
        boolean existingIsBool = existing.equals("true") || existing.equals("false");
        if (key.equals("renderClouds")) {
            // newer: "true"/"false"/"fast" with quotes, older: true/false
            String v = wanted.equals("off") ? "false" : wanted.equals("fast") ? "fast" : "true";
            if (existing.startsWith("\"")) return "\"" + v + "\"";
            return v.equals("fast") ? "true" : v; // old format has no "fast"
        }
        if (key.equals("ambientOcclusion")) {
            if (wanted.equals("off")) return existingIsBool ? "false" : "0";
            return existingIsBool ? "true" : "2";
        }
        return wanted;
    }

    private static void apply(File options, File backup, int preset) throws IOException {
        List<String> lines = readLines(options);
        Map<String, String> wanted = presetValues(preset);

        // 1) Save the original values once (never overwrite an existing backup)
        if (!backup.exists()) {
            List<String> saved = new ArrayList<>();
            for (String line : lines) {
                String key = keyOf(line);
                if (key != null && wanted.containsKey(key)) saved.add(key + ":" + valueOf(line));
            }
            writeLines(backup, saved);
        }

        // 2) Rewrite only the keys that already exist
        boolean changed = false;
        for (int i = 0; i < lines.size(); i++) {
            String key = keyOf(lines.get(i));
            if (key == null || !wanted.containsKey(key)) continue;
            String newValue = adapt(key, wanted.get(key), valueOf(lines.get(i)));
            String newLine = key + ":" + newValue;
            if (!newLine.equals(lines.get(i))) {
                lines.set(i, newLine);
                changed = true;
            }
        }
        if (changed) writeLines(options, lines);
        tuneSodiumOptions(options.getParentFile());
        tuneImmediatelyFast(options.getParentFile());
    }


    private static File configFile(File gameDir, String name) {
        return new File(new File(gameDir, "config"), name);
    }

    private static void backupConfigOnce(File file) {
        try {
            File backup = new File(file.getParentFile(), file.getName() + ".cloud_backup");
            if (!backup.exists() && file.isFile()) {
                java.nio.file.Files.copy(file.toPath(), backup.toPath());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void restoreAuxiliaryConfig(File gameDir, String name) {
        try {
            File file = configFile(gameDir, name);
            File backup = new File(file.getParentFile(), file.getName() + ".cloud_backup");
            if (!backup.isFile() || !file.isFile()) return;

            org.json.JSONObject original = new org.json.JSONObject(
                    new String(java.nio.file.Files.readAllBytes(backup.toPath()), StandardCharsets.UTF_8));
            org.json.JSONObject current = new org.json.JSONObject(
                    new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));

            if ("sodium-options.json".equals(name)) {
                restoreNestedKeys(current, original, "quality", new String[]{
                        "weather_quality", "leaves_quality", "enable_vignette", "cloud_quality"
                });
                restoreNestedKeys(current, original, "performance", new String[]{
                        "use_block_face_culling", "use_fog_occlusion", "use_entity_culling",
                        "animate_only_visible_textures", "use_no_error_g_l_context", "always_defer_chunk_updates"
                });
            } else if ("immediatelyfast.json".equals(name)) {
                restoreKeys(current, original, new String[]{
                        "font_atlas_resizing", "map_atlas_generation", "hud_batching",
                        "fast_text_lookup", "fast_buffer_upload"
                });
            }

            // Preserve every unrelated setting the user or another mod changed while the preset was active.
            writeJsonAtomically(file, current);
            //noinspection ResultOfMethodCallIgnored
            backup.delete();
        } catch (Throwable ignored) {
            // Keep the backup on disk when parsing/writing fails so the user's original settings remain recoverable.
        }
    }

    private static void restoreNestedKeys(org.json.JSONObject current, org.json.JSONObject original,
                                          String objectKey, String[] keys) throws Exception {
        org.json.JSONObject currentChild = current.optJSONObject(objectKey);
        org.json.JSONObject originalChild = original.optJSONObject(objectKey);
        if (currentChild == null || originalChild == null) return;
        restoreKeys(currentChild, originalChild, keys);
    }

    private static void restoreKeys(org.json.JSONObject current, org.json.JSONObject original,
                                    String[] keys) throws Exception {
        for (String key : keys) {
            if (original.has(key)) current.put(key, original.get(key));
        }
    }

    private static void writeJsonAtomically(File file, org.json.JSONObject root) throws Exception {
        File temp = new File(file.getParentFile(), file.getName() + ".cloud_tmp");
        java.nio.file.Files.write(temp.toPath(), root.toString(2).getBytes(StandardCharsets.UTF_8));
        try {
            java.nio.file.Files.move(temp.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception ignored) {
            java.nio.file.Files.move(temp.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void tuneImmediatelyFast(File gameDir) {
        try {
            File ifFile = configFile(gameDir, "immediatelyfast.json");
            if (!ifFile.isFile()) return;
            org.json.JSONObject root = new org.json.JSONObject(
                    new String(java.nio.file.Files.readAllBytes(ifFile.toPath()), StandardCharsets.UTF_8));
            String[] keys = {"font_atlas_resizing", "map_atlas_generation", "hud_batching", "fast_text_lookup", "fast_buffer_upload"};
            boolean changed = false;
            for (String key : keys) {
                // Only adjust options this installed mod version actually knows.
                if (root.has(key) && !root.optBoolean(key, false)) {
                    root.put(key, true);
                    changed = true;
                }
            }
            if (changed) {
                backupConfigOnce(ifFile);
                writeJsonAtomically(ifFile, root);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void tuneSodiumOptions(File gameDir) {
        try {
            File sodiumFile = configFile(gameDir, "sodium-options.json");
            if (!sodiumFile.isFile()) return;
            org.json.JSONObject root = new org.json.JSONObject(
                    new String(java.nio.file.Files.readAllBytes(sodiumFile.toPath()), StandardCharsets.UTF_8));
            boolean changed = false;
            org.json.JSONObject quality = root.optJSONObject("quality");
            if (quality != null) {
                changed |= putIfPresent(quality, "weather_quality", "FAST");
                changed |= putIfPresent(quality, "leaves_quality", "FAST");
                changed |= putIfPresent(quality, "enable_vignette", false);
                changed |= putIfPresent(quality, "cloud_quality", "OFF");
            }
            org.json.JSONObject perf = root.optJSONObject("performance");
            if (perf != null) {
                changed |= putIfPresent(perf, "use_block_face_culling", true);
                changed |= putIfPresent(perf, "use_fog_occlusion", true);
                changed |= putIfPresent(perf, "use_entity_culling", true);
                changed |= putIfPresent(perf, "animate_only_visible_textures", true);
                changed |= putIfPresent(perf, "use_no_error_g_l_context", true);
                changed |= putIfPresent(perf, "always_defer_chunk_updates", true);
            }
            if (changed) {
                backupConfigOnce(sodiumFile);
                writeJsonAtomically(sodiumFile, root);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean putIfPresent(org.json.JSONObject object, String key, Object value) throws org.json.JSONException {
        if (!object.has(key)) return false;
        if (value instanceof String && ((String) value).equals(object.optString(key))) return false;
        if (value instanceof Boolean && ((Boolean) value) == object.optBoolean(key)) return false;
        object.put(key, value);
        return true;
    }


    private static void restore(File options, File backup) throws IOException {
        if (!options.exists()) {
            // If Minecraft deleted options.txt while the preset was active, recreate the
            // saved original subset rather than throwing the backup away.
            List<String> savedLines = readLines(backup);
            writeLines(options, savedLines);
            backup.delete();
            return;
        }
        Map<String, String> original = new LinkedHashMap<>();
        for (String line : readLines(backup)) {
            String key = keyOf(line);
            if (key != null) original.put(key, valueOf(line));
        }
        List<String> lines = readLines(options);
        for (int i = 0; i < lines.size(); i++) {
            String key = keyOf(lines.get(i));
            if (key != null && original.containsKey(key)) {
                lines.set(i, key + ":" + original.get(key));
            }
        }
        writeLines(options, lines);
        backup.delete();
    }
}
