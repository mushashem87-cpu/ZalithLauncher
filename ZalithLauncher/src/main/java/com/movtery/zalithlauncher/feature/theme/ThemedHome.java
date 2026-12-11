package com.movtery.zalithlauncher.feature.theme;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Home screen layouts of the 7 themes. Pure views; every action is passed in by the fragment. */
public final class ThemedHome {
    public interface Actions {
        void home(int id);
    }

    public static final int PLAY = 0, VERSIONS = 1, DOWNLOAD = 2, ACCOUNTS = 3, SETTINGS = 4,
            WALLPAPERS = 5, CLIPS = 6, THEMES = 7, CONTROLS = 8, MORE = 9;
    private static final String[] LABELS = {"Play", "Versions", "Download", "Account", "Settings",
            "Wallpapers", "My Clips", "Themes", "Controls", "More"};
    private static final String[] ICONS = {"\u25B6", "\u2630", "\u2B07", "\u263A", "\u2699",
            "\u25A3", "\u25C9", "\u2726", "\u2316", "\u22EF"};
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Context c;
    private final Actions actions;
    private final int style, accent;
    private final boolean neon;
    private TextView versionName, versionInfo;
    private ImageView versionIcon;

    public final FrameLayout root;

    public ThemedHome(Context context, View account, Actions a) {
        c = context;
        actions = a;
        style = ThemeManager.getStyle(c);
        accent = ThemeManager.accent(c);
        neon = style == 2 || style == 6;
        int family = new int[]{0, 1, 2, 3, 1, 0, 2, 0, 1, 3, 0, 0, 1, 2, 3,
                0, 1, 2, 3, 0, 1, 2, 3}[style];
        root = new FrameLayout(c);
        if (account.getParent() != null) ((ViewGroup) account.getParent()).removeView(account);
        if (neon) neonBar(account);
        else if (family == 1) dock(account);
        else if (family == 3) rail(account);
        else sidebar(account);
        // Mirrored variants: controls move to the other side / the dock moves to the top
        if (style == 5 || style == 7 || style == 11 || style == 4 || style == 8) mirror();
        animateIn();
    }

    public void setVersion(CharSequence name, CharSequence info, Drawable icon) {
        versionName.setText(name);
        versionInfo.setText(info);
        if (versionIcon != null && icon != null && icon.getConstantState() != null)
            versionIcon.setImageDrawable(icon.getConstantState().newDrawable());
        else if (versionIcon != null) versionIcon.setImageDrawable(icon);
    }

    // ---- layouts ----

    private void sidebar(View account) {
        LinearLayout page = row();
        LinearLayout side = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR));
        LinearLayout list = column();
        list.addView(text("Cloud Launcher", 14, true));
        for (int id : new int[]{VERSIONS, DOWNLOAD, ACCOUNTS, SETTINGS, WALLPAPERS, THEMES, CONTROLS, CLIPS, MORE})
            list.addView(item(id, true), new LinearLayout.LayoutParams(MATCH, dp(34)));
        side.addView(scroll(list));
        add(page, side, dp(150), MATCH, 0);

        LinearLayout left = column(), right = column();
        LinearLayout current = versionCard("MINECRAFT VERSION", true); // built first = shows the real version
        LinearLayout welcome = card();
        welcome.addView(text("Welcome back,", 11, false));
        welcome.addView(text("Minecraft Java", 28, true));
        welcome.addView(text("FPS OPTIMIZED   \u2022   REPLAY READY", 10, true));
        add(left, welcome, MATCH, 0, 1);
        add(left, picture(), MATCH, 0, 1);
        add(right, current, MATCH, 0, 1);
        LinearLayout acc = card();
        acc.addView(text("ACCOUNT", 10, true));
        acc.addView(account, new LinearLayout.LayoutParams(WRAP, WRAP));
        add(right, acc, MATCH, 0, 1);
        add(page, left, 0, MATCH, 3);
        add(page, right, 0, MATCH, 2);
        root.addView(page, MATCH, MATCH);
    }

    private void dock(View account) {
        LinearLayout page = column();
        LinearLayout top = row();
        add(top, text("Cloud Launcher", 15, true), 0, WRAP, 1);
        top.addView(account, new LinearLayout.LayoutParams(WRAP, WRAP));
        page.addView(top);

        LinearLayout hero = column();
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(18), 0, 0, 0);
        hero.addView(text("Minecraft\nJava", 34, true));
        versionName = text("", 13, false);
        versionInfo = text("", 11, false);
        hero.addView(versionName);
        hero.addView(versionInfo);
        LinearLayout buttons = row();
        buttons.addView(play(), new LinearLayout.LayoutParams(dp(130), dp(44)));
        add(buttons, item(VERSIONS, false), dp(90), dp(44), 0);
        hero.addView(buttons);
        LinearLayout heroRow = row();
        add(heroRow, scroll(hero), 0, MATCH, 3);
        add(heroRow, picture(), 0, MATCH, 2);
        add(page, heroRow, MATCH, 0, 1);

        LinearLayout bar = card();
        bar.setOrientation(LinearLayout.HORIZONTAL);
        for (int id : new int[]{VERSIONS, DOWNLOAD, WALLPAPERS, CLIPS, THEMES, CONTROLS, SETTINGS, MORE})
            bar.addView(item(id, false), new LinearLayout.LayoutParams(dp(70), dp(48)));
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.addView(bar);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        page.addView(hs, lp);
        root.addView(page, MATCH, MATCH);
    }

    private void neonBar(View account) {
        LinearLayout page = column();
        LinearLayout bar = card();
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(text("CLOUD LAUNCHER  ", 14, true));
        for (int id : new int[]{VERSIONS, DOWNLOAD, ACCOUNTS, WALLPAPERS, THEMES, SETTINGS, MORE})
            bar.addView(item(id, true), new LinearLayout.LayoutParams(WRAP, dp(30)));
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setFillViewport(true);
        hs.addView(bar);
        page.addView(hs, MATCH, WRAP);

        LinearLayout middle = row();
        LinearLayout welcome = card();
        welcome.addView(text("// WELCOME BACK", 10, true));
        welcome.addView(text("MINECRAFT JAVA", 28, true));
        welcome.addView(play(), new LinearLayout.LayoutParams(dp(130), dp(42)));
        add(middle, welcome, 0, MATCH, 5);
        add(middle, versionCard("// VERSION", false), 0, MATCH, 3);
        add(page, middle, MATCH, 0, 1);

        LinearLayout tiles = row();
        for (int id : new int[]{CLIPS, CONTROLS, ACCOUNTS, MORE}) {
            View t = id == ACCOUNTS ? wrapCard(account) : tile(id);
            add(tiles, t, 0, dp(64), 1);
        }
        page.addView(tiles);
        root.addView(page, MATCH, MATCH);
    }

    private void rail(View account) {
        LinearLayout page = row();
        LinearLayout side = card();
        LinearLayout list = column();
        for (int id : new int[]{VERSIONS, DOWNLOAD, ACCOUNTS, WALLPAPERS, SETTINGS, MORE}) {
            TextView t = item(id, false);
            t.setText(ICONS[id]);
            t.setTextSize(18);
            t.setContentDescription(LABELS[id]);
            list.addView(t, new LinearLayout.LayoutParams(dp(40), dp(44)));
        }
        side.addView(scroll(list));
        add(page, side, dp(60), MATCH, 0);

        LinearLayout main = column();
        LinearLayout top = row();
        add(top, text("Welcome back\nCloud Launcher", 15, true), 0, WRAP, 1);
        top.addView(account, new LinearLayout.LayoutParams(WRAP, WRAP));
        main.addView(top);
        LinearLayout middle = row();
        add(middle, versionCard("LAST PLAYED", true), 0, MATCH, 3);
        add(middle, picture(), 0, MATCH, 2);
        add(main, middle, MATCH, 0, 1);
        LinearLayout tiles = row();
        for (int id : new int[]{CLIPS, CONTROLS, THEMES}) add(tiles, tile(id), 0, dp(64), 1);
        main.addView(tiles);
        add(page, main, 0, MATCH, 1);
        root.addView(page, MATCH, MATCH);
    }

    // ---- pieces ----

    private void mirror() {
        LinearLayout page = (LinearLayout) root.getChildAt(0);
        for (int i = page.getChildCount() - 2; i >= 0; i--) {
            View child = page.getChildAt(i);
            page.removeViewAt(i);
            page.addView(child);
        }
    }

    private void animateIn() {
        LinearLayout page = (LinearLayout) root.getChildAt(0);
        for (int i = 0; i < page.getChildCount(); i++) {
            View v = page.getChildAt(i);
            v.setAlpha(0f);
            if (style % 3 == 0) v.setTranslationY(dp(40));
            else if (style % 3 == 1) v.setTranslationX(dp(-60));
            else {
                v.setScaleX(.85f);
                v.setScaleY(.85f);
            }
            v.animate().alpha(1f).translationX(0).translationY(0).scaleX(1f).scaleY(1f)
                    .setStartDelay(90L * i).setDuration(420).start();
        }
    }

    /** Every theme has its own outline: {topLeft, topRight, bottomRight, bottomLeft}. */
    private float[] corners(boolean button) {
        int[][] shapes = {{18, 18, 18, 18}, {2, 28, 2, 28}, {3, 3, 3, 3}, {30, 30, 30, 30}, {26, 4, 26, 4},
                {14, 14, 14, 14}, {0, 14, 0, 14}, {32, 32, 8, 32}, {4, 22, 4, 22}, {24, 24, 4, 4},
                {10, 10, 10, 10}, {36, 8, 36, 8}, {0, 0, 22, 22}, {40, 40, 40, 6}, {2, 24, 2, 2},
                {20, 4, 20, 4}, {28, 28, 28, 28}, {2, 14, 2, 14}, {34, 12, 34, 12}, {22, 22, 6, 22},
                {6, 30, 6, 30}, {26, 26, 26, 26}, {30, 6, 30, 6}};
        float[] r = new float[8];
        for (int i = 0; i < 8; i++) r[i] = dp(shapes[style][i / 2]) * (button ? .8f : 1f);
        return r;
    }

    private Typeface font() {
        if (neon) return Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        if (style == 12 || style == 4) return Typeface.create(Typeface.SERIF, Typeface.BOLD);
        if (style == 7 || style == 13) return Typeface.create("casual", Typeface.BOLD);
        if (style == 8 || style == 14) return Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC);
        return Typeface.DEFAULT_BOLD;
    }

    private View picture() {
        if (style >= 13) return new View(c); // the wallpaper character stays visible

        FrameLayout box = new FrameLayout(c);
        box.setBackground(card().getBackground());
        box.setClipToOutline(true);
        java.io.File file = new java.io.File(c.getFilesDir(), "home_picture");
        Drawable d = null;
        try {
            if (file.isFile() && android.os.Build.VERSION.SDK_INT >= 28) {
                d = android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(file),
                        (decoder, info, source) -> decoder.setTargetSampleSize(
                                Math.max(1, info.getSize().getWidth() / 900)));
                if (d instanceof android.graphics.drawable.Animatable) ((android.graphics.drawable.Animatable) d).start();
            } else if (file.isFile()) d = Drawable.createFromPath(file.getPath());
        } catch (Throwable ignored) {
        }
        if (d != null) {
            ImageView image = new ImageView(c);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageDrawable(d);
            box.addView(image, MATCH, MATCH);
        } else {
            TextView hint = text("+  My picture\n(anime image or GIF)", 12, true);
            hint.setGravity(Gravity.CENTER);
            box.addView(hint, MATCH, MATCH);
        }
        box.setOnClickListener(v -> actions.home(10));
        return box;
    }

    private LinearLayout versionCard(String title, boolean withPlay) {
        LinearLayout card = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION));
        card.addView(text(title, 10, true));
        LinearLayout line = row();
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text("", 15, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        TextView info = text("", 11, false);
        // The sidebar layout has two version cards: only the first one is kept in sync with the icon
        if (versionName == null) {
            versionName = name;
            versionInfo = info;
            versionIcon = new ImageView(c);
            line.addView(versionIcon, new LinearLayout.LayoutParams(dp(36), dp(36)));
        } else {
            name.setText("Change version");
            info.setText("Tap to open the list");
        }
        LinearLayout names = column();
        names.addView(name);
        names.addView(info);
        add(line, names, 0, WRAP, 1);
        line.setOnClickListener(v -> actions.home(VERSIONS));
        card.addView(line);
        if (withPlay) {
            add(card, new View(c), MATCH, 0, 1);
            card.addView(play(), new LinearLayout.LayoutParams(MATCH, dp(40)));
        }
        return card;
    }

    private TextView play() {
        TextView t = text("\u25B6  PLAY", 15, true);
        t.setGravity(Gravity.CENTER);
        int playAcc = CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_PLAY);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{blend(playAcc, Color.WHITE, .25f), blend(playAcc, Color.BLACK, .25f)});
        g.setCornerRadii(corners(true));
        if (style % 3 == 1) g.setStroke(dp(2), Color.WHITE);
        t.setBackground(g);
        android.animation.ObjectAnimator pulse = android.animation.ObjectAnimator.ofFloat(t, View.ALPHA, 1f, .72f);
        pulse.setDuration(900 + style * 40L);
        pulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        t.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                pulse.start();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                pulse.cancel();
            }
        });
        t.setElevation(dp(4));
        t.setOnClickListener(v -> actions.home(PLAY));
        return t;
    }

    private TextView item(int id, boolean inline) {
        TextView t = text(inline ? ICONS[id] + "  " + LABELS[id] : ICONS[id] + "\n" + LABELS[id], inline ? 12 : 10, true);
        t.setGravity(inline ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
        t.setPadding(dp(8), 0, dp(8), 0);
        if (id == VERSIONS) {
            int vAcc = CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION);
            GradientDrawable tint = new GradientDrawable();
            tint.setColor(alpha(vAcc, 110));
            tint.setCornerRadii(corners(true));
            tint.setStroke(dp(1), vAcc);
            t.setBackground(tint);
        }
        t.setOnClickListener(v -> actions.home(id));
        return t;
    }

    private View tile(int id) {
        LinearLayout card = card();
        card.addView(item(id, true), new LinearLayout.LayoutParams(MATCH, MATCH));
        return card;
    }

    private View wrapCard(View child) {
        LinearLayout card = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_ACCOUNT));
        card.setGravity(Gravity.CENTER);
        card.addView(child, new LinearLayout.LayoutParams(WRAP, WRAP));
        return card;
    }

    private LinearLayout cardWithAccent(int cardAccent) {
        LinearLayout l = column();
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                alpha(blend(cardAccent, Color.BLACK, neon ? .85f : .45f), neon ? 190 : 125),
                alpha(blend(cardAccent, Color.BLACK, .85f), neon ? 190 : 140)});
        g.setCornerRadii(corners(false));
        g.setStroke(dp(1), neon ? alpha(cardAccent, 150) : 0x38FFFFFF);
        l.setBackground(g);
        l.setPadding(dp(10), dp(8), dp(10), dp(8));
        return l;
    }

    private LinearLayout card() {
        LinearLayout l = column();
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                alpha(blend(accent, Color.BLACK, neon ? .85f : .45f), neon ? 190 : 125),
                alpha(blend(accent, Color.BLACK, .85f), neon ? 190 : 140)});
        g.setCornerRadii(corners(false));
        g.setStroke(dp(1), neon ? alpha(accent, 150) : 0x38FFFFFF);
        l.setBackground(g);
        l.setPadding(dp(10), dp(8), dp(10), dp(8));
        return l;
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(bold ? Color.WHITE : 0xB3FFFFFF);
        if (bold) t.setTypeface(font());
        return t;
    }

    private ScrollView scroll(View child) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.addView(child);
        return s;
    }

    private LinearLayout row() {
        return new LinearLayout(c);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void add(LinearLayout parent, View v, int w, int h, float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h, weight);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        parent.addView(v, lp);
    }

    private int dp(int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static int blend(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) * (1 - t) + Color.red(b) * t),
                Math.round(Color.green(a) * (1 - t) + Color.green(b) * t),
                Math.round(Color.blue(a) * (1 - t) + Color.blue(b) * t));
    }

    public static void more(Context c, String[] names, Runnable[] runs) {
        new AlertDialog.Builder(c).setTitle("More").setItems(names, (d, i) -> runs[i].run()).show();
    }
}
