package com.movtery.zalithlauncher.feature.cloudmenu;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.fpsboost.FpsBoostPanel;
import com.movtery.zalithlauncher.feature.recorder.GameRecordingController;
import com.movtery.zalithlauncher.setting.AllSettings;
import com.movtery.zalithlauncher.setting.unit.BooleanSettingUnit;
import com.movtery.zalithlauncher.ui.subassembly.menu.MenuUtils;

import net.kdt.pojavlaunch.customcontrols.ControlLayout;

import java.io.File;
import java.util.function.Supplier;

/**
 * The "Cloud Menu": ONE button in the in-game side menu opens this tabbed window.
 * Tabs: Recording | Replay | FPS Boost | HUD | Controls
 */
public class CloudMenu {
    private static final int[] TAB_IDS = {R.id.tab_rec, R.id.tab_replay, R.id.tab_boost, R.id.tab_hud, R.id.tab_ctrl};
    private static final int[] PAGE_IDS = {R.id.page_rec, R.id.page_replay, R.id.page_boost, R.id.page_hud, R.id.page_ctrl};

    private final Activity activity;
    private final View root;
    private final Dialog dialog;
    private final GameRecordingController recording;
    private final FpsBoostPanel boostPanel;
    private final Runnable hudRefresh;
    private final Supplier<ControlLayout> controlLayout;

    private final Switch[] hudSwitches = new Switch[6];
    private final BooleanSettingUnit[] hudUnits = new BooleanSettingUnit[6];
    private boolean syncing = false;
    private int currentTab = 0;
    private Runnable virtualKeyboardAction;
    private Runnable voiceChatAction;

    /**
     * @param surfaceSupplier the game surface (for recording)
     * @param hudRefresh      re-reads the HUD settings and updates the floating info box
     * @param controlLayout   the layout holding the control buttons (for the opacity slider)
     */
    public CloudMenu(Activity activity, Supplier<View> surfaceSupplier, Runnable hudRefresh,
                     Supplier<ControlLayout> controlLayout,
                     Supplier<File> gameDir, Supplier<String> versionName) {
        this.activity = activity;
        this.hudRefresh = hudRefresh;
        this.controlLayout = controlLayout;
        this.root = LayoutInflater.from(activity).inflate(R.layout.view_cloud_menu, null, false);

        this.dialog = new Dialog(activity, R.style.CustomDialogStyle);
        this.dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        this.dialog.setContentView(root);

        this.recording = new GameRecordingController(activity, root, surfaceSupplier, this::hide);
        this.boostPanel = new FpsBoostPanel(activity, root);
        this.boostPanel.bindMods(gameDir, versionName);

        // The Cloud Menu is for SETTINGS only: the action buttons live in the gear menu
        hideAction(R.id.toggle_recording);
        hideAction(R.id.toggle_replay_buffer);
        hideAction(R.id.save_replay);

        initTabs();
        initHud();
        initOpacity();
        showTab(0);
    }

    private void hideAction(int id) {
        View v = root.findViewById(id);
        if (v != null) v.setVisibility(View.GONE);
    }

    /** Gear-menu quick buttons (Record / Replay Buffer / Save Clip) follow the recorder state. */
    public void setVirtualKeyboardAction(Runnable action) {
        this.virtualKeyboardAction = action;
    }

    public void setVoiceChatAction(Runnable action) {
        this.voiceChatAction = action;
    }

    public void attachQuickButtons(TextView rec, TextView toggle, TextView clip) {
        recording.attachQuickButtons(rec, toggle, clip);
    }

    public void quickToggleRecording() {
        recording.toggle();
    }

    public void quickToggleReplayBuffer() {
        recording.toggleReplayBuffer();
    }

    public void quickSaveClip() {
        recording.saveReplay();
    }

    public void show() {
        syncHudFromSettings();
        boostPanel.refresh();
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            w.setLayout((int) (dm.widthPixels * 0.9f), (int) (dm.heightPixels * 0.92f));
        }
    }

    public void hide() {
        if (dialog.isShowing()) dialog.dismiss();
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }

    /** Must be called when the game activity is destroyed. */
    public void release() {
        hide();
        recording.release();
    }

    // ---------------------------------------------------------------- tabs

    private void initTabs() {
        for (int i = 0; i < TAB_IDS.length; i++) {
            final int index = i;
            root.findViewById(TAB_IDS[i]).setOnClickListener(v -> showTab(index));
        }
        root.findViewById(R.id.cloud_close).setOnClickListener(v -> hide());
    }

    private void showTab(int index) {
        currentTab = index;
        for (int i = 0; i < PAGE_IDS.length; i++) {
            root.findViewById(PAGE_IDS[i]).setVisibility(i == index ? View.VISIBLE : View.GONE);
            TextView tab = root.findViewById(TAB_IDS[i]);
            tab.setAlpha(i == index ? 1f : 0.55f);
            tab.setTypeface(null, i == index ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    // ---------------------------------------------------------------- HUD switches

    private void initHud() {
        int[] switchIds = {R.id.hud_fps, R.id.hud_frametime, R.id.hud_temp, R.id.hud_ram, R.id.hud_ping, R.id.hud_net};
        int[] layoutIds = {R.id.hud_fps_layout, R.id.hud_frametime_layout, R.id.hud_temp_layout,
                R.id.hud_ram_layout, R.id.hud_ping_layout, R.id.hud_net_layout};
        hudUnits[0] = AllSettings.getGameMenuShowFPS();
        hudUnits[1] = AllSettings.getHudShowFrameTime();
        hudUnits[2] = AllSettings.getHudShowTemp();
        hudUnits[3] = AllSettings.getGameMenuShowMemory();
        hudUnits[4] = AllSettings.getHudShowPing();
        hudUnits[5] = AllSettings.getHudShowNet();

        for (int i = 0; i < switchIds.length; i++) {
            final int index = i;
            final Switch sw = root.findViewById(switchIds[i]);
            hudSwitches[i] = sw;
            sw.setChecked(hudUnits[i].getValue());
            sw.setOnCheckedChangeListener((button, checked) -> {
                if (syncing) return;
                hudUnits[index].put(checked).save();
                hudRefresh.run();
            });
            root.findViewById(layoutIds[i]).setOnClickListener(v -> sw.toggle());
        }
    }

    /** The side menu may have changed FPS / RAM since the last time. */
    private void syncHudFromSettings() {
        syncing = true;
        try {
            for (int i = 0; i < hudSwitches.length; i++) {
                hudSwitches[i].setChecked(hudUnits[i].getValue());
            }
        } finally {
            syncing = false;
        }
    }

    // ---------------------------------------------------------------- opacity slider

    private void initOpacity() {
        final SeekBar seek = root.findViewById(R.id.button_opacity);
        final TextView value = root.findViewById(R.id.button_opacity_value);
        MenuUtils.initSeekBarValue(seek, AllSettings.getButtonGlobalOpacity().getValue(), value, "%");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                MenuUtils.updateSeekbarValue(progress, value, "%");
                ControlLayout layout = controlLayout.get();
                if (layout != null) layout.refreshGlobalOpacity(progress); // live preview
                if (!fromUser) AllSettings.getButtonGlobalOpacity().put(progress).save(); // + / - buttons
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                AllSettings.getButtonGlobalOpacity().put(s.getProgress()).save();
            }
        });
        root.findViewById(R.id.button_opacity_remove).setOnClickListener(v -> MenuUtils.adjustSeekbar(seek, -1));
        root.findViewById(R.id.button_opacity_add).setOnClickListener(v -> MenuUtils.adjustSeekbar(seek, 1));

        final SeekBar gearSeek = root.findViewById(R.id.gear_opacity);
        final TextView gearValue = root.findViewById(R.id.gear_opacity_value);
        if (gearSeek != null && gearValue != null) {
            MenuUtils.initSeekBarValue(gearSeek, AllSettings.getGameMenuAlpha().getValue(), gearValue, "%");
            gearSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                    MenuUtils.updateSeekbarValue(progress, gearValue, "%");
                    AllSettings.getGameMenuAlpha().put(progress).save();
                    if (hudRefresh != null) hudRefresh.run();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {}

                @Override
                public void onStopTrackingTouch(SeekBar s) {
                    AllSettings.getGameMenuAlpha().put(s.getProgress()).save();
                    if (hudRefresh != null) hudRefresh.run();
                }
            });
            View gearMinus = root.findViewById(R.id.gear_opacity_remove);
            View gearPlus = root.findViewById(R.id.gear_opacity_add);
            if (gearMinus != null) gearMinus.setOnClickListener(v -> MenuUtils.adjustSeekbar(gearSeek, -5));
            if (gearPlus != null) gearPlus.setOnClickListener(v -> MenuUtils.adjustSeekbar(gearSeek, 5));
        }
        com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.applyThemeRecursive(root, activity);
        View vkBtn = root.findViewById(R.id.btn_virtual_keyboard_settings);
        if (vkBtn != null && vkBtn.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) vkBtn.getParent();
            TextView reloadBtn = new TextView(activity);
            reloadBtn.setText("Reload Packs & Shaders (F3+T)");
            reloadBtn.setTextColor(0xFFFFFFFF);
            reloadBtn.setTextSize(13f);
            reloadBtn.setTypeface(Typeface.DEFAULT_BOLD);
            reloadBtn.setGravity(android.view.Gravity.CENTER);
            int pad = Math.round(10 * activity.getResources().getDisplayMetrics().density);
            reloadBtn.setPadding(pad, pad, pad, pad);
            reloadBtn.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.accentButton(
                    activity, com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(activity), 10));
            reloadBtn.setOnClickListener(v -> {
                dialog.dismiss();
                org.lwjgl.glfw.CallbackBridge.sendKeyPress(292, 0, true);
                org.lwjgl.glfw.CallbackBridge.sendKeyPress(84, 0, true);
                org.lwjgl.glfw.CallbackBridge.sendKeyPress(84, 0, false);
                org.lwjgl.glfw.CallbackBridge.sendKeyPress(292, 0, false);
                android.widget.Toast.makeText(activity, "Reloading packs & shaders (F3+T)", android.widget.Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = Math.round(8 * activity.getResources().getDisplayMetrics().density);
            parent.addView(reloadBtn, rlp);

            TextView voiceBtn = new TextView(activity);
            voiceBtn.setText("Voice Chat & Mic (PUBG / Squad)");
            voiceBtn.setTextColor(0xFFFFFFFF);
            voiceBtn.setTextSize(13f);
            voiceBtn.setTypeface(Typeface.DEFAULT_BOLD);
            voiceBtn.setGravity(android.view.Gravity.CENTER);
            voiceBtn.setPadding(pad, pad, pad, pad);
            voiceBtn.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.accentButton(
                    activity, com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(activity), 10));
            voiceBtn.setOnClickListener(v -> {
                dialog.dismiss();
                if (voiceChatAction != null) voiceChatAction.run();
            });
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.topMargin = Math.round(8 * activity.getResources().getDisplayMetrics().density);
            parent.addView(voiceBtn, vlp);

            final com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager vm =
                    com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager.get(activity);
            final TextView toggleHudBtn = new TextView(activity);
            toggleHudBtn.setText(vm.isHudVisible() ? "Mic System: ON (Tap to Hide & Turn Off)" : "Mic System: OFF (Tap to Show)");
            toggleHudBtn.setTextColor(0xFFFFFFFF);
            toggleHudBtn.setTextSize(12f);
            toggleHudBtn.setTypeface(Typeface.DEFAULT_BOLD);
            toggleHudBtn.setGravity(android.view.Gravity.CENTER);
            toggleHudBtn.setPadding(pad, pad, pad, pad);
            toggleHudBtn.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(
                    activity, com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(activity), 10, false));
            toggleHudBtn.setOnClickListener(v -> {
                if (vm.isHudVisible()) {
                    vm.turnOffAndHideCompletely();
                    toggleHudBtn.setText("Mic System: OFF (Tap to Show)");
                } else {
                    vm.showHudAndRestore();
                    toggleHudBtn.setText("Mic System: ON (Tap to Hide & Turn Off)");
                }
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Math.round(6 * activity.getResources().getDisplayMetrics().density);
            parent.addView(toggleHudBtn, tlp);
        }
        if (vkBtn != null) {
            vkBtn.setOnClickListener(v -> {
                dialog.dismiss();
                if (virtualKeyboardAction != null) virtualKeyboardAction.run();
            });
        }
    }
}
