package com.movtery.zalithlauncher.feature.cutscene;

import android.widget.ImageView;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;

import com.movtery.zalithlauncher.feature.accounts.AccountsManager;
import com.movtery.zalithlauncher.feature.log.Logging;
import com.movtery.zalithlauncher.feature.theme.ThemeManager;
import com.movtery.zalithlauncher.setting.AllSettings;
import com.movtery.zalithlauncher.utils.path.PathManager;

import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Shows the entry cutscene once per launcher process, then briefly welcomes the user over Home. */
public final class LaunchCutscene {
    private static final String PREFS = "cloud_cutscene", KEY_ENABLED = "enabled";
    private static final int TITLE_IN = 280, TITLE_HOLD = 900, TITLE_OUT = 320; // 1.5 s in total
    private static boolean played, running;
    private static final List<Runnable> AFTER = new ArrayList<>();

    private LaunchCutscene() {
    }

    public static boolean isEnabled(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(Context c, boolean enabled) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    /** Call after setContentView. Does nothing on screen re-creation or when animations are off. */
    public static void maybePlay(Activity activity, boolean freshStart) {
        if (!freshStart || played) return;
        played = true;
        try {
            if (!isEnabled(activity) || !AllSettings.getAnimation().getValue()) return;
            if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return;
            start(activity);
        } catch (Throwable t) {
            Logging.e("LaunchCutscene", "Cutscene skipped", t);
            finishQueue();
        }
    }

    /** Manual replay from the menu (ignores the once-only rule). */
    public static void replay(Activity activity) {
        if (running) return;
        try {
            start(activity);
        } catch (Throwable t) {
            Logging.e("LaunchCutscene", "Replay failed", t);
            finishQueue();
        }
    }

    /** Runs now, or after the cutscene if one is on screen (used so dialogs do not cover it). */
    public static void runWhenFinished(Runnable r) {
        if (running) AFTER.add(r);
        else r.run();
    }

    private static void finishQueue() {
        running = false;
        List<Runnable> copy = new ArrayList<>(AFTER);
        AFTER.clear();
        for (Runnable r : copy) {
            try {
                r.run();
            } catch (Throwable ignored) {
            }
        }
    }

    private static Bitmap decode(File file) {
        if (!file.isFile()) return null;
        Bitmap b = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (b == null || b.getWidth() < 64 || b.getWidth() % 64 != 0
                || (b.getHeight() != b.getWidth() && b.getHeight() * 2 != b.getWidth())) return null;
        return b;
    }

    /** Lets the back key run the action. Returns null when the activity has no back dispatcher. */
    private static OnBackPressedCallback onBack(Activity activity, Runnable action) {
        if (!(activity instanceof ComponentActivity)) return null;
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                action.run();
            }
        };
        ((ComponentActivity) activity).getOnBackPressedDispatcher().addCallback(callback);
        return callback;
    }

    private static TextView titleLine(Activity activity, String text, float sizePx, float spacing, int color) {
        TextView line = new TextView(activity);
        line.setText(text);
        line.setTextColor(color);
        line.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx);
        line.setLetterSpacing(spacing);
        line.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        line.setGravity(Gravity.CENTER);
        line.setSingleLine(true);
        line.setIncludeFontPadding(false);
        return line;
    }

    /**
     * "WELCOME TO / CLOUD LAUNCHER" over the revealed Home for about 1.5 s: fade in, hold, fade out.
     * A tap or the back key closes it at once.
     */
    private static void showWelcomeOverHome(Activity activity, ViewGroup content, int accent, Runnable onDone) {
        try {
            final float density = activity.getResources().getDisplayMetrics().density;
            int width = content.getWidth();
            if (width <= 0) width = activity.getResources().getDisplayMetrics().widthPixels;

            final FrameLayout root = new FrameLayout(activity);
            root.setElevation(95 * density);
            root.setBackgroundColor(0x99020410);
            root.setClickable(true);
            root.setAlpha(0f);

            // soft accent light behind the words
            int glowSize = (int) (width * 0.62f);
            View glow = new View(activity);
            GradientDrawable light = new GradientDrawable();
            light.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            light.setGradientRadius(glowSize / 2f);
            light.setColors(new int[]{(0x70 << 24) | (accent & 0x00FFFFFF), accent & 0x00FFFFFF});
            glow.setBackground(light);
            glow.setScaleY(0.42f);
            root.addView(glow, new FrameLayout.LayoutParams(glowSize, glowSize, Gravity.CENTER));
            // the chosen theme's character, shown whole behind the title
            ImageView hero = new ImageView(activity);
            hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
            hero.setImageDrawable(com.movtery.zalithlauncher.feature.theme.ThemeCardArt.load(activity,
                    ThemeManager.getStyle(activity), "welcome"));
            hero.setAlpha(0.55f);
            hero.setScaleX(1.15f);
            hero.setScaleY(1.15f);
            hero.animate().scaleX(1f).scaleY(1f).setDuration(TITLE_IN + TITLE_HOLD).start();
            root.addView(hero, new FrameLayout.LayoutParams(-1, -1));
            root.addView(new BurstView(activity, accent, TITLE_IN + TITLE_HOLD + TITLE_OUT),
                    new FrameLayout.LayoutParams(-1, -1));

            final LinearLayout column = new LinearLayout(activity);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER_HORIZONTAL);

            float scaled = activity.getResources().getDisplayMetrics().scaledDensity;
            float bigSize = Math.min(42 * scaled, width * 0.064f);
            column.addView(titleLine(activity, "WELCOME TO", bigSize * 0.36f, 0.45f, 0xFFE8EDFF),
                    new LinearLayout.LayoutParams(-2, -2));
            // white name with a black outline: a stroked black copy sits under the white one
            TextView edge = titleLine(activity, "CLOUD LAUNCHER", bigSize, 0.12f, Color.BLACK);
            edge.getPaint().setStyle(Paint.Style.STROKE);
            edge.getPaint().setStrokeWidth(bigSize * 0.16f); // outline thickness
            edge.getPaint().setStrokeJoin(Paint.Join.ROUND);
            TextView name = titleLine(activity, "CLOUD LAUNCHER", bigSize, 0.12f, Color.WHITE);
            int room = (int) (16 * density); // keeps the outline from being clipped
            FrameLayout outlined = new FrameLayout(activity);
            for (TextView line : new TextView[]{edge, name}) {
                line.setPadding(room, (int) (8 * density), room, room);
                outlined.addView(line, new FrameLayout.LayoutParams(-2, -2));
            }
            column.addView(outlined, new LinearLayout.LayoutParams(-2, -2));
            root.addView(column, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

            final boolean[] dismissed = {false};
            final OnBackPressedCallback[] back = {null};
            final Runnable release = () -> {
                if (dismissed[0]) return;
                dismissed[0] = true;
                if (back[0] != null) back[0].remove();
                onDone.run();
            };
            final Runnable dismiss = () -> {
                if (dismissed[0]) return;
                root.animate().cancel();
                column.animate().cancel();
                // mark first so the detach callback fired by removeView does nothing
                dismissed[0] = true;
                if (back[0] != null) back[0].remove();
                content.removeView(root);
                onDone.run();
            };
            root.setOnClickListener(v -> dismiss.run());
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    release.run(); // the screen is going away: do not touch its view tree here
                }
            });

            content.addView(root, new ViewGroup.LayoutParams(-1, -1));
            back[0] = onBack(activity, dismiss);

            column.setScaleX(0.95f);
            column.setScaleY(0.95f);
            column.animate().scaleX(1.03f).scaleY(1.03f).setDuration(TITLE_IN + TITLE_HOLD + TITLE_OUT).start();
            root.animate().alpha(1f).setDuration(TITLE_IN)
                    .withEndAction(() -> root.postDelayed(() -> {
                        if (dismissed[0]) return;
                        root.animate().alpha(0f).setDuration(TITLE_OUT).withEndAction(dismiss).start();
                    }, TITLE_HOLD))
                    .start();
        } catch (Throwable t) {
            Logging.e("LaunchCutscene", "Welcome title skipped", t);
            onDone.run();
        }
    }

    private static void start(Activity activity) throws Exception {
        final ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;

        Bitmap skin = null;
        try {
            MinecraftAccount account = AccountsManager.INSTANCE.getCurrentAccount();
            if (account != null) {
                skin = decode(new File(PathManager.DIR_USER_SKIN, account.getUniqueUUID() + ".png"));
            }
        } catch (Throwable t) {
            Logging.e("LaunchCutscene", "Could not read the account skin", t);
        }
        if (skin == null) {
            try (InputStream in = activity.getAssets().open("steve.png")) {
                skin = BitmapFactory.decodeStream(in);
            }
        }
        if (skin == null) return;

        // Slim ("Alex") skins leave this pixel of the right arm empty
        int s = skin.getWidth() / 64;
        boolean slim = skin.getHeight() == skin.getWidth() && Color.alpha(skin.getPixel(54 * s, 20 * s)) == 0;
        final int accent = ThemeManager.accent(activity);

        final float density = activity.getResources().getDisplayMetrics().density;
        final FrameLayout overlay = new FrameLayout(activity);
        overlay.setClickable(true); // swallow touches, nothing underneath can be pressed
        overlay.setFocusable(true);
        overlay.setElevation(100 * density);

        final boolean[] closed = {false};
        final OnBackPressedCallback[] back = {null};
        final Runnable closeSkip = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (back[0] != null) back[0].remove();
            content.removeView(overlay);
            finishQueue();
        };
        final Runnable closeWithTitle = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (back[0] != null) back[0].remove();
            content.removeView(overlay);
            showSetupThenMontage(activity, content, accent, LaunchCutscene::finishQueue);
        };

        CutsceneView view = new CutsceneView(activity, skin, accent, slim, closeWithTitle);
        overlay.addView(view, new FrameLayout.LayoutParams(-1, -1));

        TextView skip = new TextView(activity);
        skip.setText("SKIP");
        skip.setTextColor(Color.WHITE);
        skip.setTextSize(13);
        skip.setPadding((int) (18 * density), (int) (9 * density), (int) (18 * density), (int) (9 * density));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0x66000000);
        pill.setCornerRadius(40 * density);
        pill.setStroke((int) Math.max(1, density), (0xAA << 24) | (accent & 0x00FFFFFF));
        skip.setBackground(pill);
        skip.setOnClickListener(v -> closeSkip.run());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, (int) (36 * density), (int) (18 * density));
        overlay.addView(skip, lp);

        // if the activity goes away mid-way, release the queue and do not keep the screen referenced
        overlay.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                if (!closed[0]) {
                    closed[0] = true;
                    if (back[0] != null) back[0].remove();
                    finishQueue();
                }
            }
        });

        content.addView(overlay, new ViewGroup.LayoutParams(-1, -1));
        running = true;

        back[0] = onBack(activity, closeSkip);
    }

    private static void showOverlayView(Activity activity, ViewGroup content, View view, String skipLabel, Runnable onNext) {
        final float dp = activity.getResources().getDisplayMetrics().density;
        final FrameLayout wrap = new FrameLayout(activity);
        wrap.setElevation(98 * dp);
        wrap.setClickable(true);
        wrap.setBackgroundColor(0xFF02040E);
        wrap.addView(view, new FrameLayout.LayoutParams(-1, -1));

        TextView skip = new TextView(activity);
        skip.setText(skipLabel);
        skip.setTextColor(Color.WHITE);
        skip.setTextSize(12);
        skip.setTypeface(Typeface.DEFAULT_BOLD);
        skip.setPadding((int) (18 * dp), (int) (9 * dp), (int) (18 * dp), (int) (9 * dp));
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(0xAA081830);
        sBg.setCornerRadius(20 * dp);
        sBg.setStroke((int) dp, 0x88BFEFFF);
        skip.setBackground(sBg);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        slp.bottomMargin = (int) (16 * dp);
        slp.rightMargin = (int) (16 * dp);
        wrap.addView(skip, slp);

        final boolean[] closed = {false};
        final Runnable finish = () -> {
            if (closed[0]) return;
            closed[0] = true;
            content.removeView(wrap);
            onNext.run();
        };
        skip.setOnClickListener(v -> finish.run());
        content.addView(wrap, new ViewGroup.LayoutParams(-1, -1));
    }

    private static void showSetupThenMontage(Activity activity, ViewGroup content, int accent, Runnable onDone) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || content == null) {
            onDone.run();
            return;
        }

        final Runnable[] playMontage = new Runnable[1];
        playMontage[0] = () -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                onDone.run();
                return;
            }

            final boolean[] done = {false};
            final OnBackPressedCallback[] back = {null};
            final FrameLayout wrap = new FrameLayout(activity);
            float dp = activity.getResources().getDisplayMetrics().density;
            wrap.setElevation(99 * dp);
            wrap.setClickable(true);
            wrap.setFocusable(true);
            wrap.setBackgroundColor(0xFF02030A);

            final Runnable finishMontage = () -> {
                if (done[0]) return;
                done[0] = true;
                if (back[0] != null) back[0].remove();
                if (wrap.getParent() instanceof ViewGroup) {
                    ((ViewGroup) wrap.getParent()).removeView(wrap);
                }
                onDone.run();
            };

            ThemeMontageCutsceneView montage = new ThemeMontageCutsceneView(activity, finishMontage);
            wrap.addView(montage, new FrameLayout.LayoutParams(-1, -1));

            TextView skip = new TextView(activity);
            skip.setText("SKIP");
            skip.setTextColor(Color.WHITE);
            skip.setTextSize(12);
            skip.setTypeface(Typeface.DEFAULT_BOLD);
            skip.setPadding((int) (18 * dp), (int) (9 * dp), (int) (18 * dp), (int) (9 * dp));
            GradientDrawable sBg = new GradientDrawable();
            sBg.setColor(0xAA081830);
            sBg.setCornerRadius(20 * dp);
            sBg.setStroke((int) Math.max(1, dp), 0x88BFEFFF);
            skip.setBackground(sBg);
            FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            slp.bottomMargin = (int) (16 * dp);
            slp.rightMargin = (int) (16 * dp);
            wrap.addView(skip, slp);
            skip.setOnClickListener(v -> finishMontage.run());

            wrap.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {
                }

                @Override public void onViewDetachedFromWindow(View v) {
                    if (!done[0]) {
                        done[0] = true;
                        if (back[0] != null) back[0].remove();
                        onDone.run();
                    }
                }
            });

            content.addView(wrap, new ViewGroup.LayoutParams(-1, -1));
            back[0] = onBack(activity, finishMontage);
        };

        boolean setupSeen = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean("java_setup_seen", false);
        if (!setupSeen) {
            final boolean[] setupDone = {false};
            final OnBackPressedCallback[] setupBack = {null};
            final FrameLayout wrap = new FrameLayout(activity);
            float dp = activity.getResources().getDisplayMetrics().density;
            wrap.setElevation(99 * dp);
            wrap.setClickable(true);
            wrap.setFocusable(true);
            wrap.setBackgroundColor(0xFF020816);

            final Runnable next = () -> {
                if (setupDone[0]) return;
                setupDone[0] = true;
                if (setupBack[0] != null) setupBack[0].remove();
                activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putBoolean("java_setup_seen", true).apply();
                if (wrap.getParent() instanceof ViewGroup) {
                    ((ViewGroup) wrap.getParent()).removeView(wrap);
                }
                playMontage[0].run();
            };

            JavaSetupCutsceneView setupView = new JavaSetupCutsceneView(activity, next);
            wrap.addView(setupView, new FrameLayout.LayoutParams(-1, -1));

            TextView skip = new TextView(activity);
            skip.setText("SKIP");
            skip.setTextColor(Color.WHITE);
            skip.setTextSize(12);
            skip.setTypeface(Typeface.DEFAULT_BOLD);
            skip.setPadding((int) (18 * dp), (int) (9 * dp), (int) (18 * dp), (int) (9 * dp));
            GradientDrawable sBg = new GradientDrawable();
            sBg.setColor(0xAA081830);
            sBg.setCornerRadius(20 * dp);
            sBg.setStroke((int) Math.max(1, dp), 0x88BFEFFF);
            skip.setBackground(sBg);
            FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            slp.bottomMargin = (int) (16 * dp);
            slp.rightMargin = (int) (16 * dp);
            wrap.addView(skip, slp);
            skip.setOnClickListener(v -> next.run());

            wrap.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {
                }

                @Override public void onViewDetachedFromWindow(View v) {
                    if (!setupDone[0]) {
                        setupDone[0] = true;
                        if (setupBack[0] != null) setupBack[0].remove();
                        onDone.run();
                    }
                }
            });

            content.addView(wrap, new ViewGroup.LayoutParams(-1, -1));
            setupBack[0] = onBack(activity, next);
        } else {
            playMontage[0].run();
        }
    }

}
