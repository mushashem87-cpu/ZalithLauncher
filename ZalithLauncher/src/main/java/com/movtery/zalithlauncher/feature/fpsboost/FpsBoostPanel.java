package com.movtery.zalithlauncher.feature.fpsboost;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.setting.AllSettings;

/**
 * The "FPS Boost" tab of the Cloud Menu. FPS Boost is ON (Max FPS) by default.
 * Choosing a level saves it; options.txt is rewritten at every game launch.
 */
public class FpsBoostPanel {
    private static final int[] IDS = {R.id.boost_off, R.id.boost_battery, R.id.boost_balanced, R.id.boost_max};
    private static final int[] VALUES = {FpsBoost.OFF, FpsBoost.BATTERY, FpsBoost.BALANCED, FpsBoost.MAX_FPS};
    private static final String[] NAMES = {"OFF", "Battery", "Balanced", "Max FPS"};

    private final Activity activity;
    private final View root;
    private final TextView status;

    public FpsBoostPanel(Activity activity, View menuRoot) {
        this.activity = activity;
        this.root = menuRoot;
        this.status = menuRoot.findViewById(R.id.boost_status);

        for (int i = 0; i < IDS.length; i++) {
            final int value = VALUES[i];
            root.findViewById(IDS[i]).setOnClickListener(v -> {
                AllSettings.getFpsBoostPreset().put(value).save();
                refresh();
                Toast.makeText(activity, value == FpsBoost.OFF
                        ? "FPS Boost OFF. Your original values come back on next game launch"
                        : "FPS Boost saved. It is applied on next game launch", Toast.LENGTH_LONG).show();
            });
        }
        refresh();
    }

    public void refresh() {
        int current = AllSettings.getFpsBoostPreset().getValue();
        for (int i = 0; i < IDS.length; i++) {
            TextView tv = root.findViewById(IDS[i]);
            boolean selected = VALUES[i] == current;
            tv.setAlpha(selected ? 1f : 0.5f);
            tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        String name = NAMES[0];
        for (int i = 0; i < VALUES.length; i++) if (VALUES[i] == current) name = NAMES[i];
        status.setText("Current level: " + name + (current == FpsBoost.OFF ? "" : "  (applied at every launch)"));
    }
}
