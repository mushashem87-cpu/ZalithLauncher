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
import android.media.projection.MediaProjection;
import android.os.Build;

import java.nio.ByteBuffer;

/**
 * Captures internal game audio on Android 10+ via AudioPlaybackCaptureConfiguration
 * without taking the microphone away from voice-chat mods.
 */
public final class GameAudioCapturer {
    private static final int SAMPLE_RATE = 44100;
    private static final int CHANNEL_COUNT = 2;
    private static final int BITRATE = 128000;

    private AudioRecord audioRecord;
    private MediaCodec aacEncoder;
    private volatile boolean running = false;
    private Thread thread;
    private int audioTrackIndex = -1;

    public boolean start(MediaProjection projection, final MediaMuxer muxer, final Object muxerLock) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || projection == null || muxer == null) {
            return false;
        }
        try {
            AudioPlaybackCaptureConfiguration config = new AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .build();

            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build();

            int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT);
            int bufSize = Math.max(minBuf * 2, 8192);

            @SuppressLint("MissingPermission")
            AudioRecord ar = new AudioRecord.Builder()
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufSize)
                    .setAudioPlaybackCaptureConfig(config)
                    .build();
            if (ar.getState() != AudioRecord.STATE_INITIALIZED) {
                ar.release();
                return false;
            }

            MediaFormat encFmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNEL_COUNT);
            encFmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            encFmt.setInteger(MediaFormat.KEY_BIT_RATE, BITRATE);
            encFmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bufSize);

            MediaCodec enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            enc.configure(encFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            enc.start();

            ar.startRecording();
            this.audioRecord = ar;
            this.aacEncoder = enc;
            this.running = true;

            thread = new Thread(() -> pump(muxer, muxerLock, bufSize), "CloudRec-Audio");
            thread.start();
            return true;
        } catch (Throwable t) {
            stop();
            return false;
        }
    }

    private void pump(MediaMuxer muxer, Object muxerLock, int bufSize) {
        byte[] pcm = new byte[bufSize];
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        long startNs = System.nanoTime();
        while (running) {
            try {
                int read = audioRecord.read(pcm, 0, pcm.length);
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
                while (outIdx >= 0) {
                    if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && audioTrackIndex >= 0) {
                        ByteBuffer ob = aacEncoder.getOutputBuffer(outIdx);
                        if (ob != null) {
                            synchronized (muxerLock) {
                                muxer.writeSampleData(audioTrackIndex, ob, info);
                            }
                        }
                    }
                    aacEncoder.releaseOutputBuffer(outIdx, false);
                    outIdx = aacEncoder.dequeueOutputBuffer(info, 0);
                }
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && audioTrackIndex < 0) {
                    synchronized (muxerLock) {
                        audioTrackIndex = muxer.addTrack(aacEncoder.getOutputFormat());
                    }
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
