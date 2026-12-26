package com.movtery.zalithlauncher.feature.theme;

import android.content.Context;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.io.InputStream;

/**
 * Loads dedicated per-card artwork (different poses of the same character)
 * for each of the 6 themes:
 *   - Theme folder (user files): filesDir/theme_cards/t{1..6}_{slot}.{gif|webp|png|jpg}
 *   - Bundled assets:           assets/themes/t{1..6}/{slot}.{gif|webp|png|jpg}
 * Supported slots: "sidebar", "welcome", "version", "account", "picture"
 */
public final class ThemeCardArt {
    public static final String SLOT_SIDEBAR = "sidebar";
    public static final String SLOT_WELCOME = "welcome";
    public static final String SLOT_VERSION = "version";
    public static final String SLOT_ACCOUNT = "account";
    public static final String SLOT_PICTURE = "picture";

    private static final String[] EXTS = {".gif", ".webp", ".png", ".jpg", ".jpeg"};

    private ThemeCardArt() {
    }

    public static Drawable load(Context c, int themeIndex, String slot) {
        if (c == null || slot == null) return null;
        int num = themeIndex + 1;

        // 1) Check user-placed file in internal filesDir/theme_cards/
        File dir = new File(c.getFilesDir(), "theme_cards");
        for (String ext : EXTS) {
            File f = new File(dir, "t" + num + "_" + slot + ext);
            if (f.isFile()) {
                Drawable d = decodeFile(f);
                if (d != null) return d;
            }
        }

        // 2) Check bundled APK assets/themes/t{num}/{slot}.{ext}
        for (String ext : EXTS) {
            String assetPath = "themes/t" + num + "/" + slot + ext;
            try (InputStream is = c.getAssets().open(assetPath)) {
                Drawable d;
                if (Build.VERSION.SDK_INT >= 28) {
                    byte[] bytes = readAll(is);
                    d = ImageDecoder.decodeDrawable(
                            ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes)),
                            (decoder, info, src) -> decoder.setTargetSampleSize(
                                    Math.max(1, info.getSize().getWidth() / 900))
                    );
                } else {
                    d = Drawable.createFromStream(is, assetPath);
                }
                if (d instanceof Animatable) ((Animatable) d).start();
                if (d != null) return d;
            } catch (Throwable ignored) {
            }
        }
        return null;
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
            if (d instanceof Animatable) ((Animatable) d).start();
            return d;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] readAll(InputStream is) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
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

        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setImageDrawable(art);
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
