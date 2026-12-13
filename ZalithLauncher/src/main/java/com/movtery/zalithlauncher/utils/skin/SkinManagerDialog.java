package com.movtery.zalithlauncher.utils.skin;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.event.single.AccountUpdateEvent;
import com.movtery.zalithlauncher.feature.accounts.AccountsManager;
import com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper;
import com.movtery.zalithlauncher.feature.theme.ThemeManager;
import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.VersionsManager;
import com.movtery.zalithlauncher.utils.path.PathManager;

import net.kdt.pojavlaunch.value.MinecraftAccount;

import org.greenrobot.eventbus.EventBus;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * In-Account Skin Switcher with Interactive 3D Skin Preview (drag to rotate 360°),
 * saved skins list, and automatic CloudSkinPack.zip application.
 */
public class SkinManagerDialog {
    private final Activity activity;
    private final Runnable onPickSkinRequested;
    private AlertDialog dialog;
    private LinearLayout listContainer;
    private TextView headerTitle;
    private Skin3DView skin3DView;
    private Bitmap currentPreviewBmp;

    public SkinManagerDialog(Activity activity, Runnable onPickSkinRequested) {
        this.activity = activity;
        this.onPickSkinRequested = onPickSkinRequested;
    }

    public static File getSavedSkinsDir() {
        File dir = new File(PathManager.DIR_USER_SKIN, "saved_skins");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public void show() {
        int accent = ThemeManager.accent(activity);
        int pad = dp(14);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(ScreenThemeHelper.glassCard(activity, accent, 16, true));

        // Header row
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(10));

        headerTitle = new TextView(activity);
        headerTitle.setTextColor(Color.WHITE);
        headerTitle.setTextSize(16);
        headerTitle.setTypeface(null, Typeface.BOLD);
        header.addView(headerTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (onPickSkinRequested != null) {
            Button addBtn = styledAccentButton("+ Add Skin", accent, true);
            addBtn.setOnClickListener(v -> onPickSkinRequested.run());
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.setMargins(0, 0, dp(6), 0);
            header.addView(addBtn, alp);
        }

        Button closeBtn = styledAccentButton("✕", accent, false);
        closeBtn.setOnClickListener(v -> {
            if (currentPreviewBmp != null && !currentPreviewBmp.isRecycled()) {
                currentPreviewBmp.recycle();
                currentPreviewBmp = null;
            }
            if (dialog != null) dialog.dismiss();
        });
        header.addView(closeBtn);
        root.addView(header);

        // Main horizontal split: 3D Preview on left, Saved Skins list on right
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));

        LinearLayout previewPane = new LinearLayout(activity);
        previewPane.setOrientation(LinearLayout.VERTICAL);
        previewPane.setGravity(Gravity.CENTER);
        previewPane.setPadding(0, 0, dp(10), 0);

        skin3DView = new Skin3DView(activity);
        previewPane.addView(skin3DView, new LinearLayout.LayoutParams(dp(145), dp(220)));

        TextView dragHint = new TextView(activity);
        dragHint.setText("3D Preview • Drag to rotate");
        dragHint.setTextColor(0xFF9AA4B2);
        dragHint.setTextSize(11);
        dragHint.setGravity(Gravity.CENTER);
        dragHint.setPadding(0, dp(4), 0, 0);
        previewPane.addView(dragHint);

        body.addView(previewPane, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(activity);
        listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        body.addView(scroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        root.addView(body);

        refreshList();

        dialog = new AlertDialog.Builder(activity)
                .setView(root)
                .create();
        dialog.setOnDismissListener(d -> {
            if (currentPreviewBmp != null && !currentPreviewBmp.isRecycled()) {
                currentPreviewBmp.recycle();
                currentPreviewBmp = null;
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }
    }

    public void onSkinPicked(Uri uri) {
        if (uri == null) return;
        try (InputStream is = activity.getContentResolver().openInputStream(uri)) {
            if (is == null) return;
            Bitmap bmp = BitmapFactory.decodeStream(is);
            if (bmp == null) {
                Toast.makeText(activity, "Invalid image file", Toast.LENGTH_SHORT).show();
                return;
            }
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            if (w < 64 || (h != w && h != w / 2)) {
                Toast.makeText(activity, "Skin must be 64x64 or 64x32 PNG", Toast.LENGTH_LONG).show();
                bmp.recycle();
                return;
            }
            String fileName = "Skin_" + System.currentTimeMillis() + ".png";
            File dest = new File(getSavedSkinsDir(), fileName);
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            bmp.recycle();
            Toast.makeText(activity, "Skin added!", Toast.LENGTH_SHORT).show();
            refreshList();
            showIn3D(dest);
        } catch (Throwable e) {
            Toast.makeText(activity, "Failed to import skin: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showIn3D(File skinFile) {
        if (skin3DView == null || skinFile == null || !skinFile.exists()) return;
        Bitmap bmp = BitmapFactory.decodeFile(skinFile.getAbsolutePath());
        if (bmp != null) {
            Bitmap old = currentPreviewBmp;
            currentPreviewBmp = bmp;
            skin3DView.setSkin(bmp);
            if (old != null && old != bmp && !old.isRecycled()) {
                old.recycle();
            }
        }
    }

    public void refreshList() {
        if (listContainer == null) return;
        listContainer.removeAllViews();

        File[] files = getSavedSkinsDir().listFiles((d, name) ->
                name.toLowerCase(Locale.US).endsWith(".png"));
        if (files == null || files.length == 0) {
            headerTitle.setText("3D Skins (0)");
            TextView empty = new TextView(activity);
            empty.setText("No saved skins yet.\nTap '+ Add Skin' to import a skin PNG.");
            empty.setTextColor(0xFF8C96A4);
            empty.setTextSize(12);
            empty.setPadding(dp(8), dp(24), dp(8), dp(24));
            empty.setGravity(Gravity.CENTER);
            listContainer.addView(empty);
            loadActiveAccountFallbackPreview();
            return;
        }

        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        headerTitle.setText("3D Skins (" + files.length + ")");
        showIn3D(files[0]);

        for (File skinFile : files) {
            listContainer.addView(buildSkinRow(skinFile));
        }
    }

    private void loadActiveAccountFallbackPreview() {
        MinecraftAccount acc = AccountsManager.INSTANCE.getCurrentAccount();
        if (acc == null) return;
        File currentSkin = new File(PathManager.DIR_USER_SKIN, acc.getUniqueUUID() + ".png");
        if (currentSkin.exists()) {
            showIn3D(currentSkin);
        }
    }

    private View buildSkinRow(final File skinFile) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(6), dp(8), dp(6));
        int accent = ThemeManager.accent(activity);
        row.setBackground(ScreenThemeHelper.glassCard(activity, accent, 10, false));
        row.setOnClickListener(v -> showIn3D(skinFile));

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, 0, 0, dp(6));
        row.setLayoutParams(rowLp);

        ImageView preview = new ImageView(activity);
        Bitmap raw = BitmapFactory.decodeFile(skinFile.getAbsolutePath());
        if (raw != null) {
            preview.setImageBitmap(renderFrontPreview(raw, dp(28), dp(44)));
            raw.recycle();
        } else {
            preview.setBackgroundColor(Color.BLACK);
        }
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(dp(28), dp(44));
        imgLp.setMargins(0, 0, dp(8), 0);
        row.addView(preview, imgLp);

        TextView nameTv = new TextView(activity);
        nameTv.setText(skinFile.getName().replace(".png", ""));
        nameTv.setTextColor(Color.WHITE);
        nameTv.setTextSize(13);
        nameTv.setSingleLine(true);
        row.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button applyBtn = styledAccentButton("Apply", accent, true);
        applyBtn.setOnClickListener(v -> {
            showIn3D(skinFile);
            applySkin(skinFile);
        });
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        applyLp.setMargins(dp(4), 0, dp(4), 0);
        row.addView(applyBtn, applyLp);

        Button delBtn = styledButton("X", 0xFFB71C1C);
        delBtn.setOnClickListener(v -> {
            if (skinFile.delete()) refreshList();
        });
        row.addView(delBtn);

        return row;
    }

    private void applySkin(File skinFile) {
        MinecraftAccount account = AccountsManager.INSTANCE.getCurrentAccount();
        if (account == null) {
            Toast.makeText(activity, "Select an account first!", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File target = new File(PathManager.DIR_USER_SKIN, account.getUniqueUUID() + ".png");
            if (target.getParentFile() != null) target.getParentFile().mkdirs();
            copyFile(skinFile, target);

            applyAsResourcePack(skinFile);

            EventBus.getDefault().post(new AccountUpdateEvent());
            Toast.makeText(activity, "Skin applied to " + account.username + "!", Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            Toast.makeText(activity, "Failed to apply skin: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void applyAsResourcePack(File skinFile) {
        try {
            Version current = VersionsManager.INSTANCE.getCurrentVersion();
            if (current == null) return;
            File gameDir = current.getGameDir();
            if (gameDir == null) return;

            File rpDir = new File(gameDir, "resourcepacks");
            if (!rpDir.exists()) rpDir.mkdirs();
            File zipFile = new File(rpDir, "CloudSkinPack.zip");

            byte[] skinBytes = readBytes(skinFile);
            if (skinBytes == null) return;

            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
                String mcmeta = "{\"pack\":{\"pack_format\":15,\"description\":\"Cloud Launcher Custom Skin\"}}";
                writeZipEntry(zos, "pack.mcmeta", mcmeta.getBytes(StandardCharsets.UTF_8));
                writeZipEntry(zos, "pack.png", skinBytes);

                String[] targets = {
                        "assets/minecraft/textures/entity/player/wide/steve.png",
                        "assets/minecraft/textures/entity/player/wide/alex.png",
                        "assets/minecraft/textures/entity/player/slim/steve.png",
                        "assets/minecraft/textures/entity/player/slim/alex.png",
                        "assets/minecraft/textures/entity/steve.png",
                        "assets/minecraft/textures/entity/alex.png"
                };
                for (String t : targets) writeZipEntry(zos, t, skinBytes);
            }

            enablePackInOptionsTxt(new File(gameDir, "options.txt"), "file/CloudSkinPack.zip");
        } catch (Throwable ignored) {
        }
    }

    private static void enablePackInOptionsTxt(File optionsFile, String packEntry) {
        try {
            List<String> lines = new ArrayList<>();
            boolean found = false;
            if (optionsFile.exists()) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(new FileInputStream(optionsFile), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (line.startsWith("resourcePacks:")) {
                            found = true;
                            if (!line.contains(packEntry)) {
                                int endBracket = line.lastIndexOf(']');
                                if (endBracket > 0) {
                                    String prefix = line.substring(0, endBracket).trim();
                                    String sep = prefix.endsWith("[") ? "" : ",";
                                    line = prefix + sep + "\"" + packEntry + "\"]";
                                }
                            }
                        }
                        lines.add(line);
                    }
                }
            }
            if (!found) lines.add("resourcePacks:[\"vanilla\",\"" + packEntry + "\"]");
            try (FileOutputStream fos = new FileOutputStream(optionsFile)) {
                for (String l : lines) fos.write((l + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void writeZipEntry(ZipOutputStream zos, String name, byte[] data) throws Exception {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }

    private static byte[] readBytes(File f) {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) baos.write(buf, 0, n);
            return baos.toByteArray();
        } catch (Throwable e) {
            return null;
        }
    }

    private static void copyFile(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
    }

    public static Bitmap renderFrontPreview(Bitmap skin, int outW, int outH) {
        Bitmap canvasBmp = Bitmap.createBitmap(16, 32, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(canvasBmp);
        Paint p = new Paint();
        p.setFilterBitmap(false);
        p.setAntiAlias(false);

        float s = skin.getWidth() / 64.0f;
        boolean modern = skin.getHeight() >= skin.getWidth();

        drawPart(c, skin, p, s, 8, 8, 8, 8, 4, 0, 8, 8);
        drawPart(c, skin, p, s, 40, 8, 8, 8, 4, 0, 8, 8);
        drawPart(c, skin, p, s, 20, 20, 8, 12, 4, 8, 8, 12);
        if (modern) drawPart(c, skin, p, s, 20, 36, 8, 12, 4, 8, 8, 12);
        drawPart(c, skin, p, s, 44, 20, 4, 12, 0, 8, 4, 12);
        if (modern) drawPart(c, skin, p, s, 44, 36, 4, 12, 0, 8, 4, 12);
        if (modern) {
            drawPart(c, skin, p, s, 36, 52, 4, 12, 12, 8, 4, 12);
            drawPart(c, skin, p, s, 52, 52, 4, 12, 12, 8, 4, 12);
        } else {
            drawPart(c, skin, p, s, 44, 20, 4, 12, 12, 8, 4, 12);
        }
        drawPart(c, skin, p, s, 4, 20, 4, 12, 4, 20, 4, 12);
        if (modern) drawPart(c, skin, p, s, 4, 36, 4, 12, 4, 20, 4, 12);
        if (modern) {
            drawPart(c, skin, p, s, 20, 52, 4, 12, 8, 20, 4, 12);
            drawPart(c, skin, p, s, 4, 52, 4, 12, 8, 20, 4, 12);
        } else {
            drawPart(c, skin, p, s, 4, 20, 4, 12, 8, 20, 4, 12);
        }

        Bitmap scaled = Bitmap.createScaledBitmap(canvasBmp, outW, outH, false);
        canvasBmp.recycle();
        return scaled;
    }

    private static void drawPart(Canvas c, Bitmap skin, Paint p, float s,
                                 int sx, int sy, int sw, int sh,
                                 int dx, int dy, int dw, int dh) {
        Rect src = new Rect(Math.round(sx * s), Math.round(sy * s),
                Math.round((sx + sw) * s), Math.round((sy + sh) * s));
        Rect dst = new Rect(dx, dy, dx + dw, dy + dh);
        c.drawBitmap(skin, src, dst, p);
    }

    private Button styledAccentButton(String text, int accent, boolean filled) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);
        b.setBackground(filled
                ? ScreenThemeHelper.accentButton(activity, accent, 8)
                : ScreenThemeHelper.glassCard(activity, accent, 8, true));
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        b.setMinimumHeight(dp(30));
        b.setMinimumWidth(0);
        return b;
    }

    private Button styledButton(String text, int bgColor) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(bgColor);
        g.setCornerRadius(dp(8));
        b.setBackground(g);
        b.setPadding(dp(9), dp(4), dp(9), dp(4));
        b.setMinimumHeight(dp(30));
        b.setMinimumWidth(0);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }
}
