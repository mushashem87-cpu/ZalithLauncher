package com.movtery.zalithlauncher.feature.theme;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** 3D ring of the themes. Drag to spin; tap the front card to open the themes page. */
public final class ThemeRing {
    public static void show(Context c, Runnable open) {
        Dialog d = new Dialog(c, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        float dp = c.getResources().getDisplayMetrics().density;
        String[] ids = ThemePackageManager.idsForThemes();
        int count = Math.min(ids.length, ThemeManager.NAMES.length);
        View[] cards = new View[count];
        float step = 360f / count;
        float[] turn = {-ThemeManager.getStyle(c) * step};
        Runnable place = () -> {
            for (int i = 0; i < count; i++) {
                double a = Math.toRadians(i * step + turn[0]);
                float depth = (float) (Math.cos(a) + 1) / 2f;
                View v = cards[i];
                v.setTranslationX((float) Math.sin(a) * 250 * dp);
                v.setRotationY((float) -Math.sin(a) * 40);
                v.setScaleX(.5f + .5f * depth);
                v.setScaleY(.5f + .5f * depth);
                v.setAlpha(.25f + .75f * depth);
                v.setTranslationZ(depth * 20 * dp);
            }
        };
        float[] down = new float[2];
        FrameLayout root = new FrameLayout(c) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    down[0] = e.getX(); down[1] = turn[0];
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    turn[0] = down[1] + (e.getX() - down[0]) / dp * .35f;
                    place.run();
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    if (Math.abs(e.getX() - down[0]) < 10 * dp) {
                        d.dismiss();
                        // middle of the screen opens the page, outside just closes
                        if (Math.abs(e.getX() - getWidth() / 2f) < 80 * dp) open.run();
                    } else {
                        turn[0] = Math.round(turn[0] / step) * step;
                        place.run();
                    }
                }
                return true;
            }
        };
        root.setBackgroundColor(0xF2030308);
        for (int i = 0; i < count; i++) {
            FrameLayout card = new FrameLayout(c);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFF12121C);
            bg.setCornerRadius(18 * dp);
            bg.setStroke((int) (2 * dp), ThemeManager.accent(c));
            card.setBackground(bg);
            ImageView art = new ImageView(c);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            art.setImageDrawable(ThemeCardArt.load(c, i, ThemeCardArt.SLOT_WELCOME));
            card.addView(art, -1, -1);
            TextView name = new TextView(c);
            name.setText(ThemeManager.NAMES[i]);
            name.setTextColor(Color.WHITE);
            name.setShadowLayer(8, 0, 0, Color.BLACK);
            name.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            name.setPadding(0, 0, 0, (int) (12 * dp));
            card.addView(name, -1, -1);
            cards[i] = card;
            root.addView(card, new FrameLayout.LayoutParams((int) (160 * dp), (int) (230 * dp), Gravity.CENTER));
        }
        place.run();
        d.setContentView(root);
        d.show();
    }
}
