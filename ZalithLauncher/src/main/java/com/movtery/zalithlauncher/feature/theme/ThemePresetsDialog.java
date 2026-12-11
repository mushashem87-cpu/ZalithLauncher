package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;

import java.util.List;

/**
 * Dedicated Presets dialog: Save current setup, Apply, Rename, Delete, Import, Export.
 */
public final class ThemePresetsDialog {
    private ThemePresetsDialog() {
    }

    public static void show(final Activity activity) {
        try {
            final int accent = ThemeManager.accent(activity);
            final Dialog dialog = new Dialog(activity, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));
            root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 16, true));

            TextView title = new TextView(activity);
            title.setText("Theme Presets");
            title.setTextColor(Color.WHITE);
            title.setTextSize(18);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            root.addView(title);

            TextView hint = new TextView(activity);
            hint.setText("Save, apply, rename, delete, or share your theme and card mix setups.");
            hint.setTextColor(0xB3FFFFFF);
            hint.setTextSize(12);
            hint.setPadding(0, dp(activity, 2), 0, dp(activity, 10));
            root.addView(hint);

            LinearLayout actionsRow = new LinearLayout(activity);
            actionsRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView saveBtn = makeActionButton(activity, "Save Current", accent, true);
            TextView importBtn = makeActionButton(activity, "Import JSON", accent, false);

            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp1.setMarginEnd(dp(activity, 6));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            actionsRow.addView(saveBtn, lp1);
            actionsRow.addView(importBtn, lp2);
            root.addView(actionsRow);

            final LinearLayout list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);
            ScrollView scroll = new ScrollView(activity);
            scroll.addView(list);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            slp.topMargin = dp(activity, 10);
            root.addView(scroll, slp);

            final Runnable[] rebuild = new Runnable[1];
            rebuild[0] = () -> {
                list.removeAllViews();
                List<ThemePresetsManager.Preset> presets = ThemePresetsManager.list(activity);
                if (presets.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText("No saved presets yet. Tap Save Current to store this look.");
                    empty.setTextColor(0x99FFFFFF);
                    empty.setTextSize(13);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(dp(activity, 12), dp(activity, 24), dp(activity, 12), dp(activity, 24));
                    list.addView(empty);
                    return;
                }
                for (final ThemePresetsManager.Preset p : presets) {
                    int pAccent = ThemeManager.ACCENTS[Math.max(0, Math.min(p.mainTheme, ThemeManager.ACCENTS.length - 1))];
                    LinearLayout card = new LinearLayout(activity);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
                    card.setBackground(ScreenThemeHelper.glassCard(activity, pAccent, 12, false));

                    TextView pName = new TextView(activity);
                    pName.setText(p.name);
                    pName.setTextColor(Color.WHITE);
                    pName.setTextSize(14);
                    pName.setTypeface(Typeface.DEFAULT_BOLD);
                    card.addView(pName);

                    TextView pMeta = new TextView(activity);
                    String baseName = ThemeManager.NAMES[Math.max(0, Math.min(p.mainTheme, ThemeManager.NAMES.length - 1))];
                    pMeta.setText(baseName + (p.mixEnabled ? "  |  Custom Card Mix" : "") + (p.animated ? "  |  Animated" : ""));
                    pMeta.setTextColor(0xB3FFFFFF);
                    pMeta.setTextSize(11);
                    pMeta.setPadding(0, dp(activity, 2), 0, dp(activity, 8));
                    card.addView(pMeta);

                    LinearLayout btnRow = new LinearLayout(activity);
                    btnRow.setOrientation(LinearLayout.HORIZONTAL);

                    TextView applyBtn = makeSmallChip(activity, "Apply", pAccent, true);
                    applyBtn.setOnClickListener(v -> {
                        dialog.dismiss();
                        ThemePresetsManager.apply(activity, p);
                    });

                    TextView renameBtn = makeSmallChip(activity, "Rename", pAccent, false);
                    renameBtn.setOnClickListener(v -> showInputDialog(activity, "Rename Preset", p.name, text -> {
                        ThemePresetsManager.rename(activity, p.id, text);
                        rebuild[0].run();
                    }));

                    TextView exportBtn = makeSmallChip(activity, "Export", pAccent, false);
                    exportBtn.setOnClickListener(v -> {
                        String json = ThemePresetsManager.exportJson(p);
                        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("CloudThemePreset", json));
                        Toast.makeText(activity, "Preset JSON copied to clipboard", Toast.LENGTH_SHORT).show();
                    });

                    TextView delBtn = makeSmallChip(activity, "Delete", 0xFFE04848, false);
                    delBtn.setOnClickListener(v -> {
                        ThemePresetsManager.delete(activity, p.id);
                        rebuild[0].run();
                    });

                    btnRow.addView(applyBtn, chipLp(activity, true));
                    btnRow.addView(renameBtn, chipLp(activity, true));
                    btnRow.addView(exportBtn, chipLp(activity, true));
                    btnRow.addView(delBtn, chipLp(activity, false));
                    card.addView(btnRow);

                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    clp.bottomMargin = dp(activity, 8);
                    list.addView(card, clp);
                }
            };
            rebuild[0].run();

            saveBtn.setOnClickListener(v -> showInputDialog(activity, "Save Current Preset", "", text -> {
                ThemePresetsManager.saveCurrent(activity, text);
                rebuild[0].run();
            }));

            importBtn.setOnClickListener(v -> showInputDialog(activity, "Paste Preset JSON", "", text -> {
                ThemePresetsManager.Preset imported = ThemePresetsManager.importJson(activity, text);
                if (imported == null) {
                    Toast.makeText(activity, "Invalid preset JSON", Toast.LENGTH_SHORT).show();
                } else {
                    rebuild[0].run();
                    Toast.makeText(activity, "Imported: " + imported.name, Toast.LENGTH_SHORT).show();
                }
            }));

            TextView close = makeActionButton(activity, "Close", accent, false);
            close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(activity, 10);
            root.addView(close, clp);

            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawableResource(android.R.color.transparent);
                int width = Math.min(dp(activity, 400), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f));
                int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.88f);
                w.setLayout(width, height);
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private interface TextCallback {
        void onSubmit(String text);
    }

    private static void showInputDialog(Activity activity, String titleText, String initial, TextCallback cb) {
        int accent = ThemeManager.accent(activity);
        Dialog d = new Dialog(activity, R.style.CustomDialogStyle);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));
        root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 14, true));

        TextView title = new TextView(activity);
        title.setText(titleText);
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        EditText input = new EditText(activity);
        input.setText(initial);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0x88FFFFFF);
        input.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 10), dp(activity, 10));
        GradientDrawable inBg = new GradientDrawable();
        inBg.setColor(0x22FFFFFF);
        inBg.setCornerRadius(dp(activity, 8));
        inBg.setStroke(dp(activity, 1), ScreenThemeHelper.alpha(accent, 150));
        input.setBackground(inBg);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(activity, 10);
        root.addView(input, ilp);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancel = makeActionButton(activity, "Cancel", accent, false);
        TextView ok = makeActionButton(activity, "Save", accent, true);
        cancel.setOnClickListener(v -> d.dismiss());
        ok.setOnClickListener(v -> {
            d.dismiss();
            cb.onSubmit(input.getText().toString());
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.setMarginEnd(dp(activity, 6));
        row.addView(cancel, b1);
        row.addView(ok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(activity, 12);
        root.addView(row, rlp);

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            d.getWindow().setLayout(Math.min(dp(activity, 340), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.85f)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private static TextView makeActionButton(Context c, String label, int accent, boolean filled) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 10), dp(c, 9), dp(c, 10), dp(c, 9));
        if (filled) {
            t.setBackground(ScreenThemeHelper.accentButton(c, accent, 10));
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x22FFFFFF);
            g.setCornerRadius(dp(c, 10));
            g.setStroke(dp(c, 1), ScreenThemeHelper.alpha(accent, 140));
            t.setBackground(g);
        }
        return t;
    }

    private static TextView makeSmallChip(Context c, String label, int accent, boolean filled) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(11);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 6));
        GradientDrawable g = new GradientDrawable();
        g.setColor(filled ? accent : 0x24FFFFFF);
        g.setCornerRadius(dp(c, 8));
        if (!filled) g.setStroke(dp(c, 1), ScreenThemeHelper.alpha(accent, 140));
        t.setBackground(g);
        return t;
    }

    private static LinearLayout.LayoutParams chipLp(Context c, boolean marginEnd) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (marginEnd) lp.setMarginEnd(dp(c, 5));
        return lp;
    }

    private static int dp(Context c, int v) {
        return ScreenThemeHelper.dp(c, v);
    }
}
