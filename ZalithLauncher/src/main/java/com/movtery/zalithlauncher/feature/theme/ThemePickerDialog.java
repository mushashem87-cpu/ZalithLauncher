package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;

import com.movtery.zalithlauncher.R;

/** "Themes" dialog: 7 cards + "Animated background" switch. Built in code, so no layout file is needed. */
public final class ThemePickerDialog {
    private ThemePickerDialog() {
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    public static void show(final Activity activity) {
        try {
            final Dialog dialog = new Dialog(activity, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));

            TextView title = new TextView(activity);
            title.setText("Themes");
            title.setTextColor(Color.WHITE);
            title.setTextSize(18);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            root.addView(title);

            TextView hint = new TextView(activity);
            hint.setText("Pick a look. The screens and the wallpaper change together.");
            hint.setTextColor(0xB3FFFFFF);
            hint.setTextSize(12);
            hint.setPadding(0, dp(activity, 2), 0, dp(activity, 8));
            root.addView(hint);

            TextView mixBtn = new TextView(activity);
            mixBtn.setText(CardThemeManager.isMixEnabled(activity)
                    ? "✦ Mix Card Themes (Active - Tap to Edit)"
                    : "✦ Mix Card Themes (Play / Version / Account)");
            mixBtn.setTextColor(Color.WHITE);
            mixBtn.setTextSize(13);
            mixBtn.setTypeface(Typeface.DEFAULT_BOLD);
            mixBtn.setGravity(Gravity.CENTER);
            mixBtn.setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9));
            GradientDrawable mixBg = new GradientDrawable();
            mixBg.setColor(0x28FFFFFF);
            mixBg.setCornerRadius(dp(activity, 10));
            mixBg.setStroke(dp(activity, 1), ThemeManager.accent(activity));
            mixBtn.setBackground(mixBg);
            LinearLayout.LayoutParams mixLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mixLp.bottomMargin = dp(activity, 6);
            mixBtn.setOnClickListener(v -> {
                dialog.dismiss();
                showCardMixDialog(activity);
            });
            root.addView(mixBtn, mixLp);

            final int current = ThemeManager.getStyle(activity);
            LinearLayout list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);

            for (int i = 0; i < ThemeManager.NAMES.length; i++) {
                final int index = i;
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(dp(activity, 12));
                bg.setColor(index == current ? 0x40FFFFFF : 0x1AFFFFFF);
                bg.setStroke(dp(activity, 1), index == current ? ThemeManager.ACCENTS[index] : 0x33FFFFFF);
                row.setBackground(bg);

                View dot = new View(activity);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(ThemeManager.ACCENTS[index]);
                dot.setBackground(dotBg);
                row.addView(dot, new LinearLayout.LayoutParams(dp(activity, 22), dp(activity, 22)));

                TextView name = new TextView(activity);
                name.setText((index + 1) + "  " + ThemeManager.NAMES[index]);
                name.setTextColor(Color.WHITE);
                name.setTextSize(15);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                nlp.setMarginStart(dp(activity, 12));
                row.addView(name, nlp);

                if (index == current) {
                    TextView sel = new TextView(activity);
                    sel.setText("Selected");
                    sel.setTextColor(ThemeManager.ACCENTS[index]);
                    sel.setTextSize(12);
                    row.addView(sel);
                }

                row.setOnClickListener(v -> {
                    CardThemeManager.resetMix(activity);
                    dialog.dismiss();
                    ThemeManager.select(activity, index);
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(activity, 8);
                list.addView(row, rlp);
            }

            ScrollView scroll = new ScrollView(activity);
            scroll.addView(list);
            root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            SwitchCompat animated = new SwitchCompat(activity);
            animated.setText("Animated background");
            animated.setTextColor(Color.WHITE);
            animated.setChecked(ThemeManager.isAnimated(activity));
            animated.setOnCheckedChangeListener((b, checked) -> {
                ThemeManager.setAnimated(activity, checked);
                try {
                    activity.recreate();
                } catch (Throwable ignored) {
                }
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.topMargin = dp(activity, 12);
            root.addView(animated, alp);

            TextView close = new TextView(activity);
            close.setText("Close");
            close.setTextColor(Color.WHITE);
            close.setGravity(Gravity.CENTER);
            close.setPadding(0, dp(activity, 10), 0, dp(activity, 10));
            GradientDrawable cbg = new GradientDrawable();
            cbg.setCornerRadius(dp(activity, 10));
            cbg.setColor(ThemeManager.ACCENTS[current]);
            close.setBackground(cbg);
            close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(activity, 10);
            root.addView(close, clp);

            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w != null) {
                int width = Math.min(dp(activity, 380), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.9f));
                int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.92f);
                w.setLayout(width, height);
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private static void showCardMixDialog(final Activity activity) {
        String[] items = new String[CardThemeManager.SLOT_NAMES.length];
        for (int i = 0; i < items.length; i++) {
            int t = CardThemeManager.getSlotTheme(activity, i);
            items[i] = CardThemeManager.SLOT_NAMES[i] + ": " + ThemeManager.NAMES[t];
        }
        new android.app.AlertDialog.Builder(activity)
                .setTitle("Mix Card Themes")
                .setItems(items, (d, slot) -> showSlotThemePicker(activity, slot))
                .setNeutralButton("Reset Mix", (d, w) -> {
                    CardThemeManager.resetMix(activity);
                    try { activity.recreate(); } catch (Throwable ignored) {}
                })
                .setPositiveButton("Done", (d, w) -> {
                    try { activity.recreate(); } catch (Throwable ignored) {}
                })
                .show();
    }

    private static void showSlotThemePicker(final Activity activity, final int slot) {
        new android.app.AlertDialog.Builder(activity)
                .setTitle("Theme for " + CardThemeManager.SLOT_NAMES[slot])
                .setItems(ThemeManager.NAMES, (d, themeIdx) -> {
                    CardThemeManager.setSlotTheme(activity, slot, themeIdx);
                    if (slot == CardThemeManager.SLOT_BG) {
                        ThemeManager.select(activity, themeIdx);
                        return;
                    }
                    showCardMixDialog(activity);
                })
                .setNegativeButton("Back", (d, w) -> showCardMixDialog(activity))
                .show();
    }
}