package com.movtery.zalithlauncher.feature.theme;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;

import com.movtery.zalithlauncher.R;

/**
 * Applies active Cloud Launcher theme styling across all screens, dialogs, switches,
 * progress bars, and "More" menus, eliminating default light-blue Android controls.
 */
public final class ScreenThemeHelper {
    private ScreenThemeHelper() {
    }

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int blend(int a, int b, float t) {
        return Color.rgb(
                Math.round(Color.red(a) * (1 - t) + Color.red(b) * t),
                Math.round(Color.green(a) * (1 - t) + Color.green(b) * t),
                Math.round(Color.blue(a) * (1 - t) + Color.blue(b) * t)
        );
    }

    public static android.graphics.drawable.Drawable glassCard(Context c, int accent, int radiusDp, boolean strongBorder) {
        if (LiquidGlass.isEnabled(c)) {
            float px = dp(c, radiusDp);
            return LiquidGlass.buildCard(c, accent, new float[]{px, px, px, px, px, px, px, px}, strongBorder, true);
        }
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{
                        alpha(blend(accent, Color.BLACK, 0.72f), 215),
                        alpha(blend(accent, Color.BLACK, 0.88f), 228)
                }
        );
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, 1), strongBorder ? alpha(accent, 185) : 0x33FFFFFF);
        return g;
    }

    public static android.graphics.drawable.Drawable accentButton(Context c, int accent, int radiusDp) {
        if (LiquidGlass.isEnabled(c)) {
            return LiquidGlass.buildButton(c, accent, radiusDp);
        }
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{blend(accent, Color.WHITE, 0.18f), blend(accent, Color.BLACK, 0.25f)}
        );
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, 1), alpha(Color.WHITE, 60));
        return g;
    }

    public static void tintSwitch(SwitchCompat sw, int accent) {
        if (sw == null) return;
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        ColorStateList thumbColors = new ColorStateList(states, new int[]{
                Color.WHITE,
                0xFFD0D5DD
        });
        ColorStateList trackColors = new ColorStateList(states, new int[]{
                accent,
                0x55FFFFFF
        });
        sw.setThumbTintList(thumbColors);
        sw.setTrackTintList(trackColors);
    }

    public static void tintCompoundButton(CompoundButton cb, int accent) {
        if (cb == null) return;
        if (cb instanceof SwitchCompat) {
            tintSwitch((SwitchCompat) cb, accent);
            return;
        }
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        ColorStateList tint = new ColorStateList(states, new int[]{accent, 0x99FFFFFF});
        if (Build.VERSION.SDK_INT >= 21) {
            cb.setButtonTintList(tint);
        }
    }

    public static void tintProgressBar(ProgressBar pb, int accent) {
        if (pb == null) return;
        ColorStateList csl = ColorStateList.valueOf(accent);
        if (Build.VERSION.SDK_INT >= 21) {
            pb.setIndeterminateTintList(csl);
            pb.setProgressTintList(csl);
            pb.setProgressBackgroundTintList(ColorStateList.valueOf(alpha(accent, 55)));
        } else if (pb.getIndeterminateDrawable() != null) {
            pb.getIndeterminateDrawable().setColorFilter(accent, PorterDuff.Mode.SRC_IN);
        }
    }

    public static void tintSeekBar(SeekBar sb, int accent) {
        if (sb == null) return;
        if (Build.VERSION.SDK_INT >= 21) {
            sb.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
            sb.setProgressTintList(ColorStateList.valueOf(accent));
            sb.setProgressBackgroundTintList(ColorStateList.valueOf(0x44FFFFFF));
        }
    }

    /**
     * Recursively tints switches, checkboxes, radio buttons, progress bars, and seekbars
     * inside a screen/fragment root so no default light-blue Android controls remain.
     */
    public static void applyThemeRecursive(View root, Context c) {
        if (root == null || c == null) return;
        int accent = ThemeManager.accent(c);
        applyThemeRecursive(root, accent);
    }

    private static void applyThemeRecursive(View v, int accent) {
        if (v instanceof SwitchCompat) {
            tintSwitch((SwitchCompat) v, accent);
        } else if (v instanceof android.widget.Switch) {
            android.widget.Switch sw = (android.widget.Switch) v;
            int[][] states = new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}};
            if (Build.VERSION.SDK_INT >= 23) {
                sw.setThumbTintList(new ColorStateList(states, new int[]{Color.WHITE, 0xFFD0D5DD}));
                sw.setTrackTintList(new ColorStateList(states, new int[]{accent, 0x55FFFFFF}));
            }
        } else if (v instanceof CheckBox || v instanceof RadioButton) {
            tintCompoundButton((CompoundButton) v, accent);
        } else if (v instanceof SeekBar) {
            tintSeekBar((SeekBar) v, accent);
        } else if (v instanceof ProgressBar) {
            tintProgressBar((ProgressBar) v, accent);
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyThemeRecursive(vg.getChildAt(i), accent);
            }
        }
    }

    /**
     * Clean glassmorphic "More" action sheet dialog replacing the plain white AlertDialog.
     */
    public static void showMoreMenu(Context c, String titleText, String[] names, Runnable[] runs) {
        if (c == null || names == null || runs == null) return;
        try {
            int accent = CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR);
            Dialog dialog = new Dialog(c, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout root = new LinearLayout(c);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
            root.setBackground(glassCard(c, accent, 16, true));

            TextView title = new TextView(c);
            title.setText(titleText != null ? titleText : "More");
            title.setTextColor(Color.WHITE);
            title.setTextSize(16);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setPadding(dp(c, 4), 0, dp(c, 4), dp(c, 10));
            root.addView(title);

            View divider = new View(c);
            divider.setBackgroundColor(alpha(accent, 140));
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
            divLp.bottomMargin = dp(c, 8);
            root.addView(divider, divLp);

            LinearLayout list = new LinearLayout(c);
            list.setOrientation(LinearLayout.VERTICAL);

            int count = Math.min(names.length, runs.length);
            for (int i = 0; i < count; i++) {
                final int idx = i;
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));

                GradientDrawable rowBg = new GradientDrawable();
                rowBg.setColor(0x1EFFFFFF);
                rowBg.setCornerRadius(dp(c, 10));
                rowBg.setStroke(dp(c, 1), 0x26FFFFFF);
                if (LiquidGlass.isEnabled(c)) {
                    float rpx = dp(c, 12);
                    row.setBackground(LiquidGlass.buildPill(c, accent, new float[]{rpx, rpx, rpx, rpx, rpx, rpx, rpx, rpx}, false));
                    LiquidGlass.attachPressSpring(row);
                } else {
                    row.setBackground(rowBg);
                }

                View bar = new View(c);
                GradientDrawable barBg = new GradientDrawable();
                barBg.setColor(accent);
                barBg.setCornerRadius(dp(c, 2));
                bar.setBackground(barBg);
                row.addView(bar, new LinearLayout.LayoutParams(dp(c, 3), dp(c, 18)));

                TextView label = new TextView(c);
                label.setText(names[i]);
                label.setTextColor(Color.WHITE);
                label.setTextSize(14);
                label.setTypeface(Typeface.DEFAULT_BOLD);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                llp.setMarginStart(dp(c, 10));
                row.addView(label, llp);

                TextView chevron = new TextView(c);
                chevron.setText(">");
                chevron.setTextColor(alpha(accent, 220));
                chevron.setTextSize(14);
                chevron.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(chevron);

                row.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (runs[idx] != null) runs[idx].run();
                });

                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(c, 6);
                list.addView(row, rlp);
            }

            ScrollView scroll = new ScrollView(c);
            scroll.addView(list);
            root.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView close = new TextView(c);
            close.setText("Close");
            close.setTextColor(Color.WHITE);
            close.setTextSize(13);
            close.setTypeface(Typeface.DEFAULT_BOLD);
            close.setGravity(Gravity.CENTER);
            close.setPadding(0, dp(c, 10), 0, dp(c, 10));
            close.setBackground(accentButton(c, accent, 10));
            close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(c, 12);
            root.addView(close, clp);

            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawableResource(android.R.color.transparent);
                int width = Math.min(dp(c, 340), (int) (c.getResources().getDisplayMetrics().widthPixels * 0.86f));
                w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }
}
