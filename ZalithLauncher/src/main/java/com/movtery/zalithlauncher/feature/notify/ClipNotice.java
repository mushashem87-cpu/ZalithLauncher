package com.movtery.zalithlauncher.feature.notify;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Medal-style notice: a small dark card with a red dot that slides in from the top of the screen
 * and goes away by itself. No sound on purpose (it must never disturb voice chat).
 */
public final class ClipNotice {
    private static View current;

    private ClipNotice() {
    }

    public static void show(final Activity activity, final String title, final String subtitle) {
        activity.runOnUiThread(() -> {
            try {
                showNow(activity, title, subtitle);
            } catch (Throwable ignored) {
            }
        });
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    private static void showNow(Activity activity, String title, String subtitle) {
        final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        if (current != null) {
            decor.removeView(current);
            current = null;
        }

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 18), dp(activity, 10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(235, 24, 24, 28));
        bg.setCornerRadius(dp(activity, 14));
        card.setBackground(bg);
        card.setElevation(dp(activity, 8));

        View dot = new View(activity);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(activity));
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(activity, 10), dp(activity, 10));
        dotLp.rightMargin = dp(activity, 10);
        card.addView(dot, dotLp);

        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(activity);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextSize(14);
        texts.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = new TextView(activity);
            s.setText(subtitle);
            s.setTextColor(Color.argb(180, 255, 255, 255));
            s.setTextSize(11);
            texts.addView(s);
        }
        card.addView(texts);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(activity, 20);
        decor.addView(card, lp);
        current = card;

        card.setTranslationY(-dp(activity, 90));
        card.setAlpha(0f);
        card.animate().translationY(0).alpha(1f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).start();

        card.postDelayed(() -> card.animate().translationY(-dp(activity, 90)).alpha(0f).setDuration(220)
                .withEndAction(() -> {
                    try {
                        decor.removeView(card);
                    } catch (Throwable ignored) {
                    }
                    if (current == card) current = null;
                }).start(), 2400);
    }
}
