package com.movtery.zalithlauncher.feature.voice;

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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SwitchCompat;

import com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper;

import java.io.File;

/**
 * PUBG-style Floating Mic & Squad Voice HUD + Glassmorphic Settings Panel.
 */
public class PubgMicOverlay {
    private static final String PREFS = "cloud_voice_hud";
    private static final String KEY_X = "hud_x";
    private static final String KEY_Y = "hud_y";

    private final Activity activity;
    private final FrameLayout parent;
    private final PubgVoiceChatManager manager;
    private final SharedPreferences prefs;
    private final LinearLayout pill;
    private final MicIconView micIcon;
    private final TextView statusText;
    private final TextView roomBtn;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int accentColor;

    public PubgMicOverlay(Activity activity, FrameLayout parent, File gameDir) {
        this.activity = activity;
        this.parent = parent;
        this.prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.accentColor = resolveAccentColor(activity);
        this.manager = PubgVoiceChatManager.get(activity);
        this.manager.checkModsDirectory(gameDir);

        this.pill = new LinearLayout(activity);
        this.pill.setOrientation(LinearLayout.HORIZONTAL);
        this.pill.setGravity(Gravity.CENTER_VERTICAL);
        this.pill.setPadding(dp(8), dp(5), dp(8), dp(5));
        this.pill.setBackground(ScreenThemeHelper.glassCard(activity, accentColor, 18, true));

        TextView drag = new TextView(activity);
        drag.setText("::");
        drag.setTextColor(0xAAFFFFFF);
        drag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        drag.setPadding(dp(2), dp(2), dp(6), dp(2));
        setupDrag(drag);
        this.pill.addView(drag);

        this.micIcon = new MicIconView(activity);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(26), dp(26));
        this.pill.addView(this.micIcon, mlp);

        this.statusText = new TextView(activity);
        this.statusText.setTextColor(Color.WHITE);
        this.statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        this.statusText.setTypeface(null, Typeface.BOLD);
        this.statusText.setPadding(dp(6), dp(2), dp(6), dp(2));
        this.pill.addView(this.statusText);

        this.roomBtn = new TextView(activity);
        this.roomBtn.setText("Squad");
        this.roomBtn.setTextColor(Color.WHITE);
        this.roomBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        this.roomBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
        this.roomBtn.setBackground(makeBox(0x66FFFFFF & 0x33FFFFFF, 0x55FFFFFF, 10));
        this.roomBtn.setOnClickListener(v -> showPanel());
        this.pill.addView(this.roomBtn);

        setupMicInteraction();

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.gravity = Gravity.TOP | Gravity.END;
        flp.topMargin = dp(52);
        flp.rightMargin = dp(14);
        parent.addView(this.pill, flp);

        this.pill.setTranslationX(prefs.getFloat(KEY_X, 0f));
        this.pill.setTranslationY(prefs.getFloat(KEY_Y, 0f));

        this.manager.setStateListener(() -> handler.post(this::refreshHud));
        this.manager.startIfReady();
        refreshHud();
    }

    private void setupMicInteraction() {
        View.OnTouchListener micTouch = (v, event) -> {
            if (manager.isSimpleVoiceChatDetected()) {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    showPanel();
                }
                return true;
            }
            if (manager.getMicMode() == PubgVoiceChatManager.MIC_PTT) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        manager.setPttPressed(true);
                        refreshHud();
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        manager.setPttPressed(false);
                        refreshHud();
                        return true;
                }
                return true;
            } else {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    int next = (manager.getMicMode() == PubgVoiceChatManager.MIC_MUTED)
                            ? PubgVoiceChatManager.MIC_OPEN
                            : PubgVoiceChatManager.MIC_MUTED;
                    manager.setMicMode(next);
                    if (manager.getVoiceMode() == PubgVoiceChatManager.VOICE_OFF && next == PubgVoiceChatManager.MIC_OPEN) {
                        manager.setVoiceMode(PubgVoiceChatManager.VOICE_SQUAD);
                    }
                    refreshHud();
                }
                return true;
            }
        };
        micIcon.setOnTouchListener(micTouch);
        statusText.setOnTouchListener(micTouch);
    }

    private void setupDrag(View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY, startX, startY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = pill.getTranslationX();
                        startY = pill.getTranslationY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        pill.setTranslationX(startX + (event.getRawX() - downX));
                        pill.setTranslationY(startY + (event.getRawY() - downY));
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        prefs.edit()
                                .putFloat(KEY_X, pill.getTranslationX())
                                .putFloat(KEY_Y, pill.getTranslationY())
                                .apply();
                        return true;
                }
                return false;
            }
        });
    }

    public void refreshHud() {
        pill.setVisibility(manager.isHudVisible() ? View.VISIBLE : View.GONE);
        if (manager.isSimpleVoiceChatDetected()) {
            statusText.setText("SVC Active");
            roomBtn.setText("Mic+Rec");
            micIcon.setState(false, true, false);
            return;
        }
        int vm = manager.getVoiceMode();
        int mm = manager.getMicMode();
        if (vm == PubgVoiceChatManager.VOICE_OFF) {
            statusText.setText("Voice Off");
            roomBtn.setText("Room");
            micIcon.setState(true, false, false);
        } else if (mm == PubgVoiceChatManager.MIC_PTT) {
            statusText.setText(manager.isPttPressed() ? "TALKING" : "HOLD PTT");
            roomBtn.setText(vm == PubgVoiceChatManager.VOICE_ALL ? "All" : manager.getRoomCode());
            micIcon.setState(false, manager.isPttPressed(), false);
        } else if (mm == PubgVoiceChatManager.MIC_MUTED) {
            statusText.setText("Muted");
            roomBtn.setText(vm == PubgVoiceChatManager.VOICE_ALL ? "All" : manager.getRoomCode());
            micIcon.setState(true, false, false);
        } else {
            statusText.setText(manager.isLocalSpeaking() ? "Speaking" : "Open Mic");
            roomBtn.setText(vm == PubgVoiceChatManager.VOICE_ALL ? "All" : manager.getRoomCode());
            micIcon.setState(false, manager.isLocalSpeaking(), true);
        }
    }

    public void showPanel() {
        Dialog d = new Dialog(activity);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(ScreenThemeHelper.glassCard(activity, accentColor, 14, true));

        TextView title = new TextView(activity);
        title.setText("Voice Chat & Mic (PUBG Mode)");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, 0, 0, dp(8));
        card.addView(title);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);

        if (manager.isSimpleVoiceChatDetected()) {
            TextView svcBanner = new TextView(activity);
            svcBanner.setText("Simple Voice Chat mod detected: Launcher voice room is auto-paused (no conflict). Echo Canceler & Recording Mic Mix are active so viewers hear you in videos.");
            svcBanner.setTextColor(Color.WHITE);
            svcBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            svcBanner.setPadding(dp(10), dp(8), dp(10), dp(8));
            svcBanner.setBackground(makeBox(0xAA1F3A2A, 0xFF4ADE80, 8));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.bottomMargin = dp(10);
            body.addView(svcBanner, slp);
        }

        // Voice Channel selector
        body.addView(makeLabel("Voice Channel"));
        LinearLayout chanRow = new LinearLayout(activity);
        chanRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] chanNames = {"Off", "Squad Room", "All"};
        TextView[] chanBtns = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = makeChip(chanNames[i], manager.getVoiceMode() == idx);
            b.setOnClickListener(v -> {
                manager.setVoiceMode(idx);
                for (int j = 0; j < 3; j++) {
                    chanBtns[j].setBackground(makeBox(j == idx ? accentColor : 0xFF252532, 0x44FFFFFF, 8));
                }
                refreshHud();
            });
            chanBtns[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            chanRow.addView(b, lp);
        }
        body.addView(chanRow);

        // Mic Mode selector
        body.addView(makeLabel("Mic Mode"));
        LinearLayout micRow = new LinearLayout(activity);
        micRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] micNames = {"Open Mic", "Push-to-Talk", "Muted"};
        TextView[] micBtns = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = makeChip(micNames[i], manager.getMicMode() == idx);
            b.setOnClickListener(v -> {
                manager.setMicMode(idx);
                for (int j = 0; j < 3; j++) {
                    micBtns[j].setBackground(makeBox(j == idx ? accentColor : 0xFF252532, 0x44FFFFFF, 8));
                }
                refreshHud();
            });
            micBtns[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            micRow.addView(b, lp);
        }
        body.addView(micRow);

        // Squad Room Code + Optional Relay
        body.addView(makeLabel("Squad / Group Room Code"));
        LinearLayout roomRow = new LinearLayout(activity);
        roomRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText roomEt = new EditText(activity);
        roomEt.setText(manager.getRoomCode());
        roomEt.setTextColor(Color.WHITE);
        roomEt.setHintTextColor(0x88FFFFFF);
        roomEt.setHint("SQUAD-1");
        roomEt.setSingleLine(true);
        roomEt.setPadding(dp(10), dp(7), dp(10), dp(7));
        roomEt.setBackground(makeBox(0x99161620, 0x44FFFFFF, 8));
        roomRow.addView(roomEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView joinBtn = new TextView(activity);
        joinBtn.setText("Join");
        joinBtn.setTextColor(Color.WHITE);
        joinBtn.setTypeface(null, Typeface.BOLD);
        joinBtn.setGravity(Gravity.CENTER);
        joinBtn.setPadding(dp(14), dp(8), dp(14), dp(8));
        joinBtn.setBackground(ScreenThemeHelper.accentButton(activity, accentColor, 8));
        LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        jlp.setMarginStart(dp(6));
        roomRow.addView(joinBtn, jlp);
        body.addView(roomRow);

        body.addView(makeLabel("Optional Relay IP:Port (for Internet outside LAN)"));
        EditText relayEt = new EditText(activity);
        relayEt.setText(manager.getRelayAddr());
        relayEt.setTextColor(Color.WHITE);
        relayEt.setHintTextColor(0x77FFFFFF);
        relayEt.setHint("Leave empty for LAN / Hotspot / VPN");
        relayEt.setSingleLine(true);
        relayEt.setPadding(dp(10), dp(7), dp(10), dp(7));
        relayEt.setBackground(makeBox(0x99161620, 0x44FFFFFF, 8));
        body.addView(relayEt);

        joinBtn.setOnClickListener(v -> {
            manager.setRoomCode(roomEt.getText().toString());
            manager.setRelayAddr(relayEt.getText().toString());
            manager.startIfReady();
            refreshHud();
            Toast.makeText(activity, "Joined voice room: " + manager.getRoomCode(), Toast.LENGTH_SHORT).show();
        });

        // Toggles
        SwitchCompat hudSw = new SwitchCompat(activity);
        hudSw.setText("Show Floating Mic HUD");
        hudSw.setTextColor(Color.WHITE);
        hudSw.setChecked(manager.isHudVisible());
        ScreenThemeHelper.tintSwitch(hudSw, accentColor);
        hudSw.setOnCheckedChangeListener((b, ch) -> { manager.setHudVisible(ch); refreshHud(); });
        body.addView(hudSw);

        SwitchCompat aecSw = new SwitchCompat(activity);
        aecSw.setText("Zero-Echo Canceler + Noise Suppressor");
        aecSw.setTextColor(Color.WHITE);
        aecSw.setChecked(manager.isAecEnabled());
        ScreenThemeHelper.tintSwitch(aecSw, accentColor);
        aecSw.setOnCheckedChangeListener((b, ch) -> manager.setAecEnabled(ch));
        body.addView(aecSw);

        SwitchCompat recSw = new SwitchCompat(activity);
        recSw.setText("Mix My Mic Into Video Recording");
        recSw.setTextColor(Color.WHITE);
        recSw.setChecked(manager.isMixInRecording());
        ScreenThemeHelper.tintSwitch(recSw, accentColor);
        recSw.setOnCheckedChangeListener((b, ch) -> manager.setMixInRecording(ch));
        body.addView(recSw);

        // Gains
        TextView micGainLbl = makeLabel("Mic Volume: " + manager.getMicGainPct() + "%");
        body.addView(micGainLbl);
        SeekBar micSeek = new SeekBar(activity);
        micSeek.setMax(180); // 20..200
        micSeek.setProgress(Math.max(0, Math.min(180, manager.getMicGainPct() - 20)));
        micSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int val = 20 + p;
                micGainLbl.setText("Mic Volume: " + val + "%");
                manager.setMicGainPct(val);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(micSeek);

        TextView spkGainLbl = makeLabel("Speaker Volume: " + manager.getSpkGainPct() + "%");
        body.addView(spkGainLbl);
        SeekBar spkSeek = new SeekBar(activity);
        spkSeek.setMax(200);
        spkSeek.setProgress(Math.max(0, Math.min(200, manager.getSpkGainPct())));
        spkSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                spkGainLbl.setText("Speaker Volume: " + p + "%");
                manager.setSpkGainPct(p);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(spkSeek);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView close = new TextView(activity);
        close.setText("Done");
        close.setTextColor(Color.WHITE);
        close.setTypeface(null, Typeface.BOLD);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(12), dp(9), dp(12), dp(9));
        close.setBackground(ScreenThemeHelper.accentButton(activity, accentColor, 8));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(10);
        close.setOnClickListener(v -> {
            manager.setRoomCode(roomEt.getText().toString());
            manager.setRelayAddr(relayEt.getText().toString());
            refreshHud();
            d.dismiss();
        });
        card.addView(close, clp);

        d.setContentView(card);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(dp(360), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    public void release() {
        manager.release();
    }

    private TextView makeLabel(String txt) {
        TextView tv = new TextView(activity);
        tv.setText(txt);
        tv.setTextColor(0xCCFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(0, dp(8), 0, dp(3));
        return tv;
    }

    private TextView makeChip(String txt, boolean active) {
        TextView tv = new TextView(activity);
        tv.setText(txt);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(6), dp(7), dp(6), dp(7));
        tv.setBackground(makeBox(active ? accentColor : 0xFF252532, 0x44FFFFFF, 8));
        return tv;
    }

    private GradientDrawable makeBox(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), stroke);
        return gd;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private int resolveAccentColor(Context ctx) {
        try {
            return com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(ctx);
        } catch (Throwable ignored) {}
        return 0xFFDC143C;
    }

    private final class MicIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF capsule = new RectF();
        private final RectF arc = new RectF();
        private boolean muted = false;
        private boolean speaking = false;
        private boolean openIdle = true;

        MicIconView(Context c) {
            super(c);
        }

        void setState(boolean muted, boolean speaking, boolean openIdle) {
            this.muted = muted;
            this.speaking = speaking;
            this.openIdle = openIdle;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            int color = muted ? 0xFFEF4444 : (speaking ? 0xFF4ADE80 : (openIdle ? accentColor : 0xCCFFFFFF));

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            capsule.set(w * 0.34f, h * 0.14f, w * 0.66f, h * 0.56f);
            canvas.drawRoundRect(capsule, w * 0.16f, w * 0.16f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, w * 0.08f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            arc.set(w * 0.22f, h * 0.30f, w * 0.78f, h * 0.68f);
            canvas.drawArc(arc, 0, 180, false, paint);
            canvas.drawLine(w * 0.50f, h * 0.68f, w * 0.50f, h * 0.86f, paint);
            canvas.drawLine(w * 0.32f, h * 0.86f, w * 0.68f, h * 0.86f, paint);

            if (muted) {
                paint.setColor(0xFFEF4444);
                canvas.drawLine(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f, paint);
            }
        }
    }
}
