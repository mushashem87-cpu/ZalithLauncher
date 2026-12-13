package com.movtery.zalithlauncher.feature.cloudmenu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.Base64;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.setting.AllSettings;
import com.movtery.zalithlauncher.utils.path.PathManager;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Cloud Control Code: exports and imports ONLY the active control layout JSON
 * as a single compact "CLOUD1:..." share code (without touching device RAM/resolution settings).
 */
public final class CloudSetupCodeDialog {
    private static final String PREFIX = "CLOUD1:";

    private CloudSetupCodeDialog() {}

    public static void show(Activity activity) {
        int pad = dp(activity, 14);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF181A20);

        TextView title = new TextView(activity);
        title.setText("Control Layout Code (Share & Import)");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView desc = new TextView(activity);
        desc.setText("Export your active control buttons as one code, or paste a CLOUD1 code to import a friend's controls.");
        desc.setTextColor(0xFFB0B8C4);
        desc.setTextSize(12);
        desc.setPadding(0, dp(activity, 4), 0, dp(activity, 10));
        root.addView(desc);

        final EditText codeBox = new EditText(activity);
        codeBox.setHint("Paste CLOUD1:... code here or tap Generate");
        codeBox.setHintTextColor(0xFF6B7280);
        codeBox.setTextColor(Color.WHITE);
        codeBox.setBackgroundColor(0xFF222630);
        codeBox.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 10), dp(activity, 10));
        codeBox.setMaxLines(4);
        root.addView(codeBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(activity, 10), 0, 0);

        Button genBtn = styledButton(activity, "Generate & Copy", 0xFF1976D2);
        genBtn.setOnClickListener(v -> {
            try {
                String code = exportCode();
                codeBox.setText(code);
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Cloud Control Code", code));
                }
                Toast.makeText(activity, "Control code copied!", Toast.LENGTH_SHORT).show();
            } catch (Throwable e) {
                Toast.makeText(activity, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.setMargins(0, 0, dp(activity, 6), 0);
        btnRow.addView(genBtn, b1);

        Button applyBtn = styledButton(activity, "Import Controls", 0xFF2E7D32);
        applyBtn.setOnClickListener(v -> {
            String raw = codeBox.getText().toString().trim();
            if (!raw.startsWith(PREFIX)) {
                Toast.makeText(activity, "Invalid code (must start with CLOUD1:)", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                importCode(raw);
                Toast.makeText(activity, "Controls imported & applied!", Toast.LENGTH_LONG).show();
            } catch (Throwable e) {
                Toast.makeText(activity, "Import failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(applyBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(btnRow);

        new AlertDialog.Builder(activity)
                .setView(root)
                .setNegativeButton("Close", null)
                .show();
    }

    private static String exportCode() throws Exception {
        String ctrlPath = AllSettings.getDefaultCtrl().getValue();
        File ctrlFile = ctrlPath != null ? new File(ctrlPath) : new File(PathManager.FILE_CTRLDEF_FILE);
        if (!ctrlFile.exists() || !ctrlFile.isFile()) {
            throw new IllegalStateException("No active control layout file found");
        }
        if (ctrlFile.length() > 512 * 1024) {
            throw new IllegalStateException("Control layout file is too large");
        }

        JSONObject root = new JSONObject();
        root.put("v", 2);
        root.put("ctrlName", ctrlFile.getName());
        root.put("ctrlJson", readText(ctrlFile));

        byte[] gz = gzip(root.toString().getBytes(StandardCharsets.UTF_8));
        return PREFIX + Base64.encodeToString(gz, Base64.NO_WRAP | Base64.URL_SAFE);
    }

    private static void importCode(String code) throws Exception {
        String payload = code.substring(PREFIX.length()).trim();
        byte[] compressed = Base64.decode(payload, Base64.NO_WRAP | Base64.URL_SAFE);
        String jsonStr = new String(gunzip(compressed), StandardCharsets.UTF_8);
        JSONObject root = new JSONObject(jsonStr);

        if (!root.has("ctrlJson")) {
            throw new IllegalStateException("Code does not contain control layout data");
        }
        String ctrlJson = root.getString("ctrlJson");
        File dir = new File(PathManager.DIR_CTRLMAP_PATH);
        if (!dir.exists()) dir.mkdirs();
        File dest = new File(dir, "CloudCtrl_" + System.currentTimeMillis() + ".json");
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            fos.write(ctrlJson.getBytes(StandardCharsets.UTF_8));
        }
        AllSettings.getDefaultCtrl().put(dest.getAbsolutePath()).save();
    }

    private static byte[] gzip(byte[] raw) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gos = new GZIPOutputStream(baos)) {
            gos.write(raw);
        }
        return baos.toByteArray();
    }

    private static byte[] gunzip(byte[] gz) throws Exception {
        try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(gz));
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = gis.read(buf)) != -1) baos.write(buf, 0, n);
            return baos.toByteArray();
        }
    }

    private static String readText(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) baos.write(buf, 0, n);
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static Button styledButton(Activity a, String text, int bgColor) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(bgColor);
        b.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        return b;
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }
}
