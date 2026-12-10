package com.movtery.zalithlauncher.feature.fpsboost;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.widget.EditText;
import androidx.core.app.ActivityCompat;
import java.io.File;
import java.util.function.Supplier;
import com.movtery.zalithlauncher.feature.perfmods.PerfMods;
import com.movtery.zalithlauncher.setting.unit.BooleanSettingUnit;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.perf.PerfBoost;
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
        final Switch smooth = root.findViewById(R.id.smooth_switch);
        smooth.setChecked(AllSettings.getSmoothMode().getValue());
        smooth.setOnCheckedChangeListener((button, checked) -> {
            AllSettings.getSmoothMode().put(checked).save();
            PerfBoost.apply(activity);
        });
        root.findViewById(R.id.smooth_layout).setOnClickListener(v -> smooth.toggle());
        bindSwitch(R.id.jvm_switch, R.id.jvm_layout, AllSettings.getJvmTuning());
        bindSwitch(R.id.fast_switch, R.id.fast_layout, AllSettings.getFastLaunch());
        bindSwitch(R.id.mic_switch, R.id.mic_layout, AllSettings.getMicCleanup());
        bindDistance(R.id.render_input, R.id.render_apply, AllSettings.getCustomRenderDistance(), "Render");
        bindDistance(R.id.sim_input, R.id.sim_apply, AllSettings.getCustomSimulationDistance(), "Simulation");
        root.findViewById(R.id.mic_permission).setOnClickListener(v -> {
            if (micGranted()) {
                Toast.makeText(activity, "Microphone is already allowed", Toast.LENGTH_SHORT).show();
            } else {
                ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.RECORD_AUDIO}, 7731);
            }
            refreshMic();
        });
        refresh();
    }

    private boolean micGranted() {
        return ActivityCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void refreshMic() {
        TextView st = root.findViewById(R.id.mic_status);
        st.setText(micGranted() ? "Microphone: allowed" : "Microphone: NOT allowed yet (voice chat needs it)");
    }

    private void bindDistance(int inputId, int applyId, final com.movtery.zalithlauncher.setting.unit.IntSettingUnit unit, final String label) {
        final EditText input = root.findViewById(inputId);
        int saved = unit.getValue();
        input.setText(saved > 0 ? String.valueOf(saved) : "");
        root.findViewById(applyId).setOnClickListener(v -> {
            int value = 0;
            try {
                String text = input.getText().toString().trim();
                if (!text.isEmpty()) value = Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
            }
            if (value != 0) value = Math.max(2, Math.min(512, value));
            unit.put(value).save();
            input.setText(value > 0 ? String.valueOf(value) : "");
            Toast.makeText(activity, value > 0
                    ? label + " distance " + value + " chunks - applies at the next game launch"
                    : label + " distance: not changed by the launcher", Toast.LENGTH_SHORT).show();
        });
    }

    private void bindSwitch(int switchId, int layoutId, final BooleanSettingUnit unit) {
        final Switch sw = root.findViewById(switchId);
        sw.setChecked(unit.getValue());
        sw.setOnCheckedChangeListener((button, checked) -> unit.put(checked).save());
        root.findViewById(layoutId).setOnClickListener(v -> sw.toggle());
    }

    /** Performance mods buttons (Modrinth, Fabric). Called once by the Cloud Menu. */
    public void bindMods(final Supplier<File> gameDir, final Supplier<String> versionName) {
        final TextView modsStatus = root.findViewById(R.id.mods_status);
        final PerfMods.Callback cb = (message, finished) -> modsStatus.setText(message);
        root.findViewById(R.id.mods_safe).setOnClickListener(v -> {
            modsStatus.setText("Starting...");
            PerfMods.install(activity, gameDir.get(), versionName.get(), PerfMods.SAFE_PACK, cb);
        });
        root.findViewById(R.id.mods_sodium).setOnClickListener(v -> {
            modsStatus.setText("Starting...");
            PerfMods.install(activity, gameDir.get(), versionName.get(), PerfMods.SODIUM, cb);
        });
        root.findViewById(R.id.mods_remove).setOnClickListener(v -> {
            modsStatus.setText("Removing...");
            PerfMods.remove(activity, gameDir.get(), cb);
        });
    }

    public void refresh() {
        refreshMic();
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
