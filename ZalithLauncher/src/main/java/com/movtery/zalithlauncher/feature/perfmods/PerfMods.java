package com.movtery.zalithlauncher.feature.perfmods;

import android.app.Activity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Installs / removes performance mods (Fabric) from Modrinth into the mods folder of the running game version.
 * Only files installed by this class are ever removed (they are listed in mods/.cloud_perf_mods).
 */
public final class PerfMods {
    public static final String[] SAFE_PACK = {"lithium", "ferrite-core", "modernfix", "entityculling", "immediatelyfast", "moreculling"};
    public static final String[] SODIUM = {"sodium"};
    private static final String MARKER = ".cloud_perf_mods";
    private static final String UA = "CloudLauncher/1.0 (performance mods installer)";

    /** Always called on the UI thread. */
    public interface Callback {
        void onMessage(String message, boolean finished);
    }

    private PerfMods() {
    }

    /** "fabric-loader-0.16.9-1.21.11" -> "1.21.11" (the last 1.x.y group in the name), or null. */
    static String extractMcVersion(String versionName) {
        if (versionName == null) return null;
        Matcher m = Pattern.compile("1\\.\\d+(?:\\.\\d+)?").matcher(versionName);
        String last = null;
        while (m.find()) last = m.group();
        return last;
    }

    public static void install(final Activity activity, final File gameDir, final String versionName,
                               final String[] slugs, final Callback cb) {
        new Thread(() -> {
            try {
                String mc = extractMcVersion(versionName);
                if (mc == null) {
                    post(activity, cb, "Cannot find the Minecraft version in \"" + versionName + "\"", true);
                    return;
                }
                File mods = new File(gameDir, "mods");
                if (!mods.isDirectory() && !mods.mkdirs()) {
                    post(activity, cb, "Cannot create the mods folder", true);
                    return;
                }
                int installed = 0, skipped = 0, missing = 0;
                for (String slug : slugs) {
                    post(activity, cb, "Checking " + slug + " for " + mc + "...", false);
                    try {
                        String[] file = findFile(slug, mc); // {url, filename}
                        if (file == null) {
                            missing++;
                            continue;
                        }
                        File target = new File(mods, file[1]);
                        if (target.isFile() && target.length() > 0) {
                            skipped++;
                            continue;
                        }
                        post(activity, cb, "Downloading " + file[1] + "...", false);
                        download(file[0], target);
                        rememberInstalled(mods, file[1]);
                        installed++;
                    } catch (Exception e) {
                        missing++;
                    }
                }
                post(activity, cb, "Done. Installed: " + installed + ", already there: " + skipped
                        + (missing > 0 ? ", not available / failed: " + missing : "")
                        + ".  Use a Fabric version of the game.", true);
            } catch (Throwable t) {
                post(activity, cb, "Failed: " + t.getMessage(), true);
            }
        }, "CloudPerfMods").start();
    }

    public static void remove(final Activity activity, final File gameDir, final Callback cb) {
        new Thread(() -> {
            File mods = new File(gameDir, "mods");
            File marker = new File(mods, MARKER);
            int removed = 0;
            try {
                for (String name : readLines(marker)) {
                    if (name.isEmpty() || name.contains("/") || name.contains("\\")) continue;
                    File f = new File(mods, name);
                    if (f.isFile() && f.delete()) removed++;
                }
                //noinspection ResultOfMethodCallIgnored
                marker.delete();
            } catch (Throwable ignored) {
            }
            post(activity, cb, "Removed " + removed + " mod file(s) installed by Cloud Launcher", true);
        }, "CloudPerfModsRemove").start();
    }

    // ------------------------------------------------------------------ helpers

    private static void post(Activity activity, Callback cb, String msg, boolean finished) {
        if (cb == null) return;
        activity.runOnUiThread(() -> cb.onMessage(msg, finished));
    }

    /** Newest release (else newest anything) of the project for this game version, Fabric only. */
    private static String[] findFile(String slug, String mc) throws Exception {
        String url = "https://api.modrinth.com/v2/project/" + slug + "/version"
                + "?loaders=" + URLEncoder.encode("[\"fabric\"]", "UTF-8")
                + "&game_versions=" + URLEncoder.encode("[\"" + mc + "\"]", "UTF-8");
        JSONArray versions = new JSONArray(httpGet(url));
        if (versions.length() == 0) return null;
        JSONObject pick = null;
        for (int i = 0; i < versions.length(); i++) {
            JSONObject v = versions.getJSONObject(i);
            if ("release".equals(v.optString("version_type"))) {
                pick = v;
                break;
            }
        }
        if (pick == null) pick = versions.getJSONObject(0);
        JSONArray files = pick.getJSONArray("files");
        if (files.length() == 0) return null;
        JSONObject file = files.getJSONObject(0);
        for (int i = 0; i < files.length(); i++) {
            if (files.getJSONObject(i).optBoolean("primary")) {
                file = files.getJSONObject(i);
                break;
            }
        }
        String name = file.getString("filename");
        if (name.contains("/") || name.contains("\\") || !name.endsWith(".jar")) return null;
        return new String[]{file.getString("url"), name};
    }

    private static String httpGet(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setRequestProperty("User-Agent", UA);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static void download(String address, File target) throws IOException {
        File part = new File(target.getParentFile(), target.getName() + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setRequestProperty("User-Agent", UA);
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw e;
        } finally {
            c.disconnect();
        }
        if (!part.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw new IOException("Cannot save " + target.getName());
        }
    }

    private static void rememberInstalled(File mods, String name) throws IOException {
        File marker = new File(mods, MARKER);
        List<String> lines = readLines(marker);
        if (lines.contains(name)) return;
        try (FileOutputStream out = new FileOutputStream(marker, true)) {
            out.write((name + "\n").getBytes("UTF-8"));
        }
    }

    private static List<String> readLines(File f) throws IOException {
        List<String> lines = new ArrayList<>();
        if (!f.isFile()) return lines;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(f), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) lines.add(line.trim());
        }
        return lines;
    }
}
