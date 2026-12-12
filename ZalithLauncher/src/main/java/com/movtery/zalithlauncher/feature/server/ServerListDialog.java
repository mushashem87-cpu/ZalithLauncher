package com.movtery.zalithlauncher.feature.server;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.utils.path.PathManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Live Minecraft Server List dialog with real TCP SLP ping (ms),
 * online/max player count, version info, Copy IP, and Add/Delete controls.
 */
public class ServerListDialog {
    private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final Activity activity;
    private LinearLayout listContainer;
    private final List<ServerEntry> servers = new ArrayList<>();

    public static class ServerEntry {
        public String name;
        public String address;

        public ServerEntry(String name, String address) {
            this.name = name;
            this.address = address;
        }
    }

    public ServerListDialog(Activity activity) {
        this.activity = activity;
    }

    private File storeFile() {
        return new File(PathManager.DIR_GAME_HOME, "cloud_servers.json");
    }

    public void show() {
        loadServers();

        int pad = dp(12);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF181A20);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(10));

        TextView title = new TextView(activity);
        title.setText("Servers");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setTypeface(null, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button refreshBtn = styledButton("Refresh", 0xFF1976D2);
        refreshBtn.setOnClickListener(v -> renderList());
        LinearLayout.LayoutParams refLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        refLp.setMargins(0, 0, dp(6), 0);
        header.addView(refreshBtn, refLp);

        Button addBtn = styledButton("+ Add", 0xFF2E7D32);
        addBtn.setOnClickListener(v -> showAddDialog());
        header.addView(addBtn);

        root.addView(header);

        ScrollView scroll = new ScrollView(activity);
        listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(290)));

        renderList();

        new AlertDialog.Builder(activity)
                .setView(root)
                .setNegativeButton("Close", null)
                .show();
    }

    private void showAddDialog() {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        box.setPadding(p, p, p, p);

        final EditText nameEt = new EditText(activity);
        nameEt.setHint("Server Name (e.g. My SMP)");
        box.addView(nameEt);

        final EditText ipEt = new EditText(activity);
        ipEt.setHint("IP:Port (e.g. play.example.net)");
        box.addView(ipEt);

        new AlertDialog.Builder(activity)
                .setTitle("Add Server")
                .setView(box)
                .setPositiveButton("Add", (d, w) -> {
                    String name = nameEt.getText().toString().trim();
                    String ip = ipEt.getText().toString().trim();
                    if (ip.isEmpty()) {
                        Toast.makeText(activity, "Enter server IP", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (name.isEmpty()) name = ip;
                    servers.add(0, new ServerEntry(name, ip));
                    saveServers();
                    renderList();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderList() {
        if (listContainer == null) return;
        listContainer.removeAllViews();

        if (servers.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText("No servers added yet. Tap '+ Add' to track any Minecraft server.");
            empty.setTextColor(0xFF9AA4B2);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(12), dp(30), dp(12), dp(30));
            listContainer.addView(empty);
            return;
        }

        for (int i = 0; i < servers.size(); i++) {
            final int index = i;
            final ServerEntry entry = servers.get(i);
            listContainer.addView(buildServerRow(entry, index));
        }
    }

    private View buildServerRow(final ServerEntry entry, final int index) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setBackgroundColor(0xFF222630);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(rowLp);

        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameTv = new TextView(activity);
        nameTv.setText(entry.name + "  (" + entry.address + ")");
        nameTv.setTextColor(Color.WHITE);
        nameTv.setTextSize(14);
        nameTv.setTypeface(null, Typeface.BOLD);
        nameTv.setSingleLine(true);
        top.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView pingTv = new TextView(activity);
        pingTv.setText("Pinging...");
        pingTv.setTextColor(0xFFB0B8C4);
        pingTv.setTextSize(12);
        pingTv.setTypeface(null, Typeface.BOLD);
        top.addView(pingTv);
        row.addView(top);

        final TextView statusTv = new TextView(activity);
        statusTv.setText("Checking players...");
        statusTv.setTextColor(0xFF9AA4B2);
        statusTv.setTextSize(12);
        statusTv.setPadding(0, dp(3), 0, dp(6));
        row.addView(statusTv);

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);

        Button copyBtn = styledButton("Copy IP", 0xFF37474F);
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Server IP", entry.address));
                Toast.makeText(activity, "Copied: " + entry.address, Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        copyLp.setMargins(0, 0, dp(6), 0);
        actions.addView(copyBtn, copyLp);

        Button delBtn = styledButton("Delete", 0xFFB71C1C);
        delBtn.setOnClickListener(v -> {
            if (index >= 0 && index < servers.size()) {
                servers.remove(index);
                saveServers();
                renderList();
            }
        });
        actions.addView(delBtn);
        row.addView(actions);

        PING_POOL.execute(() -> {
            PingResult res = pingMinecraftServer(entry.address);
            MAIN.post(() -> {
                if (res.online) {
                    pingTv.setText(res.pingMs + " ms");
                    pingTv.setTextColor(res.pingMs <= 110 ? 0xFF66BB6A : (res.pingMs <= 220 ? 0xFFFFCA28 : 0xFFEF5350));
                    statusTv.setText("Online • Players: " + res.onlinePlayers + " / " + res.maxPlayers
                            + (res.version.isEmpty() ? "" : " • " + res.version));
                    statusTv.setTextColor(0xFFC8E6C9);
                } else {
                    pingTv.setText("Offline");
                    pingTv.setTextColor(0xFFEF5350);
                    statusTv.setText("Server unreachable or offline");
                    statusTv.setTextColor(0xFFEF9A9A);
                }
            });
        });

        return row;
    }

    private static class PingResult {
        boolean online;
        long pingMs;
        int onlinePlayers;
        int maxPlayers;
        String version = "";
    }

    private static PingResult pingMinecraftServer(String rawAddress) {
        PingResult result = new PingResult();
        String host = rawAddress.trim();
        int port = 25565;
        int colon = host.lastIndexOf(':');
        if (colon > 0 && colon < host.length() - 1) {
            try {
                port = Integer.parseInt(host.substring(colon + 1));
                host = host.substring(0, colon);
            } catch (NumberFormatException ignored) {
            }
        }

        try (Socket socket = new Socket()) {
            long startConnect = System.currentTimeMillis();
            socket.connect(new InetSocketAddress(host, port), 3500);
            socket.setSoTimeout(3500);
            long connectPing = System.currentTimeMillis() - startConnect;

            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());

            // 1. Handshake packet (ID 0x00)
            ByteArrayOutputStream hs = new ByteArrayOutputStream();
            DataOutputStream hsOut = new DataOutputStream(hs);
            writeVarInt(hsOut, 0x00);
            writeVarInt(hsOut, 765);
            writeString(hsOut, host);
            hsOut.writeShort(port);
            writeVarInt(hsOut, 1); // status state
            writePacket(out, hs.toByteArray());

            // 2. Status request (ID 0x00)
            writePacket(out, new byte[]{0x00});

            // 3. Read status response
            readVarInt(in); // packet length
            int packetId = readVarInt(in);
            if (packetId != 0x00) return result;
            String jsonStr = readString(in);
            JSONObject obj = new JSONObject(jsonStr);
            JSONObject players = obj.optJSONObject("players");
            if (players != null) {
                result.onlinePlayers = players.optInt("online", 0);
                result.maxPlayers = players.optInt("max", 0);
            }
            JSONObject ver = obj.optJSONObject("version");
            if (ver != null) {
                result.version = ver.optString("name", "");
            }
            result.online = true;
            result.pingMs = connectPing;

            // 4. Optional Ping packet for accurate RTT
            try {
                long t0 = System.currentTimeMillis();
                ByteArrayOutputStream pingBuf = new ByteArrayOutputStream();
                DataOutputStream pOut = new DataOutputStream(pingBuf);
                writeVarInt(pOut, 0x01);
                pOut.writeLong(t0);
                writePacket(out, pingBuf.toByteArray());

                readVarInt(in);
                int pongId = readVarInt(in);
                if (pongId == 0x01) {
                    in.readLong();
                    result.pingMs = Math.max(1, System.currentTimeMillis() - t0);
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
        return result;
    }

    private static void writePacket(DataOutputStream out, byte[] data) throws Exception {
        writeVarInt(out, data.length);
        out.write(data);
        out.flush();
    }

    private static void writeString(DataOutputStream out, String s) throws Exception {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        writeVarInt(out, b.length);
        out.write(b);
    }

    private static void writeVarInt(DataOutputStream out, int value) throws Exception {
        while ((value & 0xFFFFFF80) != 0) {
            out.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.writeByte(value & 0x7F);
    }

    private static int readVarInt(DataInputStream in) throws Exception {
        int numRead = 0;
        int result = 0;
        int read;
        do {
            read = in.readUnsignedByte();
            int value = (read & 0x7F);
            result |= (value << (7 * numRead));
            numRead++;
            if (numRead > 5) throw new RuntimeException("VarInt too big");
        } while ((read & 0x80) != 0);
        return result;
    }

    private static String readString(DataInputStream in) throws Exception {
        int len = readVarInt(in);
        byte[] b = new byte[len];
        in.readFully(b);
        return new String(b, StandardCharsets.UTF_8);
    }

    private void loadServers() {
        servers.clear();
        File f = storeFile();
        if (f.exists()) {
            try (FileInputStream fis = new FileInputStream(f)) {
                byte[] b = new byte[(int) f.length()];
                int r = fis.read(b);
                if (r > 0) {
                    JSONArray arr = new JSONArray(new String(b, 0, r, StandardCharsets.UTF_8));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        servers.add(new ServerEntry(o.optString("name", "Server"), o.optString("address", "")));
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (servers.isEmpty()) {
            servers.add(new ServerEntry("Hypixel", "mc.hypixel.net"));
            servers.add(new ServerEntry("Minemen Club", "minemen.club"));
            servers.add(new ServerEntry("PvP Legacy", "play.pvplegacy.net"));
            saveServers();
        }
    }

    private void saveServers() {
        try {
            JSONArray arr = new JSONArray();
            for (ServerEntry e : servers) {
                JSONObject o = new JSONObject();
                o.put("name", e.name);
                o.put("address", e.address);
                arr.put(o);
            }
            File f = storeFile();
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    private Button styledButton(String text, int bgColor) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(bgColor);
        b.setPadding(dp(10), dp(3), dp(10), dp(3));
        b.setMinimumHeight(dp(30));
        b.setMinimumWidth(0);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }
}
