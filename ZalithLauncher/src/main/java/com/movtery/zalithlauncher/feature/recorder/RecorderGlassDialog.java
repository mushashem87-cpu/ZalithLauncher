package com.movtery.zalithlauncher.feature.recorder;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Compact dark Liquid Glass prompt used by recorder flows. */
final class RecorderGlassDialog {
    private static final int BG = Color.rgb(10, 24, 43);
    private static final int EDGE = Color.rgb(143, 232, 255);
    private static final int ROOT_ID = 0x00c10ad1;
    private static final int TEXT = Color.rgb(235, 249, 255);

    private RecorderGlassDialog() {}

    static void choose(Activity activity, String title, String[] items,
                       java.util.function.IntConsumer selected) {
        Dialog dialog = create(activity, title);
        LinearLayout content = (LinearLayout) dialog.findViewById(ROOT_ID);
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            Button item = button(activity, items[i]);
            item.setOnClickListener(v -> {
                dialog.dismiss();
                selected.accept(index);
            });
            content.addView(item, params(activity, 48));
        }
        Button close = button(activity, "Close");
        close.setOnClickListener(v -> dialog.dismiss());
        content.addView(close, params(activity, 48));
        dialog.show();
        size(dialog, activity);
    }

    static Dialog confirm(Activity activity, String title, String message,
                          String positive, String negative, Runnable onPositive) {
        return confirm(activity, title, message, positive, negative, onPositive, null);
    }

    static Dialog confirm(Activity activity, String title, String message,
                          String positive, String negative, Runnable onPositive, Runnable onNegative) {
        Dialog dialog = create(activity, title);
        LinearLayout content = (LinearLayout) dialog.findViewById(ROOT_ID);
        TextView body = new TextView(activity);
        body.setText(message);
        body.setTextColor(TEXT);
        body.setTextSize(14);
        body.setPadding(4, 8, 4, 16);
        content.addView(body, params(activity, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button no = button(activity, negative);
        Button yes = button(activity, positive);
        no.setOnClickListener(v -> {
            dialog.dismiss();
            if (onNegative != null) onNegative.run();
        });
        yes.setOnClickListener(v -> {
            dialog.dismiss();
            if (onPositive != null) onPositive.run();
        });
        actions.addView(no, new LinearLayout.LayoutParams(0, dp(activity, 48), 1));
        actions.addView(yes, new LinearLayout.LayoutParams(0, dp(activity, 48), 1));
        content.addView(actions);
        dialog.show();
        size(dialog, activity);
        return dialog;
    }

    private static Dialog create(Activity a, String title) {
        Dialog d = new Dialog(a);
        LinearLayout box = new LinearLayout(a);
        box.setId(ROOT_ID);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG);
        bg.setCornerRadius(dp(a, 22));
        bg.setStroke(dp(a, 1), EDGE);
        box.setBackground(bg);
        TextView heading = new TextView(a);
        heading.setText(title);
        heading.setTextColor(EDGE);
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setPadding(0, 0, 0, dp(a, 12));
        box.addView(heading);
        d.setContentView(box);
        d.setCancelable(true);
        return d;
    }

    private static Button button(Activity a, String text) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(14);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(18, 43, 65));
        bg.setCornerRadius(dp(a, 14));
        bg.setStroke(dp(a, 1), EDGE);
        b.setBackground(bg);
        return b;
    }

    private static LinearLayout.LayoutParams params(Activity a, int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                h == ViewGroup.LayoutParams.WRAP_CONTENT ? h : dp(a, h));
        p.bottomMargin = dp(a, 8);
        return p;
    }

    private static int dp(Activity a, int value) {
        return (int) (value * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static void size(Dialog d, Activity a) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            d.getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * .88f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
}
