package com.movtery.zalithlauncher.feature.keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;

import net.kdt.pojavlaunch.LwjglGlfwKeycode;

import org.lwjgl.glfw.CallbackBridge;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Floating on-screen virtual keyboard + live keystrokes overlay for in-game use.
 * Sends real GLFW keycodes via CallbackBridge.sendKeyPress so any mod keybind works.
 * Floats as an Android View over the SurfaceView, so PixelCopy recordings never capture it.
 */
public class OnScreenKeyboardOverlay {
    public static final int MODE_HALF = 0;
    public static final int MODE_FULL = 1;
    public static final int MODE_CUSTOM = 2;

    private static final String PREFS = "cloud_kbd";
    private static final String KEY_VISIBLE = "visible";
    private static final String KEY_MODE = "mode";
    private static final String KEY_SCALE = "scale_pct";
    private static final String KEY_OPACITY = "opacity_pct";
    private static final String KEY_ONLY_REC = "only_while_rec";
    private static final String KEY_POS_X = "pos_x";
    private static final String KEY_POS_Y = "pos_y";
    private static final String KEY_CUSTOM_KEYS = "custom_keys";

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static WeakReference<OnScreenKeyboardOverlay> sInstance = new WeakReference<>(null);
    private static boolean sRecordingActive = false;

    private final Activity activity;
    private final FrameLayout parent;
    private final SharedPreferences prefs;
    private final LinearLayout rootContainer;
    private final LinearLayout keysContainer;
    private final TextView dragHandle;
    private final Map<Integer, List<TextView>> keyViews = new HashMap<>();

    private int mode;
    private int scalePct;
    private int opacityPct;
    private boolean userVisible;
    private boolean onlyWhileRec;
    private boolean learnMode = false;
    private int accentColor;
    private TextView learnBanner;

    private static class KeyDef {
        final String label;
        final int code;
        final float weight;

        KeyDef(String label, int code, float weight) {
            this.label = label;
            this.code = code;
            this.weight = weight;
        }
    }

    private static final KeyDef[] ALL_CUSTOM_CANDIDATES = new KeyDef[] {
            new KeyDef("Esc", LwjglGlfwKeycode.GLFW_KEY_ESCAPE, 1.2f),
            new KeyDef("Tab", LwjglGlfwKeycode.GLFW_KEY_TAB, 1.2f),
            new KeyDef("1", LwjglGlfwKeycode.GLFW_KEY_1, 1f),
            new KeyDef("2", LwjglGlfwKeycode.GLFW_KEY_2, 1f),
            new KeyDef("3", LwjglGlfwKeycode.GLFW_KEY_3, 1f),
            new KeyDef("4", LwjglGlfwKeycode.GLFW_KEY_4, 1f),
            new KeyDef("5", LwjglGlfwKeycode.GLFW_KEY_5, 1f),
            new KeyDef("Q", LwjglGlfwKeycode.GLFW_KEY_Q, 1f),
            new KeyDef("W", LwjglGlfwKeycode.GLFW_KEY_W, 1f),
            new KeyDef("E", LwjglGlfwKeycode.GLFW_KEY_E, 1f),
            new KeyDef("R", LwjglGlfwKeycode.GLFW_KEY_R, 1f),
            new KeyDef("F", LwjglGlfwKeycode.GLFW_KEY_F, 1f),
            new KeyDef("H", LwjglGlfwKeycode.GLFW_KEY_H, 1f),
            new KeyDef("A", LwjglGlfwKeycode.GLFW_KEY_A, 1f),
            new KeyDef("S", LwjglGlfwKeycode.GLFW_KEY_S, 1f),
            new KeyDef("D", LwjglGlfwKeycode.GLFW_KEY_D, 1f),
            new KeyDef("Shift", LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT, 1.5f),
            new KeyDef("Ctrl", LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, 1.4f),
            new KeyDef("Space", LwjglGlfwKeycode.GLFW_KEY_SPACE, 2.2f),
            new KeyDef("X", LwjglGlfwKeycode.GLFW_KEY_X, 1f),
            new KeyDef("C", LwjglGlfwKeycode.GLFW_KEY_C, 1f),
            new KeyDef("V", LwjglGlfwKeycode.GLFW_KEY_V, 1f),
            new KeyDef("B", LwjglGlfwKeycode.GLFW_KEY_B, 1f),
            new KeyDef("G", LwjglGlfwKeycode.GLFW_KEY_G, 1f),
            new KeyDef("Z", LwjglGlfwKeycode.GLFW_KEY_Z, 1f)
    };

    public OnScreenKeyboardOverlay(Activity activity, FrameLayout parent) {
        this.activity = activity;
        this.parent = parent;
        this.prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.accentColor = resolveAccentColor(activity);

        this.mode = prefs.getInt(KEY_MODE, MODE_HALF);
        this.scalePct = prefs.getInt(KEY_SCALE, 100);
        this.opacityPct = prefs.getInt(KEY_OPACITY, 85);
        this.userVisible = prefs.getBoolean(KEY_VISIBLE, false);
        this.onlyWhileRec = prefs.getBoolean(KEY_ONLY_REC, false);

        this.rootContainer = new LinearLayout(activity);
        this.rootContainer.setOrientation(LinearLayout.VERTICAL);
        this.rootContainer.setPadding(dp(4), dp(3), dp(4), dp(4));
        this.rootContainer.setBackground(makeBoxDrawable(0xCC101016, 0x55FFFFFF, 10));
        this.rootContainer.setElevation(dp(6));

        // Top drag + mini toolbar
        LinearLayout topBar = new LinearLayout(activity);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(2), 0, dp(2), dp(3));

        this.dragHandle = new TextView(activity);
        this.dragHandle.setText("≡ Keyboard (Drag)");
        this.dragHandle.setTextColor(0xDDFFFFFF);
        this.dragHandle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        this.dragHandle.setPadding(dp(4), dp(2), dp(8), dp(2));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(this.dragHandle, handleLp);

        TextView gearBtn = makeMiniBarButton("⚙", v -> showSettingsDialog());
        TextView hideBtn = makeMiniBarButton("✕", v -> setUserVisible(false));
        topBar.addView(gearBtn);
        topBar.addView(hideBtn);
        this.rootContainer.addView(topBar);

        this.learnBanner = new TextView(activity);
        this.learnBanner.setText("LEARN MODE: Tap any key...");
        this.learnBanner.setTextColor(Color.WHITE);
        this.learnBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        this.learnBanner.setGravity(Gravity.CENTER);
        this.learnBanner.setPadding(dp(4), dp(2), dp(4), dp(2));
        this.learnBanner.setBackground(makeBoxDrawable(accentColor, 0xFFFFFFFF, 6));
        this.learnBanner.setVisibility(View.GONE);
        this.rootContainer.addView(this.learnBanner);

        this.keysContainer = new LinearLayout(activity);
        this.keysContainer.setOrientation(LinearLayout.VERTICAL);
        this.rootContainer.addView(this.keysContainer);

        setupDrag(this.dragHandle);

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        flp.gravity = Gravity.BOTTOM | Gravity.START;
        flp.leftMargin = dp(12);
        flp.bottomMargin = dp(12);
        parent.addView(this.rootContainer, flp);

        restorePosition();
        rebuildKeys();
        applyVisualSettings();
        refreshVisibility();

        sInstance = new WeakReference<>(this);
    }

    private TextView makeMiniBarButton(String text, View.OnClickListener onClick) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(7), dp(1), dp(7), dp(1));
        tv.setOnClickListener(onClick);
        return tv;
    }

    private void setupDrag(View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float downRawX, downRawY, startX, startY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = rootContainer.getTranslationX();
                        startY = rootContainer.getTranslationY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        rootContainer.setTranslationX(startX + (event.getRawX() - downRawX));
                        rootContainer.setTranslationY(startY + (event.getRawY() - downRawY));
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        prefs.edit()
                                .putFloat(KEY_POS_X, rootContainer.getTranslationX())
                                .putFloat(KEY_POS_Y, rootContainer.getTranslationY())
                                .apply();
                        return true;
                }
                return false;
            }
        });
    }

    private void restorePosition() {
        rootContainer.setTranslationX(prefs.getFloat(KEY_POS_X, 0f));
        rootContainer.setTranslationY(prefs.getFloat(KEY_POS_Y, 0f));
    }

    public void resetPosition() {
        rootContainer.setTranslationX(0f);
        rootContainer.setTranslationY(0f);
        prefs.edit().remove(KEY_POS_X).remove(KEY_POS_Y).apply();
    }

    public void toggleVisible() {
        setUserVisible(!userVisible);
    }

    public void setUserVisible(boolean visible) {
        this.userVisible = visible;
        prefs.edit().putBoolean(KEY_VISIBLE, visible).apply();
        refreshVisibility();
    }

    public boolean isUserVisible() {
        return userVisible;
    }

    public void refreshVisibility() {
        boolean show = userVisible && (!onlyWhileRec || sRecordingActive);
        rootContainer.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    public static void setRecordingActive(boolean active) {
        sRecordingActive = active;
        OnScreenKeyboardOverlay inst = sInstance.get();
        if (inst != null) {
            MAIN_HANDLER.post(inst::refreshVisibility);
        }
    }

    public static void notifyKey(int glfwKey, boolean isDown) {
        OnScreenKeyboardOverlay inst = sInstance.get();
        if (inst == null) return;
        MAIN_HANDLER.post(() -> inst.highlightKey(glfwKey, isDown));
    }

    private void highlightKey(int glfwKey, boolean isDown) {
        List<TextView> list = keyViews.get(glfwKey);
        if (list == null) return;
        for (TextView tv : list) {
            tv.setBackground(makeBoxDrawable(
                    isDown ? accentColor : 0xAA22222E,
                    isDown ? 0xFFFFFFFF : 0x44FFFFFF,
                    6
            ));
        }
    }

    private void applyVisualSettings() {
        float scale = Math.max(0.6f, Math.min(1.6f, scalePct / 100f));
        rootContainer.setScaleX(scale);
        rootContainer.setScaleY(scale);
        rootContainer.setAlpha(Math.max(0.2f, Math.min(1.0f, opacityPct / 100f)));
    }

    private void rebuildKeys() {
        keysContainer.removeAllViews();
        keyViews.clear();

        List<KeyDef[]> rows = new ArrayList<>();
        if (mode == MODE_HALF) {
            rows.add(new KeyDef[]{
                    new KeyDef("Esc", LwjglGlfwKeycode.GLFW_KEY_ESCAPE, 1.1f),
                    new KeyDef("1", LwjglGlfwKeycode.GLFW_KEY_1, 1f),
                    new KeyDef("2", LwjglGlfwKeycode.GLFW_KEY_2, 1f),
                    new KeyDef("3", LwjglGlfwKeycode.GLFW_KEY_3, 1f),
                    new KeyDef("4", LwjglGlfwKeycode.GLFW_KEY_4, 1f),
                    new KeyDef("5", LwjglGlfwKeycode.GLFW_KEY_5, 1f),
                    new KeyDef("Tab", LwjglGlfwKeycode.GLFW_KEY_TAB, 1.1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Q", LwjglGlfwKeycode.GLFW_KEY_Q, 1f),
                    new KeyDef("W", LwjglGlfwKeycode.GLFW_KEY_W, 1f),
                    new KeyDef("E", LwjglGlfwKeycode.GLFW_KEY_E, 1f),
                    new KeyDef("R", LwjglGlfwKeycode.GLFW_KEY_R, 1f),
                    new KeyDef("F", LwjglGlfwKeycode.GLFW_KEY_F, 1f),
                    new KeyDef("H", LwjglGlfwKeycode.GLFW_KEY_H, 1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Shift", LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT, 1.3f),
                    new KeyDef("A", LwjglGlfwKeycode.GLFW_KEY_A, 1f),
                    new KeyDef("S", LwjglGlfwKeycode.GLFW_KEY_S, 1f),
                    new KeyDef("D", LwjglGlfwKeycode.GLFW_KEY_D, 1f),
                    new KeyDef("Ctrl", LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, 1.2f),
                    new KeyDef("Space", LwjglGlfwKeycode.GLFW_KEY_SPACE, 1.8f)
            });
        } else if (mode == MODE_FULL) {
            rows.add(new KeyDef[]{
                    new KeyDef("Esc", LwjglGlfwKeycode.GLFW_KEY_ESCAPE, 1.2f),
                    new KeyDef("1", LwjglGlfwKeycode.GLFW_KEY_1, 1f),
                    new KeyDef("2", LwjglGlfwKeycode.GLFW_KEY_2, 1f),
                    new KeyDef("3", LwjglGlfwKeycode.GLFW_KEY_3, 1f),
                    new KeyDef("4", LwjglGlfwKeycode.GLFW_KEY_4, 1f),
                    new KeyDef("5", LwjglGlfwKeycode.GLFW_KEY_5, 1f),
                    new KeyDef("6", LwjglGlfwKeycode.GLFW_KEY_6, 1f),
                    new KeyDef("7", LwjglGlfwKeycode.GLFW_KEY_7, 1f),
                    new KeyDef("8", LwjglGlfwKeycode.GLFW_KEY_8, 1f),
                    new KeyDef("9", LwjglGlfwKeycode.GLFW_KEY_9, 1f),
                    new KeyDef("0", LwjglGlfwKeycode.GLFW_KEY_0, 1f),
                    new KeyDef("⌫", LwjglGlfwKeycode.GLFW_KEY_BACKSPACE, 1.3f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Tab", LwjglGlfwKeycode.GLFW_KEY_TAB, 1.3f),
                    new KeyDef("Q", LwjglGlfwKeycode.GLFW_KEY_Q, 1f),
                    new KeyDef("W", LwjglGlfwKeycode.GLFW_KEY_W, 1f),
                    new KeyDef("E", LwjglGlfwKeycode.GLFW_KEY_E, 1f),
                    new KeyDef("R", LwjglGlfwKeycode.GLFW_KEY_R, 1f),
                    new KeyDef("T", LwjglGlfwKeycode.GLFW_KEY_T, 1f),
                    new KeyDef("Y", LwjglGlfwKeycode.GLFW_KEY_Y, 1f),
                    new KeyDef("U", LwjglGlfwKeycode.GLFW_KEY_U, 1f),
                    new KeyDef("I", LwjglGlfwKeycode.GLFW_KEY_I, 1f),
                    new KeyDef("O", LwjglGlfwKeycode.GLFW_KEY_O, 1f),
                    new KeyDef("P", LwjglGlfwKeycode.GLFW_KEY_P, 1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Shift", LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT, 1.5f),
                    new KeyDef("A", LwjglGlfwKeycode.GLFW_KEY_A, 1f),
                    new KeyDef("S", LwjglGlfwKeycode.GLFW_KEY_S, 1f),
                    new KeyDef("D", LwjglGlfwKeycode.GLFW_KEY_D, 1f),
                    new KeyDef("F", LwjglGlfwKeycode.GLFW_KEY_F, 1f),
                    new KeyDef("G", LwjglGlfwKeycode.GLFW_KEY_G, 1f),
                    new KeyDef("H", LwjglGlfwKeycode.GLFW_KEY_H, 1f),
                    new KeyDef("J", LwjglGlfwKeycode.GLFW_KEY_J, 1f),
                    new KeyDef("K", LwjglGlfwKeycode.GLFW_KEY_K, 1f),
                    new KeyDef("L", LwjglGlfwKeycode.GLFW_KEY_L, 1f),
                    new KeyDef("↵", LwjglGlfwKeycode.GLFW_KEY_ENTER, 1.4f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Ctrl", LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, 1.4f),
                    new KeyDef("Z", LwjglGlfwKeycode.GLFW_KEY_Z, 1f),
                    new KeyDef("X", LwjglGlfwKeycode.GLFW_KEY_X, 1f),
                    new KeyDef("C", LwjglGlfwKeycode.GLFW_KEY_C, 1f),
                    new KeyDef("V", LwjglGlfwKeycode.GLFW_KEY_V, 1f),
                    new KeyDef("B", LwjglGlfwKeycode.GLFW_KEY_B, 1f),
                    new KeyDef("N", LwjglGlfwKeycode.GLFW_KEY_N, 1f),
                    new KeyDef("M", LwjglGlfwKeycode.GLFW_KEY_M, 1f),
                    new KeyDef("Space", LwjglGlfwKeycode.GLFW_KEY_SPACE, 3.0f)
            });
        } else {
            // Custom mode
            Set<String> enabled = getCustomKeysSet();
            List<KeyDef> currentRow = new ArrayList<>();
            for (KeyDef kd : ALL_CUSTOM_CANDIDATES) {
                if (enabled.contains(String.valueOf(kd.code))) {
                    currentRow.add(kd);
                    if (currentRow.size() >= 6) {
                        rows.add(currentRow.toArray(new KeyDef[0]));
                        currentRow = new ArrayList<>();
                    }
                }
            }
            if (!currentRow.isEmpty()) rows.add(currentRow.toArray(new KeyDef[0]));
            if (rows.isEmpty()) {
                rows.add(new KeyDef[]{
                        new KeyDef("W", LwjglGlfwKeycode.GLFW_KEY_W, 1f),
                        new KeyDef("A", LwjglGlfwKeycode.GLFW_KEY_A, 1f),
                        new KeyDef("S", LwjglGlfwKeycode.GLFW_KEY_S, 1f),
                        new KeyDef("D", LwjglGlfwKeycode.GLFW_KEY_D, 1f),
                        new KeyDef("Space", LwjglGlfwKeycode.GLFW_KEY_SPACE, 2f)
                });
            }
        }

        int keyH = dp(mode == MODE_FULL ? 26 : 30);
        int unitW = dp(mode == MODE_FULL ? 26 : 32);

        for (KeyDef[] row : rows) {
            LinearLayout rowLayout = new LinearLayout(activity);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            rowLayout.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(2);

            for (KeyDef kd : row) {
                TextView btn = new TextView(activity);
                btn.setText(kd.label);
                btn.setTextColor(Color.WHITE);
                btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, mode == MODE_FULL ? 10 : 11);
                btn.setGravity(Gravity.CENTER);
                btn.setSingleLine(true);
                btn.setBackground(makeBoxDrawable(0xAA22222E, 0x44FFFFFF, 6));

                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        Math.round(unitW * kd.weight), keyH);
                blp.leftMargin = dp(2);
                blp.rightMargin = dp(2);

                btn.setOnTouchListener((v, event) -> {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        highlightKey(kd.code, true);
                        if (learnMode) {
                            learnMode = false;
                            learnBanner.setVisibility(View.GONE);
                            Toast.makeText(activity, "Learned key: " + kd.label + " (GLFW " + kd.code + ")", Toast.LENGTH_SHORT).show();
                            addCustomKey(kd.code);
                            return true;
                        }
                        try {
                            CallbackBridge.sendKeyPress(kd.code, CallbackBridge.getCurrentMods(), true);
                        } catch (Throwable ignored) {}
                        return true;
                    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        highlightKey(kd.code, false);
                        if (!learnMode) {
                            try {
                                CallbackBridge.sendKeyPress(kd.code, CallbackBridge.getCurrentMods(), false);
                            } catch (Throwable ignored) {}
                        }
                        return true;
                    }
                    return false;
                });

                List<TextView> list = keyViews.get(kd.code);
                if (list == null) {
                    list = new ArrayList<>();
                    keyViews.put(kd.code, list);
                }
                list.add(btn);
                rowLayout.addView(btn, blp);
            }
            keysContainer.addView(rowLayout, rlp);
        }
    }

    private Set<String> getCustomKeysSet() {
        Set<String> saved = prefs.getStringSet(KEY_CUSTOM_KEYS, null);
        if (saved != null && !saved.isEmpty()) return new HashSet<>(saved);
        Set<String> def = new HashSet<>();
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_ESCAPE));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_1));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_2));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_W));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_A));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_S));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_D));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_H));
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_SPACE));
        return def;
    }

    private void addCustomKey(int code) {
        Set<String> set = getCustomKeysSet();
        set.add(String.valueOf(code));
        prefs.edit().putStringSet(KEY_CUSTOM_KEYS, set).apply();
        if (mode == MODE_CUSTOM) rebuildKeys();
    }

    public void showSettingsDialog() {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(12), dp(16), dp(12));

        Switch showSw = new Switch(activity);
        showSw.setText("Show Virtual Keyboard");
        showSw.setChecked(userVisible);
        showSw.setOnCheckedChangeListener((b, c) -> setUserVisible(c));
        body.addView(showSw);

        Switch onlyRecSw = new Switch(activity);
        onlyRecSw.setText("Show only while recording");
        onlyRecSw.setChecked(onlyWhileRec);
        onlyRecSw.setOnCheckedChangeListener((b, c) -> {
            onlyWhileRec = c;
            prefs.edit().putBoolean(KEY_ONLY_REC, c).apply();
            refreshVisibility();
        });
        body.addView(onlyRecSw);

        TextView modeTitle = new TextView(activity);
        modeTitle.setText("Layout Mode");
        modeTitle.setPadding(0, dp(10), 0, dp(4));
        body.addView(modeTitle);

        LinearLayout modeRow = new LinearLayout(activity);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] modeNames = {"Half", "Full", "Custom"};
        TextView[] modeBtns = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = new TextView(activity);
            b.setText(modeNames[i]);
            b.setTextColor(Color.WHITE);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(12), dp(6), dp(12), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            modeBtns[i] = b;
            b.setOnClickListener(v -> {
                mode = idx;
                prefs.edit().putInt(KEY_MODE, mode).apply();
                rebuildKeys();
                for (int j = 0; j < 3; j++) {
                    modeBtns[j].setBackground(makeBoxDrawable(j == mode ? accentColor : 0xFF2A2A36, 0x44FFFFFF, 6));
                }
            });
            b.setBackground(makeBoxDrawable(i == mode ? accentColor : 0xFF2A2A36, 0x44FFFFFF, 6));
            modeRow.addView(b, lp);
        }
        body.addView(modeRow);

        TextView scaleLabel = new TextView(activity);
        scaleLabel.setText("Size: " + scalePct + "%");
        scaleLabel.setPadding(0, dp(10), 0, dp(2));
        body.addView(scaleLabel);

        SeekBar scaleSeek = new SeekBar(activity);
        scaleSeek.setMax(100); // 60..160
        scaleSeek.setProgress(Math.max(0, Math.min(100, scalePct - 60)));
        scaleSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                scalePct = 60 + p;
                scaleLabel.setText("Size: " + scalePct + "%");
                applyVisualSettings();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                prefs.edit().putInt(KEY_SCALE, scalePct).apply();
            }
        });
        body.addView(scaleSeek);

        TextView opLabel = new TextView(activity);
        opLabel.setText("Opacity: " + opacityPct + "%");
        opLabel.setPadding(0, dp(8), 0, dp(2));
        body.addView(opLabel);

        SeekBar opSeek = new SeekBar(activity);
        opSeek.setMax(80); // 20..100
        opSeek.setProgress(Math.max(0, Math.min(80, opacityPct - 20)));
        opSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                opacityPct = 20 + p;
                opLabel.setText("Opacity: " + opacityPct + "%");
                applyVisualSettings();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                prefs.edit().putInt(KEY_OPACITY, opacityPct).apply();
            }
        });
        body.addView(opSeek);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);

        new AlertDialog.Builder(activity)
                .setTitle("Virtual Keyboard")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .setNeutralButton("Learn Key", (d, w) -> {
                    setUserVisible(true);
                    learnMode = true;
                    learnBanner.setVisibility(View.VISIBLE);
                    Toast.makeText(activity, "Tap any key on the virtual keyboard to capture", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Custom Keys", (d, w) -> showCustomKeysDialog())
                .show();
    }

    private void showCustomKeysDialog() {
        Set<String> current = getCustomKeysSet();
        String[] labels = new String[ALL_CUSTOM_CANDIDATES.length];
        boolean[] checked = new boolean[ALL_CUSTOM_CANDIDATES.length];
        for (int i = 0; i < ALL_CUSTOM_CANDIDATES.length; i++) {
            labels[i] = ALL_CUSTOM_CANDIDATES[i].label + " (GLFW " + ALL_CUSTOM_CANDIDATES[i].code + ")";
            checked[i] = current.contains(String.valueOf(ALL_CUSTOM_CANDIDATES[i].code));
        }
        new AlertDialog.Builder(activity)
                .setTitle("Custom Keys")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    String codeStr = String.valueOf(ALL_CUSTOM_CANDIDATES[which].code);
                    if (isChecked) current.add(codeStr);
                    else current.remove(codeStr);
                })
                .setPositiveButton("Save", (d, w) -> {
                    prefs.edit().putStringSet(KEY_CUSTOM_KEYS, current).putInt(KEY_MODE, MODE_CUSTOM).apply();
                    mode = MODE_CUSTOM;
                    rebuildKeys();
                })
                .setNeutralButton("Reset Pos", (d, w) -> resetPosition())
                .setNegativeButton("Cancel", null)
                .show();
    }

    public void release() {
        sInstance.clear();
    }

    private int resolveAccentColor(Context ctx) {
        try {
            TypedValue tv = new TypedValue();
            if (ctx.getTheme().resolveAttribute(R.attr.cl_accent, tv, true)) {
                return tv.data;
            }
        } catch (Throwable ignored) {}
        return 0xFFDC143C;
    }

    private GradientDrawable makeBoxDrawable(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), stroke);
        return gd;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }
}
