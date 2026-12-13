package com.movtery.zalithlauncher.feature.recorder;

import android.annotation.SuppressLint;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.media.projection.MediaProjection;
import android.os.Build;

import com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager;

import java.nio.ByteBuffer;

/**
 * Captures game audio (via MediaProjection on Android 10+ when available) and/or
 * microphone/speaker audio into an AAC track inside the video's MediaMuxer.
 */
public final class GameAudioCapturer {
    private static final int SAMPLE_RATE = 44100;
    private static final int CHANNEL_COUNT = 2;
    private static final int BITRATE = 128_000;

    public interface MuxerReadyCheck {
        boolean isMuxerStarted();
    }

    private AudioRecord audioRecord;
    private AudioRecord micRecord;
    private AcousticEchoCanceler micAec;
    private NoiseSuppressor micNs;
    private MediaCodec aacEncoder;
    private Thread thread;
    private volatile boolean running;
    private volatile int audioTrackIndex = -1;

    public boolean isRunning() {
        return running;
    }

    public boolean isTrackAdded() {
        return audioTrackIndex >= 0;
    }

    public boolean start(MediaProjection projection, final MediaMuxer muxer, final Object muxerLock, final MuxerReadyCheck readyCheck) {
        if (muxer == null || muxerLock == null) return false;
        try {
            AudioRecord ar = null;
            int bufSize;

            if (projection != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                AudioPlaybackCaptureConfiguration config = new AudioPlaybackCaptureConfiguration.Builder(projection)
                        .addMatchingUsage(AudioAttributes.USAGE_GAME)
                        .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                        .addMatchingUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .build();

                AudioFormat format = new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                        .build();

                int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT);
                bufSize = Math.max(minBuf * 2, 8192);

                @SuppressLint("MissingPermission")
                AudioRecord playbackAr = new AudioRecord.Builder()
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(bufSize)
                        .setAudioPlaybackCaptureConfig(config)
                        .build();
                if (playbackAr.getState() == AudioRecord.STATE_INITIALIZED) {
                    ar = playbackAr;
                } else {
                    playbackAr.release();
                }
            } else {
                // Fallback when recording directly from game Surface without MediaProjection:
                // record via MIC (captures voice + speaker game sound cleanly when RECORD_AUDIO is granted)
                int micMin = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                if (micMin <= 0) return false;
                int micBuf = Math.max(micMin * 2, 4096);
                bufSize = micBuf * 2; // stereo buffer size for AAC encoder

                int source = PubgVoiceChatManager.isAecPreferred()
                        ? MediaRecorder.AudioSource.VOICE_COMMUNICATION
                        : MediaRecorder.AudioSource.MIC;

                @SuppressLint("MissingPermission")
                AudioRecord mr = new AudioRecord(
                        source,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        micBuf
                );
                if (mr.getState() == AudioRecord.STATE_INITIALIZED) {
                    if (PubgVoiceChatManager.isAecPreferred()) {
                        int sid = mr.getAudioSessionId();
                        try {
                            if (AcousticEchoCanceler.isAvailable()) {
                                micAec = AcousticEchoCanceler.create(sid);
                                if (micAec != null) micAec.setEnabled(true);
                            }
                        } catch (Throwable ignored) {}
                        try {
                            if (NoiseSuppressor.isAvailable()) {
                                micNs = NoiseSuppressor.create(sid);
                                if (micNs != null) micNs.setEnabled(true);
                            }
                        } catch (Throwable ignored) {}
                    }
                    this.micRecord = mr;
                    mr.startRecording();
                } else {
                    mr.release();
                    return false;
                }
            }

            if (ar != null && PubgVoiceChatManager.shouldMixMicIntoRecording()) {
                try {
                    int micMin = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                    int micBuf = Math.max(micMin * 2, 4096);
                    @SuppressLint("MissingPermission")
                    AudioRecord mr = new AudioRecord(
                            PubgVoiceChatManager.isAecPreferred()
                                    ? MediaRecorder.AudioSource.VOICE_COMMUNICATION
                                    : MediaRecorder.AudioSource.MIC,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            micBuf
                    );
                    if (mr.getState() == AudioRecord.STATE_INITIALIZED) {
                        mr.startRecording();
                        this.micRecord = mr;
                    } else {
                        mr.release();
                    }
                } catch (Throwable ignored) {
                }
            }

            MediaFormat encFmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNEL_COUNT);
            encFmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            encFmt.setInteger(MediaFormat.KEY_BIT_RATE, BITRATE);
            encFmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, Math.max(bufSize, 8192));

            MediaCodec enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            enc.configure(encFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            enc.start();

            if (ar != null) {
                ar.startRecording();
                this.audioRecord = ar;
            }
            this.aacEncoder = enc;
            this.running = true;

            final int finalBufSize = bufSize;
            thread = new Thread(() -> pump(muxer, muxerLock, readyCheck, finalBufSize), "CloudRec-Audio");
            thread.start();
            return true;
        } catch (Throwable t) {
            stop();
            return false;
        }
    }

    private void pump(MediaMuxer muxer, Object muxerLock, MuxerReadyCheck readyCheck, int bufSize) {
        byte[] pcm = new byte[bufSize];
        byte[] micMono = new byte[bufSize / 2];
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        long startNs = System.nanoTime();
        while (running) {
            try {
                int read = 0;
                if (audioRecord != null) {
                    read = audioRecord.read(pcm, 0, pcm.length);
                    if (read > 0 && micRecord != null) {
                        int wantMono = read / 2;
                        int mRead = micRecord.read(micMono, 0, Math.min(wantMono, micMono.length));
                        if (mRead > 1) {
                            float gain = PubgVoiceChatManager.getMicGainForRecording() / 100f;
                            int pairs = Math.min(read / 4, mRead / 2);
                            for (int i = 0; i < pairs; i++) {
                                int mIdx = i * 2;
                                short mSample = (short) ((micMono[mIdx] & 0xFF) | (micMono[mIdx + 1] << 8));
                                int mBoost = Math.round(mSample * gain);

                                int gIdx = i * 4;
                                short l = (short) ((pcm[gIdx] & 0xFF) | (pcm[gIdx + 1] << 8));
                                short r = (short) ((pcm[gIdx + 2] & 0xFF) | (pcm[gIdx + 3] << 8));

                                int ml = Math.max(-32768, Math.min(32767, l + mBoost));
                                int mr = Math.max(-32768, Math.min(32767, r + mBoost));

                                pcm[gIdx] = (byte) (ml & 0xFF);
                                pcm[gIdx + 1] = (byte) ((ml >> 8) & 0xFF);
                                pcm[gIdx + 2] = (byte) (mr & 0xFF);
                                pcm[gIdx + 3] = (byte) ((mr >> 8) & 0xFF);
                            }
                        }
                    }
                } else if (micRecord != null) {
                    // Mono-only capture -> expand to stereo PCM
                    int mRead = micRecord.read(micMono, 0, micMono.length);
                    if (mRead > 1) {
                        float gain = Math.max(1.0f, PubgVoiceChatManager.getMicGainForRecording() / 100f);
                        int samples = mRead / 2;
                        for (int i = 0; i < samples; i++) {
                            int mIdx = i * 2;
                            short s = (short) ((micMono[mIdx] & 0xFF) | (micMono[mIdx + 1] << 8));
                            int boosted = Math.max(-32768, Math.min(32767, Math.round(s * gain)));
                            byte lo = (byte) (boosted & 0xFF);
                            byte hi = (byte) ((boosted >> 8) & 0xFF);
                            int gIdx = i * 4;
                            pcm[gIdx] = lo;
                            pcm[gIdx + 1] = hi;
                            pcm[gIdx + 2] = lo;
                            pcm[gIdx + 3] = hi;
                        }
                        read = samples * 4;
                    }
                }

                if (read > 0) {
                    int inIdx = aacEncoder.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer ib = aacEncoder.getInputBuffer(inIdx);
                        if (ib != null) {
                            ib.clear();
                            int put = Math.min(read, ib.remaining());
                            ib.put(pcm, 0, put);
                            long ptsUs = (System.nanoTime() - startNs) / 1000L;
                            aacEncoder.queueInputBuffer(inIdx, 0, put, ptsUs, 0);
                        }
                    }
                }

                int outIdx = aacEncoder.dequeueOutputBuffer(info, 0);
                while (outIdx != MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        synchronized (muxerLock) {
                            if (audioTrackIndex < 0 && !readyCheck.isMuxerStarted()) {
                                audioTrackIndex = muxer.addTrack(aacEncoder.getOutputFormat());
                                muxerLock.notifyAll();
                            }
                        }
                    } else if (outIdx >= 0) {
                        if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && audioTrackIndex >= 0) {
                            ByteBuffer ob = aacEncoder.getOutputBuffer(outIdx);
                            if (ob != null) {
                                synchronized (muxerLock) {
                                    if (readyCheck.isMuxerStarted()) {
                                        muxer.writeSampleData(audioTrackIndex, ob, info);
                                    }
                                }
                            }
                        }
                        aacEncoder.releaseOutputBuffer(outIdx, false);
                    }
                    outIdx = aacEncoder.dequeueOutputBuffer(info, 0);
                }
            } catch (Throwable ignored) {
                break;
            }
        }
    }

    public void stop() {
        running = false;
        if (thread != null) {
            try { thread.join(600); } catch (InterruptedException ignored) {}
            thread = null;
        }
        if (micAec != null) { try { micAec.release(); } catch (Throwable ignored) {} micAec = null; }
        if (micNs != null) { try { micNs.release(); } catch (Throwable ignored) {} micNs = null; }
        if (micRecord != null) {
            try { micRecord.stop(); } catch (Throwable ignored) {}
            try { micRecord.release(); } catch (Throwable ignored) {}
            micRecord = null;
        }
        if (audioRecord != null) {
            try { audioRecord.stop(); } catch (Throwable ignored) {}
            try { audioRecord.release(); } catch (Throwable ignored) {}
            audioRecord = null;
        }
        if (aacEncoder != null) {
            try { aacEncoder.stop(); } catch (Throwable ignored) {}
            try { aacEncoder.release(); } catch (Throwable ignored) {}
            aacEncoder = null;
        }
        audioTrackIndex = -1;
    }
}
