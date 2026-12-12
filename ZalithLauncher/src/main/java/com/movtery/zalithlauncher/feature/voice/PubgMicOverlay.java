package com.movtery.zalithlauncher.feature.voice;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SwitchCompat;

import com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PUBG-style Icon-Only Floating Mic & Speaker HUD + Independent Draggable Shortcut Buttons.
 * - Zero text clutter on the floating buttons: pure Mic & Speaker icons with a small red (/) badge when muted.
 * - Supports Horizontal or Vertical orientation, 6 screen anchors, and free drag anywhere on screen.
 * - Supports standalone draggable Shortcut Buttons (Mic / Speaker / Hold-to-Talk) placed anywhere on screen.
 */
public class PubgMicOverlay {
    private static final String PREFS = "cloud_voice_hud";
    private static final String KEY_X = "hud_x";
    private static final String KEY_Y = "hud_y";
    private static final String KEY_SC_MIC_X = "sc_mic_x";
    private static final String KEY_SC_MIC_Y = "sc_mic_y";
    private static final String KEY_SC_SPK_X = "sc_spk_x";
    private static final String KEY_SC_SPK_Y = "sc_spk_y";
    private static final String KEY_SC_PTT_X = "sc_ptt_x";
    private static final String KEY_SC_PTT_Y = "sc_ptt_y";

    private final Activity activity;
    private final FrameLayout parent;
    private final PubgVoiceChatManager manager;
    private final SharedPreferences prefs;
    private final LinearLayout pill;
    private final LinearLayout groupHeadsBar;
    private static final Map<String, Bitmap> SKIN_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> SKIN_FETCHING = java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final MicIconView micIcon;
    private final SpeakerIconView spkIcon;
    private final GearIconView gearIcon;

    // Standalone draggable shortcut buttons
    private final FrameLayout scMicBtn;
    private final MicIconView scMicIcon;
    private final FrameLayout scSpkBtn;
    private final SpeakerIconView scSpkIcon;
    private final FrameLayout scPttBtn;
    private final MicIconView scPttIcon;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int accentColor;
    private int lastSavedSpkGain = 100;

    public PubgMicOverlay(Activity activity, FrameLayout parent, File gameDir) {
        this.activity = activity;
        this.parent = parent;
        this.prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.accentColor = resolveAccentColor(activity);
        this.manager = PubgVoiceChatManager.get(activity);
        this.manager.checkModsDirectory(gameDir);
        if (this.manager.getSpkGainPct() > 0) this.lastSavedSpkGain = this.manager.getSpkGainPct();

        // Top-Left Simple Voice Chat style Group Heads Bar
        this.groupHeadsBar = new LinearLayout(activity);
        this.groupHeadsBar.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams ghlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ghlp.gravity = Gravity.TOP | Gravity.START;
        ghlp.setMargins(dp(12), dp(48), 0, 0);
        parent.addView(this.groupHeadsBar, ghlp);

        // Main icon-only floating pill (no words!)
        this.pill = new LinearLayout(activity);
        this.pill.setGravity(Gravity.CENTER);
        this.pill.setPadding(dp(6), dp(6), dp(6), dp(6));
        this.pill.setBackground(ScreenThemeHelper.glassCard(activity, accentColor, 18, true));

        this.micIcon = new MicIconView(activity);
        this.spkIcon = new SpeakerIconView(activity);
        this.gearIcon = new GearIconView(activity);

        this.pill.addView(this.micIcon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        this.pill.addView(this.spkIcon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        this.pill.addView(this.gearIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        parent.addView(this.pill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setupPillInteractions();

        // Standalone Quick Shortcut Buttons (draggable anywhere on screen)
        this.scMicIcon = new MicIconView(activity);
        this.scMicBtn = makeShortcutCircle(this.scMicIcon, KEY_SC_MIC_X, KEY_SC_MIC_Y, dp(16), dp(140), true, false, false);
        parent.addView(this.scMicBtn);

        this.scSpkIcon = new SpeakerIconView(activity);
        this.scSpkBtn = makeShortcutCircle(this.scSpkIcon, KEY_SC_SPK_X, KEY_SC_SPK_Y, dp(68), dp(140), false, true, false);
        parent.addView(this.scSpkBtn);

        this.scPttIcon = new MicIconView(activity);
        this.scPttBtn = makeShortcutCircle(this.scPttIcon, KEY_SC_PTT_X, KEY_SC_PTT_Y, dp(120), dp(140), false, false, true);
        parent.addView(this.scPttBtn);

        applyPillAnchorAndOrientation(false);
        this.pill.setTranslationX(prefs.getFloat(KEY_X, 0f));
        this.pill.setTranslationY(prefs.getFloat(KEY_Y, 0f));

        this.manager.setStateListener(() -> handler.post(this::refreshHud));
        this.manager.startIfReady();
        refreshHud();
    }

    private FrameLayout makeShortcutCircle(View icon, String keyX, String keyY, int defX, int defY,
                                           boolean isMicToggle, boolean isSpkToggle, boolean isPttHold) {
        FrameLayout box = new FrameLayout(activity);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        box.setBackground(ScreenThemeHelper.glassCard(activity, accentColor, 22, true));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER);
        box.addView(icon, ilp);

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dp(46), dp(46));
        flp.gravity = Gravity.TOP | Gravity.START;
        flp.leftMargin = defX;
        flp.topMargin = defY;
        box.setLayoutParams(flp);
        box.setTranslationX(prefs.getFloat(keyX, 0f));
        box.setTranslationY(prefs.getFloat(keyY, 0f));

        box.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY, startTx, startTy;
            boolean moved;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startTx = box.getTranslationX();
                        startTy = box.getTranslationY();
                        moved = false;
                        if (isPttHold && !manager.isSimpleVoiceChatDetected()) {
                            if (manager.getVoiceMode() == PubgVoiceChatManager.VOICE_OFF) {
                                manager.setVoiceMode(PubgVoiceChatManager.VOICE_SQUAD);
                            }
                            manager.setMicMode(PubgVoiceChatManager.MIC_PTT);
                            manager.setPttPressed(true);
                            refreshHud();
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true;
                        if (moved) {
                            box.setTranslationX(startTx + dx);
                            box.setTranslationY(startTy + dy);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (isPttHold && !manager.isSimpleVoiceChatDetected()) {
                            manager.setPttPressed(false);
                            refreshHud();
                        }
                        if (moved) {
                            prefs.edit()
                                    .putFloat(keyX, box.getTranslationX())
                                    .putFloat(keyY, box.getTranslationY())
                                    .apply();
                        } else {
                            if (isMicToggle) toggleMicQuick();
                            else if (isSpkToggle) toggleSpeakerQuick();
                        }
                        return true;
                }
                return false;
            }
        });
        return box;
    }

    private void setupPillInteractions() {
        // Drag anywhere via long-drag on any icon, or tap for action
        attachDragOrTap(micIcon, this::toggleMicQuick, true);

        attachDragOrTap(spkIcon, this::toggleSpeakerQuick, false);
        attachDragOrTap(gearIcon, this::showPanel, false);
    }

    private void attachDragOrTap(View target, Runnable onTap, boolean supportPttHold) {
        target.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY, startTx, startTy;
            boolean moved;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startTx = pill.getTranslationX();
                        startTy = pill.getTranslationY();
                        moved = false;
                        if (supportPttHold && !manager.isSimpleVoiceChatDetected()
                                && manager.getMicMode() == PubgVoiceChatManager.MIC_PTT) {
                            manager.setPttPressed(true);
                            refreshHud();
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true;
                        if (moved) {
                            pill.setTranslationX(startTx + dx);
                            pill.setTranslationY(startTy + dy);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (supportPttHold && !manager.isSimpleVoiceChatDetected()
                                && manager.getMicMode() == PubgVoiceChatManager.MIC_PTT) {
                            manager.setPttPressed(false);
                            refreshHud();
                        }
                        if (moved) {
                            prefs.edit()
                                    .putFloat(KEY_X, pill.getTranslationX())
                                    .putFloat(KEY_Y, pill.getTranslationY())
                                    .apply();
                        } else if (supportPttHold && manager.getMicMode() == PubgVoiceChatManager.MIC_PTT
                                && !manager.isSimpleVoiceChatDetected()) {
                            // PTT handled on down/up
                        } else {
                            onTap.run();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void toggleMicQuick() {
        if (manager.isSimpleVoiceChatDetected()) {
            manager.toggleSvcMicMuted();
            refreshHud();
            return;
        }
        int next = (manager.getMicMode() == PubgVoiceChatManager.MIC_MUTED)
                ? PubgVoiceChatManager.MIC_OPEN
                : PubgVoiceChatManager.MIC_MUTED;
        manager.setMicMode(next);
        if (manager.getVoiceMode() == PubgVoiceChatManager.VOICE_OFF && next == PubgVoiceChatManager.MIC_OPEN) {
            manager.setVoiceMode(PubgVoiceChatManager.VOICE_SQUAD);
        }
        refreshHud();
    }

    private void toggleSpeakerQuick() {
        if (manager.getSpkGainPct() > 0) {
            lastSavedSpkGain = manager.getSpkGainPct();
            manager.setSpkGainPct(0);
        } else {
            manager.setSpkGainPct(lastSavedSpkGain > 0 ? lastSavedSpkGain : 100);
            if (manager.getVoiceMode() == PubgVoiceChatManager.VOICE_OFF && !manager.isSimpleVoiceChatDetected()) {
                manager.setVoiceMode(PubgVoiceChatManager.VOICE_SQUAD);
            }
        }
        refreshHud();
    }

    private void applyPillAnchorAndOrientation(boolean resetTranslation) {
        boolean vertical = manager.isHudVertical();
        pill.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);

        LinearLayout.LayoutParams ml = (LinearLayout.LayoutParams) micIcon.getLayoutParams();
        LinearLayout.LayoutParams sl = (LinearLayout.LayoutParams) spkIcon.getLayoutParams();
        LinearLayout.LayoutParams gl = (LinearLayout.LayoutParams) gearIcon.getLayoutParams();
        if (vertical) {
            ml.setMargins(0, 0, 0, dp(6));
            sl.setMargins(0, 0, 0, dp(6));
            gl.setMargins(0, 0, 0, 0);
        } else {
            ml.setMargins(0, 0, dp(6), 0);
            sl.setMargins(0, 0, dp(6), 0);
            gl.setMargins(0, 0, 0, 0);
        }
        micIcon.setLayoutParams(ml);
        spkIcon.setLayoutParams(sl);
        gearIcon.setLayoutParams(gl);

        FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        int g;
        switch (manager.getHudAnchor()) {
            case 0: g = Gravity.TOP | Gravity.START; break;
            case 1: g = Gravity.TOP | Gravity.CENTER_HORIZONTAL; break;
            case 2: g = Gravity.TOP | Gravity.END; break;
            case 3: g = Gravity.BOTTOM | Gravity.START; break;
            case 4: g = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; break;
            default: g = Gravity.BOTTOM | Gravity.END; break;
        }
        flp.gravity = g;
        flp.setMargins(dp(14), dp(48), dp(14), dp(14));
        pill.setLayoutParams(flp);

        if (resetTranslation) {
            pill.setTranslationX(0f);
            pill.setTranslationY(0f);
            prefs.edit().remove(KEY_X).remove(KEY_Y).apply();
        }
    }

    public void refreshHud() {
        boolean visible = manager.isHudVisible();
        pill.setVisibility(visible ? View.VISIBLE : View.GONE);
        scMicBtn.setVisibility(visible && manager.isShortcutMic() ? View.VISIBLE : View.GONE);
        scSpkBtn.setVisibility(visible && manager.isShortcutSpk() ? View.VISIBLE : View.GONE);
        scPttBtn.setVisibility(visible && manager.isShortcutPtt() ? View.VISIBLE : View.GONE);

        boolean voiceOff = manager.getVoiceMode() == PubgVoiceChatManager.VOICE_OFF;
        boolean micMuted = manager.isSimpleVoiceChatDetected()
                ? manager.isSvcMicMuted()
                : (voiceOff || manager.getMicMode() == PubgVoiceChatManager.MIC_MUTED);
        boolean micSpeaking = manager.isSimpleVoiceChatDetected()
                ? !manager.isSvcMicMuted()
                : (manager.isLocalSpeaking() || (manager.getMicMode() == PubgVoiceChatManager.MIC_PTT && manager.isPttPressed()));
        boolean spkMuted = (manager.getSpkGainPct() <= 0) || (voiceOff && !manager.isSimpleVoiceChatDetected());
        boolean spkActive = !spkMuted && (manager.getActiveSpeakerCount() > 0 || manager.isSimpleVoiceChatDetected());

        micIcon.setState(micMuted, micSpeaking);
        scMicIcon.setState(micMuted, micSpeaking);
        scPttIcon.setState(false, manager.isPttPressed());

        spkIcon.setState(spkMuted, spkActive);
        scSpkIcon.setState(spkMuted, spkActive);

        float sc = Math.max(0.6f, Math.min(1.6f, manager.getShortcutSizePct() / 100f));
        refreshGroupHeads(visible && manager.isShowGroupHeads());

        pill.setScaleX(sc);
        pill.setScaleY(sc);
        scMicBtn.setScaleX(sc);
        scMicBtn.setScaleY(sc);
        scSpkBtn.setScaleX(sc);
        scSpkBtn.setScaleY(sc);
        scPttBtn.setScaleX(sc);
        scPttBtn.setScaleY(sc);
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

        // Position & Direction (6 zones + Horizontal/Vertical)
        body.addView(makeLabel("HUD Position & Direction"));
        LinearLayout orientRow = new LinearLayout(activity);
        orientRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView hBtn = makeChip("Horizontal", !manager.isHudVertical());
        TextView vBtn = makeChip("Vertical", manager.isHudVertical());
        hBtn.setOnClickListener(v -> {
            manager.setHudVertical(false);
            applyPillAnchorAndOrientation(false);
            hBtn.setBackground(makeBox(accentColor, 0x44FFFFFF, 8));
            vBtn.setBackground(makeBox(0xFF252532, 0x44FFFFFF, 8));
        });
        vBtn.setOnClickListener(v -> {
            manager.setHudVertical(true);
            applyPillAnchorAndOrientation(false);
            vBtn.setBackground(makeBox(accentColor, 0x44FFFFFF, 8));
            hBtn.setBackground(makeBox(0xFF252532, 0x44FFFFFF, 8));
        });
        LinearLayout.LayoutParams olp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        olp1.setMarginEnd(dp(4));
        orientRow.addView(hBtn, olp1);
        orientRow.addView(vBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(orientRow);

        String[][] gridLabels = {
                {"Top L", "Top C", "Top R"},
                {"Bot L", "Bot C", "Bot R"}
        };
        final TextView[] anchorCells = new TextView[6];
        for (int r = 0; r < 2; r++) {
            LinearLayout gRow = new LinearLayout(activity);
            gRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(4);
            for (int c = 0; c < 3; c++) {
                final int aIdx = r * 3 + c;
                TextView cell = makeChip(gridLabels[r][c], manager.getHudAnchor() == aIdx);
                anchorCells[aIdx] = cell;
                cell.setOnClickListener(v -> {
                    manager.setHudAnchor(aIdx);
                    applyPillAnchorAndOrientation(true);
                    for (int k = 0; k < 6; k++) {
                        anchorCells[k].setBackground(makeBox(k == aIdx ? accentColor : 0xFF252532, 0x44FFFFFF, 8));
                    }
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c < 2) clp.setMarginEnd(dp(4));
                gRow.addView(cell, clp);
            }
            body.addView(gRow, rlp);
        }

        // Standalone Quick Shortcut Buttons on screen
        body.addView(makeLabel("On-Screen Shortcut Buttons (Drag Anywhere)"));
        SwitchCompat scMicSw = new SwitchCompat(activity);
        scMicSw.setText("Quick Mic Toggle Button");
        scMicSw.setTextColor(Color.WHITE);
        scMicSw.setChecked(manager.isShortcutMic());
        ScreenThemeHelper.tintSwitch(scMicSw, accentColor);
        scMicSw.setOnCheckedChangeListener((b, ch) -> { manager.setShortcutMic(ch); refreshHud(); });
        body.addView(scMicSw);

        SwitchCompat scSpkSw = new SwitchCompat(activity);
        scSpkSw.setText("Quick Speaker Toggle Button");
        scSpkSw.setTextColor(Color.WHITE);
        scSpkSw.setChecked(manager.isShortcutSpk());
        ScreenThemeHelper.tintSwitch(scSpkSw, accentColor);
        scSpkSw.setOnCheckedChangeListener((b, ch) -> { manager.setShortcutSpk(ch); refreshHud(); });
        body.addView(scSpkSw);

        SwitchCompat scPttSw = new SwitchCompat(activity);
        scPttSw.setText("Quick Hold-to-Talk (PTT) Button");
        scPttSw.setTextColor(Color.WHITE);
        scPttSw.setChecked(manager.isShortcutPtt());
        ScreenThemeHelper.tintSwitch(scPttSw, accentColor);
        scPttSw.setOnCheckedChangeListener((b, ch) -> { manager.setShortcutPtt(ch); refreshHud(); });
        body.addView(scPttSw);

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
        relayEt.setHint("Friend IP or Relay IP:Port (empty = LAN/Hotspot)");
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
        SwitchCompat headsSw = new SwitchCompat(activity);
        headsSw.setText("Show Group Heads & Names (Top-Left)");
        headsSw.setTextColor(Color.WHITE);
        headsSw.setChecked(manager.isShowGroupHeads());
        ScreenThemeHelper.tintSwitch(headsSw, accentColor);
        headsSw.setOnCheckedChangeListener((b, ch) -> { manager.setShowGroupHeads(ch); refreshHud(); });
        body.addView(headsSw);

        SwitchCompat hudSw = new SwitchCompat(activity);
        hudSw.setText("Show Floating Mic & Speaker HUD");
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

        // Shortcut & HUD Size Slider
        TextView sizeLbl = makeLabel("Shortcut & HUD Size: " + manager.getShortcutSizePct() + "%");
        body.addView(sizeLbl);
        SeekBar sizeSeek = new SeekBar(activity);
        sizeSeek.setMax(100); // 60..160
        sizeSeek.setProgress(Math.max(0, Math.min(100, manager.getShortcutSizePct() - 60)));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int val = 60 + p;
                sizeLbl.setText("Shortcut & HUD Size: " + val + "%");
                manager.setShortcutSizePct(val);
                refreshHud();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(sizeSeek);

        // Gains
        TextView micGainLbl = makeLabel("Mic Volume: " + manager.getMicGainPct() + "%");
        body.addView(micGainLbl);
        SeekBar micSeek = new SeekBar(activity);
        micSeek.setMax(180);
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
                refreshHud();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(spkSeek);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = dp(10);

        TextView hideOff = new TextView(activity);
        hideOff.setText("Hide & Turn Off");
        hideOff.setTextColor(Color.WHITE);
        hideOff.setTypeface(null, Typeface.BOLD);
        hideOff.setGravity(Gravity.CENTER);
        hideOff.setPadding(dp(10), dp(9), dp(10), dp(9));
        hideOff.setBackground(makeBox(0xCC991B1B, 0xFFEF4444, 8));
        hideOff.setOnClickListener(v -> {
            manager.turnOffAndHideCompletely();
            refreshHud();
            d.dismiss();
            Toast.makeText(activity, "Mic HUD hidden & turned off. Re-enable anytime from Cloud Menu.", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.rightMargin = dp(6);
        btnRow.addView(hideOff, hlp);

        TextView close = new TextView(activity);
        close.setText("Done");
        close.setTextColor(Color.WHITE);
        close.setTypeface(null, Typeface.BOLD);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(12), dp(9), dp(12), dp(9));
        close.setBackground(ScreenThemeHelper.accentButton(activity, accentColor, 8));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        close.setOnClickListener(v -> {
            manager.setRoomCode(roomEt.getText().toString());
            manager.setRelayAddr(relayEt.getText().toString());
            refreshHud();
            d.dismiss();
        });
        btnRow.addView(close, clp);
        card.addView(btnRow, brlp);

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

    private void refreshGroupHeads(boolean show) {
        if (!show) {
            groupHeadsBar.setVisibility(View.GONE);
            groupHeadsBar.removeAllViews();
            return;
        }
        List<PubgVoiceChatManager.PeerInfo> peers = manager.getPeersSnapshot();
        if (peers.isEmpty()) {
            groupHeadsBar.setVisibility(View.GONE);
            groupHeadsBar.removeAllViews();
            return;
        }
        groupHeadsBar.setVisibility(View.VISIBLE);
        groupHeadsBar.removeAllViews();

        for (PubgVoiceChatManager.PeerInfo p : peers) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(5);

            // Head container with white border when speaking (Simple Voice Chat style)
            FrameLayout headFrame = new FrameLayout(activity);
            int pad = dp(2);
            headFrame.setPadding(pad, pad, pad, pad);
            GradientDrawable border = new GradientDrawable();
            border.setCornerRadius(dp(4));
            border.setColor(0xCC181822);
            border.setStroke(dp(p.speaking ? 2 : 1), p.speaking ? 0xFFFFFFFF : 0x44FFFFFF);
            headFrame.setBackground(border);

            ImageView iv = new ImageView(activity);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            Bitmap bmp = SKIN_CACHE.get(p.name);
            if (bmp != null) {
                iv.setImageBitmap(bmp);
            } else {
                iv.setBackgroundColor(p.isSelf ? accentColor : 0xFF3B82F6);
                fetchSkinHeadAsync(p.name);
            }
            headFrame.addView(iv, new FrameLayout.LayoutParams(dp(26), dp(26)));
            row.addView(headFrame);

            TextView nameTv = new TextView(activity);
            nameTv.setText(p.name);
            nameTv.setTextColor(p.speaking ? 0xFFFFFFFF : 0xCCFFFFFF);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            nameTv.setTypeface(null, p.speaking ? Typeface.BOLD : Typeface.NORMAL);
            nameTv.setPadding(dp(6), dp(2), dp(8), dp(2));
            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setCornerRadius(dp(6));
            pillBg.setColor(p.speaking ? 0xAA000000 : 0x77000000);
            nameTv.setBackground(pillBg);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.leftMargin = dp(5);
            row.addView(nameTv, nlp);

            groupHeadsBar.addView(row, rlp);
        }
    }

    private void fetchSkinHeadAsync(final String username) {
        if (username == null || username.isEmpty() || SKIN_CACHE.containsKey(username)) return;
        if (!SKIN_FETCHING.add(username)) return;
        new Thread(() -> {
            try {
                URL url = new URL("https://mc-heads.net/avatar/" + android.net.Uri.encode(username) + "/64");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                if (conn.getResponseCode() == 200) {
                    try (InputStream is = conn.getInputStream()) {
                        Bitmap bmp = BitmapFactory.decodeStream(is);
                        if (bmp != null) {
                            SKIN_CACHE.put(username, bmp);
                            handler.post(() -> refreshGroupHeads(manager.isHudVisible() && manager.isShowGroupHeads()));
                        }
                    }
                }
                conn.disconnect();
            } catch (Throwable ignored) {
            } finally {
                SKIN_FETCHING.remove(username);
            }
        }, "SkinHeadFetch").start();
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

    private static void drawNoBadge(Canvas canvas, float w, float h) {
        float r = Math.min(w, h) * 0.20f;
        float cx = w - r - w * 0.04f;
        float cy = h - r - h * 0.04f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF111118);
        canvas.drawCircle(cx, cy, r + 1.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.8f, r * 0.34f));
        p.setColor(0xFFEF4444);
        canvas.drawCircle(cx, cy, r, p);
        float d = r * 0.65f;
        canvas.drawLine(cx - d, cy - d, cx + d, cy + d, p);
    }

    private final class MicIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF capsule = new RectF();
        private final RectF arc = new RectF();
        private boolean muted = false;
        private boolean active = false;

        MicIconView(Context c) { super(c); }

        void setState(boolean muted, boolean active) {
            this.muted = muted;
            this.active = active;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            int color = muted ? 0xAAFFFFFF : (active ? 0xFF4ADE80 : 0xFFFFFFFF);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            capsule.set(w * 0.35f, h * 0.14f, w * 0.65f, h * 0.54f);
            canvas.drawRoundRect(capsule, w * 0.15f, w * 0.15f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, w * 0.08f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            arc.set(w * 0.23f, h * 0.28f, w * 0.77f, h * 0.66f);
            canvas.drawArc(arc, 0, 180, false, paint);
            canvas.drawLine(w * 0.50f, h * 0.66f, w * 0.50f, h * 0.84f, paint);
            canvas.drawLine(w * 0.34f, h * 0.84f, w * 0.66f, h * 0.84f, paint);

            if (muted) drawNoBadge(canvas, w, h);
        }
    }

    private final class SpeakerIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path horn = new Path();
        private final RectF wave = new RectF();
        private boolean muted = false;
        private boolean active = false;

        SpeakerIconView(Context c) { super(c); }

        void setState(boolean muted, boolean active) {
            this.muted = muted;
            this.active = active;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            int color = muted ? 0xAAFFFFFF : (active ? 0xFF4ADE80 : 0xFFFFFFFF);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            horn.reset();
            horn.moveTo(w * 0.16f, h * 0.38f);
            horn.lineTo(w * 0.34f, h * 0.38f);
            horn.lineTo(w * 0.56f, h * 0.20f);
            horn.lineTo(w * 0.56f, h * 0.80f);
            horn.lineTo(w * 0.34f, h * 0.62f);
            horn.lineTo(w * 0.16f, h * 0.62f);
            horn.close();
            canvas.drawPath(horn, paint);

            if (!muted) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.8f, w * 0.07f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                wave.set(w * 0.48f, h * 0.32f, w * 0.72f, h * 0.68f);
                canvas.drawArc(wave, -50, 100, false, paint);
                wave.set(w * 0.48f, h * 0.20f, w * 0.86f, h * 0.80f);
                canvas.drawArc(wave, -50, 100, false, paint);
            } else {
                drawNoBadge(canvas, w, h);
            }
        }
    }

    private final class GearIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        GearIconView(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float r = Math.min(w, h) * 0.26f;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.8f, w * 0.09f));
            paint.setColor(0xCCFFFFFF);
            canvas.drawCircle(cx, cy, r, paint);
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3.0;
                float x1 = cx + (float) Math.cos(a) * (r * 0.9f);
                float y1 = cy + (float) Math.sin(a) * (r * 0.9f);
                float x2 = cx + (float) Math.cos(a) * (r * 1.45f);
                float y2 = cy + (float) Math.sin(a) * (r * 1.45f);
                canvas.drawLine(x1, y1, x2, y2, paint);
            }
        }
    }
}
