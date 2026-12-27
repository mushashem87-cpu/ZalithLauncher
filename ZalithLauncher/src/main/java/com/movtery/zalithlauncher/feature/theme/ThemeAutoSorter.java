package com.movtery.zalithlauncher.feature.theme;

import android.content.Context;

import com.movtery.zalithlauncher.feature.background.BackgroundManager;
import com.movtery.zalithlauncher.feature.background.BackgroundType;
import com.movtery.zalithlauncher.feature.background.BuiltinWallpapers;
import com.movtery.zalithlauncher.utils.path.PathManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Single-folder automatic theme sorter.
 * Drop ALL downloaded images/GIFs/WebPs/MP4s into ONE folder:
 *   <GameHome>/themes_inbox/
 * This class reads each filename, detects the character (theme 1..8) and slot
 * (main / sidebar / welcome / version / account / picture), or assigns the next
 * empty slot automatically, then moves it into the right launcher location.
 */
public final class ThemeAutoSorter {
    private static final String[] MEDIA_EXTS = {".mp4", ".webm", ".gif", ".webp", ".png", ".jpg", ".jpeg"};

    // Theme index 0..7 keywords matching ThemeManager.NAMES
    private static final String[][] THEME_KEYWORDS = {
            {"jinwoo", "jin-woo", "jin_woo", "solo", "beru", "monarch", "shadow-king"},       // 0: Sung Jin-Woo
            {"gojo", "satoru", "hollow", "infinity", "jjk"},                                  // 1: Gojo Satoru
            {"sukuna", "ryomen", "jogo", "curses", "malevolent"},                             // 2: Ryomen Sukuna
            {"killua", "zoldyck", "godspeed", "hxh", "hunter-x"},                             // 3: Killua Zoldyck
            {"raiden", "shogun", "magatsu", "eternity", "engulfing", "genshin"},              // 4: Raiden Shogun
            {"makima", "chainsaw", "control-devil"},                                          // 5: Makima
            {"2b", "nier", "yorha", "blindfold", "kitsune"},                                  // 6: 2B
            {"boa", "hancock", "one-piece", "onepiece", "stampede"}                           // 7: Boa Hancock
    };

    private static final String[] SLOT_KEYS = {
            "main",
            ThemeCardArt.SLOT_SIDEBAR,
            ThemeCardArt.SLOT_WELCOME,
            ThemeCardArt.SLOT_VERSION,
            ThemeCardArt.SLOT_ACCOUNT,
            ThemeCardArt.SLOT_PICTURE
    };

    private ThemeAutoSorter() {
    }

    public static File getInboxDir() {
        File dir = new File(PathManager.DIR_GAME_HOME, "themes_inbox");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    /** Ensures the single drop folder exists and writes a tiny helper readme. */
    public static void ensureInboxReady() {
        try {
            File dir = getInboxDir();
            File readme = new File(dir, "README_PUT_ALL_FILES_HERE.txt");
            if (!readme.exists()) {
                String txt = "Drop ALL your theme files (.mp4, .gif, .webp, .png, .jpg) right here!\n"
                        + "Cloud Launcher will auto-sort each file into the matching theme & slot.\n\n"
                        + "Optional slot tags in filename: main, sidebar, welcome, version, account, picture\n"
                        + "Character keywords: jinwoo, sukuna, gojo, killua, raiden, makima, 2b, boa/hancock\n";
                try (FileOutputStream os = new FileOutputStream(readme)) {
                    os.write(txt.getBytes("UTF-8"));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Scans both <GameHome>/themes_inbox/ and bundled assets/themes_inbox/,
     * auto-sorting matching media files into their proper theme slots.
     * Returns the total number of files sorted.
     */
    public static int autoSortAll(Context context) {
        if (context == null) return 0;
        ensureInboxReady();
        int moved = 0;

        // 1) Scan user-accessible single drop folder on phone storage
        try {
            File inbox = getInboxDir();
            File[] files = inbox.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (!f.isFile()) continue;
                    String lower = f.getName().toLowerCase(Locale.ROOT);
                    String ext = getMediaExt(lower);
                    if (ext == null) continue;

                    int themeIdx = detectTheme(lower);
                    if (themeIdx < 0) continue;

                    String slotKey = detectSlot(lower);
                    if (slotKey == null) {
                        slotKey = findNextEmptySlot(context, themeIdx, ext);
                    }
                    if (placeFile(context, f, null, themeIdx, slotKey, ext)) {
                        //noinspection ResultOfMethodCallIgnored
                        f.delete();
                        moved++;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 2) Scan bundled APK assets/themes_inbox/ (if user packed files in update.zip)
        try {
            String[] assetFiles = context.getAssets().list("themes_inbox");
            if (assetFiles != null) {
                for (String name : assetFiles) {
                    String lower = name.toLowerCase(Locale.ROOT);
                    String ext = getMediaExt(lower);
                    if (ext == null) continue;

                    int themeIdx = detectTheme(lower);
                    if (themeIdx < 0) continue;

                    String slotKey = detectSlot(lower);
                    if (slotKey == null) {
                        slotKey = findNextEmptySlot(context, themeIdx, ext);
                    }
                    File target = targetFile(context, themeIdx, slotKey, ext);
                    if (target.isFile()) continue; // already imported
                    try (InputStream is = context.getAssets().open("themes_inbox/" + name)) {
                        if (placeFile(context, null, is, themeIdx, slotKey, ext)) {
                            moved++;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        return moved;
    }

    private static String getMediaExt(String lower) {
        for (String e : MEDIA_EXTS) {
            if (lower.endsWith(e)) return e;
        }
        return null;
    }

    private static int detectTheme(String lower) {
        for (int t = 0; t < THEME_KEYWORDS.length; t++) {
            for (String kw : THEME_KEYWORDS[t]) {
                if (lower.contains(kw)) return t;
            }
        }
        return -1;
    }

    private static String detectSlot(String lower) {
        if (lower.contains("sidebar") || lower.contains("_side") || lower.contains("-side")) return ThemeCardArt.SLOT_SIDEBAR;
        if (lower.contains("welcome") || lower.contains("java")) return ThemeCardArt.SLOT_WELCOME;
        if (lower.contains("version") || lower.contains("_ver") || lower.contains("-ver") || lower.contains("play")) return ThemeCardArt.SLOT_VERSION;
        if (lower.contains("account") || lower.contains("_acc") || lower.contains("-acc")) return ThemeCardArt.SLOT_ACCOUNT;
        if (lower.contains("picture") || lower.contains("_pic") || lower.contains("-pic")) return ThemeCardArt.SLOT_PICTURE;
        if (lower.contains("main") || lower.contains("_bg") || lower.contains("-bg") || lower.contains("wall")) return "main";
        return null;
    }

    private static String findNextEmptySlot(Context context, int themeIdx, String ext) {
        if (".mp4".equals(ext) || ".webm".equals(ext)) {
            if (!isSlotDownloaded(context, themeIdx, "main")) return "main";
        }
        for (int i = 1; i < SLOT_KEYS.length; i++) {
            if (!isSlotDownloaded(context, themeIdx, SLOT_KEYS[i])) return SLOT_KEYS[i];
        }
        return (".mp4".equals(ext) || ".webm".equals(ext)) ? "main" : ThemeCardArt.SLOT_PICTURE;
    }

    public static boolean isSlotDownloaded(Context context, int themeIdx, String slotKey) {
        int num = ThemeManager.assetNumberForStyle(themeIdx);
        if ("main".equals(slotKey)) {
            File packaged = ThemePackageManager.getMainWallpaperFile(context, themeIdx);
            if (packaged != null && packaged.isFile() && packaged.length() > 1024) return true;
            String name = BuiltinWallpapers.getFileNameForStyle(themeIdx);
            File f = new File(PathManager.DIR_BACKGROUND, name);
            if (f.isFile() && f.length() > 1024) return true;
            for (String e : MEDIA_EXTS) {
                File own = new File(PathManager.DIR_BACKGROUND, "Cloud " + num + " " + ThemeManager.NAMES[themeIdx] + e);
                if (own.isFile() && own.length() > 1024) return true;
            }
            return false;
        }
        File dir = new File(context.getFilesDir(), "theme_cards");
        for (String e : MEDIA_EXTS) {
            File f = new File(dir, "t" + num + "_" + slotKey + e);
            if (f.isFile() && f.length() > 512) return true;
        }
        return false;
    }

    private static File targetFile(Context context, int themeIdx, String slotKey, String ext) {
        int num = ThemeManager.assetNumberForStyle(themeIdx);
        if ("main".equals(slotKey)) {
            File bgDir = PathManager.DIR_BACKGROUND;
            if (!bgDir.exists()) //noinspection ResultOfMethodCallIgnored
                bgDir.mkdirs();
            String safeName = (themeIdx < BuiltinWallpapers.FILE_NAMES.length)
                    ? BuiltinWallpapers.getFileNameForStyle(themeIdx)
                    : ("Cloud " + num + " " + ThemeManager.NAMES[themeIdx] + ext);
            return new File(bgDir, safeName);
        }
        File cardDir = new File(context.getFilesDir(), "theme_cards");
        if (!cardDir.exists()) //noinspection ResultOfMethodCallIgnored
            cardDir.mkdirs();
        return new File(cardDir, "t" + num + "_" + slotKey + ext);
    }

    private static boolean placeFile(Context context, File srcFile, InputStream srcStream,
                                     int themeIdx, String slotKey, String ext) {
        File dest = targetFile(context, themeIdx, slotKey, ext);
        if (!"main".equals(slotKey)) {
            int num = ThemeManager.assetNumberForStyle(themeIdx);
            File cardDir = dest.getParentFile();
            if (cardDir != null) {
                for (String oldExt : MEDIA_EXTS) {
                    File old = new File(cardDir, "t" + num + "_" + slotKey + oldExt);
                    if (old.isFile() && !old.getName().endsWith(ext)) {
                        //noinspection ResultOfMethodCallIgnored
                        old.delete();
                    }
                }
            }
        }
        // Write beside the target first, so a failed copy keeps the old file.
        File tmp = new File(dest.getPath() + ".part");
        try (InputStream in = srcFile != null ? new FileInputStream(srcFile) : srcStream) {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            }
            if (!tmp.renameTo(dest)) {
                tmp.delete();
                return false;
            }
            if ("main".equals(slotKey) && themeIdx == ThemeManager.getStyle(context)) {
                Map<BackgroundType, String> map = new EnumMap<>(BackgroundType.class);
                for (BackgroundType t : BackgroundType.values()) map.put(t, dest.getName());
                BackgroundManager.INSTANCE.saveProperties(map);
            }
            return true;
        } catch (Throwable ignored) {
            tmp.delete();
            return false;
        }
    }
}
