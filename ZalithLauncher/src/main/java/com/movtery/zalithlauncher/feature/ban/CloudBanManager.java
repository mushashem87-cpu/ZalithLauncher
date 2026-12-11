package com.movtery.zalithlauncher.feature.ban;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.feature.accounts.AccountsManager;
import com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper;
import com.movtery.zalithlauncher.feature.theme.ThemeManager;

import net.kdt.pojavlaunch.value.MinecraftAccount;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Remote Ban, IP/Device/Account Enforcement, and optional Discord Webhook logger via banlist.json.
 */
public final class CloudBanManager {
    private static final String BANLIST_URL =
            "https://raw.githubusercontent.com/mushashem87-cpu/ZalithLauncher/main/banlist.json";
    private static final String PREFS = "cloud_ban";
    private static final String KEY_BANNED = "is_banned";
    private static final String KEY_REASON = "ban_reason";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean sDialogShown = false;
    private static volatile boolean sWebhookSent = false;

    private CloudBanManager() {}

    public static String getDeviceId(Context ctx) {
        try {
            String androidId = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ANDROID_ID);
            if (androidId == null) androidId = "unknown";
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(("cloud:" + androidId).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sb.append(String.format(Locale.US, "%02X", dig[i]));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "UNKNOWN-DEV";
        }
    }

    private static String fetchText(String urlStr, int timeoutMs) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setUseCaches(false);
            if (conn.getResponseCode() != 200) return "";
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString().trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static Set<String> collectLocalIps() {
        Set<String> ips = new HashSet<>();
        try {
            for (NetworkInterface intf : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress addr : Collections.list(intf.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr.getHostAddress() != null) {
                        ips.add(addr.getHostAddress().trim());
                    }
                }
            }
        } catch (Throwable ignored) {}
        return ips;
    }

    private static void postWebhook(String webhookUrl, String devId, String pubIp, String accountsCsv, boolean banned) {
        if (webhookUrl == null || !webhookUrl.startsWith("http") || sWebhookSent) return;
        sWebhookSent = true;
        try {
            String content = "**Cloud Launcher Activity**\n"
                    + "• **Status:** " + (banned ? "BANNED" : "Active") + "\n"
                    + "• **Accounts:** `" + (accountsCsv.isEmpty() ? "None" : accountsCsv) + "`\n"
                    + "• **Device ID:** `" + devId + "`\n"
                    + "• **Public IP:** `" + (pubIp.isEmpty() ? "Unknown" : pubIp) + "`\n"
                    + "• **Device:** `" + Build.MANUFACTURER + " " + Build.MODEL + " (Android " + Build.VERSION.RELEASE + ")`";

            JSONObject payload = new JSONObject();
            payload.put("content", content);
            byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);

            HttpURLConnection conn = (HttpURLConnection) new URL(webhookUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
            }
            conn.getResponseCode();
            conn.disconnect();
        } catch (Throwable ignored) {}
    }

    public static void checkAndEnforce(final Activity activity) {
        if (activity == null) return;
        final Context app = activity.getApplicationContext();
        final SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (prefs.getBoolean(KEY_BANNED, false)) {
            String reason = prefs.getString(KEY_REASON, "Access to Cloud Launcher has been suspended.");
            MAIN.post(() -> showBanDialog(activity, reason));
        }

        new Thread(() -> {
            try {
                String raw = fetchText(BANLIST_URL + "?t=" + (System.currentTimeMillis() / 60000L), 4000);
                if (raw.isEmpty()) return;

                JSONObject json = new JSONObject(raw);
                boolean globalLock = json.optBoolean("global_lock", false);
                String msg = json.optString("message", "Access to Cloud Launcher has been suspended by the administrator.");
                String webhookUrl = json.optString("webhook_url", "").trim();

                String devId = getDeviceId(app);
                boolean matched = globalLock;

                // Collect accounts
                StringBuilder accSb = new StringBuilder();
                Set<String> localNames = new HashSet<>();
                try {
                    List<MinecraftAccount> accounts = AccountsManager.INSTANCE.getAllAccounts();
                    if (accounts != null) {
                        for (MinecraftAccount a : accounts) {
                            if (a != null && a.username != null && !a.username.trim().isEmpty()) {
                                String u = a.username.trim();
                                localNames.add(u.toLowerCase(Locale.US));
                                if (accSb.length() > 0) accSb.append(", ");
                                accSb.append(u);
                            }
                        }
                    }
                } catch (Throwable ignored) {}

                // 1. Device ID check
                JSONArray devArr = json.optJSONArray("banned_devices");
                if (!matched && devArr != null) {
                    for (int i = 0; i < devArr.length(); i++) {
                        if (devId.equalsIgnoreCase(devArr.optString(i, "").trim())) {
                            matched = true;
                            break;
                        }
                    }
                }

                // 2. Public & Local IP check
                JSONArray ipArr = json.optJSONArray("banned_ips");
                String pubIp = "";
                if (!webhookUrl.isEmpty() || (!matched && ipArr != null && ipArr.length() > 0)) {
                    pubIp = fetchText("https://api.ipify.org", 3000);
                    if (pubIp.isEmpty()) pubIp = fetchText("https://ifconfig.me/ip", 3000);
                }
                if (!matched && ipArr != null && ipArr.length() > 0) {
                    Set<String> myIps = collectLocalIps();
                    if (!pubIp.isEmpty()) myIps.add(pubIp);
                    for (int i = 0; i < ipArr.length() && !matched; i++) {
                        String banIp = ipArr.optString(i, "").trim();
                        if (banIp.isEmpty()) continue;
                        for (String myIp : myIps) {
                            if (myIp.equalsIgnoreCase(banIp) || (banIp.endsWith(".") && myIp.startsWith(banIp))) {
                                matched = true;
                                break;
                            }
                        }
                    }
                }

                // 3. Account username check
                JSONArray accArr = json.optJSONArray("banned_accounts");
                if (!matched && accArr != null && accArr.length() > 0) {
                    for (int i = 0; i < accArr.length(); i++) {
                        String n = accArr.optString(i, "").trim().toLowerCase(Locale.US);
                        if (!n.isEmpty() && localNames.contains(n)) {
                            matched = true;
                            break;
                        }
                    }
                }

                // Report to owner's Discord Webhook if configured in banlist.json
                postWebhook(webhookUrl, devId, pubIp, accSb.toString(), matched);

                prefs.edit()
                        .putBoolean(KEY_BANNED, matched)
                        .putString(KEY_REASON, msg)
                        .apply();

                if (matched) {
                    MAIN.post(() -> showBanDialog(activity, msg));
                }
            } catch (Throwable ignored) {
            }
        }, "CloudBanCheck").start();
    }

    private static void showBanDialog(final Activity activity, final String reason) {
        if (activity.isFinishing() || activity.isDestroyed() || sDialogShown) return;
        sDialogShown = true;

        final int accent = ThemeManager.accent(activity);
        final String devId = getDeviceId(activity);

        Dialog d = new Dialog(activity);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);
        d.setCanceledOnTouchOutside(false);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 20), dp(activity, 18), dp(activity, 20), dp(activity, 18));
        card.setBackground(ScreenThemeHelper.glassCard(activity, 0xFFEF4444, 16, true));

        TextView title = new TextView(activity);
        title.setText("Access Suspended");
        title.setTextColor(0xFFEF4444);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(null, Typeface.BOLD);
        card.addView(title);

        TextView body = new TextView(activity);
        body.setText(reason);
        body.setTextColor(Color.WHITE);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        body.setPadding(0, dp(activity, 10), 0, dp(activity, 10));
        card.addView(body);

        TextView idTv = new TextView(activity);
        idTv.setText("Device ID: " + devId);
        idTv.setTextColor(0xCCFFFFFF);
        idTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        idTv.setPadding(0, 0, 0, dp(activity, 14));
        card.addView(idTv);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView copyBtn = new TextView(activity);
        copyBtn.setText("Copy ID");
        copyBtn.setTextColor(Color.WHITE);
        copyBtn.setGravity(Gravity.CENTER);
        copyBtn.setTypeface(null, Typeface.BOLD);
        copyBtn.setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9));
        copyBtn.setBackground(ScreenThemeHelper.glassCard(activity, accent, 8, false));
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Device ID", devId));
            Toast.makeText(activity, "Device ID copied", Toast.LENGTH_SHORT).show();
        });

        TextView exitBtn = new TextView(activity);
        exitBtn.setText("Exit");
        exitBtn.setTextColor(Color.WHITE);
        exitBtn.setGravity(Gravity.CENTER);
        exitBtn.setTypeface(null, Typeface.BOLD);
        exitBtn.setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9));
        exitBtn.setBackground(ScreenThemeHelper.accentButton(activity, 0xFFEF4444, 8));
        exitBtn.setOnClickListener(v -> {
            d.dismiss();
            activity.finishAffinity();
            System.exit(0);
        });

        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(dp(activity, 8));
        btnRow.addView(copyBtn, lp1);
        btnRow.addView(exitBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(btnRow);

        d.setContentView(card);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(dp(activity, 320), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
