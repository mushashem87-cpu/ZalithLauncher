package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-bleed 3D theme ring with Previous / Apply / Next Liquid Glass controls. */
public final class ThemeRing {
    private ThemeRing() {}

    public static void show(Context c, Runnable unusedLegacyOpen) {
        if (c == null) return;
        if (c instanceof Activity && (((Activity) c).isFinishing() || ((Activity) c).isDestroyed())) return;
        int themes = ThemeManager.NAMES == null ? 0 : ThemeManager.NAMES.length;
        String[] ids = ThemePackageManager.idsForThemes();
        if (ids != null && ids.length > 0) themes = Math.min(themes, ids.length);
        final int count = themes; // used inside lambdas, must be final
        if (count <= 0) return;

        Dialog d = new Dialog(c, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        float dp = c.getResources().getDisplayMetrics().density;
        View[] cards = new View[count];
        float step = 360f / count;
        int currentStart = Math.max(0, Math.min(count - 1, ThemeManager.getStyle(c)));
        float[] turn = {-currentStart * step};

        Runnable place = () -> {
            int frontIdx = (((Math.round(-turn[0] / step)) % count) + count) % count;
            int accent = ThemeManager.accent(c);
            for (int i = 0; i < count; i++) {
                double a = Math.toRadians(i * step + turn[0]);
                float depth = (float) (Math.cos(a) + 1) / 2f;
                View v = cards[i];
                v.setTranslationX((float) Math.sin(a) * 260 * dp);
                v.setRotationY((float) -Math.sin(a) * 38);
                v.setScaleX(.56f + .44f * depth);
                v.setScaleY(.56f + .44f * depth);
                v.setAlpha(.30f + .70f * depth);
                v.setTranslationZ(depth * 24 * dp);
                if (v.getBackground() instanceof GradientDrawable) {
                    GradientDrawable gd = (GradientDrawable) v.getBackground();
                    gd.setStroke((int) ((i == frontIdx ? 3 : 1.5f) * dp), i == frontIdx ? accent : 0x55FFFFFF);
                }
            }
        };

        Runnable applyCurrent = () -> {
            int frontIdx = (((Math.round(-turn[0] / step)) % count) + count) % count;
            d.dismiss();
            if (c instanceof Activity) {
                ThemeManager.select((Activity) c, frontIdx);
            } else {
                ThemeManager.applyStyleSilent(c, frontIdx);
            }
        };

        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(0xF2030712);

        float[] down = new float[2];
        FrameLayout stage = new FrameLayout(c) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    down[0] = e.getX();
                    down[1] = turn[0];
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    turn[0] = down[1] + (e.getX() - down[0]) / dp * 0.42f;
                    place.run();
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    if (Math.abs(e.getX() - down[0]) < 10 * dp) {
                        if (Math.abs(e.getX() - getWidth() / 2f) < 110 * dp) {
                            applyCurrent.run();
                        }
                    } else {
                        turn[0] = Math.round(turn[0] / step) * step;
                        place.run();
                    }
                }
                return true;
            }
        };

        for (int i = 0; i < count; i++) {
            FrameLayout card = new FrameLayout(c);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFF06101E);
            bg.setCornerRadius(22 * dp);
            bg.setStroke((int) (2 * dp), 0x55FFFFFF);
            card.setBackground(bg);
            card.setClipToOutline(true);

            ImageView art = new ImageView(c);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            android.graphics.drawable.Drawable artwork = null;
            try {
                artwork = ThemeCardArt.load(c, i, ThemeCardArt.SLOT_WELCOME);
            } catch (Throwable ignored) {
            }
            if (artwork != null) {
                art.setImageDrawable(artwork);
            } else {
                TextView fallback = new TextView(c);
                fallback.setText(ThemeManager.NAMES[i]);
                fallback.setTextColor(0x66FFFFFF);
                fallback.setTextSize(22);
                fallback.setTypeface(Typeface.DEFAULT_BOLD);
                fallback.setGravity(Gravity.CENTER);
                card.addView(fallback, new FrameLayout.LayoutParams(-1, -1));
            }
            card.addView(art, new FrameLayout.LayoutParams(-1, -1));

            View scrim = new View(c);
            scrim.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, 0xCC030A18}
            ));
            card.addView(scrim, new FrameLayout.LayoutParams(-1, (int) (72 * dp), Gravity.BOTTOM));

            TextView name = new TextView(c);
            name.setText(ThemeManager.NAMES[i]);
            name.setTextColor(Color.WHITE);
            name.setTextSize(15);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setShadowLayer(8, 0, 1, Color.BLACK);
            name.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            name.setPadding((int) (8 * dp), 0, (int) (8 * dp), (int) (14 * dp));
            card.addView(name, new FrameLayout.LayoutParams(-1, -1));

            cards[i] = card;
            stage.addView(card, new FrameLayout.LayoutParams((int) (290 * dp), (int) (182 * dp), Gravity.CENTER));
        }

        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));

        // Top header pill
        TextView header = new TextView(c);
        header.setText("THEMES");
        header.setTextColor(Color.WHITE);
        header.setTextSize(15);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setLetterSpacing(0.12f);
        header.setPadding((int) (20 * dp), (int) (9 * dp), (int) (20 * dp), (int) (9 * dp));
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(0x66081830);
        hBg.setCornerRadius(20 * dp);
        hBg.setStroke((int) dp, 0x55BFEFFF);
        header.setBackground(hBg);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hlp.topMargin = (int) (18 * dp);
        root.addView(header, hlp);

        // Close pill (top-right)
        TextView closeBtn = new TextView(c);
        closeBtn.setText("Close");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(12);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setPadding((int) (16 * dp), (int) (8 * dp), (int) (16 * dp), (int) (8 * dp));
        closeBtn.setBackground(hBg.getConstantState().newDrawable().mutate());
        closeBtn.setOnClickListener(v -> d.dismiss());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        clp.topMargin = (int) (18 * dp);
        clp.rightMargin = (int) (18 * dp);
        root.addView(closeBtn, clp);

        // Bottom controls: Previous / Apply / Next
        LinearLayout ctl = new LinearLayout(c);
        ctl.setOrientation(LinearLayout.HORIZONTAL);
        ctl.setGravity(Gravity.CENTER);

        TextView prevBtn = makePill(c, "Previous", false, dp);
        prevBtn.setOnClickListener(v -> { turn[0] += step; place.run(); });

        TextView applyBtn = makePill(c, "Apply", true, dp);
        applyBtn.setOnClickListener(v -> applyCurrent.run());

        TextView nextBtn = makePill(c, "Next", false, dp);
        nextBtn.setOnClickListener(v -> { turn[0] -= step; place.run(); });

        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams((int) (116 * dp), (int) (42 * dp));
        bp.leftMargin = (int) (8 * dp);
        bp.rightMargin = (int) (8 * dp);
        ctl.addView(prevBtn, bp);
        ctl.addView(applyBtn, bp);
        ctl.addView(nextBtn, bp);

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        blp.bottomMargin = (int) (22 * dp);
        root.addView(ctl, blp);

        place.run();
        d.setContentView(root);
        d.show();
    }

    private static TextView makePill(Context c, String label, boolean primary, float dp) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        int accent = ThemeManager.accent(c);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(21 * dp);
        if (primary) {
            bg.setColor(accent);
            bg.setStroke((int) dp, 0xCCFFFFFF);
            t.setTextColor(0xFF06121F);
        } else {
            bg.setColor(0x88081830);
            bg.setStroke((int) dp, 0x66BFEFFF);
            t.setTextColor(Color.WHITE);
        }
        t.setBackground(bg);
        return t;
    }
}
