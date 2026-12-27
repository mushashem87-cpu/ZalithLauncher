package com.movtery.zalithlauncher.feature.hud;

import android.net.TrafficStats;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

/**
 * Data for the HUD lines "Internet RTT" and "Net".
 * - Ping = time to open a TCP connection to 1.1.1.1:443 (internet latency of the phone,
 *   NOT the ping of the Minecraft server).
 * - Net = download / upload speed of the whole phone, from TrafficStats.
 */
public final class NetStats {
    private static final int PING_FAILED = -2;
    private static final int PING_UNKNOWN = -1;

    private volatile int pingMs = PING_UNKNOWN;
    private volatile boolean pingRunning = false;
    private Thread pingThread;

    private long lastRx = -1;
    private long lastTx = -1;
    private long lastTime = 0;

    public synchronized void startPing() {
        if (pingRunning) return;
        pingRunning = true;
        pingMs = PING_UNKNOWN;
        pingThread = new Thread(() -> {
            while (pingRunning) {
                long t0 = System.nanoTime();
                Socket socket = new Socket();
                try {
                    socket.connect(new InetSocketAddress("1.1.1.1", 443), 1500);
                    pingMs = (int) ((System.nanoTime() - t0) / 1_000_000L);
                } catch (Exception e) {
                    pingMs = PING_FAILED;
                } finally {
                    try {
                        socket.close();
                    } catch (Exception ignored) {
                    }
                }
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "CloudHud-Ping");
        pingThread.setDaemon(true);
        pingThread.start();
    }

    public synchronized void stopPing() {
        pingRunning = false;
        if (pingThread != null) {
            pingThread.interrupt();
            pingThread = null;
        }
    }

    public String pingText() {
        int p = pingMs;
        if (p == PING_UNKNOWN) return "Internet RTT: ...";
        if (p == PING_FAILED) return "Internet RTT: offline";
        return "Internet RTT: " + p + " ms";
    }

    /** Call once per refresh. */
    public synchronized String speedText() {
        long rx = TrafficStats.getTotalRxBytes();
        long tx = TrafficStats.getTotalTxBytes();
        long now = System.currentTimeMillis();
        if (rx == TrafficStats.UNSUPPORTED || tx == TrafficStats.UNSUPPORTED) return "Net: n/a";
        String text;
        if (lastRx < 0 || now <= lastTime) {
            text = "Net: ...";
        } else {
            double secs = (now - lastTime) / 1000.0;
            text = "Net: D " + format((rx - lastRx) / secs) + "  U " + format((tx - lastTx) / secs);
        }
        lastRx = rx;
        lastTx = tx;
        lastTime = now;
        return text;
    }

    private static String format(double bytesPerSec) {
        if (bytesPerSec < 0) bytesPerSec = 0;
        if (bytesPerSec >= 1024 * 1024) return String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024 * 1024));
        return String.format(Locale.US, "%d KB/s", (int) (bytesPerSec / 1024));
    }
}
