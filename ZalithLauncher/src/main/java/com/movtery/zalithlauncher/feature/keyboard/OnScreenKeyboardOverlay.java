package com.movtery.zalithlauncher.feature.keyboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SwitchCompat;

import com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper;

import net.kdt.pojavlaunch.LwjglGlfwKeycode;

import org.lwjgl.glfw.CallbackBridge;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Floating on-screen virtual keyboard + mouse + live keystrokes overlay for in-game use.
 * Supports:
 * - Half / Full / Custom layouts
 * - 6 screen position/direction presets + free drag
 * - 3 visibility targets: Screen + Video, Screen Only, Video Only
 * - Mod Action Visual Translator: remaps mod trigger keys (e.g. H -> Slot 2 + LMB, G -> Slot 4 + RMB)
 *   without ever showing the raw trigger key (H/G) on the keyboard.
 */
public class OnScreenKeyboardOverlay {
    public static final int MODE_HALF = 0;
    public static final int MODE_FULL = 1;
    public static final int MODE_CUSTOM = 2;

    public static final int VIS_BOTH = 0;
    public static final int VIS_SCREEN_ONLY = 1;
    public static final int VIS_VIDEO_ONLY = 2;

    public static final int ANCHOR_BOTTOM_LEFT = 0;
    public static final int ANCHOR_BOTTOM_CENTER = 1;
    public static final int ANCHOR_BOTTOM_RIGHT = 2;
    public static final int ANCHOR_TOP_LEFT = 3;
    public static final int ANCHOR_TOP_CENTER = 4;
    public static final int ANCHOR_TOP_RIGHT = 5;

    public static final int MOUSE_NONE = -1;
    public static final int MOUSE_LMB = 0;
    public static final int MOUSE_RMB = 1;
    public static final int MOUSE_BOTH = 2;

    private static final String PREFS = "cloud_kbd";
    private static final String KEY_VISIBLE = "visible";
    private static final String KEY_MODE = "mode";
    private static final String KEY_VIS_MODE = "vis_mode";
    private static final String KEY_POS_ANCHOR = "pos_anchor";
    private static final String KEY_SCALE = "scale_pct";
    private static final String KEY_OPACITY = "opacity_pct";
    private static final String KEY_ONLY_REC = "only_while_rec";
    private static final String KEY_POS_X = "pos_x";
    private static final String KEY_POS_Y = "pos_y";
    private static final String KEY_CUSTOM_KEYS = "custom_keys";
    private static final String KEY_MOD_RULES = "mod_action_rules_v1";

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static WeakReference<OnScreenKeyboardOverlay> sInstance = new WeakReference<>(null);
    private static volatile boolean sRecordingActive = false;
    private static final Set<Integer> sActiveKeys = ConcurrentHashMap.newKeySet();
    private static volatile boolean sLmbDown = false;
    private static volatile boolean sRmbDown = false;
    private static final Map<Integer, ModActionRule> sRuleMap = new ConcurrentHashMap<>();

    public static final class ModActionRule {
        public final int triggerKey;
        public final int visualKey;   // e.g. GLFW_KEY_2, GLFW_KEY_4, or 0 for none
        public final int mouseBtn;    // MOUSE_NONE, MOUSE_LMB, MOUSE_RMB, MOUSE_BOTH
        public final boolean enabled;

        public ModActionRule(int triggerKey, int visualKey, int mouseBtn, boolean enabled) {
            this.triggerKey = triggerKey;
            this.visualKey = visualKey;
            this.mouseBtn = mouseBtn;
            this.enabled = enabled;
        }
    }

    private final Activity activity;
    private final FrameLayout parent;
    private final SharedPreferences prefs;
    private final LinearLayout rootContainer;
    private final LinearLayout keysContainer;
    private final MouseGraphicView mouseView;
    private final TextView dragHandle;
    private final Map<Integer, List<TextView>> keyViews = new HashMap<>();

    private int mode;
    private int visMode;
    private int posAnchor;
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

    private static final KeyDef[] ALL_CUSTOM_CANDIDATES = new KeyDef[]{
            new KeyDef("Esc", LwjglGlfwKeycode.GLFW_KEY_ESCAPE, 1.2f),
            new KeyDef("Tab", LwjglGlfwKeycode.GLFW_KEY_TAB, 1.2f),
            new KeyDef("1", LwjglGlfwKeycode.GLFW_KEY_1, 1f),
            new KeyDef("2", LwjglGlfwKeycode.GLFW_KEY_2, 1f),
            new KeyDef("3", LwjglGlfwKeycode.GLFW_KEY_3, 1f),
            new KeyDef("4", LwjglGlfwKeycode.GLFW_KEY_4, 1f),
            new KeyDef("5", LwjglGlfwKeycode.GLFW_KEY_5, 1f),
            new KeyDef("6", LwjglGlfwKeycode.GLFW_KEY_6, 1f),
            new KeyDef("Q", LwjglGlfwKeycode.GLFW_KEY_Q, 1f),
            new KeyDef("W", LwjglGlfwKeycode.GLFW_KEY_W, 1f),
            new KeyDef("E", LwjglGlfwKeycode.GLFW_KEY_E, 1f),
            new KeyDef("R", LwjglGlfwKeycode.GLFW_KEY_R, 1f),
            new KeyDef("F", LwjglGlfwKeycode.GLFW_KEY_F, 1f),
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
            new KeyDef("Z", LwjglGlfwKeycode.GLFW_KEY_Z, 1f)
    };

    private static final int[] TRIGGER_CHOICES = {
            LwjglGlfwKeycode.GLFW_KEY_H,
            LwjglGlfwKeycode.GLFW_KEY_G,
            LwjglGlfwKeycode.GLFW_KEY_R,
            LwjglGlfwKeycode.GLFW_KEY_V,
            LwjglGlfwKeycode.GLFW_KEY_X,
            LwjglGlfwKeycode.GLFW_KEY_C,
            LwjglGlfwKeycode.GLFW_KEY_Z,
            LwjglGlfwKeycode.GLFW_KEY_B,
            LwjglGlfwKeycode.GLFW_KEY_F
    };

    private static final int[] VISUAL_KEY_CHOICES = {
            LwjglGlfwKeycode.GLFW_KEY_1,
            LwjglGlfwKeycode.GLFW_KEY_2,
            LwjglGlfwKeycode.GLFW_KEY_3,
            LwjglGlfwKeycode.GLFW_KEY_4,
            LwjglGlfwKeycode.GLFW_KEY_5,
            LwjglGlfwKeycode.GLFW_KEY_6,
            LwjglGlfwKeycode.GLFW_KEY_SPACE,
            LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT,
            0
    };

    public OnScreenKeyboardOverlay(Activity activity, FrameLayout parent) {
        this.activity = activity;
        this.parent = parent;
        this.prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.accentColor = resolveAccentColor(activity);

        this.mode = prefs.getInt(KEY_MODE, MODE_HALF);
        this.visMode = prefs.getInt(KEY_VIS_MODE, VIS_BOTH);
        this.posAnchor = prefs.getInt(KEY_POS_ANCHOR, ANCHOR_BOTTOM_LEFT);
        this.scalePct = prefs.getInt(KEY_SCALE, 100);
        this.opacityPct = prefs.getInt(KEY_OPACITY, 85);
        this.userVisible = prefs.getBoolean(KEY_VISIBLE, false);
        this.onlyWhileRec = prefs.getBoolean(KEY_ONLY_REC, false);

        loadModRules();

        this.rootContainer = new LinearLayout(activity) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                return false;
            }

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                return false;
            }
        };
        this.rootContainer.setClickable(false);
        this.rootContainer.setFocusable(false);
        this.rootContainer.setOrientation(LinearLayout.VERTICAL);
        this.rootContainer.setPadding(dp(4), dp(3), dp(4), dp(4));
        this.rootContainer.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout topBar = new LinearLayout(activity);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(2), 0, dp(2), dp(3));

        this.dragHandle = new TextView(activity);
        this.dragHandle.setText("Drag");
        this.dragHandle.setTextColor(0xDDFFFFFF);
        this.dragHandle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        this.dragHandle.setPadding(dp(4), dp(2), dp(8), dp(2));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(this.dragHandle, handleLp);

        topBar.addView(makeMiniBarButton("Pos", v -> showPositionPickerDialog()));
        topBar.addView(makeMiniBarButton("Config", v -> showSettingsDialog()));
        topBar.addView(makeMiniBarButton("Hide", v -> setUserVisible(false)));
        topBar.setVisibility(View.GONE);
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

        LinearLayout bodyRow = new LinearLayout(activity);
        bodyRow.setOrientation(LinearLayout.HORIZONTAL);
        bodyRow.setGravity(Gravity.CENTER_VERTICAL);

        this.keysContainer = new LinearLayout(activity);
        this.keysContainer.setOrientation(LinearLayout.VERTICAL);
        bodyRow.addView(this.keysContainer);

        this.mouseView = new MouseGraphicView(activity);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(50), dp(78));
        mlp.setMarginStart(dp(6));
        bodyRow.addView(this.mouseView, mlp);

        this.rootContainer.addView(bodyRow);

        setupDrag(this.dragHandle);

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        parent.addView(this.rootContainer, flp);

        applyAnchorLayout(false);
        restorePosition();
        rebuildKeys();
        applyVisualSettings();
        refreshVisibility();

        sInstance = new WeakReference<>(this);
    }

    private void loadModRules() {
        sRuleMap.clear();
        String raw = prefs.getString(KEY_MOD_RULES, null);
        if (raw == null || raw.trim().isEmpty()) {
            // Sensible defaults:
            // H (Spear Lunge) -> Hotbar 2 + LMB
            // G (MLG Water Bucket) -> Hotbar 4 + RMB
            sRuleMap.put((int) LwjglGlfwKeycode.GLFW_KEY_H,
                    new ModActionRule(LwjglGlfwKeycode.GLFW_KEY_H, LwjglGlfwKeycode.GLFW_KEY_2, MOUSE_LMB, true));
            sRuleMap.put((int) LwjglGlfwKeycode.GLFW_KEY_G,
                    new ModActionRule(LwjglGlfwKeycode.GLFW_KEY_G, LwjglGlfwKeycode.GLFW_KEY_4, MOUSE_RMB, true));
            saveModRules();
            return;
        }
        String[] entries = raw.split(";");
        for (String e : entries) {
            if (e.trim().isEmpty()) continue;
            String[] parts = e.split(",");
            if (parts.length == 4) {
                try {
                    int trig = Integer.parseInt(parts[0]);
                    int vis = Integer.parseInt(parts[1]);
                    int mb = Integer.parseInt(parts[2]);
                    boolean en = "1".equals(parts[3]);
                    sRuleMap.put(trig, new ModActionRule(trig, vis, mb, en));
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    private void saveModRules() {
        StringBuilder sb = new StringBuilder();
        for (ModActionRule r : sRuleMap.values()) {
            if (sb.length() > 0) sb.append(";");
            sb.append(r.triggerKey).append(",")
              .append(r.visualKey).append(",")
              .append(r.mouseBtn).append(",")
              .append(r.enabled ? "1" : "0");
        }
        prefs.edit().putString(KEY_MOD_RULES, sb.toString()).apply();
    }

    private TextView makeMiniBarButton(String text, View.OnClickListener onClick) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(6), dp(1), dp(6), dp(1));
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

    private void applyAnchorLayout(boolean resetTranslation) {
        FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) rootContainer.getLayoutParams();
        int g;
        switch (posAnchor) {
            case ANCHOR_BOTTOM_CENTER: g = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; break;
            case ANCHOR_BOTTOM_RIGHT:  g = Gravity.BOTTOM | Gravity.END; break;
            case ANCHOR_TOP_LEFT:      g = Gravity.TOP | Gravity.START; break;
            case ANCHOR_TOP_CENTER:    g = Gravity.TOP | Gravity.CENTER_HORIZONTAL; break;
            case ANCHOR_TOP_RIGHT:     g = Gravity.TOP | Gravity.END; break;
            default:                   g = Gravity.BOTTOM | Gravity.START; break;
        }
        flp.gravity = g;
        int m = dp(12);
        flp.setMargins(m, m, m, m);
        rootContainer.setLayoutParams(flp);
        if (resetTranslation) {
            resetPosition();
        }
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
        boolean showOnScreen = userVisible
                && (visMode != VIS_VIDEO_ONLY)
                && (!onlyWhileRec || sRecordingActive);
        rootContainer.setVisibility(showOnScreen ? View.VISIBLE : View.GONE);
    }

    public static void setRecordingActive(boolean active) {
        sRecordingActive = active;
        OnScreenKeyboardOverlay inst = sInstance.get();
        if (inst != null) {
            MAIN_HANDLER.post(inst::refreshVisibility);
        }
    }

    public static void notifyMouse(int button, boolean isDown) {
        if (button == 0) sLmbDown = isDown;
        else if (button == 1) sRmbDown = isDown;
        OnScreenKeyboardOverlay inst = sInstance.get();
        if (inst == null || inst.mouseView == null) return;
        MAIN_HANDLER.post(() -> inst.mouseView.setButtonState(button, isDown));
    }

    public static void notifyKey(int glfwKey, boolean isDown) {
        ModActionRule rule = sRuleMap.get(glfwKey);
        if (rule != null && rule.enabled) {
            // Suppress raw trigger key (e.g. H or G) and translate visually to Hotbar Slot + Mouse Button
            if (rule.visualKey > 0) {
                if (isDown) sActiveKeys.add(rule.visualKey);
                else sActiveKeys.remove(rule.visualKey);
            }
            if (rule.mouseBtn == MOUSE_LMB || rule.mouseBtn == MOUSE_BOTH) {
                sLmbDown = isDown;
            }
            if (rule.mouseBtn == MOUSE_RMB || rule.mouseBtn == MOUSE_BOTH) {
                sRmbDown = isDown;
            }
            OnScreenKeyboardOverlay inst = sInstance.get();
            if (inst != null) {
                MAIN_HANDLER.post(() -> {
                    if (rule.visualKey > 0) inst.highlightKey(rule.visualKey, isDown);
                    if (inst.mouseView != null) {
                        if (rule.mouseBtn == MOUSE_LMB || rule.mouseBtn == MOUSE_BOTH) {
                            inst.mouseView.setButtonState(0, isDown);
                        }
                        if (rule.mouseBtn == MOUSE_RMB || rule.mouseBtn == MOUSE_BOTH) {
                            inst.mouseView.setButtonState(1, isDown);
                        }
                    }
                });
            }
            return;
        }

        if (isDown) sActiveKeys.add(glfwKey);
        else sActiveKeys.remove(glfwKey);
        OnScreenKeyboardOverlay inst = sInstance.get();
        if (inst == null) return;
        MAIN_HANDLER.post(() -> inst.highlightKey(glfwKey, isDown));
    }

    private void highlightKey(int glfwKey, boolean isDown) {
        List<TextView> list = keyViews.get(glfwKey);
        if (list != null) {
            for (TextView tv : list) {
                tv.setBackground(makeBoxDrawable(
                        isDown ? accentColor : 0xAA22222E,
                        isDown ? 0xFFFFFFFF : 0x44FFFFFF,
                        6
                ));
            }
        }
    }

    private static String formatKeyLabel(int code) {
        if (code == 0) return "None";
        if (code >= LwjglGlfwKeycode.GLFW_KEY_A && code <= LwjglGlfwKeycode.GLFW_KEY_Z) {
            return String.valueOf((char) ('A' + (code - LwjglGlfwKeycode.GLFW_KEY_A)));
        }
        if (code >= LwjglGlfwKeycode.GLFW_KEY_0 && code <= LwjglGlfwKeycode.GLFW_KEY_9) {
            return String.valueOf((char) ('0' + (code - LwjglGlfwKeycode.GLFW_KEY_0)));
        }
        switch (code) {
            case LwjglGlfwKeycode.GLFW_KEY_SPACE: return "Space";
            case LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT: return "Shift";
            case LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL: return "Ctrl";
            case LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT: return "Alt";
            case LwjglGlfwKeycode.GLFW_KEY_TAB: return "Tab";
            case LwjglGlfwKeycode.GLFW_KEY_ESCAPE: return "Esc";
            default: return "K" + code;
        }
    }

    private static String formatMouseLabel(int mb) {
        switch (mb) {
            case MOUSE_LMB: return "LMB";
            case MOUSE_RMB: return "RMB";
            case MOUSE_BOTH: return "LMB+RMB";
            default: return "None";
        }
    }

    private final class MouseGraphicView extends View {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bodyRect = new RectF();
        private final RectF wheelRect = new RectF();
        private boolean lmbDown = false;
        private boolean rmbDown = false;

        MouseGraphicView(Context c) {
            super(c);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(1.5f));
            strokePaint.setColor(0xCCFFFFFF);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }

        void setButtonState(int button, boolean down) {
            if (button == 0) lmbDown = down;
            else if (button == 1) rmbDown = down;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float pad = dp(2);
            float rad = (w - 2 * pad) * 0.48f;
            float splitY = h * 0.42f;
            float midX = w * 0.5f;

            bodyRect.set(pad, pad, w - pad, h - pad);

            fillPaint.setColor(0x88101016);
            canvas.drawRoundRect(bodyRect, rad, rad, fillPaint);

            if (lmbDown || rmbDown) {
                canvas.save();
                Path clip = new Path();
                clip.addRoundRect(bodyRect, rad, rad, Path.Direction.CW);
                canvas.clipPath(clip);
                fillPaint.setColor(accentColor);
                if (lmbDown) canvas.drawRect(pad, pad, midX, splitY, fillPaint);
                if (rmbDown) canvas.drawRect(midX, pad, w - pad, splitY, fillPaint);
                canvas.restore();
            }

            canvas.drawRoundRect(bodyRect, rad, rad, strokePaint);
            canvas.drawLine(pad, splitY, w - pad, splitY, strokePaint);
            canvas.drawLine(midX, pad, midX, splitY, strokePaint);

            float ww = dp(4);
            float wh = dp(10);
            wheelRect.set(midX - ww, splitY * 0.45f - wh * 0.5f, midX + ww, splitY * 0.45f + wh * 0.5f);
            fillPaint.setColor(0xDDFFFFFF);
            canvas.drawRoundRect(wheelRect, dp(2), dp(2), fillPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float y = event.getY();
            float x = event.getX();
            float splitY = getHeight() * 0.42f;
            if (y <= splitY) {
                int btn = (x < getWidth() * 0.5f) ? 0 : 1;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        setButtonState(btn, true);
                        CallbackBridge.sendMouseButton(btn, true);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        setButtonState(btn, false);
                        CallbackBridge.sendMouseButton(btn, false);
                        return true;
                }
            }
            return super.onTouchEvent(event);
        }
    }

    private void applyVisualSettings() {
        float scale = Math.max(0.6f, Math.min(1.6f, scalePct / 100f));
        rootContainer.setScaleX(scale);
        rootContainer.setScaleY(scale);
        rootContainer.setAlpha(Math.max(0.2f, Math.min(1.0f, opacityPct / 100f)));
    }

    private List<KeyDef[]> buildRowsForMode(int targetMode) {
        List<KeyDef[]> rows = new ArrayList<>();
        if (targetMode == MODE_HALF) {
            rows.add(new KeyDef[]{
                    new KeyDef("1", LwjglGlfwKeycode.GLFW_KEY_1, 1f),
                    new KeyDef("2", LwjglGlfwKeycode.GLFW_KEY_2, 1f),
                    new KeyDef("3", LwjglGlfwKeycode.GLFW_KEY_3, 1f),
                    new KeyDef("4", LwjglGlfwKeycode.GLFW_KEY_4, 1f),
                    new KeyDef("5", LwjglGlfwKeycode.GLFW_KEY_5, 1f),
                    new KeyDef("6", LwjglGlfwKeycode.GLFW_KEY_6, 1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Tab", LwjglGlfwKeycode.GLFW_KEY_TAB, 1.2f),
                    new KeyDef("Q", LwjglGlfwKeycode.GLFW_KEY_Q, 1f),
                    new KeyDef("W", LwjglGlfwKeycode.GLFW_KEY_W, 1f),
                    new KeyDef("E", LwjglGlfwKeycode.GLFW_KEY_E, 1f),
                    new KeyDef("R", LwjglGlfwKeycode.GLFW_KEY_R, 1f),
                    new KeyDef("T", LwjglGlfwKeycode.GLFW_KEY_T, 1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Caps", LwjglGlfwKeycode.GLFW_KEY_CAPS_LOCK, 1.3f),
                    new KeyDef("A", LwjglGlfwKeycode.GLFW_KEY_A, 1f),
                    new KeyDef("S", LwjglGlfwKeycode.GLFW_KEY_S, 1f),
                    new KeyDef("D", LwjglGlfwKeycode.GLFW_KEY_D, 1f),
                    new KeyDef("F", LwjglGlfwKeycode.GLFW_KEY_F, 1f),
                    new KeyDef("G", LwjglGlfwKeycode.GLFW_KEY_G, 1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Shift", LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT, 1.4f),
                    new KeyDef("Z", LwjglGlfwKeycode.GLFW_KEY_Z, 1f),
                    new KeyDef("X", LwjglGlfwKeycode.GLFW_KEY_X, 1f),
                    new KeyDef("C", LwjglGlfwKeycode.GLFW_KEY_C, 1f),
                    new KeyDef("V", LwjglGlfwKeycode.GLFW_KEY_V, 1f),
                    new KeyDef("B", LwjglGlfwKeycode.GLFW_KEY_B, 1f)
            });
            rows.add(new KeyDef[]{
                    new KeyDef("Ctrl", LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, 1.2f),
                    new KeyDef("Alt", LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT, 1.1f),
                    new KeyDef("Space", LwjglGlfwKeycode.GLFW_KEY_SPACE, 3.2f)
            });
        } else if (targetMode == MODE_FULL) {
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
                    new KeyDef("Bksp", LwjglGlfwKeycode.GLFW_KEY_BACKSPACE, 1.3f)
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
                    new KeyDef("Ent", LwjglGlfwKeycode.GLFW_KEY_ENTER, 1.4f)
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
        return rows;
    }

    private void rebuildKeys() {
        keysContainer.removeAllViews();
        keyViews.clear();

        List<KeyDef[]> rows = buildRowsForMode(mode);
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
                boolean active = sActiveKeys.contains(kd.code);
                btn.setBackground(makeBoxDrawable(active ? accentColor : 0xAA22222E, active ? 0xFFFFFFFF : 0x44FFFFFF, 6));

                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        Math.round(unitW * kd.weight), keyH);
                blp.leftMargin = dp(2);
                blp.rightMargin = dp(2);

                btn.setClickable(false); btn.setFocusable(false); if (false) btn.setOnTouchListener((v, event) -> {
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

    /**
     * Composites the live keyboard + mouse directly onto the GameRecorder's video Canvas
     * when Video visibility is enabled (even if hidden from screen).
     */
    public static boolean shouldDrawInVideo() {
        OnScreenKeyboardOverlay inst = sInstance.get();
        return inst != null && inst.userVisible && (inst.visMode == VIS_BOTH || inst.visMode == VIS_VIDEO_ONLY);
    }

    public static void drawOntoCanvas(Canvas canvas, int videoW, int videoH) {
        OnScreenKeyboardOverlay inst = sInstance.get();
        if (inst == null || canvas == null) return;
        if (!inst.userVisible) return;
        if (inst.visMode == VIS_SCREEN_ONLY) return;

        float scale = Math.max(0.6f, Math.min(1.6f, inst.scalePct / 100f)) * (videoH / 720f);
        int alphaVal = Math.max(50, Math.min(255, Math.round(255f * (inst.opacityPct / 100f))));
        int accent = inst.accentColor;

        List<KeyDef[]> rows = inst.buildRowsForMode(inst.mode);
        float unitW = (inst.mode == MODE_FULL ? 26f : 32f) * scale;
        float keyH = (inst.mode == MODE_FULL ? 26f : 30f) * scale;
        float gap = 3f * scale;

        float maxRowW = 0f;
        for (KeyDef[] r : rows) {
            float rw = 0f;
            for (KeyDef k : r) rw += unitW * k.weight + gap;
            if (rw > maxRowW) maxRowW = rw;
        }
        float keysH = rows.size() * (keyH + gap);
        float mouseW = 48f * scale;
        float mouseH = 74f * scale;
        float totalW = maxRowW + gap * 2 + mouseW;
        float totalH = Math.max(keysH, mouseH);

        float margin = 16f * scale;
        float originX;
        float originY;
        switch (inst.posAnchor) {
            case ANCHOR_BOTTOM_CENTER:
                originX = (videoW - totalW) * 0.5f;
                originY = videoH - totalH - margin;
                break;
            case ANCHOR_BOTTOM_RIGHT:
                originX = videoW - totalW - margin;
                originY = videoH - totalH - margin;
                break;
            case ANCHOR_TOP_LEFT:
                originX = margin;
                originY = margin;
                break;
            case ANCHOR_TOP_CENTER:
                originX = (videoW - totalW) * 0.5f;
                originY = margin;
                break;
            case ANCHOR_TOP_RIGHT:
                originX = videoW - totalW - margin;
                originY = margin;
                break;
            default:
                originX = margin;
                originY = videoH - totalH - margin;
                break;
        }

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1.2f, 1.5f * scale));
        Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
        textP.setColor(Color.WHITE);
        textP.setAlpha(alphaVal);
        textP.setTextAlign(Paint.Align.CENTER);
        textP.setTextSize((inst.mode == MODE_FULL ? 10f : 11f) * scale);
        textP.setTypeface(Typeface.DEFAULT_BOLD);

        float curY = originY;
        RectF r = new RectF();
        float radius = 6f * scale;

        for (KeyDef[] row : rows) {
            float curX = originX;
            for (KeyDef kd : row) {
                float kw = unitW * kd.weight;
                boolean down = sActiveKeys.contains(kd.code);
                r.set(curX, curY, curX + kw, curY + keyH);

                fill.setColor(down ? accent : 0xAA22222E);
                fill.setAlpha(down ? alphaVal : Math.round(alphaVal * 0.78f));
                canvas.drawRoundRect(r, radius, radius, fill);

                stroke.setColor(down ? 0xFFFFFFFF : 0x66FFFFFF);
                stroke.setAlpha(alphaVal);
                canvas.drawRoundRect(r, radius, radius, stroke);

                float ty = r.centerY() - (textP.descent() + textP.ascent()) * 0.5f;
                canvas.drawText(kd.label, r.centerX(), ty, textP);
                curX += kw + gap;
            }
            curY += keyH + gap;
        }

        float mx = originX + maxRowW + gap * 2;
        float my = originY + (totalH - mouseH) * 0.5f;
        RectF mRect = new RectF(mx, my, mx + mouseW, my + mouseH);
        float mRad = mouseW * 0.46f;
        float splitY = my + mouseH * 0.42f;
        float midX = mx + mouseW * 0.5f;

        fill.setColor(0x88101016);
        fill.setAlpha(Math.round(alphaVal * 0.7f));
        canvas.drawRoundRect(mRect, mRad, mRad, fill);

        if (sLmbDown || sRmbDown) {
            canvas.save();
            Path clip = new Path();
            clip.addRoundRect(mRect, mRad, mRad, Path.Direction.CW);
            canvas.clipPath(clip);
            fill.setColor(accent);
            fill.setAlpha(alphaVal);
            if (sLmbDown) canvas.drawRect(mx, my, midX, splitY, fill);
            if (sRmbDown) canvas.drawRect(midX, my, mx + mouseW, splitY, fill);
            canvas.restore();
        }

        stroke.setColor(0xCCFFFFFF);
        stroke.setAlpha(alphaVal);
        canvas.drawRoundRect(mRect, mRad, mRad, stroke);
        canvas.drawLine(mx, splitY, mx + mouseW, splitY, stroke);
        canvas.drawLine(midX, my, midX, splitY, stroke);

        float ww = 3.5f * scale;
        float wh = 9f * scale;
        float wcy = my + (splitY - my) * 0.45f;
        fill.setColor(0xDDFFFFFF);
        fill.setAlpha(alphaVal);
        canvas.drawRoundRect(new RectF(midX - ww, wcy - wh * 0.5f, midX + ww, wcy + wh * 0.5f), 2f * scale, 2f * scale, fill);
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
        def.add(String.valueOf(LwjglGlfwKeycode.GLFW_KEY_SPACE));
        return def;
    }

    private void addCustomKey(int code) {
        Set<String> set = getCustomKeysSet();
        set.add(String.valueOf(code));
        prefs.edit().putStringSet(KEY_CUSTOM_KEYS, set).apply();
        if (mode == MODE_CUSTOM) rebuildKeys();
    }

    private Dialog createGlassDialog(String title, View content) {
        Dialog d = new Dialog(activity);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(ScreenThemeHelper.glassCard(activity, accentColor, 14, true));

        TextView titleTv = new TextView(activity);
        titleTv.setText(title);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setPadding(0, 0, 0, dp(10));
        card.addView(titleTv);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        card.addView(scroll, slp);

        d.setContentView(card);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(dp(340), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    private TextView makeDialogBtn(String label, boolean primary, View.OnClickListener click) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        tv.setBackground(primary
                ? ScreenThemeHelper.accentButton(activity, accentColor, 8)
                : makeBoxDrawable(0xFF22222E, 0x44FFFFFF, 8));
        tv.setOnClickListener(click);
        return tv;
    }

    public void showPositionPickerDialog() {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);

        TextView hint = new TextView(activity);
        hint.setText("Tap a screen zone to snap the keyboard & mouse overlay:");
        hint.setTextColor(0xCCFFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setPadding(0, 0, 0, dp(10));
        body.addView(hint);

        LinearLayout screenFrame = new LinearLayout(activity);
        screenFrame.setOrientation(LinearLayout.VERTICAL);
        screenFrame.setPadding(dp(8), dp(8), dp(8), dp(8));
        screenFrame.setBackground(makeBoxDrawable(0x880B0B12, accentColor, 10));

        int[][] gridAnchors = {
                {ANCHOR_TOP_LEFT, ANCHOR_TOP_CENTER, ANCHOR_TOP_RIGHT},
                {ANCHOR_BOTTOM_LEFT, ANCHOR_BOTTOM_CENTER, ANCHOR_BOTTOM_RIGHT}
        };
        String[][] gridLabels = {
                {"Top Left", "Top Center", "Top Right"},
                {"Bottom Left", "Bottom Center", "Bottom Right"}
        };

        final Dialog[] dlgRef = new Dialog[1];
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
            if (r == 0) rlp.bottomMargin = dp(8);
            for (int c = 0; c < 3; c++) {
                final int anchorVal = gridAnchors[r][c];
                TextView cell = new TextView(activity);
                cell.setText(gridLabels[r][c]);
                cell.setTextColor(Color.WHITE);
                cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(makeBoxDrawable(
                        posAnchor == anchorVal ? accentColor : 0xAA1F1F2A,
                        posAnchor == anchorVal ? 0xFFFFFFFF : 0x44FFFFFF,
                        8));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (c < 2) clp.setMarginEnd(dp(6));
                cell.setOnClickListener(v -> {
                    posAnchor = anchorVal;
                    prefs.edit().putInt(KEY_POS_ANCHOR, posAnchor).apply();
                    applyAnchorLayout(true);
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                });
                row.addView(cell, clp);
            }
            screenFrame.addView(row, rlp);
        }
        body.addView(screenFrame);

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(12), 0, 0);
        TextView resetBtn = makeDialogBtn("Reset Drag", false, v -> {
            resetPosition();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        TextView closeBtn = makeDialogBtn("Close", true, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        footer.addView(resetBtn, blp1);
        footer.addView(closeBtn, blp2);
        body.addView(footer);

        dlgRef[0] = createGlassDialog("Keyboard Position & Direction", body);
        dlgRef[0].show();
    }

    public void showModActionMapDialog() {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);

        TextView desc = new TextView(activity);
        desc.setText("Translate mod shortcut keys (e.g. H or G) into real hotbar slots + mouse clicks so the trigger key stays hidden on the keyboard:");
        desc.setTextColor(0xCCFFFFFF);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        desc.setPadding(0, 0, 0, dp(10));
        body.addView(desc);

        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(listContainer);

        Runnable[] rebuildList = new Runnable[1];
        rebuildList[0] = () -> {
            listContainer.removeAllViews();
            for (final ModActionRule rule : new ArrayList<>(sRuleMap.values())) {
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                row.setBackground(makeBoxDrawable(0x991C1C28, 0x33FFFFFF, 8));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(6);

                TextView label = new TextView(activity);
                label.setText(formatKeyLabel(rule.triggerKey) + "  ->  Slot " + formatKeyLabel(rule.visualKey) + " + " + formatMouseLabel(rule.mouseBtn));
                label.setTextColor(Color.WHITE);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                label.setTypeface(null, Typeface.BOLD);
                row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                SwitchCompat sw = new SwitchCompat(activity);
                sw.setChecked(rule.enabled);
                ScreenThemeHelper.tintSwitch(sw, accentColor);
                sw.setOnCheckedChangeListener((b, ch) -> {
                    sRuleMap.put(rule.triggerKey, new ModActionRule(rule.triggerKey, rule.visualKey, rule.mouseBtn, ch));
                    saveModRules();
                });
                row.addView(sw);

                row.setOnClickListener(v -> {
                    // Cycle visual slot or mouse on tap
                    int nextSlotIdx = 0;
                    for (int i = 0; i < VISUAL_KEY_CHOICES.length; i++) {
                        if (VISUAL_KEY_CHOICES[i] == rule.visualKey) {
                            nextSlotIdx = (i + 1) % VISUAL_KEY_CHOICES.length;
                            break;
                        }
                    }
                    int nextMouse = (rule.mouseBtn == MOUSE_NONE) ? MOUSE_LMB
                            : (rule.mouseBtn == MOUSE_LMB) ? MOUSE_RMB
                            : (rule.mouseBtn == MOUSE_RMB) ? MOUSE_BOTH : MOUSE_NONE;
                    // Tap cycles mouse button; long-press cycles hotbar slot
                    sRuleMap.put(rule.triggerKey, new ModActionRule(rule.triggerKey, rule.visualKey, nextMouse, rule.enabled));
                    saveModRules();
                    rebuildList[0].run();
                });
                row.setOnLongClickListener(v -> {
                    int nextSlotIdx = 0;
                    for (int i = 0; i < VISUAL_KEY_CHOICES.length; i++) {
                        if (VISUAL_KEY_CHOICES[i] == rule.visualKey) {
                            nextSlotIdx = (i + 1) % VISUAL_KEY_CHOICES.length;
                            break;
                        }
                    }
                    sRuleMap.put(rule.triggerKey, new ModActionRule(rule.triggerKey, VISUAL_KEY_CHOICES[nextSlotIdx], rule.mouseBtn, rule.enabled));
                    saveModRules();
                    rebuildList[0].run();
                    return true;
                });

                listContainer.addView(row, rlp);
            }
        };
        rebuildList[0].run();

        TextView tip = new TextView(activity);
        tip.setText("Tip: Tap a row to change Mouse (LMB/RMB), Long-press to change Slot (1-6 / Space / Shift).");
        tip.setTextColor(0x99FFFFFF);
        tip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tip.setPadding(0, dp(4), 0, dp(10));
        body.addView(tip);

        final Dialog[] dlgRef = new Dialog[1];
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        TextView addBtn = makeDialogBtn("Add Trigger Key", false, v -> {
            // Add next unused trigger choice
            for (int trig : TRIGGER_CHOICES) {
                if (!sRuleMap.containsKey(trig)) {
                    sRuleMap.put(trig, new ModActionRule(trig, LwjglGlfwKeycode.GLFW_KEY_1, MOUSE_LMB, true));
                    saveModRules();
                    rebuildList[0].run();
                    return;
                }
            }
            Toast.makeText(activity, "All preset trigger keys added", Toast.LENGTH_SHORT).show();
        });
        TextView doneBtn = makeDialogBtn("Done", true, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        footer.addView(addBtn, lp1);
        footer.addView(doneBtn, lp2);
        body.addView(footer);

        dlgRef[0] = createGlassDialog("Mod Action Translator", body);
        dlgRef[0].show();
    }

    public void showSettingsDialog() {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);

        SwitchCompat showSw = new SwitchCompat(activity);
        showSw.setText("Enable Keyboard Overlay");
        showSw.setTextColor(Color.WHITE);
        showSw.setChecked(userVisible);
        ScreenThemeHelper.tintSwitch(showSw, accentColor);
        showSw.setOnCheckedChangeListener((b, c) -> setUserVisible(c));
        body.addView(showSw);

        SwitchCompat onlyRecSw = new SwitchCompat(activity);
        onlyRecSw.setText("Show only while recording");
        onlyRecSw.setTextColor(Color.WHITE);
        onlyRecSw.setChecked(onlyWhileRec);
        ScreenThemeHelper.tintSwitch(onlyRecSw, accentColor);
        onlyRecSw.setOnCheckedChangeListener((b, c) -> {
            onlyWhileRec = c;
            prefs.edit().putBoolean(KEY_ONLY_REC, c).apply();
            refreshVisibility();
        });
        body.addView(onlyRecSw);

        TextView visTitle = new TextView(activity);
        visTitle.setText("Visibility Target");
        visTitle.setTextColor(0xCCFFFFFF);
        visTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        visTitle.setPadding(0, dp(10), 0, dp(4));
        body.addView(visTitle);

        LinearLayout visRow = new LinearLayout(activity);
        visRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] visNames = {"Screen + Video", "Screen Only", "Video Only"};
        TextView[] visBtns = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = new TextView(activity);
            b.setText(visNames[i]);
            b.setTextColor(Color.WHITE);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(6), dp(7), dp(6), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            visBtns[i] = b;
            b.setOnClickListener(v -> {
                visMode = idx;
                prefs.edit().putInt(KEY_VIS_MODE, visMode).apply();
                refreshVisibility();
                for (int j = 0; j < 3; j++) {
                    visBtns[j].setBackground(makeBoxDrawable(j == visMode ? accentColor : 0xFF2A2A36, 0x44FFFFFF, 6));
                }
            });
            b.setBackground(makeBoxDrawable(i == visMode ? accentColor : 0xFF2A2A36, 0x44FFFFFF, 6));
            visRow.addView(b, lp);
        }
        body.addView(visRow);

        TextView modeTitle = new TextView(activity);
        modeTitle.setText("Layout Mode");
        modeTitle.setTextColor(0xCCFFFFFF);
        modeTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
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
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(10), dp(7), dp(10), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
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
        scaleLabel.setTextColor(0xCCFFFFFF);
        scaleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        scaleLabel.setPadding(0, dp(10), 0, dp(2));
        body.addView(scaleLabel);

        SeekBar scaleSeek = new SeekBar(activity);
        scaleSeek.setMax(100);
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
        opLabel.setTextColor(0xCCFFFFFF);
        opLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        opLabel.setPadding(0, dp(8), 0, dp(2));
        body.addView(opLabel);

        SeekBar opSeek = new SeekBar(activity);
        opSeek.setMax(80);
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

        final Dialog[] dlgRef = new Dialog[1];
        LinearLayout actions1 = new LinearLayout(activity);
        actions1.setOrientation(LinearLayout.HORIZONTAL);
        actions1.setPadding(0, dp(12), 0, 0);
        TextView posBtn = makeDialogBtn("Position & Direction", false, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showPositionPickerDialog();
        });
        TextView modMapBtn = makeDialogBtn("Mod Action Map", false, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showModActionMapDialog();
        });
        LinearLayout.LayoutParams alp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        alp1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams alp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actions1.addView(posBtn, alp1);
        actions1.addView(modMapBtn, alp2);
        body.addView(actions1);

        LinearLayout actions2 = new LinearLayout(activity);
        actions2.setOrientation(LinearLayout.HORIZONTAL);
        actions2.setPadding(0, dp(8), 0, 0);
        TextView customBtn = makeDialogBtn("Custom Keys", false, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showCustomKeysDialog();
        });
        TextView closeBtn = makeDialogBtn("Done", true, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actions2.addView(customBtn, blp1);
        actions2.addView(closeBtn, blp2);
        body.addView(actions2);

        dlgRef[0] = createGlassDialog("Virtual Keyboard", body);
        dlgRef[0].show();
    }

    private void showCustomKeysDialog() {
        Set<String> current = getCustomKeysSet();
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);

        for (KeyDef kd : ALL_CUSTOM_CANDIDATES) {
            CheckBox cb = new CheckBox(activity);
            cb.setText(kd.label + " (GLFW " + kd.code + ")");
            cb.setTextColor(Color.WHITE);
            String codeStr = String.valueOf(kd.code);
            cb.setChecked(current.contains(codeStr));
            ScreenThemeHelper.tintCompoundButton(cb, accentColor);
            cb.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked) current.add(codeStr);
                else current.remove(codeStr);
            });
            body.addView(cb);
        }

        final Dialog[] dlgRef = new Dialog[1];
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);
        TextView cancelBtn = makeDialogBtn("Cancel", false, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        TextView saveBtn = makeDialogBtn("Save", true, v -> {
            prefs.edit().putStringSet(KEY_CUSTOM_KEYS, current).putInt(KEY_MODE, MODE_CUSTOM).apply();
            mode = MODE_CUSTOM;
            rebuildKeys();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        footer.addView(cancelBtn, lp1);
        footer.addView(saveBtn, lp2);
        body.addView(footer);

        dlgRef[0] = createGlassDialog("Custom Keys", body);
        dlgRef[0].show();
    }

    public void release() {
        sInstance.clear();
    }

    private int resolveAccentColor(Context ctx) {
        try {
            return com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(ctx);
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
