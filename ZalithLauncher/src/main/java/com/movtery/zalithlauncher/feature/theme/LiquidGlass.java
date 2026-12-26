package com.movtery.zalithlauncher.feature.theme;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * Liquid Glass surface system (iOS 26-inspired):
 * Multi-layer translucent tinted body, top curved specular sheen,
 * bottom accent refraction glow, crisp Fresnel rim border,
 * spring press animation, and optional API 31+ backdrop blur.
 */
public final class LiquidGlass {
    private static final String KEY_ENABLED = "liquid_glass_enabled";

    private LiquidGlass() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(ThemeManager.PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context c) {
        try {
            return prefs(c).getBoolean(KEY_ENABLED, true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static void setEnabled(Context c, boolean enabled) {
        try {
            prefs(c).edit().putBoolean(KEY_ENABLED, enabled).apply();
        } catch (Throwable ignored) {
        }
    }

    public static int dp(Context c, int v) {
        return ScreenThemeHelper.dp(c, v);
    }

    private static int alpha(int color, int a) {
        return ScreenThemeHelper.alpha(color, a);
    }

    private static int blend(int a, int b, float t) {
        return ScreenThemeHelper.blend(a, b, t);
    }

    private static float[] uniformRadii(Context c, int radiusDp) {
        float px = dp(c, radiusDp);
        return new float[]{px, px, px, px, px, px, px, px};
    }

    public static Drawable buildCard(Context c, int accent, int radiusDp, boolean strongBorder) {
        return buildCard(c, accent, uniformRadii(c, radiusDp), strongBorder, false);
    }

    public static Drawable buildCard(Context c, int accent, float[] radii, boolean strongBorder, boolean dialogMode) {
        // Layer 0: translucent frosted liquid body
        int topBg = dialogMode
                ? alpha(blend(accent, Color.rgb(18, 22, 34), 0.78f), 178)
                : alpha(blend(accent, Color.rgb(20, 24, 38), 0.72f), 118);
        int botBg = dialogMode
                ? alpha(blend(accent, Color.rgb(8, 10, 18), 0.88f), 196)
                : alpha(blend(accent, Color.rgb(10, 12, 22), 0.85f), 148);
        GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{topBg, botBg});
        body.setCornerRadii(radii);

        // Layer 1: top curved specular glass sheen (white reflection fading downward)
        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x48FFFFFF, 0x16FFFFFF, 0x00FFFFFF}
        );
        sheen.setCornerRadii(radii);

        // Layer 2: subtle bottom accent refraction glow
        GradientDrawable glow = new GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{alpha(blend(accent, Color.WHITE, 0.25f), 58), 0x00000000}
        );
        glow.setCornerRadii(radii);

        // Layer 3: outer crisp Fresnel rim
        GradientDrawable rim = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x00000000, 0x00000000}
        );
        rim.setCornerRadii(radii);
        int strokeColor = strongBorder
                ? alpha(blend(accent, Color.WHITE, 0.58f), 190)
                : alpha(Color.WHITE, 118);
        rim.setStroke(Math.max(1, dp(c, 1)), strokeColor);

        // Layer 4: soft inner hairline highlight
        GradientDrawable innerRim = new GradientDrawable();
        innerRim.setColor(0x00000000);
        innerRim.setCornerRadii(radii);
        innerRim.setStroke(Math.max(1, dp(c, 1)), 0x30FFFFFF);

        LayerDrawable ld = new LayerDrawable(new Drawable[]{body, sheen, glow, innerRim, rim});
        int inset = Math.max(1, dp(c, 1));
        ld.setLayerInset(1, inset, inset, inset, inset);
        ld.setLayerInset(3, inset, inset, inset, inset);
        return ld;
    }

    public static Drawable buildButton(Context c, int accent, int radiusDp) {
        return buildButton(c, accent, uniformRadii(c, radiusDp));
    }

    public static Drawable buildButton(Context c, int accent, float[] radii) {
        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{
                        alpha(blend(accent, Color.WHITE, 0.32f), 205),
                        alpha(blend(accent, Color.BLACK, 0.18f), 225)
                }
        );
        body.setCornerRadii(radii);

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66FFFFFF, 0x20FFFFFF, 0x00FFFFFF}
        );
        sheen.setCornerRadii(radii);

        GradientDrawable rim = new GradientDrawable();
        rim.setColor(0x00000000);
        rim.setCornerRadii(radii);
        rim.setStroke(Math.max(1, dp(c, 1)), 0xBBFFFFFF);

        LayerDrawable ld = new LayerDrawable(new Drawable[]{body, sheen, rim});
        int inset = Math.max(1, dp(c, 1));
        ld.setLayerInset(1, inset, inset, inset, inset);
        return ld;
    }

    public static Drawable buildPill(Context c, int accent, float[] radii, boolean highlighted) {
        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        highlighted ? alpha(blend(accent, Color.WHITE, 0.25f), 115) : 0x36FFFFFF,
                        highlighted ? alpha(accent, 88) : 0x1AFFFFFF
                }
        );
        body.setCornerRadii(radii);

        GradientDrawable rim = new GradientDrawable();
        rim.setColor(0x00000000);
        rim.setCornerRadii(radii);
        rim.setStroke(Math.max(1, dp(c, 1)), highlighted ? alpha(blend(accent, Color.WHITE, 0.45f), 195) : 0x4DFFFFFF);

        return new LayerDrawable(new Drawable[]{body, rim});
    }

    /** Subtle iOS-like liquid spring press feedback. Safe to call alongside OnClickListener. */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressSpring(View v) {
        if (v == null) return;
        v.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.955f).scaleY(0.955f).alpha(0.92f).setDuration(90).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setInterpolator(new OvershootInterpolator(1.6f))
                        .setDuration(210).start();
            }
            return false;
        });
    }

    /** Applies real frosted backdrop blur on Android 12+ (API 31+). Only call on wallpaper/background views! */
    public static void applyBackgroundBlur(View backgroundView, float radiusPx) {
        if (backgroundView == null || Build.VERSION.SDK_INT < 31) return;
        try {
            if (radiusPx > 0f) {
                backgroundView.setRenderEffect(
                        RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                );
            } else {
                backgroundView.setRenderEffect(null);
            }
        } catch (Throwable ignored) {
        }
    }
}
