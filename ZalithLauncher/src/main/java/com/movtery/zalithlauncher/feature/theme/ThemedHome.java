package com.movtery.zalithlauncher.feature.theme;

import android.app.Dialog;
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

/** Home screen layouts shared by the 8 Cloud Launcher themes. */
public final class ThemedHome {
    public interface Actions {
        void home(int id);
    }

    public static final int PLAY = 0, VERSIONS = 1, DOWNLOAD = 2, ACCOUNTS = 3, SETTINGS = 4,
            CAPES = 5, CLIPS = 6, THEMES = 7, CONTROLS = 8, FILES = 9;
    /** @deprecated Kept only for source compatibility with older integrations. */
    @Deprecated public static final int WALLPAPERS = CAPES;
    /** @deprecated Kept only for source compatibility with older integrations. */
    @Deprecated public static final int MORE = FILES;
    private static final String[] LABELS = {"Play", "Versions", "Download", "Account", "Settings",
            "Capes", "My Clips", "Themes", "Controls", "Files"};
    private static final String[] RAIL_BADGES = {"PLAY", "VER", "DL", "ACC", "SET",
            "CAPE", "CLIP", "THM", "CTRL", "FILE"};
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
        actions = id -> {
            if (id == THEMES) ThemeRing.show(context, () -> {});
            else a.home(id);
        };
        style = ThemeManager.getStyle(c);
        accent = ThemeManager.accent(c);
        neon = style == 2 || style == 6 || style == 9;
        root = new FrameLayout(c);
        if (account.getParent() != null) ((ViewGroup) account.getParent()).removeView(account);
        // Keep navigation and launch controls in consistent positions across themes.
        // Theme selection changes art, accent and card treatment, never the user's muscle memory.
        sidebar(account);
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

    /**
     * Cloud's primary landscape dashboard. The selected profile, loader and Play action
     * deliberately live in one launch console so the user never has to hunt across cards.
     * Existing Actions are reused; this class does not launch or install anything itself.
     */
    private void sidebar(View account) {
        LinearLayout page = row();
        LinearLayout side = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR));
        LinearLayout list = column();
        TextView brand = text("CLOUD LAUNCHER", 13, true);
        brand.setLetterSpacing(0.08f);
        brand.setPadding(dp(8), dp(3), dp(8), dp(9));
        list.addView(brand);
        TextView edition = text("JAVA EDITION  /  ANDROID", 8, false);
        edition.setLetterSpacing(0.08f);
        edition.setPadding(dp(8), 0, dp(8), dp(12));
        list.addView(edition);
        for (int id : new int[]{VERSIONS, DOWNLOAD, ACCOUNTS, SETTINGS, THEMES, CAPES, CONTROLS, CLIPS, FILES})
            list.addView(item(id, true), new LinearLayout.LayoutParams(MATCH, dp(36)));
        side.addView(scroll(list));
        View nav = ThemeCardArt.wrapWithArt(c, side, style, ThemeCardArt.SLOT_SIDEBAR,
                CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR), corners(false));

        LinearLayout main = column();
        LinearLayout launch = launchConsole();
        add(main, ThemeCardArt.wrapWithArt(c, launch, style, ThemeCardArt.SLOT_WELCOME,
                CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_PLAY), corners(false)), MATCH, 0, 1.08f);

        LinearLayout lower = row();
        add(lower, picture(), 0, MATCH, 1.12f);
        LinearLayout acc = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_ACCOUNT));
        acc.addView(text("ACTIVE ACCOUNT", 10, true));
        TextView accountHint = text("Your identity across every world", 9, false);
        accountHint.setPadding(0, dp(2), 0, dp(7));
        acc.addView(accountHint);
        acc.addView(account, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView manage = text("MANAGE ACCOUNT", 10, true);
        manage.setGravity(Gravity.CENTER);
        manage.setPadding(dp(6), dp(8), dp(6), dp(8));
        manage.setOnClickListener(v -> actions.home(ACCOUNTS));
        if (LiquidGlass.isEnabled(c)) {
            manage.setBackground(LiquidGlass.buildPill(c,
                    CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_ACCOUNT), corners(true), false));
            LiquidGlass.attachPressSpring(manage);
        }
        acc.addView(manage, new LinearLayout.LayoutParams(MATCH, dp(34)));
        add(lower, ThemeCardArt.wrapWithArt(c, acc, style, ThemeCardArt.SLOT_ACCOUNT,
                CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_ACCOUNT), corners(false)), 0, MATCH, .88f);
        add(main, lower, MATCH, 0, 1f);

        TextView status = text("CLOUD SYSTEM   JAVA EDITION   READY WHEN YOU ARE", 8, false);
        status.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        status.setPadding(0, dp(2), dp(8), 0);
        add(main, status, MATCH, dp(20), 0);
        add(page, main, 0, MATCH, 1);
        add(page, nav, dp(158), MATCH, 0);
        root.addView(page, MATCH, MATCH);
    }

    private LinearLayout launchConsole() {
        LinearLayout panel = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION));
        panel.setPadding(dp(18), dp(14), dp(18), dp(14));

        TextView eyebrow = text("WELCOME BACK  /  CLOUD LAUNCH SYSTEM", 9, true);
        eyebrow.setLetterSpacing(0.16f);
        eyebrow.setTextColor(blend(accent, Color.WHITE, .28f));
        panel.addView(eyebrow);

        TextView title = text("MINECRAFT JAVA", 25, true);
        title.setLetterSpacing(0.025f);
        title.setPadding(0, dp(3), 0, 0);
        panel.addView(title);

        TextView tagline = text("YOUR NEXT WORLD IS ONE TAP AWAY", 9, true);
        tagline.setLetterSpacing(0.12f);
        tagline.setTextColor(0xD9FFFFFF);
        tagline.setPadding(0, dp(2), 0, dp(10));
        panel.addView(tagline);

        LinearLayout profile = row();
        profile.setGravity(Gravity.CENTER_VERTICAL);
        profile.setPadding(0, dp(7), 0, dp(5));
        versionIcon = new ImageView(c);
        versionIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        iconLp.setMarginEnd(dp(12));
        profile.addView(versionIcon, iconLp);

        LinearLayout details = column();
        TextView section = text("SELECTED GAME PROFILE", 8, true);
        section.setLetterSpacing(0.12f);
        section.setTextColor(0xBFFFFFFF);
        details.addView(section);
        versionName = text("Select a Minecraft version", 15, true);
        versionName.setSingleLine(true);
        versionName.setEllipsize(TextUtils.TruncateAt.END);
        versionInfo = text("Choose a version and loader to begin", 10, false);
        versionInfo.setSingleLine(true);
        versionInfo.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(versionName);
        details.addView(versionInfo);
        add(profile, details, 0, WRAP, 1);

        TextView change = text("CHANGE", 9, true);
        change.setGravity(Gravity.CENTER);
        change.setPadding(dp(8), dp(8), dp(8), dp(8));
        change.setOnClickListener(v -> actions.home(VERSIONS));
        change.setBackground(LiquidGlass.isEnabled(c)
                ? LiquidGlass.buildPill(c, CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION), corners(true), false)
                : accentBackground(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION)));
        LinearLayout.LayoutParams changeLp = new LinearLayout.LayoutParams(dp(86), dp(36));
        changeLp.setMarginStart(dp(8));
        profile.addView(change, changeLp);
        panel.addView(profile);

        LinearLayout bottom = row();
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        TextView ready = text("CURRENT PROFILE", 9, true);
        ready.setTextColor(blend(accent, Color.WHITE, .35f));
        add(bottom, ready, 0, WRAP, 1);
        TextView play = play();
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(dp(156), dp(42));
        playLp.setMarginStart(dp(10));
        bottom.addView(play, playLp);
        panel.addView(bottom);
        return panel;
    }

    private Drawable accentBackground(int color) {
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{alpha(blend(color, Color.WHITE, .12f), 75), alpha(color, 36)});
        background.setCornerRadii(corners(true));
        background.setStroke(dp(1), alpha(color, 180));
        return background;
    }

    private void dock(View account) {
        LinearLayout page = column();
        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        add(top, text("Cloud Launcher", 15, true), 0, WRAP, 1);
        top.addView(account, new LinearLayout.LayoutParams(WRAP, WRAP));
        page.addView(top);

        LinearLayout hero = column();
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(18), 0, 0, 0);
        hero.addView(text("Minecraft\nJava", 32, true));
        versionName = text("", 13, false);
        versionInfo = text("", 11, false);
        hero.addView(versionName);
        hero.addView(versionInfo);
        LinearLayout buttons = row();
        buttons.setPadding(0, dp(8), 0, 0);
        buttons.addView(play(), new LinearLayout.LayoutParams(dp(134), dp(44)));
        add(buttons, item(VERSIONS, false), dp(94), dp(44), 0);
        hero.addView(buttons);
        LinearLayout heroRow = row();
        add(heroRow, scroll(hero), 0, MATCH, 3);
        add(heroRow, picture(), 0, MATCH, 2);
        add(page, heroRow, MATCH, 0, 1);

        LinearLayout bar = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR));
        bar.setOrientation(LinearLayout.HORIZONTAL);
        for (int id : new int[]{VERSIONS, DOWNLOAD, CAPES, CLIPS, THEMES, CONTROLS, SETTINGS, FILES})
            bar.addView(item(id, false), new LinearLayout.LayoutParams(dp(74), dp(44)));
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.addView(bar);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        page.addView(hs, lp);
        root.addView(page, MATCH, MATCH);
    }

    private void neonBar(View account) {
        LinearLayout page = column();
        LinearLayout bar = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR));
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(text("CLOUD LAUNCHER  ", 13, true));
        for (int id : new int[]{VERSIONS, DOWNLOAD, ACCOUNTS, CAPES, THEMES, SETTINGS, FILES})
            bar.addView(item(id, true), new LinearLayout.LayoutParams(WRAP, dp(30)));
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setFillViewport(true);
        hs.addView(bar);
        page.addView(hs, MATCH, WRAP);

        LinearLayout middle = row();
        LinearLayout welcome = card();
        welcome.addView(text("LAUNCHER READY", 10, true));
        welcome.addView(text("MINECRAFT JAVA", 26, true));
        LinearLayout playWrap = row();
        playWrap.setPadding(0, dp(8), 0, 0);
        playWrap.addView(play(), new LinearLayout.LayoutParams(dp(136), dp(42)));
        welcome.addView(playWrap);
        add(middle, welcome, 0, MATCH, 5);
        add(middle, versionCard("VERSION", false), 0, MATCH, 3);
        add(page, middle, MATCH, 0, 1);

        LinearLayout tiles = row();
        for (int id : new int[]{CLIPS, CONTROLS, ACCOUNTS, FILES}) {
            View t = id == ACCOUNTS ? wrapCard(account) : tile(id);
            add(tiles, t, 0, dp(58), 1);
        }
        page.addView(tiles);
        root.addView(page, MATCH, MATCH);
    }

    private void rail(View account) {
        LinearLayout page = row();
        LinearLayout side = cardWithAccent(CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_SIDEBAR));
        LinearLayout list = column();
        for (int id : new int[]{VERSIONS, DOWNLOAD, ACCOUNTS, CAPES, SETTINGS, FILES}) {
            TextView t = item(id, false);
            t.setText(RAIL_BADGES[id]);
            t.setTextSize(10);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setContentDescription(LABELS[id]);
            list.addView(t, new LinearLayout.LayoutParams(dp(48), dp(42)));
        }
        side.addView(scroll(list));
        add(page, side, dp(68), MATCH, 0);

        LinearLayout main = column();
        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        add(top, text("Cloud Launcher", 15, true), 0, WRAP, 1);
        top.addView(account, new LinearLayout.LayoutParams(WRAP, WRAP));
        main.addView(top);
        LinearLayout middle = row();
        add(middle, versionCard("LAST PLAYED", true), 0, MATCH, 3);
        add(middle, picture(), 0, MATCH, 2);
        add(main, middle, MATCH, 0, 1);
        LinearLayout tiles = row();
        for (int id : new int[]{CLIPS, CONTROLS, THEMES}) add(tiles, tile(id), 0, dp(56), 1);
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
        if (!ThemeManager.isAnimated(c)) return;
        LinearLayout page = (LinearLayout) root.getChildAt(0);
        for (int i = 0; i < page.getChildCount(); i++) {
            View v = page.getChildAt(i);
            v.setAlpha(0f);
            if (style % 3 == 0) v.setTranslationY(dp(24));
            else if (style % 3 == 1) v.setTranslationX(dp(-36));
            else {
                v.setScaleX(.92f);
                v.setScaleY(.92f);
            }
            v.animate().alpha(1f).translationX(0).translationY(0).scaleX(1f).scaleY(1f)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.3f))
                    .setStartDelay(90L * i).setDuration(460).start();
        }
    }

    /** Outline corner radii per theme: {topLeft, topRight, bottomRight, bottomLeft}. */
    private float[] corners(boolean button) {
        int[][] shapes = {
                {16, 16, 16, 16}, {4, 24, 4, 24}, {4, 4, 4, 4}, {26, 26, 26, 26},
                {22, 6, 22, 6}, {14, 14, 14, 14}, {2, 16, 2, 16},
                {20, 6, 20, 6}, {24, 24, 24, 24}, {4, 14, 4, 14}, {26, 10, 26, 10},
                {20, 20, 6, 20}, {8, 24, 8, 24}, {22, 22, 22, 22}, {24, 8, 24, 8}
        };
        int idx = 3; // one soft shape for every theme
        float[] r = new float[8];
        for (int i = 0; i < 8; i++) r[i] = dp(shapes[idx][i / 2]) * (button ? .8f : 1f);
        return r;
    }

    private Typeface font() {
        if (neon) return Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        if (style == 4 || style == 7 || style == 11) return Typeface.create(Typeface.SERIF, Typeface.BOLD);
        if (style == 8 || style == 14) return Typeface.create("sans-serif-condensed", Typeface.BOLD);
        return Typeface.DEFAULT_BOLD;
    }

    private View picture() {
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
                // Custom picture artwork is rendered as a still preview in the home card;
                // only the dedicated welcome hero is allowed to animate.
            } else if (file.isFile()) d = Drawable.createFromPath(file.getPath());
        } catch (Throwable ignored) {
        }
        if (d == null) d = ThemeCardArt.load(c, style, ThemeCardArt.SLOT_PICTURE);
        if (d != null) {
            ImageView image = new ImageView(c);
            ThemeCardArt.addBacking(c, box, d);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageDrawable(d);
            box.addView(image, MATCH, MATCH);
        } else {
            TextView hint = text("My picture\n(image or GIF)", 12, true);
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
        line.setPadding(0, dp(4), 0, dp(4));
        TextView name = text("", 15, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        TextView info = text("", 11, false);
        if (versionName == null) {
            versionName = name;
            versionInfo = info;
            versionIcon = new ImageView(c);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
            ilp.setMarginEnd(dp(8));
            line.addView(versionIcon, ilp);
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
            card.addView(play(), new LinearLayout.LayoutParams(MATCH, dp(42)));
        }
        return card;
    }

    private TextView play() {
        TextView t = text("PLAY", 15, true);
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(0.08f);
        int playAcc = CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_PLAY);
        if (LiquidGlass.isEnabled(c)) {
            t.setBackground(LiquidGlass.buildButton(c, playAcc, corners(true)));
            LiquidGlass.attachPressSpring(t);
        } else {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{blend(playAcc, Color.WHITE, .22f), blend(playAcc, Color.BLACK, .28f)});
            g.setCornerRadii(corners(true));
            g.setStroke(dp(1), alpha(Color.WHITE, 90));
            t.setBackground(g);
        }
        t.setElevation(dp(6));
        t.setOnClickListener(v -> actions.home(PLAY));
        return t;
    }

    private TextView item(int id, boolean inline) {
        TextView t = text(LABELS[id], inline ? 12 : 11, true);
        t.setGravity(inline ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
        t.setPadding(dp(10), 0, dp(10), 0);
        if (LiquidGlass.isEnabled(c)) {
            if (id == VERSIONS) {
                int vAcc = CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION);
                t.setBackground(LiquidGlass.buildPill(c, vAcc, corners(true), true));
            } else if (id == FILES) {
                t.setBackground(LiquidGlass.buildPill(c, accent, corners(true), false));
            }
            LiquidGlass.attachPressSpring(t);
        } else if (id == VERSIONS) {
            int vAcc = CardThemeManager.getSlotAccent(c, CardThemeManager.SLOT_VERSION);
            GradientDrawable tint = new GradientDrawable();
            tint.setColor(alpha(vAcc, 95));
            tint.setCornerRadii(corners(true));
            tint.setStroke(dp(1), alpha(vAcc, 210));
            t.setBackground(tint);
        } else if (id == FILES) {
            GradientDrawable moreBg = new GradientDrawable();
            moreBg.setColor(0x20FFFFFF);
            moreBg.setCornerRadii(corners(true));
            moreBg.setStroke(dp(1), alpha(accent, 140));
            t.setBackground(moreBg);
        }
        t.setOnClickListener(v -> actions.home(id));
        return t;
    }

    private View tile(int id) {
        LinearLayout card = card();
        card.setGravity(Gravity.CENTER);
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
        if (LiquidGlass.isEnabled(c)) {
            l.setBackground(LiquidGlass.buildCard(c, cardAccent, corners(false), neon, false));
            l.setElevation(dp(4));
        } else {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                    alpha(blend(cardAccent, Color.BLACK, neon ? .86f : .62f), neon ? 205 : 155),
                    alpha(blend(cardAccent, Color.BLACK, .88f), neon ? 215 : 175)});
            g.setCornerRadii(corners(false));
            g.setStroke(dp(1), neon ? alpha(cardAccent, 165) : alpha(cardAccent, 110));
            l.setBackground(g);
        }
        l.setPadding(dp(10), dp(8), dp(10), dp(8));
        return l;
    }

    private LinearLayout card() {
        return cardWithAccent(accent);
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(bold ? Color.WHITE : 0xCCFFFFFF);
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

    /**
     * Legacy compatibility hook. The old More popup is intentionally disabled;
     * its destinations are exposed by the dedicated Home / Settings screens.
     */
    @Deprecated
    public static void more(Context c, String[] names, Runnable[] runs) {
        // Deliberately no-op: do not resurrect the removed More popup.
    }
}
