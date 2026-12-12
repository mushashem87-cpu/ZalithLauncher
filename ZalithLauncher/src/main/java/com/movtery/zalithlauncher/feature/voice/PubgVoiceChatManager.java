package com.movtery.zalithlauncher.feature.voice;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;

import java.io.File;

/**
 * Audio Enhancement & Mic-in-Recording Controller for Cloud Launcher.
 * - Keeps hardware AcousticEchoCanceler (AEC) + NoiseSuppressor + smart speakerphone routing
 *   active for clear, echo-free audio (including with Simple Voice Chat mod).
 * - Controls mixing the echo-cancelled mic into GameRecorder MP4 videos.
 * - Floating mic HUD & built-in UDP voice chat are removed per user request.
 */
public final class PubgVoiceChatManager {
    public static final int VOICE_OFF = 0;
    public static final int VOICE_SQUAD = 1;
    public static final int VOICE_ALL = 2;
    public static final int MIC_OPEN = 0;
    public static final int MIC_PTT = 1;
    public static final int MIC_MUTED = 2;

    public static final class PeerInfo {
        public final int peerId = 0;
        public final String name = "";
        public final boolean isSelf = true;
        public final boolean speaking = false;
    }

    public int getVoiceMode() { return VOICE_OFF; }
    public void setVoiceMode(int m) {}
    public int getMicMode() { return MIC_MUTED; }
    public void setMicMode(int m) {}
    public boolean isSimpleVoiceChatDetected() { return simpleVoiceChatDetected; }
    public boolean isLocalSpeaking() { return false; }
    public boolean isPttPressed() { return false; }
    public void setPttPressed(boolean p) {}
    public int getActiveSpeakerCount() { return 0; }
    public int getSpkGainPct() { return 100; }
    public void setSpkGainPct(int p) {}
    public int getMicGainPct() { return micGainPct; }
    public void setMicGainPct(int p) { micGainPct = Math.max(20, Math.min(200, p)); }
    public boolean isHudVisible() { return false; }
    public void setHudVisible(boolean v) {}
    public boolean isShortcutMic() { return false; }
    public void setShortcutMic(boolean v) {}
    public boolean isShortcutSpk() { return false; }
    public void setShortcutSpk(boolean v) {}
    public boolean isShortcutPtt() { return false; }
    public void setShortcutPtt(boolean v) {}
    public int getShortcutSizePct() { return 100; }
    public void setShortcutSizePct(int p) {}
    public int getHudAnchor() { return 0; }
    public void setHudAnchor(int a) {}
    public boolean isHudVertical() { return false; }
    public void setHudVertical(boolean v) {}
    public boolean isShowGroupHeads() { return false; }
    public void setShowGroupHeads(boolean v) {}
    public String getRoomCode() { return "SQUAD-1"; }
    public void setRoomCode(String c) {}
    public String getRelayAddr() { return ""; }
    public void setRelayAddr(String a) {}
    public boolean isAecEnabled() { return aecEnabled; }
    public boolean isMixInRecording() { return mixInRecording; }
    public boolean isSvcMicMuted() { return false; }
    public void toggleSvcMicMuted() {}
    public void turnOffAndHideCompletely() {}
    public void showHudAndRestore() {}
    public void startIfReady() {}
    public void setStateListener(Runnable r) {}
    public java.util.List<PeerInfo> getPeersSnapshot() { return java.util.Collections.emptyList(); }

    private static final String PREFS = "cloud_voice";
    private static final String KEY_AEC_ENABLED = "aec_enabled";
    private static final String KEY_MIX_RECORDING = "mix_recording";
    private static final String KEY_MIC_GAIN = "mic_gain";

    private static PubgVoiceChatManager sInstance;

    private final Context context;
    private final SharedPreferences prefs;
    private volatile boolean simpleVoiceChatDetected = false;
    private volatile boolean aecEnabled = true;
    private volatile boolean mixInRecording = true;
    private volatile int micGainPct = 100;

    private PubgVoiceChatManager(Context ctx) {
        this.context = ctx.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.aecEnabled = prefs.getBoolean(KEY_AEC_ENABLED, true);
        this.mixInRecording = prefs.getBoolean(KEY_MIX_RECORDING, true);
        this.micGainPct = prefs.getInt(KEY_MIC_GAIN, 100);
    }

    public static synchronized PubgVoiceChatManager get(Context ctx) {
        if (sInstance == null) {
            sInstance = new PubgVoiceChatManager(ctx);
        }
        return sInstance;
    }

    public void initAudioEnhancementOnly(File gameDir) {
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
        this.aecEnabled = prefs.getBoolean(KEY_AEC_ENABLED, true);
        this.mixInRecording = prefs.getBoolean(KEY_MIX_RECORDING, true);
        if ((found || mixInRecording) && aecEnabled) {
            applyCommunicationAudioMode(true);
        }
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
                    am.setMode(AudioManager.MODE_NORMAL);
                }
            }
        } catch (Throwable ignored) {}
    }

    public static boolean shouldMixMicIntoRecording() {
        PubgVoiceChatManager m = sInstance;
        if (m == null) return false;
        return m.mixInRecording || m.simpleVoiceChatDetected;
    }

    public static int getMicGainForRecording() {
        PubgVoiceChatManager m = sInstance;
        return m == null ? 100 : m.micGainPct;
    }

    public static boolean isAecPreferred() {
        PubgVoiceChatManager m = sInstance;
        return m == null || m.aecEnabled;
    }

    public void setAecEnabled(boolean enabled) {
        this.aecEnabled = enabled;
        prefs.edit().putBoolean(KEY_AEC_ENABLED, enabled).apply();
        applyCommunicationAudioMode(enabled && (simpleVoiceChatDetected || mixInRecording));
    }

    public void setMixInRecording(boolean mix) {
        this.mixInRecording = mix;
        prefs.edit().putBoolean(KEY_MIX_RECORDING, mix).apply();
    }

    public void release() {
        applyCommunicationAudioMode(false);
    }
}
