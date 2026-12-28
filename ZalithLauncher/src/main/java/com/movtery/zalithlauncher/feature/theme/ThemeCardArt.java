package com.movtery.zalithlauncher.feature.theme;

import android.content.Context;
import android.graphics.ImageDecoder;
import android.media.MediaMetadataRetriever;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.io.InputStream;
import java.util.Set;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads dedicated per-card artwork (different poses of the same character)
 * for each of the 8 themes:
 *   - Theme folder (user files): filesDir/theme_cards/t{1..8}_{slot}.{gif|webp|png|jpg}
 *   - Bundled assets:           assets/themes/t{1..8}/{slot}.{gif|webp|png|jpg}
 * Supported slots: "sidebar", "welcome", "version", "account", "picture"
 */
public final class ThemeCardArt {
    public static final String SLOT_SIDEBAR = "sidebar";
    public static final String SLOT_WELCOME = "welcome";
    public static final String SLOT_VERSION = "version";
    public static final String SLOT_ACCOUNT = "account";
    public static final String SLOT_PICTURE = "picture";

    private static final String[] EXTS = {".gif", ".webp", ".png", ".jpg", ".jpeg"};
    private static final String[] VIDEO_EXTS = {".mp4", ".webm"};
    private static final ExecutorService POSTER_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Cloud-Theme-Poster");
        thread.setDaemon(true);
        return thread;
    });
    private static final Set<String> PENDING_POSTERS = ConcurrentHashMap.newKeySet();
    private static final ExecutorService PRELOAD_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Cloud-Theme-Preload");
        thread.setPriority(Thread.NORM_PRIORITY + 1);
        thread.setDaemon(true);
        return thread;
    });
    private static final String[] ALL_SLOTS = {
            SLOT_WELCOME, SLOT_SIDEBAR, SLOT_VERSION, SLOT_ACCOUNT, SLOT_PICTURE
    };
    // Keep decoded theme drawables hot in RAM so entering Home shows artwork immediately.
    private static final LruCache<String, Drawable> MEMORY_CACHE = new LruCache<String, Drawable>(48) {
        @Override protected int sizeOf(String key, Drawable value) {
            return 1;
        }
    };
    private static final Map<View, Animatable> ACTIVE_ANIMATIONS = new WeakHashMap<>();
    private static final Object ANIMATION_LOCK = new Object();

    /** Clears the in-memory artwork cache (call after installing/updating a theme pack). */
    public static void clearCache() {
        MEMORY_CACHE.evictAll();
    }

    /** Pre-decodes all 5 slots for the given theme on a background thread. */
    public static void preloadThemeAsync(Context c, int themeIndex) {
        if (c == null) return;
        final Context app = c.getApplicationContext();
        final int idx = themeIndex;
        PRELOAD_EXECUTOR.execute(() -> {
            for (String slot : ALL_SLOTS) {
                try {
                    String key = idx + ":" + slot;
                    if (MEMORY_CACHE.get(key) == null) {
                        Drawable d = loadUncached(app, idx, slot);
                        if (d != null) MEMORY_CACHE.put(key, d);
                    }
                } catch (Throwable ignored) {}
            }
        });
    }

    private ThemeCardArt() {
    }

    public static Drawable load(Context c, int themeIndex, String slot) {
        if (c == null || slot == null) return null;
        String cacheKey = themeIndex + ":" + slot;
        Drawable cached = MEMORY_CACHE.get(cacheKey);
        if (cached != null) {
            Drawable.ConstantState cs = cached.getConstantState();
            return cs != null ? cs.newDrawable(c.getResources()).mutate() : cached;
        }
        Drawable loaded = loadUncached(c, themeIndex, slot);
        if (loaded != null) MEMORY_CACHE.put(cacheKey, loaded);
        return loaded;
    }

    private static Drawable loadUncached(Context c, int themeIndex, String slot) {
        String[] themeNames = ThemeManager.NAMES;
        if (c == null || slot == null || themeNames == null
                || themeIndex < 0 || themeIndex >= themeNames.length) return null;

        int num;
        try {
            num = ThemeManager.assetNumberForStyle(themeIndex);
        } catch (Throwable ignored) {
            // The bundled artwork convention is t1..t8 in the same order as theme names.
            num = themeIndex + 1;
        }
        if (num < 1) num = themeIndex + 1;

        // 0) Complete downloaded theme package (private app storage). A missing or
        // partially-installed package list must never prevent the bundled asset fallback.
        String[] packageExts = {".webp", ".gif", ".png", ".jpg", ".jpeg", ".mp4", ".webm"};
        try {
            String[] themeIds = ThemePackageManager.idsForThemes();
            Object rootValue = ThemePackageManager.root(c);
            File packageRoot = rootValue instanceof File ? (File) rootValue
                    : rootValue instanceof String && !((String) rootValue).trim().isEmpty()
                    ? new File((String) rootValue) : null;
            if (themeIds != null && themeIndex < themeIds.length
                    && themeIds[themeIndex] != null && !themeIds[themeIndex].trim().isEmpty()
                    && packageRoot != null) {
                File packageDir = new File(packageRoot, themeIds[themeIndex]);
                for (String ext : packageExts) {
                    File packaged = new File(packageDir, slot + ext);
                    if (packaged.isFile() && packaged.length() > 512) {
                        Drawable d = (ext.equals(".mp4") || ext.equals(".webm"))
                                ? loadCachedVideoPoster(packaged) : decodeFile(packaged);
                        if (d != null) return d;
                    }
                }
            }
        } catch (Throwable ignored) {
            // Built-in artwork remains available even when package metadata is unavailable.
        }

        // 1) Check user-placed file in internal filesDir/theme_cards/
        File dir = new File(c.getFilesDir(), "theme_cards");
        for (String ext : EXTS) {
            File f = new File(dir, "t" + num + "_" + slot + ext);
            if (f.isFile()) {
                Drawable d = decodeFile(f);
                if (d != null) return d;
            }
        }
        // Theme Browser accepts videos for any slot. Render a cached poster instead of
        // spawning another MediaPlayer/decoder per small card (important on Android GPUs).
        for (String ext : VIDEO_EXTS) {
            File video = new File(dir, "t" + num + "_" + slot + ext);
            if (video.isFile()) {
                Drawable poster = loadCachedVideoPoster(video);
                if (poster != null) return poster;
            }
        }

        // 2) Check bundled APK assets/themes/t{num}/{slot}.{ext}
        for (String ext : EXTS) {
            String assetPath = "themes/t" + num + "/" + slot + ext;
            try (InputStream is = c.getAssets().open(assetPath)) {
                Drawable d;
                if (Build.VERSION.SDK_INT >= 28) {
                    d = ImageDecoder.decodeDrawable(
                            ImageDecoder.createSource(c.getAssets(), assetPath),
                            (decoder, info, src) -> decoder.setTargetSampleSize(
                                    Math.max(1, Math.min(4, info.getSize().getWidth() / 900)))
                    );
                } else {
                    d = Drawable.createFromStream(is, assetPath);
                }
                if (d != null) return d;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }


    /**
     * Never decode a user MP4 on the launcher UI thread. The first visit schedules a
     * one-time poster extraction; the cached poster is used on the next bind/reopen.
     */
    private static Drawable loadCachedVideoPoster(File video) {
        File cache = new File(video.getParentFile(), video.getName() + ".poster.jpg");
        if (!cache.isFile() || cache.length() < 512 || cache.lastModified() < video.lastModified()) {
            String key = video.getAbsolutePath();
            if (PENDING_POSTERS.add(key)) {
                try {
                    POSTER_EXECUTOR.execute(() -> {
                        try {
                            createVideoPoster(video, cache);
                        } finally {
                            PENDING_POSTERS.remove(key);
                        }
                    });
                } catch (Throwable ignored) {
                    PENDING_POSTERS.remove(key);
                }
            }
            return null;
        }
        return decodeFile(cache);
    }

    private static void createVideoPoster(File video, File cache) {
        Bitmap frame = null;
        Bitmap scaled = null;
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(video.getAbsolutePath());
            frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
        } catch (Throwable ignored) {
        } finally {
            try { retriever.release(); } catch (Throwable ignored) {}
        }
        if (frame == null) return;
        try {
            scaled = frame;
            int width = frame.getWidth();
            int height = frame.getHeight();
            int maxWidth = 960;
            if (width > maxWidth) {
                int outH = Math.max(1, Math.round(height * (maxWidth / (float) width)));
                scaled = Bitmap.createScaledBitmap(frame, maxWidth, outH, true);
            }
            File parent = cache.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) return;
            File temp = new File(parent, cache.getName() + ".tmp");
            try (java.io.FileOutputStream output = new java.io.FileOutputStream(temp)) {
                scaled.compress(Bitmap.CompressFormat.JPEG, 84, output);
                output.flush();
                output.getFD().sync();
            }
            if (!temp.renameTo(cache)) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        } catch (Throwable ignored) {
        } finally {
            if (scaled != null && scaled != frame) scaled.recycle();
            frame.recycle();
        }
    }

    private static Drawable decodeFile(File f) {
        try {
            Drawable d;
            if (Build.VERSION.SDK_INT >= 28) {
                d = ImageDecoder.decodeDrawable(
                        ImageDecoder.createSource(f),
                        (decoder, info, src) -> decoder.setTargetSampleSize(
                                Math.max(1, info.getSize().getWidth() / 900))
                );
            } else {
                d = Drawable.createFromPath(f.getPath());
            }
            return d;
        } catch (Throwable ignored) {
            return null;
        }
    }


    /** Register optional animated artwork; motion starts only while the view is attached. */
    public static void manageAnimation(View view, Drawable artwork, Context context, boolean allowMotion) {
        if (view == null || !(artwork instanceof Animatable) || !allowMotion) return;
        Animatable animatable = (Animatable) artwork;
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                synchronized (ANIMATION_LOCK) { ACTIVE_ANIMATIONS.put(v, animatable); }
                if (ThemeManager.isAnimated(context)) {
                    try { animatable.start(); } catch (Throwable ignored) {}
                }
            }
            @Override public void onViewDetachedFromWindow(View v) {
                try { animatable.stop(); } catch (Throwable ignored) {}
                synchronized (ANIMATION_LOCK) { ACTIVE_ANIMATIONS.remove(v); }
            }
        });
    }

    /** Immediately applies a motion preference change to currently visible animated views. */
    public static void refreshAnimations(Context context) {
        boolean enabled = ThemeManager.isAnimated(context);
        synchronized (ANIMATION_LOCK) {
            for (Map.Entry<View, Animatable> entry : ACTIVE_ANIMATIONS.entrySet()) {
                View view = entry.getKey();
                Animatable animatable = entry.getValue();
                if (view == null || animatable == null) continue;
                try {
                    if (enabled && view.isAttachedToWindow()) animatable.start();
                    else animatable.stop();
                } catch (Throwable ignored) {}
            }
        }
    }

    /** A dimmed CENTER_CROP backing keeps image cards full-bleed while preserving the foreground art. */
    static void addBacking(Context c, FrameLayout frame, Drawable art) {
        if (art.getConstantState() == null) return;
        ImageView back = new ImageView(c);
        back.setScaleType(ImageView.ScaleType.CENTER_CROP);
        back.setImageDrawable(art.getConstantState().newDrawable().mutate());
        back.setAlpha(0.35f);
        if (Build.VERSION.SDK_INT >= 31) {
            back.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                    28f, 28f, android.graphics.Shader.TileMode.CLAMP));
        }
        frame.addView(back, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /**
     * Wraps a glass card LinearLayout inside a rounded FrameLayout carrying
     * the slot's dedicated character pose artwork underneath the glass sheen.
     */
    public static View wrapWithArt(Context c, LinearLayout contentCard, int themeIndex, String slot, int cardAccent, float[] radii) {
        Drawable art = load(c, themeIndex, slot);
        if (art == null) {
            // No pose image yet: return the clean translucent Liquid Glass card directly
            return contentCard;
        }
        FrameLayout frame = new FrameLayout(c);
        frame.setBackground(contentCard.getBackground());
        frame.setClipToOutline(true);
        frame.setElevation(contentCard.getElevation());

        // Clear outer background from content so art shows clearly behind glass overlay
        android.graphics.drawable.Drawable glassOverlay = LiquidGlass.buildCard(c, cardAccent, radii, false, false);
        glassOverlay.setAlpha(110); // light frosted sheen over the artwork

        addBacking(c, frame, art);

        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setImageDrawable(art);
        // Only the welcome/hero artwork animates; other slots stay static to save GPU/CPU.
        // Animations run only while attached and only when the user enabled motion.
        // Only the welcome/hero slot animates to avoid multiple simultaneous decoders.
        manageAnimation(img, art, c, SLOT_WELCOME.equals(slot));
        frame.addView(img, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View scrim = new View(c);
        scrim.setBackgroundColor(0x52000000); // readability scrim so white text stays crisp
        frame.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        contentCard.setBackground(glassOverlay);
        contentCard.setElevation(0);
        frame.addView(contentCard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.FILL));
        return frame;
    }
}
