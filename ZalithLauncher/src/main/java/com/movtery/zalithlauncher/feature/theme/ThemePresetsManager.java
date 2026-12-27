package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages saved Theme + Card-Mix presets (save, apply, rename, delete, import/export JSON).
 */
public final class ThemePresetsManager {
    private static final String PREFS = "cloud_theme_presets";
    private static final String KEY_LIST = "presets_json";
    private static final String KEY_ORDER_MIGRATED = "theme_order_jinwoo_gojo_sukuna_v2";

    public static final class Preset {
        public String id;
        public String name;
        public int mainTheme;
        public boolean animated;
        public boolean mixEnabled;
        public int[] slots;

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("id", id);
                obj.put("name", name);
                obj.put("themeOrderVersion", 2);
                obj.put("mainTheme", mainTheme);
                obj.put("animated", animated);
                obj.put("mixEnabled", mixEnabled);
                JSONArray arr = new JSONArray();
                if (slots != null) {
                    for (int s : slots) arr.put(s);
                }
                obj.put("slots", arr);
            } catch (Throwable ignored) {
            }
            return obj;
        }

        public static Preset fromJson(JSONObject obj) {
            if (obj == null) return null;
            Preset p = new Preset();
            p.id = obj.optString("id", String.valueOf(System.currentTimeMillis()));
            p.name = obj.optString("name", "Custom Preset");
            boolean legacyOrder = obj.optInt("themeOrderVersion", 1) < 2;
            int storedMainTheme = obj.optInt("mainTheme", 0);
            p.mainTheme = clampTheme(legacyOrder ? migrateLegacyIndex(storedMainTheme) : storedMainTheme);
            p.animated = obj.optBoolean("animated", true);
            p.mixEnabled = obj.optBoolean("mixEnabled", false);
            p.slots = new int[CardThemeManager.SLOT_NAMES.length];
            JSONArray arr = obj.optJSONArray("slots");
            for (int i = 0; i < p.slots.length; i++) {
                int storedSlot = arr != null && i < arr.length() ? arr.optInt(i, p.mainTheme) : p.mainTheme;
                p.slots[i] = clampTheme(legacyOrder ? migrateLegacyIndex(storedSlot) : storedSlot);
            }
            return p;
        }
    }

    private ThemePresetsManager() {
    }

    private static int clampTheme(int idx) {
        if (idx >= 15 && idx <= 22) idx -= 8;
        return (idx < 0 || idx >= ThemeManager.NAMES.length) ? 0 : idx;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static int migrateLegacyIndex(int style) {
        if (style == 1) return 2;
        if (style == 2) return 1;
        return style;
    }

    private static void migrateStoredPresets(Context c) {
        try {
            SharedPreferences sp = prefs(c);
            if (sp.getBoolean(KEY_ORDER_MIGRATED, false)) return;
            JSONArray source = new JSONArray(sp.getString(KEY_LIST, "[]"));
            JSONArray migrated = new JSONArray();
            for (int i = 0; i < source.length(); i++) {
                JSONObject obj = source.optJSONObject(i);
                if (obj == null) continue;
                obj.put("mainTheme", migrateLegacyIndex(obj.optInt("mainTheme", 0)));
                JSONArray oldSlots = obj.optJSONArray("slots");
                if (oldSlots != null) {
                    JSONArray newSlots = new JSONArray();
                    for (int j = 0; j < oldSlots.length(); j++) {
                        newSlots.put(migrateLegacyIndex(oldSlots.optInt(j, 0)));
                    }
                    obj.put("slots", newSlots);
                }
                obj.put("themeOrderVersion", 2);
                migrated.put(obj);
            }
            sp.edit().putString(KEY_LIST, migrated.toString()).putBoolean(KEY_ORDER_MIGRATED, true).apply();
        } catch (Throwable ignored) {
            try { prefs(c).edit().putBoolean(KEY_ORDER_MIGRATED, true).apply(); } catch (Throwable ignoredAgain) {}
        }
    }

    public static List<Preset> list(Context c) {
        List<Preset> out = new ArrayList<>();
        try {
            migrateStoredPresets(c);
            String raw = prefs(c).getString(KEY_LIST, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                Preset p = Preset.fromJson(arr.optJSONObject(i));
                if (p != null) out.add(p);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void saveList(Context c, List<Preset> list) {
        JSONArray arr = new JSONArray();
        for (Preset p : list) arr.put(p.toJson());
        prefs(c).edit().putString(KEY_LIST, arr.toString()).apply();
    }

    public static Preset saveCurrent(Context c, String name) {
        Preset p = new Preset();
        p.id = String.valueOf(System.currentTimeMillis());
        p.name = (name == null || name.trim().isEmpty()) ? "Preset " + (list(c).size() + 1) : name.trim();
        p.mainTheme = ThemeManager.getStyle(c);
        p.animated = ThemeManager.isAnimated(c);
        p.mixEnabled = CardThemeManager.isMixEnabled(c);
        p.slots = new int[CardThemeManager.SLOT_NAMES.length];
        for (int i = 0; i < p.slots.length; i++) {
            p.slots[i] = CardThemeManager.getSlotTheme(c, i);
        }
        List<Preset> all = list(c);
        all.add(0, p);
        saveList(c, all);
        return p;
    }

    public static void apply(Activity activity, Preset p) {
        if (activity == null || p == null) return;
        // Run the old index migration before writing preset card slots; otherwise a first-run
        // preset application could have its freshly written Gojo/Sukuna slots swapped again.
        ThemeManager.getStyle(activity);
        ThemeManager.setAnimated(activity, p.animated);
        if (p.mixEnabled && p.slots != null) {
            for (int i = 0; i < CardThemeManager.SLOT_NAMES.length && i < p.slots.length; i++) {
                CardThemeManager.setSlotTheme(activity, i, clampTheme(p.slots[i]));
            }
        } else {
            CardThemeManager.resetMix(activity);
        }
        ThemeManager.select(activity, clampTheme(p.mainTheme));
    }

    public static void rename(Context c, String id, String newName) {
        if (newName == null || newName.trim().isEmpty()) return;
        List<Preset> all = list(c);
        for (Preset p : all) {
            if (p.id.equals(id)) {
                p.name = newName.trim();
                break;
            }
        }
        saveList(c, all);
    }

    public static void delete(Context c, String id) {
        List<Preset> all = list(c);
        all.removeIf(p -> p.id.equals(id));
        saveList(c, all);
    }

    public static String exportJson(Preset p) {
        return p != null ? p.toJson().toString() : "{}";
    }

    public static Preset importJson(Context c, String json) {
        try {
            JSONObject obj = new JSONObject(json.trim());
            Preset p = Preset.fromJson(obj);
            if (p == null) return null;
            p.id = String.valueOf(System.currentTimeMillis());
            List<Preset> all = list(c);
            all.add(0, p);
            saveList(c, all);
            return p;
        } catch (Throwable t) {
            return null;
        }
    }
}
