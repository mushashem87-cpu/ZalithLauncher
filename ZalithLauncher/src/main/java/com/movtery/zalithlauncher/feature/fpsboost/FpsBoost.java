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


    private static void tuneImmediatelyFast(File gameDir) {
        try {
            File cfgDir = new File(gameDir, "config");
            if (!cfgDir.exists()) return;
            File ifFile = new File(cfgDir, "immediatelyfast.json");
            if (!ifFile.exists()) return;
            String raw = new String(java.nio.file.Files.readAllBytes(ifFile.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            org.json.JSONObject root = new org.json.JSONObject(raw);
            root.put("font_atlas_resizing", true);
            root.put("map_atlas_generation", true);
            root.put("hud_batching", true);
            root.put("fast_text_lookup", true);
            root.put("fast_buffer_upload", true);
            root.put("experimental_disable_error_checking", true);
            java.nio.file.Files.write(ifFile.toPath(), root.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    private static void tuneSodiumOptions(File gameDir) {
        try {
            File cfgDir = new File(gameDir, "config");
            File sodiumFile = new File(cfgDir, "sodium-options.json");
            if (!sodiumFile.exists()) return;
            String raw = new String(java.nio.file.Files.readAllBytes(sodiumFile.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            org.json.JSONObject root = new org.json.JSONObject(raw);
            org.json.JSONObject quality = root.optJSONObject("quality");
            if (quality == null) { quality = new org.json.JSONObject(); root.put("quality", quality); }
            quality.put("weather_quality", "FAST");
            quality.put("leaves_quality", "FAST");
            quality.put("enable_vignette", false);
            quality.put("cloud_quality", "OFF");

            org.json.JSONObject perf = root.optJSONObject("performance");
            if (perf == null) { perf = new org.json.JSONObject(); root.put("performance", perf); }
            perf.put("use_block_face_culling", true);
            perf.put("use_fog_occlusion", true);
            perf.put("use_entity_culling", true);
            perf.put("animate_only_visible_textures", true);
            perf.put("use_no_error_g_l_context", true);
            perf.put("always_defer_chunk_updates", true);

            java.nio.file.Files.write(sodiumFile.toPath(), root.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }


    private static void restore(File options, File backup) throws IOException {
        if (!options.exists()) {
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
