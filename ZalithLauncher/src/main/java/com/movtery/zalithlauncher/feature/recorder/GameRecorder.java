package com.movtery.zalithlauncher.feature.recorder;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Range;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Cloud Launcher game recorder.
 * Copies ONLY the game surface (no launcher controls / buttons on top of it)
 * and encodes it to an MP4 file.
 */
public class GameRecorder {

    public interface StopCallback {
        void onStopped(File file, long durationMs, boolean ok);
    }

    private final View source;
    private final File outFile;
    private final int srcWidth;
    private final int srcHeight;
    private final int fps;

    private int encWidth;
    private int encHeight;

    private MediaCodec codec;
    private Surface inputSurface;
    private MediaMuxer muxer;
    private volatile int trackIndex = -1;
    private volatile boolean muxerStarted = false;

    private HandlerThread captureThread;
    private Handler captureHandler;
    private Thread drainThread;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Bitmap bitmap;
    private Rect dstRect;
    private volatile boolean running = false;
    private volatile int framesDrawn = 0;
    private long startUptime;
    private long firstPtsUs = -1;
    private long frameIntervalMs;

    public GameRecorder(View source, File outFile, int srcWidth, int srcHeight, int fps) {
        this.source = source;
        this.outFile = outFile;
        this.srcWidth = srcWidth;
        this.srcHeight = srcHeight;
        this.fps = fps;
        this.frameIntervalMs = Math.max(1, 1000L / fps);
    }

    public int getEncodedWidth() {
        return encWidth;
    }

    public int getEncodedHeight() {
        return encHeight;
    }

    public boolean isRunning() {
        return running;
    }

    private static int align(int value, int alignment) {
        if (alignment <= 1) alignment = 2;
        int v = value - (value % alignment);
        return Math.max(v, alignment);
    }

    /**
     * Tries HEVC first (better quality for the same bitrate), then H.264.
     */
    public void start() throws IOException {
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        if (outFile.exists()) outFile.delete();

        String[] mimes = {MediaFormat.MIMETYPE_VIDEO_HEVC, MediaFormat.MIMETYPE_VIDEO_AVC};
        Exception lastError = null;

        for (String mime : mimes) {
            MediaCodec c = null;
            try {
                c = MediaCodec.createEncoderByType(mime);
                MediaCodecInfo.CodecCapabilities caps = c.getCodecInfo().getCapabilitiesForType(mime);
                MediaCodecInfo.VideoCapabilities vc = caps.getVideoCapabilities();

                int w = align(srcWidth, vc.getWidthAlignment());
                int h = align(srcHeight, vc.getHeightAlignment());
                int guard = 0;
                while ((!vc.isSizeSupported(w, h) || !vc.areSizeAndRateSupported(w, h, fps)) && guard < 12) {
                    w = align(w * 3 / 4, vc.getWidthAlignment());
                    h = align(h * 3 / 4, vc.getHeightAlignment());
                    guard++;
                }
                if (!vc.isSizeSupported(w, h)) {
                    c.release();
                    continue;
                }

                long wanted = (long) (w * (long) h * fps * 0.25);
                Range<Integer> br = vc.getBitrateRange();
                long clamped = Math.min(Math.max(wanted, br.getLower()), Math.min(br.getUpper(), 100_000_000));
                int bitrate = (int) clamped;

                MediaFormat format = MediaFormat.createVideoFormat(mime, w, h);
                format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
                format.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
                format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
                format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
                MediaCodecInfo.EncoderCapabilities ec = caps.getEncoderCapabilities();
                if (ec != null && ec.isBitrateModeSupported(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)) {
                    format.setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR);
                }

                c.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
                inputSurface = c.createInputSurface();
                c.start();
                codec = c;
                encWidth = w;
                encHeight = h;
                break;
            } catch (Exception e) {
                lastError = e;
                if (c != null) {
                    try {
                        c.release();
                    } catch (Exception ignored) {
                    }
                }
                codec = null;
                inputSurface = null;
            }
        }

        if (codec == null) {
            throw new IOException("No supported video encoder: " + (lastError == null ? "" : lastError.getMessage()));
        }

        muxer = new MediaMuxer(outFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        bitmap = Bitmap.createBitmap(encWidth, encHeight, Bitmap.Config.ARGB_8888);
        dstRect = new Rect(0, 0, encWidth, encHeight);

        running = true;
        startUptime = SystemClock.uptimeMillis();

        drainThread = new Thread(this::drainLoop, "CloudRec-Drain");
        drainThread.start();

        captureThread = new HandlerThread("CloudRec-Capture");
        captureThread.start();
        captureHandler = new Handler(captureThread.getLooper());
        captureHandler.post(this::captureFrame);
    }

    private void captureFrame() {
        if (!running) return;
        final long t0 = SystemClock.uptimeMillis();

        if (source instanceof SurfaceView) {
            SurfaceView sv = (SurfaceView) source;
            if (sv.getHolder().getSurface().isValid()) {
                try {
                    PixelCopy.request(sv, bitmap, result -> {
                        if (result == PixelCopy.SUCCESS) drawFrame();
                        scheduleNext(t0);
                    }, captureHandler);
                    return;
                } catch (IllegalArgumentException ignored) {
                }
            }
            scheduleNext(t0);
        } else if (source instanceof TextureView) {
            mainHandler.post(() -> {
                boolean ok = false;
                try {
                    TextureView tv = (TextureView) source;
                    if (tv.isAvailable()) {
                        tv.getBitmap(bitmap);
                        ok = true;
                    }
                } catch (Exception ignored) {
                }
                final boolean fine = ok;
                if (captureHandler != null) {
                    captureHandler.post(() -> {
                        if (fine) drawFrame();
                        scheduleNext(t0);
                    });
                }
            });
        } else {
            scheduleNext(t0);
        }
    }

    private void scheduleNext(long t0) {
        if (!running) return;
        long delay = Math.max(0, frameIntervalMs - (SystemClock.uptimeMillis() - t0));
        Handler h = captureHandler;
        if (h != null) h.postDelayed(this::captureFrame, delay);
    }

    private void drawFrame() {
        Surface s = inputSurface;
        if (s == null || !running) return;
        try {
            Canvas canvas = s.lockHardwareCanvas();
            try {
                canvas.drawBitmap(bitmap, null, dstRect, null);
            } finally {
                s.unlockCanvasAndPost(canvas);
            }
            framesDrawn++;
        } catch (Exception ignored) {
        }
    }

    private void drainLoop() {
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        long endWaitStart = -1;
        while (true) {
            if (!running) {
                if (endWaitStart < 0) endWaitStart = SystemClock.uptimeMillis();
                else if (SystemClock.uptimeMillis() - endWaitStart > 6000) break;
            }
            int idx;
            try {
                idx = codec.dequeueOutputBuffer(info, 10_000);
            } catch (Exception e) {
                break;
            }
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) continue;
            if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                try {
                    trackIndex = muxer.addTrack(codec.getOutputFormat());
                    muxer.start();
                    muxerStarted = true;
                } catch (Exception e) {
                    break;
                }
                continue;
            }
            if (idx < 0) continue;

            ByteBuffer buf = codec.getOutputBuffer(idx);
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0;
            if (info.size > 0 && muxerStarted && buf != null) {
                if (firstPtsUs < 0) firstPtsUs = info.presentationTimeUs;
                info.presentationTimeUs = Math.max(0, info.presentationTimeUs - firstPtsUs);
                buf.position(info.offset);
                buf.limit(info.offset + info.size);
                try {
                    muxer.writeSampleData(trackIndex, buf, info);
                } catch (Exception ignored) {
                }
            }
            codec.releaseOutputBuffer(idx, false);
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
        }
    }

    /**
     * Stops recording asynchronously. The callback runs on the main thread.
     */
    public void stop(final StopCallback callback) {
        if (!running) return;
        running = false;

        new Thread(() -> {
            try {
                if (captureHandler != null) captureHandler.removeCallbacksAndMessages(null);
                if (captureThread != null) {
                    captureThread.quitSafely();
                    try {
                        captureThread.join(500);
                    } catch (InterruptedException ignored) {
                    }
                }
                try {
                    codec.signalEndOfInputStream();
                } catch (Exception ignored) {
                }
                try {
                    if (drainThread != null) drainThread.join(7000);
                } catch (InterruptedException ignored) {
                }

                boolean ok = muxerStarted && framesDrawn > 0;
                try {
                    if (muxerStarted) muxer.stop();
                } catch (Exception e) {
                    ok = false;
                }
                try {
                    muxer.release();
                } catch (Exception ignored) {
                }
                try {
                    codec.stop();
                } catch (Exception ignored) {
                }
                try {
                    codec.release();
                } catch (Exception ignored) {
                }
                try {
                    if (inputSurface != null) inputSurface.release();
                } catch (Exception ignored) {
                }

                final long duration = SystemClock.uptimeMillis() - startUptime;
                final boolean finalOk = ok;
                mainHandler.post(() -> {
                    if (callback != null) callback.onStopped(outFile, duration, finalOk);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onStopped(outFile, 0, false);
                });
            }
        }, "CloudRec-Stop").start();
    }
}
