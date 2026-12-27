package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.widget.SwitchCompat;

import com.google.gson.JsonObject;
import com.movtery.zalithlauncher.feature.download.utils.PlatformUtils;
import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.recorder.RecordingSettings;
import com.movtery.zalithlauncher.feature.renderer.RendererBenchmark;

import java.util.HashMap;


/**
 * Outside-of-game settings hub for all Cloud Launcher features:
 * Themes/Presets, Recording & Replay, GPU Surface Capture, Audio, Voice Clip, Virtual Keyboard,
 * Auto Renderer Benchmark, and optional CurseForge API Key.
 */
public final class CloudFeaturesDialog {
    private static final String PREFS_EXTRA = "cloud_launcher_extra";
    private static final String KEY_CF_API = "cf_api_key";

    private CloudFeaturesDialog() {
    }

    public static String getCurseForgeKey(Context c) {
        if (c == null) return "";
        try {
            return c.getApplicationContext()
                    .getSharedPreferences(PREFS_EXTRA, Context.MODE_PRIVATE)
                    .getString(KEY_CF_API, "");
        } catch (Throwable t) {
            return "";
        }
    }

    public static void setCurseForgeKey(Context c, String key) {
        if (c == null) return;
        c.getApplicationContext()
                .getSharedPreferences(PREFS_EXTRA, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CF_API, key == null ? "" : key.trim())
                .apply();
    }

    public static void show(final Activity activity) {
        try {
            final int accent = ThemeManager.accent(activity);
            final RecordingSettings rec = RecordingSettings.load(activity);
            final SharedPreferences kbdSp = activity.getSharedPreferences("cloud_kbd", Context.MODE_PRIVATE);
            final SharedPreferences voiceSp = activity.getSharedPreferences("cloud_voice", Context.MODE_PRIVATE);
            final String devId = com.movtery.zalithlauncher.feature.ban.CloudBanManager.getDeviceId(activity);

            final Dialog dialog = new Dialog(activity, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14));
            root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 16, true));

            TextView title = new TextView(activity);
            title.setText("Cloud Launcher Settings");
            title.setTextColor(Color.WHITE);
            title.setTextSize(18);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            root.addView(title);

            TextView sub = new TextView(activity);
            sub.setText("Configure themes, recording, virtual keyboard, and performance tools.");
            sub.setTextColor(0xB3FFFFFF);
            sub.setTextSize(12);
            sub.setPadding(0, dp(activity, 2), 0, dp(activity, 10));
            root.addView(sub);

            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);

            // 1. Themes & Presets row
            LinearLayout themeRow = new LinearLayout(activity);
            themeRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView themesBtn = makeBtn(activity, "Themes", accent, true);
            themesBtn.setOnClickListener(v -> {
                dialog.dismiss();
                ThemePickerDialog.show(activity);
            });
            TextView presetsBtn = makeBtn(activity, "Presets", accent, false);
            presetsBtn.setOnClickListener(v -> {
                dialog.dismiss();
                ThemePresetsDialog.show(activity);
            });
            LinearLayout.LayoutParams t1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            t1.setMarginEnd(dp(activity, 6));
            themeRow.addView(themesBtn, t1);
            themeRow.addView(presetsBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            content.addView(themeRow);

            // 2. Recording & Replay section
            content.addView(sectionHeader(activity, "Recording & Instant Replay", accent));

            SwitchCompat fps60 = makeSwitch(activity, "60 FPS Recording (otherwise 30 FPS)", rec.fps >= 60, accent);
            fps60.setOnCheckedChangeListener((b, c) -> {
                rec.fps = c ? 60 : 30;
                rec.preset = RecordingSettings.PRESET_CUSTOM;
                rec.save(activity);
            });
            content.addView(fps60);

            SwitchCompat vertical = makeSwitch(activity, "9:16 Vertical Crop (TikTok / Shorts)", rec.vertical, accent);
            vertical.setOnCheckedChangeListener((b, c) -> {
                rec.vertical = c;
                rec.preset = RecordingSettings.PRESET_CUSTOM;
                rec.save(activity);
            });
            content.addView(vertical);

            SwitchCompat zeroCopy = makeSwitch(activity, "GPU Surface Capture (GL Bridge)", rec.zeroCopy, accent);
            zeroCopy.setOnCheckedChangeListener((b, c) -> {
                rec.zeroCopy = c;
                rec.save(activity);
            });
            content.addView(zeroCopy);

            SwitchCompat recAudio = makeSwitch(activity, "Capture Microphone Audio (optional)", rec.recordAudio, accent);
            recAudio.setOnCheckedChangeListener((b, c) -> {
                rec.recordAudio = c;
                rec.save(activity);
            });
            content.addView(recAudio);
            TextView recAudioNote = new TextView(activity);
            recAudioNote.setText("Uses Android microphone input when enabled. Internal playback capture needs a separate Android screen-capture consent flow.");
            recAudioNote.setTextColor(0x99FFFFFF);
            recAudioNote.setTextSize(10);
            recAudioNote.setPadding(dp(activity, 4), 0, dp(activity, 4), dp(activity, 6));
            content.addView(recAudioNote);

            SwitchCompat mixMic = makeSwitch(activity, "Mix Mic Into Video Recording",
                    voiceSp.getBoolean("mix_recording", true), accent);
            mixMic.setOnCheckedChangeListener((b, c) -> {
                voiceSp.edit().putBoolean("mix_recording", c).apply();
                com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager.get(activity).setMixInRecording(c);
            });
            content.addView(mixMic);

            SwitchCompat zeroEcho = makeSwitch(activity, "Zero-Echo Canceler & Audio Enhancement",
                    voiceSp.getBoolean("aec_enabled", true), accent);
            zeroEcho.setOnCheckedChangeListener((b, c) -> {
                voiceSp.edit().putBoolean("aec_enabled", c).apply();
                com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager.get(activity).setAecEnabled(c);
            });
            content.addView(zeroEcho);

            SwitchCompat voiceClip = makeSwitch(activity, "Voice Command (\"Clip that\")", rec.voiceClipEnabled, accent);
            voiceClip.setOnCheckedChangeListener((b, c) -> {
                rec.voiceClipEnabled = c;
                rec.save(activity);
            });
            content.addView(voiceClip);

            SwitchCompat drawKeys = makeSwitch(activity, "Draw Keystrokes in Video", rec.drawKeystrokesInVideo, accent);
            drawKeys.setOnCheckedChangeListener((b, c) -> {
                rec.drawKeystrokesInVideo = c;
                rec.save(activity);
            });
            content.addView(drawKeys);

            // Scale slider
            final TextView scaleLabel = new TextView(activity);
            scaleLabel.setText("Video Resolution Scale: " + rec.scalePercent + "%");
            scaleLabel.setTextColor(Color.WHITE);
            scaleLabel.setTextSize(13);
            scaleLabel.setPadding(0, dp(activity, 8), 0, dp(activity, 2));
            content.addView(scaleLabel);

            SeekBar scaleBar = new SeekBar(activity);
            scaleBar.setMax(65);
            scaleBar.setProgress(Math.max(0, rec.scalePercent - 35));
            ScreenThemeHelper.tintSeekBar(scaleBar, accent);
            scaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                    rec.scalePercent = 35 + p;
                    scaleLabel.setText("Video Resolution Scale: " + rec.scalePercent + "%");
                }
                @Override public void onStartTrackingTouch(SeekBar sb) {}
                @Override public void onStopTrackingTouch(SeekBar sb) {
                    rec.preset = RecordingSettings.PRESET_CUSTOM;
                    rec.save(activity);
                }
            });
            content.addView(scaleBar);

            // 3. Virtual Keyboard section
            content.addView(sectionHeader(activity, "On-Screen Virtual Keyboard", accent));

            SwitchCompat kbdOnlyRec = makeSwitch(activity, "Show Virtual Keyboard Only While Recording",
                    kbdSp.getBoolean("only_recording", false), accent);
            kbdOnlyRec.setOnCheckedChangeListener((b, c) -> kbdSp.edit().putBoolean("only_recording", c).apply());
            content.addView(kbdOnlyRec);

            SwitchCompat kbdKeystrokes = makeSwitch(activity, "Highlight Keystrokes on Keyboard",
                    kbdSp.getBoolean("keystrokes", true), accent);
            kbdKeystrokes.setOnCheckedChangeListener((b, c) -> kbdSp.edit().putBoolean("keystrokes", c).apply());
            content.addView(kbdKeystrokes);

            // 4. Performance & API Tools
            content.addView(sectionHeader(activity, "Renderer & Platform Tools", accent));

            TextView benchBtn = makeBtn(activity, "Run Auto Renderer Benchmark", accent, false);
            benchBtn.setOnClickListener(v -> {
                RendererBenchmark.Result res = RendererBenchmark.run(activity);
                ScreenThemeHelper.showMoreMenu(
                        activity,
                        "Renderer Benchmark",
                        new String[]{
                                "Recommended: " + res.recommendedRenderer,
                                "CPU Cores: " + res.cpuCores,
                                "Vulkan: " + (res.vulkanSupported ? "Supported" : "Unavailable")
                        },
                        new Runnable[]{() -> {}, () -> {}, () -> {}}
                );
            });
            content.addView(benchBtn);

            TextView cfLabel = new TextView(activity);
            cfLabel.setText("CurseForge API Key (Optional - uses public mirror if empty)");
            cfLabel.setTextColor(0xCCFFFFFF);
            cfLabel.setTextSize(12);
            cfLabel.setPadding(0, dp(activity, 10), 0, dp(activity, 4));
            content.addView(cfLabel);

            EditText cfInput = new EditText(activity);
            cfInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            cfInput.setSingleLine(true);
            cfInput.setText(getCurseForgeKey(activity));
            cfInput.setHint("Paste custom CurseForge API key (optional)");
            cfInput.setHintTextColor(0x77FFFFFF);
            cfInput.setTextColor(Color.WHITE);
            cfInput.setTextSize(12);
            cfInput.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));
            GradientDrawable cfBg = new GradientDrawable();
            cfBg.setColor(0x22FFFFFF);
            cfBg.setCornerRadius(dp(activity, 8));
            cfBg.setStroke(dp(activity, 1), ScreenThemeHelper.alpha(accent, 140));
            cfInput.setBackground(cfBg);
            content.addView(cfInput);

            TextView saveCf = makeBtn(activity, "Save CurseForge Key", accent, false);
            LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sclp.topMargin = dp(activity, 6);
            saveCf.setOnClickListener(v -> {
                setCurseForgeKey(activity, cfInput.getText().toString());
                Toast.makeText(activity, "CurseForge key updated", Toast.LENGTH_SHORT).show();
            });
            content.addView(saveCf, sclp);

            TextView testCf = makeBtn(activity, "Test CurseForge Connection", accent, true);
            LinearLayout.LayoutParams testCfLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            testCfLp.topMargin = dp(activity, 6);
            testCf.setOnClickListener(v -> {
                testCf.setEnabled(false);
                testCf.setAlpha(0.65f);
                new Thread(() -> {
                    String result;
                    try {
                        HashMap<String, Object> params = new HashMap<>();
                        params.put("gameId", 432);
                        params.put("classId", 6);
                        params.put("pageSize", 1);
                        params.put("index", 0);
                        params.put("searchFilter", "");
                        JsonObject response = PlatformUtils.Companion.createCurseForgeApi()
                                .get("mods/search", params, JsonObject.class);
                        if (response != null && response.has("data") && response.get("data").isJsonArray()) {
                            result = "CurseForge connection OK";
                        } else {
                            result = "CurseForge responded, but returned an invalid payload";
                        }
                    } catch (Throwable error) {
                        String message = error.getMessage() == null ? "Unknown error" : error.getMessage();
                        if (message.length() > 160) message = message.substring(0, 160);
                        result = "CurseForge test failed: " + message;
                    }
                    final String display = result;
                    new Handler(Looper.getMainLooper()).post(() -> {
                        testCf.setEnabled(true);
                        testCf.setAlpha(1f);
                        Toast.makeText(activity, display, Toast.LENGTH_LONG).show();
                    });
                }, "Cloud-CurseForge-Test").start();
            });
            content.addView(testCf, testCfLp);

            ScrollView scroll = new ScrollView(activity);
            scroll.addView(content);
            root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            TextView close = makeBtn(activity, "Close", accent, true);
            close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(activity, 10);
            root.addView(close, clp);

            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawableResource(android.R.color.transparent);
                int width = Math.min(dp(activity, 420), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f));
                int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.90f);
                w.setLayout(width, height);
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private static TextView sectionHeader(Context c, String text, int accent) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(ScreenThemeHelper.blend(accent, Color.WHITE, 0.45f));
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(c, 12), 0, dp(c, 4));
        return tv;
    }

    private static SwitchCompat makeSwitch(Context c, String label, boolean checked, int accent) {
        SwitchCompat sw = new SwitchCompat(c);
        sw.setText(label);
        sw.setTextColor(Color.WHITE);
        sw.setTextSize(13);
        sw.setChecked(checked);
        sw.setPadding(0, dp(c, 5), 0, dp(c, 5));
        ScreenThemeHelper.tintSwitch(sw, accent);
        return sw;
    }

    private static TextView makeBtn(Context c, String label, int accent, boolean filled) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 10), dp(c, 9), dp(c, 10), dp(c, 9));
        t.setBackground(filled
                ? ScreenThemeHelper.accentButton(c, accent, 10)
                : ScreenThemeHelper.glassCard(c, accent, 10, true));
        return t;
    }

    private static int dp(Context c, int v) {
        return ScreenThemeHelper.dp(c, v);
    }
}
