package com.movtery.zalithlauncher.feature.recorder;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Optional voice command listener ("Clip that") using Android SpeechRecognizer.
 * Disabled by default so it never steals the microphone unless the user enables it.
 */
public final class VoiceClipListener {
    private final Context context;
    private final Runnable onClipTriggered;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean active = false;

    public VoiceClipListener(Context context, Runnable onClipTriggered) {
        this.context = context.getApplicationContext();
        this.onClipTriggered = onClipTriggered;
    }

    public void start() {
        if (active) return;
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return;
        active = true;
        main.post(this::beginListening);
    }

    public void stop() {
        active = false;
        main.post(() -> {
            if (recognizer != null) {
                try { recognizer.destroy(); } catch (Throwable ignored) {}
                recognizer = null;
            }
        });
    }

    private void beginListening() {
        if (!active) return;
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context);
                recognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle params) {}
                    @Override public void onBeginningOfSpeech() {}
                    @Override public void onRmsChanged(float rmsdB) {}
                    @Override public void onBufferReceived(byte[] buffer) {}
                    @Override public void onEndOfSpeech() {}
                    @Override public void onPartialResults(Bundle partialResults) {
                        checkMatches(partialResults);
                    }
                    @Override public void onResults(Bundle results) {
                        checkMatches(results);
                        scheduleRestart();
                    }
                    @Override public void onError(int error) {
                        scheduleRestart();
                    }
                    @Override public void onEvent(int eventType, Bundle params) {}
                });
            }
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toString());
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            recognizer.startListening(intent);
        } catch (Throwable ignored) {
            scheduleRestart();
        }
    }

    private void checkMatches(Bundle bundle) {
        if (bundle == null) return;
        ArrayList<String> list = bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (list == null) return;
        for (String phrase : list) {
            String low = phrase.toLowerCase(Locale.US);
            if (low.contains("clip that") || low.contains("save clip")) {
                if (onClipTriggered != null) onClipTriggered.run();
                break;
            }
        }
    }

    private void scheduleRestart() {
        if (!active) return;
        main.postDelayed(this::beginListening, 450);
    }
}
