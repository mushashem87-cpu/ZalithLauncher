package com.movtery.zalithlauncher.feature.recorder;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.nio.ByteBuffer;

/**
 * Pure Android MediaExtractor + MediaMuxer clip editor supporting fast trim and
 * cinematic slow-motion / speed-ramp (0.25x, 0.5x, 1.0x, 1.5x, 2.0x) without external deps.
 */
public final class VideoEditor {
    public interface Callback {
        void onDone(File outFile, boolean ok, String message);
    }

    private VideoEditor() {
    }

    public static void exportWithSpeed(
            final File src,
            final File dst,
            final float speedMultiplier,
            final long trimStartMs,
            final long trimEndMs,
            final Callback callback
    ) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            String msg = "Export failed";
            MediaExtractor extractor = null;
            MediaMuxer muxer = null;
            try {
                float speed = Math.max(0.25f, Math.min(4.0f, speedMultiplier));
                extractor = new MediaExtractor();
                extractor.setDataSource(src.getAbsolutePath());

                int trackCount = extractor.getTrackCount();
                int videoTrack = -1;
                MediaFormat videoFormat = null;
                for (int i = 0; i < trackCount; i++) {
                    MediaFormat fmt = extractor.getTrackFormat(i);
                    String mime = fmt.getString(MediaFormat.KEY_MIME);
                    if (mime != null && mime.startsWith("video/")) {
                        videoTrack = i;
                        videoFormat = fmt;
                        break;
                    }
                }
                if (videoTrack < 0 || videoFormat == null) {
                    throw new IllegalStateException("No video track found");
                }

                extractor.selectTrack(videoTrack);
                long startUs = Math.max(0L, trimStartMs * 1000L);
                long endUs = trimEndMs > 0 ? trimEndMs * 1000L : Long.MAX_VALUE;
                if (startUs > 0) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                }

                if (dst.exists()) dst.delete();
                muxer = new MediaMuxer(dst.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                int outTrack = muxer.addTrack(videoFormat);
                muxer.start();

                ByteBuffer buffer = ByteBuffer.allocate(1024 * 1024);
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                long basePts = -1L;
                int written = 0;

                while (true) {
                    int size = extractor.readSampleData(buffer, 0);
                    if (size < 0) break;
                    long sampleTime = extractor.getSampleTime();
                    if (sampleTime > endUs) break;
                    if (sampleTime >= startUs) {
                        if (basePts < 0) basePts = sampleTime;
                        long scaledPts = Math.round((sampleTime - basePts) / (double) speed);
                        info.offset = 0;
                        info.size = size;
                        info.presentationTimeUs = Math.max(0L, scaledPts);
                        info.flags = (extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                                ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                        muxer.writeSampleData(outTrack, buffer, info);
                        written++;
                    }
                    extractor.advance();
                }

                muxer.stop();
                ok = written > 0;
                msg = ok ? "Saved " + speed + "x clip" : "No frames written";
            } catch (Throwable t) {
                ok = false;
                msg = t.getMessage() != null ? t.getMessage() : "Export error";
            } finally {
                if (extractor != null) {
                    try { extractor.release(); } catch (Throwable ignored) {}
                }
                if (muxer != null) {
                    try { muxer.release(); } catch (Throwable ignored) {}
                }
            }
            final boolean finalOk = ok;
            final String finalMsg = msg;
            if (!finalOk && dst.exists()) dst.delete();
            main.post(() -> {
                if (callback != null) callback.onDone(dst, finalOk, finalMsg);
            });
        }, "CloudRec-VideoEditor").start();
    }
}
