package com.movtery.zalithlauncher.feature.voice;

import android.app.Activity;
import android.widget.FrameLayout;
import java.io.File;

/** Stub kept for source compatibility; floating mic HUD removed per user request. */
public class PubgMicOverlay {
    public PubgMicOverlay(Activity activity, FrameLayout parent, File gameDir) {
        PubgVoiceChatManager.get(activity).initAudioEnhancementOnly(gameDir);
    }
    public void showPanel() {}
    public void release() {}
}
