package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;

/**
 * Native Liquid Glass Theme Store inside Cloud Launcher.
 * Shows each of the 8 themes with its own color accent and dedicated
 * download cards for every slot (Main BG, sidebar, welcome, version, account, picture),
 * plus one-tap Auto-Sort for the single themes_inbox drop folder.
 */
public final class ThemeStoreDialog {
    private static final String[] SLOT_LABELS = {
            "Main BG", "sidebar", "welcome", "version", "account", "picture"
    };
    private static final String[] SLOT_KEYS = {
            "main",
            ThemeCardArt.SLOT_SIDEBAR,
            ThemeCardArt.SLOT_WELCOME,
            ThemeCardArt.SLOT_VERSION,
            ThemeCardArt.SLOT_ACCOUNT,
            ThemeCardArt.SLOT_PICTURE
    };

    private static final String[][] TITLES = {
            // 0: Sung Jin-Woo
            {"Shadow King – Sung Jin-Woo", "Sung Jin-Woo Hunter", "Sung Jin Woo's Rise", "Shadow Monarch", "Sung Jinwoo Dark Aura", "Sung Jin-Woo & Beru"},
            // 1: Ryomen Sukuna
            {"Sukuna's Wrath", "Sukuna Ryomen", "Sukuna: King of Curses", "Sukuna Vs Jogo Flames", "Sukuna Manga Scroll", "Sukuna Jujutsu Kaisen"},
            // 2: Gojo Satoru
            {"Gojo Hollow Purple Void", "Gojo Hollow Eyes", "Gojo Beyond Infinity", "Gojo Purple Aura", "Gojo Hollow Purple", "Gojo vs Sukuna"},
            // 3: Killua Zoldyck
            {"Killua Lightning Godspeed", "Killua Cold Gaze", "Killua Godspeed", "Killua Lightning", "Killua Assassin Mode", "Killua Winter Eyes"},
            // 4: Raiden Shogun
            {"Raiden Purple Lightning", "Raiden Throne Room", "Raiden Beneath the Waves", "Cherry Blossom Bliss", "Engulfing Lightning", "Raiden Dark Purple"},
            // 5: Makima
            {"Makima Ritual of Control", "Makima Controlling", "Makima Hand Signs", "Makima Listening", "Makima Silhouette", "Makima Under Moonlight"},
            // 6: 2B
            {"2B in White Silence", "2B in Silent Waters", "2B Monochrome", "2B Blindfold", "2B Kitsune Winter", "2B in White"},
            // 7: Boa Hancock
            {"Boa Starry Night Sky", "Boa Hancock", "Boa Hancock (One Piece)", "Boa Hancock Beneath the Stars", "Boa Hancock Anime", "Boa Hancock & Law"}
    };

    private static final String[][] URLS = {
            // 0: Sung Jin-Woo
            {
                    "https://motionbgs.com/shadow-king-sung-jin-woo",
                    "https://motionbgs.com/sung-jin-woo-hunter",
                    "https://motionbgs.com/sung-jin-woos-rise",
                    "https://moewalls.com/anime/sung-jin-woo-shadow-monarch-solo-leveling-live-wallpaper/",
                    "https://motionbgs.com/sung-jinwoo-dark-aura",
                    "https://motionbgs.com/sung-jin-woo-beru"
            },
            // 1: Ryomen Sukuna
            {
                    "https://motionbgs.com/sukunas-wrath",
                    "https://motionbgs.com/sukuna-ryomen",
                    "https://motionbgs.com/ryomen-sukuna-2",
                    "https://moewalls.com/anime/sukuna-vs-jogo-flames-jujutsu-kaisen-y-live-wallpaper/",
                    "https://moewalls.com/anime/sukuna-manga-scroll-jujutsu-kaisen-z-live-wallpaper/",
                    "https://moewalls.com/anime/sukuna-jujutsu-kaisen-z-live-wallpaper/"
            },
            // 2: Gojo Satoru
            {
                    "https://moewalls.com/anime/gojo-hollow-purple-unlimited-void-jujutsu-kaisen-z-live-wallpaper/",
                    "https://motionbgs.com/gojo-hollow-eyes",
                    "https://motionbgs.com/gojo-satoru-beyond-infinity",
                    "https://moewalls.com/anime/gojo-purple-aura-jujutsu-kaisen-z-live-wallpaper/",
                    "https://moewalls.com/anime/gojo-hollow-purple-jujutsu-kaisen-2-z-live-wallpaper/",
                    "https://motionbgs.com/gojo-vs-sukuna"
            },
            // 3: Killua Zoldyck (picture replaced so it differs from account!)
            {
                    "https://moewalls.com/anime/killua-lightning-godspeed-hunter-x-hunter-x-live-wallpaper/",
                    "https://moewalls.com/anime/killua-cold-gaze-hunter-x-hunter-live-wallpaper/",
                    "https://moewalls.com/anime/killua-godspeed-hunter-x-hunter-w-live-wallpaper/",
                    "https://moewalls.com/anime/killua-lightning-hunter-x-hunter-x-live-wallpaper/",
                    "https://moewalls.com/anime/killua-assassin-mode-hunter-x-hunter-x-live-wallpaper/",
                    "https://motionbgs.com/killua-winter-eyes"
            },
            // 4: Raiden Shogun
            {
                    "https://moewalls.com/anime/raiden-shogun-purple-lightning-genshin-impact-live-wallpaper/",
                    "https://moewalls.com/anime/raiden-shogun-throne-room-genshin-impact-live-wallpaper/",
                    "https://motionbgs.com/raiden-beneath-the-waves",
                    "https://motionbgs.com/raidens-cherry-blossom-bliss",
                    "https://moewalls.com/anime/raiden-shogun-engulfing-lightning-genshin-impact-live-wallpaper/",
                    "https://moewalls.com/anime/raiden-shogun-dark-purple-genshin-impact-live-wallpaper/"
            },
            // 5: Makima
            {
                    "https://motionbgs.com/makima-ritual-of-control",
                    "https://moewalls.com/anime/makima-controlling-chainsaw-man-y-live-wallpaper/",
                    "https://moewalls.com/anime/makima-hand-signs-chainsaw-man-z-live-wallpaper/",
                    "https://motionbgs.com/mobile/makima-listening",
                    "https://motionbgs.com/makima-silhouette",
                    "https://moewalls.com/anime/makima-under-the-moonlight-chainsaw-man-y-live-wallpaper/"
            },
            // 6: 2B
            {
                    "https://motionbgs.com/2b-in-white-silence",
                    "https://motionbgs.com/2b-in-silent-waters",
                    "https://moewalls.com/anime/2b-monochrome-nier-automata-live-wallpaper/",
                    "https://moewalls.com/anime/2b-blindfold-nier-automata-live-wallpaper/",
                    "https://moewalls.com/anime/2b-kitsune-winter-nier-automata-live-wallpaper/",
                    "https://moewalls.com/anime/2b-in-white-nier-automata-live-wallpaper/"
            },
            // 7: Boa Hancock (version replaced so it differs from Main BG!)
            {
                    "https://moewalls.com/anime/boa-hancock-starry-night-sky-one-piece-live-wallpaper/",
                    "https://motionbgs.com/boa-hancock",
                    "https://motionbgs.com/boa-hancock-one-piece",
                    "https://motionbgs.com/hancock",
                    "https://moewalls.com/anime/boa-hancock-one-piece-live-wallpaper/",
                    "https://moewalls.com/anime/boa-hancock-and-law-one-piece-stampede-live-wallpaper/"
            }
    };

    private ThemeStoreDialog() {
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    public static void show(final Activity activity) {
        show(activity, ThemeManager.getStyle(activity));
    }

    public static void show(final Activity activity, final int initialTheme) {
        try {
            final int[] selected = {Math.max(0, Math.min(initialTheme, ThemeManager.NAMES.length - 1))};
            final int accent = ThemeManager.ACCENTS[selected[0]];

            final Dialog dialog = new Dialog(activity, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            final LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));
            root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 16, true));

            // Header row
            LinearLayout header = new LinearLayout(activity);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = new TextView(activity);
            title.setText("Theme Store");
            title.setTextColor(Color.WHITE);
            title.setTextSize(18);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView autoSortBtn = actionPill(activity, "Auto-Sort Folder", accent, true);
            autoSortBtn.setOnClickListener(v -> {
                int count = ThemeAutoSorter.autoSortAll(activity);
                String msg = count > 0
                        ? ("Sorted " + count + " file(s) into themes!")
                        : ("Drop files into themes_inbox/ first.");
                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show();
                dialog.dismiss();
                show(activity, selected[0]);
            });
            header.addView(autoSortBtn);

            TextView searchAllBtn = actionPill(activity, "Search Web", accent, false);
            LinearLayout.LayoutParams salp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            salp.setMarginStart(dp(activity, 6));
            searchAllBtn.setOnClickListener(v -> {
                dialog.dismiss();
                ThemeBrowserDialog.show(activity, selected[0], 0);
            });
            header.addView(searchAllBtn, salp);

            root.addView(header);

            TextView subtitle = new TextView(activity);
            subtitle.setText("Pick a theme tab, download each slot individually, or drop everything into themes_inbox/.");
            subtitle.setTextColor(0xB3FFFFFF);
            subtitle.setTextSize(11);
            subtitle.setPadding(0, dp(activity, 2), 0, dp(activity, 8));
            root.addView(subtitle);

            // Theme tabs strip
            HorizontalScrollView tabScroll = new HorizontalScrollView(activity);
            tabScroll.setHorizontalScrollBarEnabled(false);
            final LinearLayout tabs = new LinearLayout(activity);
            tabs.setOrientation(LinearLayout.HORIZONTAL);
            tabScroll.addView(tabs);
            root.addView(tabScroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Slot cards container
            final LinearLayout cards = new LinearLayout(activity);
            cards.setOrientation(LinearLayout.VERTICAL);
            cards.setPadding(0, dp(activity, 8), 0, dp(activity, 4));
            ScrollView cardScroll = new ScrollView(activity);
            cardScroll.addView(cards);
            root.addView(cardScroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            // Render helper
            final Runnable[] render = new Runnable[1];
            render[0] = () -> {
                int tIdx = selected[0];
                int tAccent = ThemeManager.ACCENTS[tIdx];
                root.setBackground(ScreenThemeHelper.glassCard(activity, tAccent, 16, true));

                tabs.removeAllViews();
                for (int i = 0; i < ThemeManager.NAMES.length; i++) {
                    final int idx = i;
                    boolean active = (i == tIdx);
                    TextView tab = actionPill(activity, (i + 1) + ". " + ThemeManager.NAMES[i],
                            ThemeManager.ACCENTS[i], active);
                    tab.setOnClickListener(v -> {
                        selected[0] = idx;
                        render[0].run();
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    tlp.setMarginEnd(dp(activity, 6));
                    tabs.addView(tab, tlp);
                }

                cards.removeAllViews();
                for (int s = 0; s < SLOT_KEYS.length; s++) {
                    final int slotIdx = s;
                    final String slotKey = SLOT_KEYS[s];
                    final String url = URLS[tIdx][s];
                    boolean done = ThemeAutoSorter.isSlotDownloaded(activity, tIdx, slotKey);

                    LinearLayout card = new LinearLayout(activity);
                    card.setOrientation(LinearLayout.HORIZONTAL);
                    card.setGravity(Gravity.CENTER_VERTICAL);
                    card.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
                    card.setBackground(LiquidGlass.buildCard(activity, tAccent,
                            new float[]{dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12),
                                    dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12)},
                            false, done));

                    LinearLayout info = new LinearLayout(activity);
                    info.setOrientation(LinearLayout.VERTICAL);

                    TextView slotBadge = new TextView(activity);
                    slotBadge.setText(SLOT_LABELS[s].toUpperCase() + (done ? "  •  READY" : "  •  NOT DOWNLOADED"));
                    slotBadge.setTextColor(done ? 0xFF4ADE80 : ScreenThemeHelper.blend(tAccent, Color.WHITE, 0.45f));
                    slotBadge.setTextSize(10);
                    slotBadge.setTypeface(Typeface.DEFAULT_BOLD);
                    info.addView(slotBadge);

                    TextView nameTv = new TextView(activity);
                    nameTv.setText(TITLES[tIdx][s]);
                    nameTv.setTextColor(Color.WHITE);
                    nameTv.setTextSize(13);
                    nameTv.setTypeface(Typeface.DEFAULT_BOLD);
                    nameTv.setPadding(0, dp(activity, 2), 0, 0);
                    info.addView(nameTv);

                    card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView dlBtn = actionPill(activity, done ? "Replace" : "Download", tAccent, true);
                    dlBtn.setOnClickListener(v -> {
                        dialog.dismiss();
                        ThemeBrowserDialog.showUrl(activity, url, tIdx, slotIdx);
                    });
                    card.addView(dlBtn);

                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    clp.topMargin = dp(activity, 7);
                    cards.addView(card, clp);
                }
            };
            render[0].run();

            // Close button
            TextView close = new TextView(activity);
            close.setText("Close");
            close.setTextColor(Color.WHITE);
            close.setTypeface(Typeface.DEFAULT_BOLD);
            close.setGravity(Gravity.CENTER);
            close.setPadding(0, dp(activity, 10), 0, dp(activity, 10));
            close.setBackground(ScreenThemeHelper.accentButton(activity, accent, 10));
            close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            closeLp.topMargin = dp(activity, 8);
            root.addView(close, closeLp);

            dialog.setContentView(root);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawableResource(android.R.color.transparent);
                int width = Math.min(dp(activity, 520), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.95f));
                int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.92f);
                w.setLayout(width, height);
            }
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private static TextView actionPill(Activity a, String text, int accent, boolean filled) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(a, 9));
        bg.setColor(filled ? ScreenThemeHelper.alpha(accent, 200) : 0x26FFFFFF);
        bg.setStroke(dp(a, 1), filled ? ScreenThemeHelper.alpha(accent, 255) : 0x44FFFFFF);
        tv.setBackground(bg);
        LiquidGlass.attachPressSpring(tv);
        return tv;
    }
}
