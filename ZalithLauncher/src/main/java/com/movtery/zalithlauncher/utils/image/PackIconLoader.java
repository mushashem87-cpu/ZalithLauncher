package com.movtery.zalithlauncher.utils.image;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Asynchronously extracts embedded icons from mods (.jar/.jar.disabled),
 * resource packs / shader packs (.zip or folder), and worlds (icon.png).
 * Falls back to a solid black image when no icon is embedded.
 */
public final class PackIconLoader {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(160);
    private static final Bitmap BLACK_ICON = createBlackBitmap();
    private static final Pattern TOML_LOGO_PATTERN =
            Pattern.compile("logoFile\\s*=\\s*[\"']([^\"']+)[\"']");

    private PackIconLoader() {}

    private static Bitmap createBlackBitmap() {
        Bitmap bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(Color.BLACK);
        return bmp;
    }

    public static boolean isInspectableItem(File file) {
        if (file == null || !file.exists()) return false;
        String name = file.getName().toLowerCase(Locale.US);
        if (file.isFile()) {
            return name.endsWith(".jar")
                    || name.endsWith(".jar.disabled")
                    || name.endsWith(".zip")
                    || name.endsWith(".mrpack");
        }
        if (file.isDirectory()) {
            if (new File(file, "pack.png").isFile()
                    || new File(file, "pack.mcmeta").isFile()
                    || new File(file, "icon.png").isFile()
                    || new File(file, "level.dat").isFile()) {
                return true;
            }
            File parent = file.getParentFile();
            if (parent != null) {
                String pName = parent.getName().toLowerCase(Locale.US);
                return "resourcepacks".equals(pName)
                        || "shaderpacks".equals(pName)
                        || "saves".equals(pName);
            }
        }
        return false;
    }

    public static void loadInto(ImageView imageView, File file) {
        if (imageView == null || file == null) return;
        final String cacheKey = file.getAbsolutePath() + ":" + file.lastModified();
        imageView.setTag(cacheKey);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);

        Bitmap cached = CACHE.get(cacheKey);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            return;
        }

        // Show black placeholder while loading
        imageView.setImageBitmap(BLACK_ICON);

        EXECUTOR.execute(() -> {
            Bitmap loaded = extractIcon(file);
            Bitmap result = (loaded != null) ? loaded : BLACK_ICON;
            CACHE.put(cacheKey, result);
            MAIN.post(() -> {
                Object tag = imageView.getTag();
                if (cacheKey.equals(tag)) {
                    imageView.setImageBitmap(result);
                }
            });
        });
    }

    private static Bitmap extractIcon(File file) {
        try {
            if (file.isDirectory()) {
                String[] candidates = {"icon.png", "pack.png", "logo.png"};
                for (String c : candidates) {
                    File img = new File(file, c);
                    if (img.isFile()) {
                        Bitmap bmp = decodeFileScaled(img);
                        if (bmp != null) return bmp;
                    }
                }
                return null;
            }

            try (ZipFile zip = new ZipFile(file)) {
                // 1. Fabric mod icon
                String fabricIcon = readFabricIconPath(zip, "fabric.mod.json");
                if (fabricIcon != null) {
                    Bitmap bmp = decodeZipEntry(zip, fabricIcon);
                    if (bmp != null) return bmp;
                }

                // 2. Quilt mod icon
                String quiltIcon = readQuiltIconPath(zip);
                if (quiltIcon != null) {
                    Bitmap bmp = decodeZipEntry(zip, quiltIcon);
                    if (bmp != null) return bmp;
                }

                // 3. Forge / NeoForge mods.toml logoFile
                for (String tomlPath : new String[]{"META-INF/neoforge.mods.toml", "META-INF/mods.toml"}) {
                    String logoPath = readTomlLogoPath(zip, tomlPath);
                    if (logoPath != null) {
                        Bitmap bmp = decodeZipEntry(zip, logoPath);
                        if (bmp != null) return bmp;
                    }
                }

                // 4. Legacy Forge mcmod.info
                String mcmodLogo = readMcmodInfoLogoPath(zip);
                if (mcmodLogo != null) {
                    Bitmap bmp = decodeZipEntry(zip, mcmodLogo);
                    if (bmp != null) return bmp;
                }

                // 5. ResourcePack / ShaderPack / Root icons
                for (String rootCandidate : new String[]{"pack.png", "icon.png", "logo.png"}) {
                    Bitmap bmp = decodeZipEntry(zip, rootCandidate);
                    if (bmp != null) return bmp;
                }

                // 6. Fallback scan for assets/*/icon.png or */logo.png
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (entry.isDirectory()) continue;
                    String ename = entry.getName();
                    String lower = ename.toLowerCase(Locale.US);
                    if ((lower.endsWith("/icon.png") || lower.endsWith("/logo.png"))
                            && !lower.startsWith("meta-inf/")) {
                        Bitmap bmp = decodeZipEntry(zip, ename);
                        if (bmp != null) return bmp;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String readFabricIconPath(ZipFile zip, String entryName) {
        try {
            String jsonStr = readZipText(zip, entryName);
            if (jsonStr == null) return null;
            JSONObject obj = new JSONObject(jsonStr);
            Object iconObj = obj.opt("icon");
            if (iconObj instanceof String) {
                return normalizeEntryPath((String) iconObj);
            } else if (iconObj instanceof JSONObject) {
                JSONObject sizes = (JSONObject) iconObj;
                if (sizes.length() > 0) {
                    String firstKey = sizes.keys().next();
                    return normalizeEntryPath(sizes.optString(firstKey, null));
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String readQuiltIconPath(ZipFile zip) {
        try {
            String jsonStr = readZipText(zip, "quilt.mod.json");
            if (jsonStr == null) return null;
            JSONObject root = new JSONObject(jsonStr);
            JSONObject loader = root.optJSONObject("quilt_loader");
            if (loader == null) return null;
            JSONObject metadata = loader.optJSONObject("metadata");
            if (metadata == null) return null;
            String icon = metadata.optString("icon", null);
            return normalizeEntryPath(icon);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String readTomlLogoPath(ZipFile zip, String entryName) {
        try {
            String text = readZipText(zip, entryName);
            if (text == null) return null;
            Matcher m = TOML_LOGO_PATTERN.matcher(text);
            if (m.find()) {
                return normalizeEntryPath(m.group(1));
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String readMcmodInfoLogoPath(ZipFile zip) {
        try {
            String text = readZipText(zip, "mcmod.info");
            if (text == null) return null;
            text = text.trim();
            if (text.startsWith("[")) {
                org.json.JSONArray arr = new org.json.JSONArray(text);
                if (arr.length() > 0) {
                    return normalizeEntryPath(arr.getJSONObject(0).optString("logoFile", null));
                }
            } else if (text.startsWith("{")) {
                JSONObject obj = new JSONObject(text);
                return normalizeEntryPath(obj.optString("logoFile", null));
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String normalizeEntryPath(String path) {
        if (path == null) return null;
        String p = path.trim();
        while (p.startsWith("/")) p = p.substring(1);
        return p.isEmpty() ? null : p;
    }

    private static String readZipText(ZipFile zip, String entryName) {
        ZipEntry entry = zip.getEntry(entryName);
        if (entry == null || entry.isDirectory() || entry.getSize() > 512 * 1024) return null;
        try (InputStream is = zip.getInputStream(entry);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap decodeZipEntry(ZipFile zip, String entryName) {
        if (entryName == null) return null;
        ZipEntry entry = zip.getEntry(entryName);
        if (entry == null || entry.isDirectory()) return null;
        try (InputStream is = zip.getInputStream(entry)) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > 4 * 1024 * 1024) return null;
                baos.write(buf, 0, n);
            }
            byte[] bytes = baos.toByteArray();
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
            opts.inSampleSize = calcSampleSize(opts.outWidth, opts.outHeight, 128, 128);
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap decodeFileScaled(File img) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(img.getAbsolutePath(), opts);
            opts.inSampleSize = calcSampleSize(opts.outWidth, opts.outHeight, 128, 128);
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(img.getAbsolutePath(), opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int calcSampleSize(int w, int h, int reqW, int reqH) {
        int inSampleSize = 1;
        if (h > reqH || w > reqW) {
            final int halfH = h / 2;
            final int halfW = w / 2;
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2;
            }
        }
        return Math.max(1, inSampleSize);
    }
}
