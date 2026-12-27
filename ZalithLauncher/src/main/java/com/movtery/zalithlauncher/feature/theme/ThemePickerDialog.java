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

/** Themes picker dialog: 4 Core + 4 Anime themes, Card Mix, Presets, and Animated switch. */
public final class ThemePickerDialog {
    private ThemePickerDialog() {
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    public static void show(final Activity activity) {
        try {
            ThemeAutoSorter.autoSortAll(activity);
            final int current = ThemeManager.getStyle(activity);
            final int accent = ThemeManager.ACCENTS[current];
            final Dialog dialog = new Dialog(activity, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));
            root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 16, true));

            TextView title = new TextView(activity);
            title.setText("Themes");
            title.setTextColor(Color.WHITE);
            title.setTextSize(18);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            root.addView(title);

            TextView hint = new TextView(activity);
            hint.setText("Select a theme to update all launcher screens and liquid glass accent.");
            hint.setTextColor(0xB3FFFFFF);
            hint.setTextSize(12);
            hint.setPadding(0, dp(activity, 2), 0, dp(activity, 10));
            root.addView(hint);

            LinearLayout topActions = new LinearLayout(activity);
            topActions.setOrientation(LinearLayout.HORIZONTAL);

            TextView mixBtn = makeTopChip(activity,
                    CardThemeManager.isMixEnabled(activity) ? "Card Mix (Active)" : "Card Mix",
                    accent);
            mixBtn.setOnClickListener(v -> {
                dialog.dismiss();
                showCardMixDialog(activity);
            });

            TextView presetsBtn = makeTopChip(activity, "Presets", accent);
            presetsBtn.setOnClickListener(v -> {
                dialog.dismiss();
                ThemePresetsDialog.show(activity);
            });

            TextView browseBtn = makeTopChip(activity, "Theme Store", accent);
            browseBtn.setOnClickListener(v -> {
                dialog.dismiss();
                ThemeStoreDialog.show(activity);
            });

            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            mlp.setMarginEnd(dp(activity, 6));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            plp.setMarginEnd(dp(activity, 6));
            topActions.addView(mixBtn, mlp);
            topActions.addView(presetsBtn, plp);
            topActions.addView(browseBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
            LinearLayout.LayoutParams talp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            talp.bottomMargin = dp(activity, 8);
            root.addView(topActions, talp);

            LinearLayout list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);

            list.addView(sectionHeader(activity, "Core Themes (Jin-Woo / Gojo / Sukuna / Killua)", accent));
            for (int i = 0; i < 4; i++) {
                list.addView(themeRow(activity, dialog, i, current));
            }

            TextView animeHeader = sectionHeader(activity, "Anime Girl Themes (Raiden / Makima / 2B / Boa)", accent);
            animeHeader.setPadding(dp(activity, 2), dp(activity, 12), 0, dp(activity, 2));
            list.addView(animeHeader);
            for (int i = 4; i < ThemeManager.NAMES.length; i++) {
                list.addView(themeRow(activity, dialog, i, current));
            }

            ScrollView scroll = new ScrollView(activity);
            scroll.addView(list);
            root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            SwitchCompat glassSw = new SwitchCompat(activity);
            glassSw.setText("Liquid Glass (iOS Style)");
            glassSw.setTextColor(Color.WHITE);
            glassSw.setChecked(LiquidGlass.isEnabled(activity));
            ScreenThemeHelper.tintSwitch(glassSw, accent);
            glassSw.setOnCheckedChangeListener((b, checked) -> {
                LiquidGlass.setEnabled(activity, checked);
                try {
                    activity.recreate();
                } catch (Throwable ignored) {
                }
            });
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.topMargin = dp(activity, 10);
            root.addView(glassSw, glp);

            SwitchCompat animated = new SwitchCompat(activity);
            animated.setText("Animated background");
            animated.setTextColor(Color.WHITE);
            animated.setChecked(ThemeManager.isAnimated(activity));
            ScreenThemeHelper.tintSwitch(animated, accent);
            animated.setOnCheckedChangeListener((b, checked) -> {
                ThemeManager.setAnimated(activity, checked);
                try {
                    activity.recreate();
                } catch (Throwable ignored) {
                }
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.topMargin = dp(activity, 10);
            root.addView(animated, alp);

            TextView close = new TextView(activity);
            close.setText("Close");
            close.setTextColor(Color.WHITE);
            close.setTypeface(Typeface.DEFAULT_BOLD);
            close.setGravity(Gravity.CENTER);
            close.setPadding(0, dp(activity, 10), 0, dp(activity, 10));
            close.setBackground(ScreenThemeHelper.accentButton(activity, accent, 10));
            close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(activity, 10);
            root.addView(close, clp);

            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawableResource(android.R.color.transparent);
                int width = Math.min(dp(activity, 400), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f));
                int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.90f);
                w.setLayout(width, height);
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private static TextView makeTopChip(Activity a, String label, int accent) {
        TextView btn = new TextView(a);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(13);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(a, 10), dp(a, 9), dp(a, 10), dp(a, 9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x26FFFFFF);
        bg.setCornerRadius(dp(a, 10));
        bg.setStroke(dp(a, 1), ScreenThemeHelper.alpha(accent, 180));
        btn.setBackground(bg);
        return btn;
    }

    private static TextView sectionHeader(Activity a, String label, int accent) {
        TextView tv = new TextView(a);
        tv.setText(label);
        tv.setTextColor(ScreenThemeHelper.blend(accent, Color.WHITE, 0.45f));
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(dp(a, 2), dp(a, 4), 0, dp(a, 2));
        return tv;
    }

    private static View themeRow(final Activity activity, final Dialog dialog, final int index, int current) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(activity, 11));
        bg.setColor(index == current ? 0x38FFFFFF : 0x18FFFFFF);
        bg.setStroke(dp(activity, 1), index == current ? ThemeManager.ACCENTS[index] : 0x28FFFFFF);
        row.setBackground(bg);

        View dot = new View(activity);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(ThemeManager.ACCENTS[index]);
        dot.setBackground(dotBg);
        row.addView(dot, new LinearLayout.LayoutParams(dp(activity, 18), dp(activity, 18)));

        TextView name = new TextView(activity);
        name.setText((index + 1) + ".  " + ThemeManager.NAMES[index]);
        name.setTextColor(Color.WHITE);
        name.setTextSize(14);
        name.setTypeface(index == current ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.setMarginStart(dp(activity, 12));
        row.addView(name, nlp);

        boolean installed = ThemePackageManager.isInstalled(activity, index);
        if (!installed) {
            TextView sel = new TextView(activity);
            sel.setText("Download");
            sel.setTextColor(0xFFFFC36B);
            sel.setTextSize(11);
            sel.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(sel);
        } else if (index == current) {
            TextView sel = new TextView(activity);
            sel.setText("Active");
            sel.setTextColor(ThemeManager.ACCENTS[index]);
            sel.setTextSize(11);
            sel.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(sel);
        }

        row.setOnClickListener(v -> {
            CardThemeManager.resetMix(activity);
            dialog.dismiss();
            if (ThemePackageManager.isInstalled(activity, index)) ThemeManager.select(activity, index);
            else ThemeStoreDialog.show(activity, index);
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(activity, 6);
        row.setLayoutParams(rlp);
        return row;
    }

    private static void showCardMixDialog(final Activity activity) {
        String[] items = new String[CardThemeManager.SLOT_NAMES.length + 1];
        Runnable[] runs = new Runnable[items.length];
        for (int i = 0; i < CardThemeManager.SLOT_NAMES.length; i++) {
            final int slot = i;
            int t = CardThemeManager.getSlotTheme(activity, i);
            items[i] = CardThemeManager.SLOT_NAMES[i] + "  -  " + ThemeManager.NAMES[t];
            runs[i] = () -> showSlotThemePicker(activity, slot);
        }
        items[items.length - 1] = "Reset All Slots to Default";
        runs[runs.length - 1] = () -> {
            CardThemeManager.resetMix(activity);
            try {
                activity.recreate();
            } catch (Throwable ignored) {
            }
        };
        ScreenThemeHelper.showMoreMenu(activity, "Mix Card Themes", items, runs);
    }

    private static void showSlotThemePicker(final Activity activity, final int slot) {
        String[] items = new String[ThemeManager.NAMES.length];
        Runnable[] runs = new Runnable[ThemeManager.NAMES.length];
        for (int i = 0; i < ThemeManager.NAMES.length; i++) {
            final int themeIdx = i;
            items[i] = (i + 1) + ". " + ThemeManager.NAMES[i] + (ThemePackageManager.isInstalled(activity, i) ? "" : " (Download first)");
            runs[i] = () -> {
                if (!ThemePackageManager.isInstalled(activity, themeIdx)) { ThemeStoreDialog.show(activity, themeIdx); return; }
                CardThemeManager.setSlotTheme(activity, slot, themeIdx);
                if (slot == CardThemeManager.SLOT_BG) {
                    ThemeManager.select(activity, themeIdx);
                } else {
                    try {
                        activity.recreate();
                    } catch (Throwable ignored) {
                    }
                }
            };
        }
        ScreenThemeHelper.showMoreMenu(activity, "Theme for " + CardThemeManager.SLOT_NAMES[slot], items, runs);
    }
}