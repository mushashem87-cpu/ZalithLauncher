package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.background.BackgroundManager;
import com.movtery.zalithlauncher.feature.background.BackgroundType;
import com.movtery.zalithlauncher.feature.background.BuiltinWallpapers;
import com.movtery.zalithlauncher.utils.path.PathManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * In-launcher Theme Browser & Downloader:
 * Lets the user browse, search, and download animated wallpapers directly
 * from MotionBGs / MoeWalls inside Cloud Launcher and assign each download
 * directly to any of the 8 themes and any slot:
 *   Main Background | sidebar | welcome | version | account | picture
 */
public final class ThemeBrowserDialog {
    private static final String SITE_MOTIONBGS = "https://motionbgs.com/";
    private static final String SITE_MOEWALLS = "https://moewalls.com/";

    private static final String[] SLOT_LABELS = {
            "Main BG", "sidebar", "welcome", "version", "account", "picture"
    };
    private static final String[] SLOT_KEYS = {
            "main",
            ThemeCardArt.SLOT_SIDEBAR,
            ThemeCardArt.SLOT_WELCOME,
            ThemeCardArt.SLOT_VERSION,
            ThemeCardArt.SLOT_ACCOUNT,
            ThemeCardArt.SLOT_PICTURE
    };
    private static final String[] CLEAN_EXTS = {".mp4", ".webm", ".gif", ".webp", ".png", ".jpg", ".jpeg"};

    private ThemeBrowserDialog() {
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    public static void show(final Activity activity) {
        show(activity, ThemeManager.getStyle(activity), 0);
    }

    public static void show(final Activity activity, final int initialTheme, final int initialSlot) {
        showUrl(activity, null, initialTheme, initialSlot);
    }

    public static void showUrl(final Activity activity, final String initialUrl, final int initialTheme, final int initialSlot) {
        try {
            final int[] targetTheme = {Math.max(0, Math.min(initialTheme, ThemeManager.NAMES.length - 1))};
            final int[] targetSlot = {Math.max(0, Math.min(initialSlot, SLOT_KEYS.length - 1))};
            final String[] activeSite = {SITE_MOTIONBGS};
            final int accent = ThemeManager.ACCENTS[targetTheme[0]];

            final Dialog dialog = new Dialog(activity, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 14, true));
            root.setPadding(dp(activity, 8), dp(activity, 8), dp(activity, 8), dp(activity, 8));

            // --- Top Navigation & Site Switcher ---
            LinearLayout topBar = new LinearLayout(activity);
            topBar.setOrientation(LinearLayout.HORIZONTAL);
            topBar.setGravity(Gravity.CENTER_VERTICAL);

            final WebView webView = new WebView(activity);

            TextView backBtn = chip(activity, "<", accent, false);
            backBtn.setPadding(dp(activity, 10), dp(activity, 6), dp(activity, 10), dp(activity, 6));
            backBtn.setOnClickListener(v -> {
                if (webView.canGoBack()) webView.goBack();
            });
            topBar.addView(backBtn);

            final TextView mbgBtn = chip(activity, "MotionBGs", accent, true);
            final TextView moeBtn = chip(activity, "MoeWalls", accent, false);

            LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            s1.setMarginStart(dp(activity, 6));
            topBar.addView(mbgBtn, s1);

            LinearLayout.LayoutParams s2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            s2.setMarginStart(dp(activity, 6));
            topBar.addView(moeBtn, s2);

            final EditText searchInput = new EditText(activity);
            searchInput.setHint("Search character...");
            searchInput.setHintTextColor(0x99FFFFFF);
            searchInput.setTextColor(Color.WHITE);
            searchInput.setTextSize(12);
            searchInput.setSingleLine(true);
            searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            GradientDrawable sBg = new GradientDrawable();
            sBg.setColor(0x28000000);
            sBg.setCornerRadius(dp(activity, 8));
            sBg.setStroke(dp(activity, 1), 0x44FFFFFF);
            searchInput.setBackground(sBg);
            searchInput.setPadding(dp(activity, 10), dp(activity, 5), dp(activity, 10), dp(activity, 5));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            slp.setMarginStart(dp(activity, 8));
            slp.setMarginEnd(dp(activity, 6));
            topBar.addView(searchInput, slp);

            TextView goBtn = chip(activity, "Go", accent, true);
            goBtn.setOnClickListener(v -> runSearch(webView, activeSite[0], searchInput.getText().toString()));
            topBar.addView(goBtn);

            TextView closeBtn = chip(activity, "X", accent, false);
            closeBtn.setPadding(dp(activity, 10), dp(activity, 6), dp(activity, 10), dp(activity, 6));
            closeBtn.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginStart(dp(activity, 6));
            topBar.addView(closeBtn, clp);

            root.addView(topBar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // --- Target Theme & Slot Bar ---
            LinearLayout targetBar = new LinearLayout(activity);
            targetBar.setOrientation(LinearLayout.HORIZONTAL);
            targetBar.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tblp.topMargin = dp(activity, 6);
            tblp.bottomMargin = dp(activity, 4);

            TextView saveLabel = new TextView(activity);
            saveLabel.setText("Save download to:");
            saveLabel.setTextColor(0xCCFFFFFF);
            saveLabel.setTextSize(11);
            targetBar.addView(saveLabel);

            final TextView themeChip = chip(activity, (targetTheme[0] + 1) + ". " + ThemeManager.NAMES[targetTheme[0]], accent, false);
            themeChip.setOnClickListener(v -> {
                String[] names = new String[ThemeManager.NAMES.length];
                Runnable[] runs = new Runnable[ThemeManager.NAMES.length];
                for (int i = 0; i < ThemeManager.NAMES.length; i++) {
                    final int idx = i;
                    names[i] = (i + 1) + ". " + ThemeManager.NAMES[i];
                    runs[i] = () -> {
                        targetTheme[0] = idx;
                        themeChip.setText((idx + 1) + ". " + ThemeManager.NAMES[idx]);
                    };
                }
                ScreenThemeHelper.showMoreMenu(activity, "Target Theme", names, runs);
            });
            LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tclp.setMarginStart(dp(activity, 6));
            targetBar.addView(themeChip, tclp);

            final TextView slotChip = chip(activity, SLOT_LABELS[targetSlot[0]], accent, true);
            slotChip.setOnClickListener(v -> {
                Runnable[] runs = new Runnable[SLOT_LABELS.length];
                for (int i = 0; i < SLOT_LABELS.length; i++) {
                    final int idx = i;
                    runs[i] = () -> {
                        targetSlot[0] = idx;
                        slotChip.setText(SLOT_LABELS[idx]);
                    };
                }
                ScreenThemeHelper.showMoreMenu(activity, "Target Slot", SLOT_LABELS, runs);
            });
            LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sclp.setMarginStart(dp(activity, 6));
            targetBar.addView(slotChip, sclp);

            root.addView(targetBar, tblp);

            // --- Loading Progress Bar ---
            final ProgressBar progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
            progress.setMax(100);
            progress.setVisibility(View.GONE);
            root.addView(progress, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 3)));

            // --- WebView Configuration ---
            WebSettings ws = webView.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            ws.setSupportZoom(true);
            ws.setBuiltInZoomControls(true);
            ws.setDisplayZoomControls(false);
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            ws.setAllowFileAccess(false);
            ws.setAllowContentAccess(false);

            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    progress.setProgress(newProgress);
                    progress.setVisibility(newProgress < 100 ? View.VISIBLE : View.GONE);
                }
            });

            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                    // Weak phones may kill the renderer; close the browser instead of the whole app.
                    try {
                        dialog.dismiss();
                    } catch (Throwable ignored) {
                    }
                    return true;
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    Uri u = request.getUrl();
                    String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
                    if (scheme.equals("https")) {
                        String path = u.getPath() == null ? "" : u.getPath().toLowerCase(Locale.ROOT);
                        if (isDirectMediaPath(path)) {
                            confirmAndDownload(activity, u.toString(), null, targetTheme[0], targetSlot[0]);
                            return true;
                        }
                        return false;
                    }
                    return true;
                }
            });

            webView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) ->
                    confirmAndDownload(activity, url, contentDisposition, targetTheme[0], targetSlot[0]));

            mbgBtn.setOnClickListener(v -> {
                activeSite[0] = SITE_MOTIONBGS;
                styleChip(activity, mbgBtn, accent, true);
                styleChip(activity, moeBtn, accent, false);
                webView.loadUrl(SITE_MOTIONBGS);
            });
            moeBtn.setOnClickListener(v -> {
                activeSite[0] = SITE_MOEWALLS;
                styleChip(activity, mbgBtn, accent, false);
                styleChip(activity, moeBtn, accent, true);
                webView.loadUrl(SITE_MOEWALLS);
            });
            searchInput.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    runSearch(webView, activeSite[0], searchInput.getText().toString());
                    return true;
                }
                return false;
            });

            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            root.addView(webView, wlp);

            dialog.setContentView(root);
            dialog.setOnDismissListener(d -> {
                try {
                    webView.stopLoading();
                    root.removeView(webView);
                    webView.destroy();
                } catch (Throwable ignored) {
                }
            });

            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawableResource(android.R.color.transparent);
                int width = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.96f);
                int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.94f);
                w.setLayout(width, height);
            }
            dialog.show();
            if (initialUrl != null && initialUrl.trim().toLowerCase(Locale.ROOT).startsWith("https://")) {
                webView.loadUrl(initialUrl.trim());
            } else {
                String startQuery = ThemeManager.NAMES[targetTheme[0]];
                runSearch(webView, SITE_MOTIONBGS, startQuery);
            }
        } catch (Throwable t) {
            Toast.makeText(activity, "Browser error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean isDirectMediaPath(String lowerPath) {
        return lowerPath.endsWith(".mp4") || lowerPath.endsWith(".webm")
                || lowerPath.endsWith(".gif") || lowerPath.endsWith(".webp")
                || lowerPath.endsWith(".png") || lowerPath.endsWith(".jpg")
                || lowerPath.endsWith(".jpeg");
    }

    private static void runSearch(WebView webView, String baseSite, String rawQuery) {
        try {
            String q = rawQuery == null ? "" : rawQuery.trim();
            if (q.isEmpty()) {
                webView.loadUrl(baseSite);
                return;
            }
            String enc = URLEncoder.encode(q, "UTF-8");
            if (baseSite.equals(SITE_MOEWALLS)) {
                webView.loadUrl(SITE_MOEWALLS + "?s=" + enc);
            } else {
                webView.loadUrl(SITE_MOTIONBGS + "search:" + enc.replace("+", "-") + "/");
            }
        } catch (Throwable ignored) {
            webView.loadUrl(baseSite);
        }
    }

    private static void confirmAndDownload(final Activity activity, final String url,
                                           final String contentDisposition,
                                           final int themeIdx, final int slotIdx) {
        if (themeIdx < 0 || themeIdx >= ThemeManager.NAMES.length ||
                slotIdx < 0 || slotIdx >= SLOT_LABELS.length ||
                url == null || !url.toLowerCase(Locale.ROOT).startsWith("https://")) {
            Toast.makeText(activity, "Only valid HTTPS media links are supported.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String guessed = URLUtil.guessFileName(url, contentDisposition, null);
        String title = "Download to " + ThemeManager.NAMES[themeIdx] + " (" + SLOT_LABELS[slotIdx] + ")?";
        String[] options = {
                "Download & Apply Now",
                "Cancel"
        };
        Runnable[] actions = {
                () -> startDownload(activity, url, guessed, themeIdx, slotIdx),
                () -> {
                }
        };
        ScreenThemeHelper.showMoreMenu(activity, title, options, actions);
    }

    private static void startDownload(final Activity activity, final String url,
                                      final String guessedName,
                                      final int themeIdx, final int slotIdx) {
        final Handler main = new Handler(Looper.getMainLooper());
        main.post(() -> Toast.makeText(activity,
                "Downloading for " + ThemeManager.NAMES[themeIdx] + " / " + SLOT_LABELS[slotIdx] + "...",
                Toast.LENGTH_SHORT).show());

        new Thread(() -> {
            File tmp = null;
            HttpURLConnection conn = null;
            try {
                String ext = extractExt(guessedName, url);
                int num = ThemeManager.assetNumberForStyle(themeIdx);
                String slotKey = SLOT_KEYS[slotIdx];

                File dest;
                boolean isMain = "main".equals(slotKey);
                if (isMain) {
                    File bgDir = PathManager.DIR_BACKGROUND;
                    if (!bgDir.exists()) bgDir.mkdirs();
                    String safeName = (themeIdx < BuiltinWallpapers.FILE_NAMES.length)
                            ? BuiltinWallpapers.getFileNameForStyle(themeIdx)
                            : ("Cloud " + num + " " + ThemeManager.NAMES[themeIdx] + ext);
                    if (!safeName.toLowerCase(Locale.ROOT).endsWith(ext) && ext.equals(".mp4")) {
                        safeName = safeName + ".mp4";
                    }
                    dest = new File(bgDir, safeName);
                } else {
                    File cardDir = new File(activity.getFilesDir(), "theme_cards");
                    if (!cardDir.exists()) cardDir.mkdirs();
                    // Clean up older extensions for the same theme/slot so new file always takes effect
                    for (String oldExt : CLEAN_EXTS) {
                        File old = new File(cardDir, "t" + num + "_" + slotKey + oldExt);
                        if (old.isFile() && !old.getName().endsWith(ext)) {
                            //noinspection ResultOfMethodCallIgnored
                            old.delete();
                        }
                    }
                    dest = new File(cardDir, "t" + num + "_" + slotKey + ext);
                }

                tmp = File.createTempFile("dl_", ".part", dest.getParentFile());
                // Redirects are followed by hand: HTTPS on every hop, and only that hop's cookies.
                URL u = new URL(url);
                int code;
                for (int hop = 0; ; hop++) {
                    if (!"https".equalsIgnoreCase(u.getProtocol())) throw new IOException("HTTPS is required.");
                    conn = (HttpURLConnection) u.openConnection();
                    conn.setInstanceFollowRedirects(false);
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(45000);
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) CloudLauncher");
                    String cookie = CookieManager.getInstance().getCookie(u.toString());
                    if (cookie != null) conn.setRequestProperty("Cookie", cookie);
                    code = conn.getResponseCode();
                    if (code != 301 && code != 302 && code != 303 && code != 307 && code != 308) break;
                    String next = conn.getHeaderField("Location");
                    if (next == null || hop >= 5) throw new IOException("Too many or invalid redirects.");
                    u = new URL(u, next);
                    conn.disconnect();
                }
                if (code < 200 || code >= 300) {
                    throw new IOException("HTTP " + code);
                }
                String type = conn.getContentType();
                if (type != null && type.toLowerCase(Locale.ROOT).startsWith("text/html")) {
                    throw new IOException("This link is a web page, not a media file.");
                }
                final long maxBytes = 100L * 1024L * 1024L;
                if (conn.getContentLength() > maxBytes) {
                    throw new IOException("Media file exceeds 100 MB.");
                }

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16 * 1024];
                    int n;
                    long total = 0;
                    while ((n = in.read(buf)) != -1) {
                        if (n == 0) continue;
                        total += n;
                        if (total > maxBytes) throw new IOException("Media file exceeds 100 MB.");
                        out.write(buf, 0, n);
                    }
                    out.getFD().sync();
                }
                try {
                    java.nio.file.Files.move(tmp.toPath(), dest.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (Exception moveError) {
                    java.nio.file.Files.move(tmp.toPath(), dest.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }

                if (isMain) {
                    Map<BackgroundType, String> map = new EnumMap<>(BackgroundType.class);
                    for (BackgroundType t : BackgroundType.values()) map.put(t, dest.getName());
                    BackgroundManager.INSTANCE.saveProperties(map);
                }

                main.post(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    Toast.makeText(activity,
                            "Saved to " + ThemeManager.NAMES[themeIdx] + " (" + SLOT_LABELS[slotIdx] + ")!",
                            Toast.LENGTH_LONG).show();
                    try {
                        activity.recreate();
                    } catch (Throwable ignored) {
                    }
                });
            } catch (Throwable t) {
                if (tmp != null && tmp.exists()) //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                main.post(() -> Toast.makeText(activity,
                        "Download failed: " + t.getMessage(),
                        Toast.LENGTH_LONG).show());
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private static String extractExt(String guessedName, String url) {
        String candidate = (guessedName != null ? guessedName : url).toLowerCase(Locale.ROOT);
        int q = candidate.indexOf('?');
        if (q >= 0) candidate = candidate.substring(0, q);
        for (String e : CLEAN_EXTS) {
            if (candidate.endsWith(e)) return e;
        }
        return ".mp4";
    }

    private static TextView chip(Activity a, String label, int accent, boolean active) {
        TextView tv = new TextView(a);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        styleChip(a, tv, accent, active);
        return tv;
    }

    private static void styleChip(Activity a, TextView tv, int accent, boolean active) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(a, 8));
        bg.setColor(active ? ScreenThemeHelper.alpha(accent, 190) : 0x26FFFFFF);
        bg.setStroke(dp(a, 1), active ? ScreenThemeHelper.alpha(accent, 255) : 0x44FFFFFF);
        tv.setBackground(bg);
    }
}
