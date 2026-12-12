package com.movtery.zalithlauncher.feature.voice;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.net.wifi.WifiManager;
import android.os.Build;

import com.movtery.zalithlauncher.feature.accounts.AccountsManager;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.File;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PUBG-style In-Game Voice Chat & Echo-Free Mic Engine for Cloud Launcher.
 * - Supports Squad/Group rooms (Room Code) + All channel via LAN multicast & optional UDP relay
 * - Hardware AcousticEchoCanceler (AEC) + NoiseSuppressor (NS) + AutomaticGainControl (AGC)
 * - Open Mic (VAD) and Push-to-Talk (PTT) modes
 * - Auto-detects Simple Voice Chat mod: pauses built-in voice to prevent conflicts,
 *   keeps AEC active, and enables Mic-to-Recording mixing so viewers hear the player.
 */
public final class PubgVoiceChatManager {
    public static final int VOICE_OFF = 0;
    public static final int VOICE_SQUAD = 1;
    public static final int VOICE_ALL = 2;

    public static final int MIC_OPEN = 0;
    public static final int MIC_PTT = 1;
    public static final int MIC_MUTED = 2;

    private static final int SAMPLE_RATE = 16000;
    private static final int FRAME_SAMPLES = 320; // 20ms
    private static final int VOICE_PORT = 45780;
    private static final String MULTICAST_ADDR = "239.255.77.88";
    private static final int MAGIC = 0x434C5643; // "CLVC"
    private static final int MAGIC_HELLO = 0x434C5648; // "CLVH" (name + speaking state)

    private static final String PREFS = "cloud_voice";
    private static final String KEY_HUD_VISIBLE = "hud_visible";
    private static final String KEY_VOICE_MODE = "voice_mode";
    private static final String KEY_MIC_MODE = "mic_mode";
    private static final String KEY_ROOM_CODE = "room_code";
    private static final String KEY_RELAY_ADDR = "relay_addr";
    private static final String KEY_AEC_ENABLED = "aec_enabled";
    private static final String KEY_MIX_RECORDING = "mix_recording";
    private static final String KEY_MIC_GAIN = "mic_gain";
    private static final String KEY_SPK_GAIN = "spk_gain";
    private static final String KEY_HUD_ANCHOR = "hud_anchor";
    private static final String KEY_HUD_VERTICAL = "hud_vertical";
    private static final String KEY_SC_MIC = "sc_mic";
    private static final String KEY_SC_SPK = "sc_spk";
    private static final String KEY_SC_PTT = "sc_ptt";
    private static final String KEY_SC_SIZE = "sc_size_pct";
    private static final String KEY_SHOW_HEADS = "show_group_heads";

    private static PubgVoiceChatManager sInstance;

    private final Context context;
    private final SharedPreferences prefs;
    private final int localPeerId = new Random().nextInt();

    private volatile boolean simpleVoiceChatDetected = false;
    private volatile boolean svcMicMuted = false;
    private volatile int voiceMode = VOICE_SQUAD;
    private volatile int micMode = MIC_OPEN;
    private volatile boolean hudVisible = true;
    private volatile boolean pttPressed = false;
    private volatile boolean aecEnabled = true;
    private volatile boolean mixInRecording = true;
    private volatile int micGainPct = 100;
    private volatile int spkGainPct = 100;
    private volatile String roomCode = "SQUAD-1";
    private volatile String relayAddr = "";
    private volatile int hudAnchor = 2; // 0:TL 1:TC 2:TR 3:BL 4:BC 5:BR
    private volatile boolean hudVertical = false;
    private volatile boolean shortcutMic = false;
    private volatile boolean shortcutSpk = false;
    private volatile boolean shortcutPtt = false;
    private volatile int shortcutSizePct = 100;
    private volatile boolean showGroupHeads = true;

    private volatile boolean running = false;
    private volatile boolean localSpeaking = false;
    public static final class PeerInfo {
        public final int peerId;
        public final String name;
        public final boolean isSelf;
        public final boolean speaking;

        public PeerInfo(int peerId, String name, boolean isSelf, boolean speaking) {
            this.peerId = peerId;
            this.name = name;
            this.isSelf = isSelf;
            this.speaking = speaking;
        }
    }

    private static final class PeerEntry {
        String name;
        long lastSeenMs;
        long lastSpokeMs;
    }

    private final Map<Integer, Long> activePeers = new ConcurrentHashMap<>();
    private final Map<Integer, PeerEntry> peerEntries = new ConcurrentHashMap<>();
    private final Set<InetSocketAddress> learnedPeers = new CopyOnWriteArraySet<>();
    private WifiManager.MulticastLock multicastLock;
    private long lastHelloSentMs = 0L;

    private AudioRecord micRecord;
    private AudioTrack speakerTrack;
    private AcousticEchoCanceler aec;
    private NoiseSuppressor ns;
    private AutomaticGainControl agc;
    private DatagramSocket sendSocket;
    private MulticastSocket recvSocket;
    private Thread txThread;
    private Thread rxThread;
    private Runnable stateListener;

    private PubgVoiceChatManager(Context ctx) {
        this.context = ctx.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.hudVisible = prefs.getBoolean(KEY_HUD_VISIBLE, true);
        this.voiceMode = prefs.getInt(KEY_VOICE_MODE, VOICE_SQUAD);
        this.micMode = prefs.getInt(KEY_MIC_MODE, MIC_OPEN);
        this.roomCode = prefs.getString(KEY_ROOM_CODE, "SQUAD-1");
        this.relayAddr = prefs.getString(KEY_RELAY_ADDR, "");
        this.aecEnabled = prefs.getBoolean(KEY_AEC_ENABLED, true);
        this.mixInRecording = prefs.getBoolean(KEY_MIX_RECORDING, true);
        this.micGainPct = prefs.getInt(KEY_MIC_GAIN, 100);
        this.spkGainPct = prefs.getInt(KEY_SPK_GAIN, 100);
        this.hudAnchor = prefs.getInt(KEY_HUD_ANCHOR, 2);
        this.hudVertical = prefs.getBoolean(KEY_HUD_VERTICAL, false);
        this.shortcutMic = prefs.getBoolean(KEY_SC_MIC, false);
        this.shortcutSpk = prefs.getBoolean(KEY_SC_SPK, false);
        this.shortcutPtt = prefs.getBoolean(KEY_SC_PTT, false);
        this.shortcutSizePct = prefs.getInt(KEY_SC_SIZE, 100);
        this.showGroupHeads = prefs.getBoolean(KEY_SHOW_HEADS, true);
    }

    public static synchronized PubgVoiceChatManager get(Context ctx) {
        if (sInstance == null) {
            sInstance = new PubgVoiceChatManager(ctx);
        }
        return sInstance;
    }

    public static PubgVoiceChatManager peek() {
        return sInstance;
    }

    public void checkModsDirectory(File gameDir) {
        boolean found = false;
        if (gameDir != null) {
            File modsDir = new File(gameDir, "mods");
            File[] files = modsDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    String n = f.getName().toLowerCase();
                    if (n.endsWith(".jar") && (n.contains("voicechat") || n.contains("simplevoicechat"))) {
                        found = true;
                        break;
                    }
                }
            }
        }
        this.simpleVoiceChatDetected = found;
        if (found) {
            // Auto-pause built-in voice so Simple Voice Chat has zero conflict,
            // and keep AEC + Recording Mic Mix active.
            stopEngine();
            applyCommunicationAudioMode(true);
            try {
                WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    multicastLock = wm.createMulticastLock("CloudVoiceLock");
                    multicastLock.setReferenceCounted(false);
                    multicastLock.acquire();
                }
            } catch (Throwable ignored) {}
        }
        notifyState();
    }

    public boolean isSimpleVoiceChatDetected() {
        return simpleVoiceChatDetected;
    }

    public static boolean shouldMixMicIntoRecording() {
        PubgVoiceChatManager m = sInstance;
        if (m == null) return false;
        if (m.simpleVoiceChatDetected) return true;
        return m.mixInRecording && m.voiceMode != VOICE_OFF && m.micMode != MIC_MUTED;
    }

    public static int getMicGainForRecording() {
        PubgVoiceChatManager m = sInstance;
        return m == null ? 100 : m.micGainPct;
    }

    public static boolean isAecPreferred() {
        PubgVoiceChatManager m = sInstance;
        return m == null || m.aecEnabled;
    }

    public void setStateListener(Runnable r) {
        this.stateListener = r;
    }

    private void notifyState() {
        if (stateListener != null) stateListener.run();
    }

    public void startIfReady() {
        if (simpleVoiceChatDetected || voiceMode == VOICE_OFF) {
            stopEngine();
            return;
        }
        if (running) return;
        startEngine();
    }

    public void setVoiceMode(int mode) {
        this.voiceMode = mode;
        prefs.edit().putInt(KEY_VOICE_MODE, mode).apply();
        if (simpleVoiceChatDetected || mode == VOICE_OFF) {
            stopEngine();
        } else {
            startEngine();
        }
        notifyState();
    }

    public int getVoiceMode() { return voiceMode; }

    public void setMicMode(int mode) {
        this.micMode = mode;
        prefs.edit().putInt(KEY_MIC_MODE, mode).apply();
        notifyState();
    }

    public int getMicMode() { return micMode; }

    public void setPttPressed(boolean pressed) {
        this.pttPressed = pressed;
        notifyState();
    }

    public boolean isPttPressed() { return pttPressed; }

    public void setHudVisible(boolean visible) {
        this.hudVisible = visible;
        prefs.edit().putBoolean(KEY_HUD_VISIBLE, visible).apply();
        notifyState();
    }

    public boolean isHudVisible() { return hudVisible; }

    public void setRoomCode(String code) {
        this.roomCode = (code == null || code.trim().isEmpty()) ? "SQUAD-1" : code.trim().toUpperCase();
        prefs.edit().putString(KEY_ROOM_CODE, this.roomCode).apply();
        notifyState();
    }

    public String getRoomCode() { return roomCode; }

    public void setRelayAddr(String addr) {
        this.relayAddr = addr == null ? "" : addr.trim();
        prefs.edit().putString(KEY_RELAY_ADDR, this.relayAddr).apply();
    }

    public String getRelayAddr() { return relayAddr; }

    public void setAecEnabled(boolean enabled) {
        this.aecEnabled = enabled;
        prefs.edit().putBoolean(KEY_AEC_ENABLED, enabled).apply();
        if (running) {
            stopEngine();
            startEngine();
        }
        notifyState();
    }

    public boolean isAecEnabled() { return aecEnabled; }

    public void setMixInRecording(boolean mix) {
        this.mixInRecording = mix;
        prefs.edit().putBoolean(KEY_MIX_RECORDING, mix).apply();
        notifyState();
    }

    public boolean isMixInRecording() { return mixInRecording; }

    public void setMicGainPct(int pct) {
        this.micGainPct = Math.max(20, Math.min(200, pct));
        prefs.edit().putInt(KEY_MIC_GAIN, this.micGainPct).apply();
    }

    public int getMicGainPct() { return micGainPct; }

    public void setSpkGainPct(int pct) {
        this.spkGainPct = Math.max(0, Math.min(200, pct));
        prefs.edit().putInt(KEY_SPK_GAIN, this.spkGainPct).apply();
    }

    public int getSpkGainPct() { return spkGainPct; }

    public int getHudAnchor() { return hudAnchor; }
    public void setHudAnchor(int a) { hudAnchor = a; prefs.edit().putInt(KEY_HUD_ANCHOR, a).apply(); notifyState(); }

    public boolean isHudVertical() { return hudVertical; }
    public void setHudVertical(boolean v) { hudVertical = v; prefs.edit().putBoolean(KEY_HUD_VERTICAL, v).apply(); notifyState(); }

    public boolean isShortcutMic() { return shortcutMic; }
    public void setShortcutMic(boolean v) { shortcutMic = v; prefs.edit().putBoolean(KEY_SC_MIC, v).apply(); notifyState(); }

    public boolean isShortcutSpk() { return shortcutSpk; }
    public void setShortcutSpk(boolean v) { shortcutSpk = v; prefs.edit().putBoolean(KEY_SC_SPK, v).apply(); notifyState(); }

    public boolean isShortcutPtt() { return shortcutPtt; }
    public void setShortcutPtt(boolean v) { shortcutPtt = v; prefs.edit().putBoolean(KEY_SC_PTT, v).apply(); notifyState(); }

    public boolean isShowGroupHeads() { return showGroupHeads; }
    public void setShowGroupHeads(boolean v) {
        showGroupHeads = v;
        prefs.edit().putBoolean(KEY_SHOW_HEADS, v).apply();
        notifyState();
    }

    public String getLocalPlayerName() {
        try {
            MinecraftAccount acc = AccountsManager.INSTANCE.getCurrentAccount();
            if (acc != null && acc.username != null && !acc.username.trim().isEmpty()) {
                return acc.username.trim();
            }
        } catch (Throwable ignored) {}
        return "Player";
    }

    public List<PeerInfo> getPeersSnapshot() {
        List<PeerInfo> list = new ArrayList<>();
        if (voiceMode == VOICE_OFF && !simpleVoiceChatDetected) return list;
        boolean selfTalking = simpleVoiceChatDetected ? !svcMicMuted : localSpeaking;
        list.add(new PeerInfo(localPeerId, getLocalPlayerName(), true, selfTalking));
        long now = System.currentTimeMillis();
        for (Map.Entry<Integer, PeerEntry> e : peerEntries.entrySet()) {
            PeerEntry pe = e.getValue();
            if (now - pe.lastSeenMs > 6000L) {
                peerEntries.remove(e.getKey());
            } else {
                boolean spk = (now - pe.lastSpokeMs) < 450L;
                list.add(new PeerInfo(e.getKey(), pe.name != null ? pe.name : "Player", false, spk));
            }
        }
        return list;
    }

    public int getShortcutSizePct() { return shortcutSizePct; }
    public void setShortcutSizePct(int pct) { shortcutSizePct = Math.max(60, Math.min(160, pct)); prefs.edit().putInt(KEY_SC_SIZE, shortcutSizePct).apply(); notifyState(); }

    public boolean isLocalSpeaking() { return localSpeaking; }

    public int getActiveSpeakerCount() {
        long now = System.currentTimeMillis();
        int count = 0;
        for (Map.Entry<Integer, Long> e : activePeers.entrySet()) {
            if (now - e.getValue() < 600L) count++;
            else activePeers.remove(e.getKey());
        }
        return count;
    }

    @SuppressWarnings("deprecation")
    private void applyCommunicationAudioMode(boolean comm) {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                if (comm && aecEnabled) {
                    am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                    boolean headset = am.isWiredHeadsetOn() || am.isBluetoothA2dpOn() || am.isBluetoothScoOn();
                    if (!headset) {
                        am.setSpeakerphoneOn(true);
                    }
                } else {
                    am.setMicrophoneMute(false);
                    am.setMode(AudioManager.MODE_NORMAL);
                }
            }
        } catch (Throwable ignored) {}
    }

    public boolean isSvcMicMuted() { return svcMicMuted; }

    public void toggleSvcMicMuted() {
        svcMicMuted = !svcMicMuted;
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.setMicrophoneMute(svcMicMuted);
        } catch (Throwable ignored) {}
        notifyState();
    }

    public void turnOffAndHideCompletely() {
        this.voiceMode = VOICE_OFF;
        this.hudVisible = false;
        this.svcMicMuted = false;
        this.pttPressed = false;
        prefs.edit()
                .putInt(KEY_VOICE_MODE, VOICE_OFF)
                .putBoolean(KEY_HUD_VISIBLE, false)
                .apply();
        stopEngine();
        applyCommunicationAudioMode(false);
        notifyState();
    }

    public void showHudAndRestore() {
        this.hudVisible = true;
        prefs.edit().putBoolean(KEY_HUD_VISIBLE, true).apply();
        if (simpleVoiceChatDetected) {
            applyCommunicationAudioMode(true);
        } else {
            startIfReady();
        }
        notifyState();
    }

    @SuppressLint("MissingPermission")
    private synchronized void startEngine() {
        if (running || simpleVoiceChatDetected || voiceMode == VOICE_OFF) return;
        try {
            applyCommunicationAudioMode(true);

            int minRec = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int recBuf = Math.max(minRec * 2, FRAME_SAMPLES * 4);
            AudioRecord ar = new AudioRecord(
                    aecEnabled ? MediaRecorder.AudioSource.VOICE_COMMUNICATION : MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    recBuf
            );
            if (ar.getState() != AudioRecord.STATE_INITIALIZED) {
                ar.release();
                return;
            }

            if (aecEnabled) {
                int sid = ar.getAudioSessionId();
                try {
                    if (AcousticEchoCanceler.isAvailable()) {
                        aec = AcousticEchoCanceler.create(sid);
                        if (aec != null) aec.setEnabled(true);
                    }
                } catch (Throwable ignored) {}
                try {
                    if (NoiseSuppressor.isAvailable()) {
                        ns = NoiseSuppressor.create(sid);
                        if (ns != null) ns.setEnabled(true);
                    }
                } catch (Throwable ignored) {}
                try {
                    if (AutomaticGainControl.isAvailable()) {
                        agc = AutomaticGainControl.create(sid);
                        if (agc != null) agc.setEnabled(true);
                    }
                } catch (Throwable ignored) {}
            }

            int minPlay = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioTrack at = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(minPlay * 2, FRAME_SAMPLES * 4))
                    .setSessionId(ar.getAudioSessionId())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();

            sendSocket = new DatagramSocket();
            sendSocket.setBroadcast(true);
            recvSocket = new MulticastSocket(VOICE_PORT);
            recvSocket.setReuseAddress(true);
            try {
                recvSocket.joinGroup(InetAddress.getByName(MULTICAST_ADDR));
            } catch (Throwable ignored) {}

            ar.startRecording();
            at.play();

            this.micRecord = ar;
            this.speakerTrack = at;
            this.running = true;

            txThread = new Thread(this::txLoop, "CloudVoice-TX");
            rxThread = new Thread(this::rxLoop, "CloudVoice-RX");
            txThread.start();
            rxThread.start();
        } catch (Throwable t) {
            stopEngine();
        }
    }

    private int currentChannelHash() {
        return voiceMode == VOICE_ALL ? 0x00A11A11 : roomCode.hashCode();
    }

    private void txLoop() {
        short[] pcm = new short[FRAME_SAMPLES];
        byte[] pkt = new byte[16 + FRAME_SAMPLES]; // 16B header + 320B mu-law
        ByteBuffer hdr = ByteBuffer.wrap(pkt);
        int seq = 0;

        while (running) {
            try {
                int read = micRecord.read(pcm, 0, FRAME_SAMPLES);
                if (read <= 0) continue;

                long nowMs = System.currentTimeMillis();
                if (nowMs - lastHelloSentMs >= 1200L) {
                    lastHelloSentMs = nowMs;
                    sendHelloPacket(localSpeaking);
                }

                boolean shouldSend = (micMode == MIC_OPEN) || (micMode == MIC_PTT && pttPressed);
                if (!shouldSend) {
                    if (localSpeaking) {
                        localSpeaking = false;
                        sendHelloPacket(false);
                        notifyState();
                    }
                    continue;
                }

                // Apply gain + Voice Activity Detection (VAD)
                double sumSq = 0;
                float gain = micGainPct / 100f;
                for (int i = 0; i < read; i++) {
                    int s = Math.round(pcm[i] * gain);
                    if (s > 32767) s = 32767;
                    else if (s < -32768) s = -32768;
                    pcm[i] = (short) s;
                    sumSq += (double) s * s;
                }
                double rms = Math.sqrt(sumSq / read);
                boolean talking = (micMode == MIC_PTT && pttPressed) || rms > 260.0;
                if (talking != localSpeaking) {
                    localSpeaking = talking;
                    sendHelloPacket(talking);
                    notifyState();
                }
                if (!talking) continue;

                hdr.clear();
                hdr.putInt(MAGIC);
                hdr.putInt(currentChannelHash());
                hdr.putInt(localPeerId);
                hdr.putInt(seq++);

                for (int i = 0; i < read; i++) {
                    pkt[16 + i] = linearToMuLaw(pcm[i]);
                }

                broadcastPacket(pkt, 16 + read);
            } catch (Throwable ignored) {
                if (!running) break;
            }
        }
        localSpeaking = false;
    }

    private void rxLoop() {
        byte[] buf = new byte[512];
        short[] outPcm = new short[FRAME_SAMPLES];
        DatagramPacket dp = new DatagramPacket(buf, buf.length);

        while (running) {
            try {
                recvSocket.receive(dp);
                int len = dp.getLength();
                if (len < 16) continue;
                ByteBuffer bb = ByteBuffer.wrap(buf, 0, len);
                int magic = bb.getInt();
                int chan = bb.getInt();
                int peer = bb.getInt();
                int meta = bb.getInt(); // seq or speaking flag
                if (peer == localPeerId || chan != currentChannelHash()) continue;

                // Learn remote peer IP:port for 2-way modless P2P/Relay communication
                try {
                    InetAddress srcAddr = dp.getAddress();
                    if (srcAddr != null && !srcAddr.isAnyLocalAddress() && !srcAddr.isLoopbackAddress() && !srcAddr.isMulticastAddress()) {
                        learnedPeers.add(new InetSocketAddress(srcAddr, VOICE_PORT));
                    }
                } catch (Throwable ignored) {}

                long now = System.currentTimeMillis();
                if (magic == MAGIC_HELLO) {
                    if (len >= 17) {
                        int nLen = bb.get() & 0xFF;
                        if (17 + nLen <= len) {
                            String pName = new String(buf, 17, nLen, StandardCharsets.UTF_8);
                            PeerEntry pe = peerEntries.get(peer);
                            if (pe == null) {
                                pe = new PeerEntry();
                                peerEntries.put(peer, pe);
                            }
                            pe.name = pName;
                            pe.lastSeenMs = now;
                            if (meta == 1) pe.lastSpokeMs = now;
                            notifyState();
                        }
                    }
                    continue;
                }

                if (magic != MAGIC || len <= 16) continue;

                activePeers.put(peer, now);
                PeerEntry pe = peerEntries.get(peer);
                if (pe == null) {
                    pe = new PeerEntry();
                    pe.name = "Player";
                    peerEntries.put(peer, pe);
                }
                pe.lastSeenMs = now;
                pe.lastSpokeMs = now;
                notifyState();
                int samples = Math.min(FRAME_SAMPLES, len - 16);
                float spkGain = spkGainPct / 100f;
                for (int i = 0; i < samples; i++) {
                    int v = Math.round(muLawToLinear(buf[16 + i]) * spkGain);
                    if (v > 32767) v = 32767;
                    else if (v < -32768) v = -32768;
                    outPcm[i] = (short) v;
                }
                if (spkGainPct > 0 && speakerTrack != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        speakerTrack.write(outPcm, 0, samples, AudioTrack.WRITE_NON_BLOCKING);
                    } else {
                        speakerTrack.write(outPcm, 0, samples);
                    }
                }
            } catch (Throwable ignored) {
                if (!running) break;
            }
        }
    }

    private void broadcastPacket(byte[] data, int len) {
        if (sendSocket == null) return;
        try {
            InetAddress mcast = InetAddress.getByName(MULTICAST_ADDR);
            sendSocket.send(new DatagramPacket(data, len, mcast, VOICE_PORT));
        } catch (Throwable ignored) {}
        try {
            InetAddress bcast = InetAddress.getByName("255.255.255.255");
            sendSocket.send(new DatagramPacket(data, len, bcast, VOICE_PORT));
        } catch (Throwable ignored) {}
        String rel = relayAddr;
        if (!rel.isEmpty()) {
            try {
                String host = rel;
                int port = VOICE_PORT;
                int colon = rel.indexOf(':');
                if (colon > 0) {
                    host = rel.substring(0, colon);
                    port = Integer.parseInt(rel.substring(colon + 1));
                }
                sendSocket.send(new DatagramPacket(data, len, new InetSocketAddress(host, port)));
            } catch (Throwable ignored) {}
        }
        for (InetSocketAddress peerAddr : learnedPeers) {
            try {
                sendSocket.send(new DatagramPacket(data, len, peerAddr));
            } catch (Throwable ignored) {}
        }
    }

    private void sendHelloPacket(boolean speaking) {
        try {
            byte[] nameBytes = getLocalPlayerName().getBytes(StandardCharsets.UTF_8);
            int nLen = Math.min(32, nameBytes.length);
            byte[] pkt = new byte[17 + nLen];
            ByteBuffer bb = ByteBuffer.wrap(pkt);
            bb.putInt(MAGIC_HELLO);
            bb.putInt(currentChannelHash());
            bb.putInt(localPeerId);
            bb.putInt(speaking ? 1 : 0);
            bb.put((byte) nLen);
            System.arraycopy(nameBytes, 0, pkt, 17, nLen);
            broadcastPacket(pkt, pkt.length);
        } catch (Throwable ignored) {}
    }

    public synchronized void stopEngine() {
        running = false;
        localSpeaking = false;
        if (sendSocket != null) { try { sendSocket.close(); } catch (Throwable ignored) {} sendSocket = null; }
        if (recvSocket != null) { try { recvSocket.close(); } catch (Throwable ignored) {} recvSocket = null; }
        if (txThread != null) { try { txThread.join(300); } catch (InterruptedException ignored) {} txThread = null; }
        if (rxThread != null) { try { rxThread.join(300); } catch (InterruptedException ignored) {} rxThread = null; }
        if (aec != null) { try { aec.release(); } catch (Throwable ignored) {} aec = null; }
        if (ns != null) { try { ns.release(); } catch (Throwable ignored) {} ns = null; }
        if (agc != null) { try { agc.release(); } catch (Throwable ignored) {} agc = null; }
        if (micRecord != null) {
            try { micRecord.stop(); } catch (Throwable ignored) {}
            try { micRecord.release(); } catch (Throwable ignored) {}
            micRecord = null;
        }
        if (speakerTrack != null) {
            try { speakerTrack.stop(); } catch (Throwable ignored) {}
            try { speakerTrack.release(); } catch (Throwable ignored) {}
            speakerTrack = null;
        }
        if (!simpleVoiceChatDetected) {
            applyCommunicationAudioMode(false);
        }
    }

    public void release() {
        stopEngine();
        stateListener = null;
    }

    // G.711 mu-law codec (cuts voice packet size 2x for ultra-low latency)
    private static byte linearToMuLaw(short sample) {
        int sign = (sample >> 8) & 0x80;
        if (sign != 0) sample = (short) -sample;
        if (sample > 32635) sample = 32635;
        sample = (short) (sample + 0x84);
        int exp = 7;
        for (int expMask = 0x4000; (sample & expMask) == 0 && exp > 0; exp--, expMask >>= 1) {}
        int mant = (sample >> (exp + 3)) & 0x0F;
        return (byte) ~(sign | (exp << 4) | mant);
    }

    private static short muLawToLinear(byte ulaw) {
        int u = ~ulaw;
        int t = ((u & 0x0F) << 3) + 0x84;
        t <<= (u & 0x70) >> 4;
        return (short) ((u & 0x80) != 0 ? (0x84 - t) : (t - 0x84));
    }
}
