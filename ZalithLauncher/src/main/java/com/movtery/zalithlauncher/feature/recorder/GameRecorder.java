package com.movtery.zalithlauncher.feature.recorder;

import android.app.ActivityManager;
import android.content.Context;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Cloud Launcher game recorder.
 * Copies ONLY the game surface (no launcher controls / buttons on top of it)
 * and encodes it.
 *
 * Two modes:
 *  - FILE mode (normal recording): encoded video goes straight into an MP4 file.
 *  - REPLAY mode (Instant Replay): encoded video is kept in a RAM ring buffer that holds
 *    only the last N seconds. {@link #saveReplay} writes those seconds to an MP4 file.
 */
public class GameRecorder {

    public interface StopCallback {
        void onStopped(File file, long durationMs, boolean ok);
    }

    public interface SaveCallback {
        void onSaved(File file, boolean ok);
    }

    private static final class Sample {
        final byte[] data;
        final long ptsUs;
        final int flags;

        Sample(byte[] data, long ptsUs, int flags) {
            this.data = data;
            this.ptsUs = ptsUs;
            this.flags = flags;
        }
    }

    private final View source;
    private final File outFile;
    private final int srcWidth;
    private final int srcHeight;
    private final int fps;
    private final long replayWindowMs;
    private final int maxBitrate;
    private final long maxRingBytes;

    private int encWidth;
    private int encHeight;

    private MediaCodec codec;
    private Surface inputSurface;
    private MediaMuxer muxer;
    private final Object muxerLock = new Object();
    private GameAudioCapturer audioCapturer;
    private volatile int trackIndex = -1;
    private volatile boolean muxerStarted = false;

    private HandlerThread captureThread;
    private Handler captureHandler;
    private Thread drainThread;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Bitmap bitmap;
    private Rect dstRect;
    public static native void nativeSetRecorderSurface(Surface surface);
    public static native void nativeClearRecorderSurface();
    public static native boolean nativeIsZeroCopyActive();
    public static native int nativeGetRecorderFrameCount();

    private static boolean safeIsZeroCopyActive() {
        try {
            return nativeIsZeroCopyActive();
        } catch (Throwable t) {
            return false;
        }
    }

    private static int safeGetZeroCopyFrameCount() {
        try {
            return Math.max(0, nativeGetRecorderFrameCount());
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private volatile boolean zeroCopyAttached = false;
    private boolean zeroCopyEnabled = true;
    private boolean audioCaptureEnabled = false;
    private boolean preferHevc = false;
    private final java.util.concurrent.atomic.AtomicBoolean uiCopyBusy = new java.util.concurrent.atomic.AtomicBoolean(false);
    private volatile boolean running = false;
    private volatile int framesDrawn = 0;
    private long startUptime;
    private long firstPtsUs = -1;
    private final long frameIntervalMs;

    private final Object ringLock = new Object();
    private final ArrayDeque<Sample> ring = new ArrayDeque<>();
    private long ringBytes = 0;
    private volatile MediaFormat ringFormat;

    /**
     * Normal recording to a file.
     */
    public GameRecorder(View source, File outFile, int srcWidth, int srcHeight, int fps) {
        this(source, outFile, srcWidth, srcHeight, fps, 0, 100_000_000);
    }

    private GameRecorder(View source, File outFile, int srcWidth, int srcHeight, int fps,
                         long replayWindowMs, int maxBitrate) {
        this.source = source;
        this.outFile = outFile;
        this.srcWidth = srcWidth;
        this.srcHeight = srcHeight;
        this.fps = fps;
        this.replayWindowMs = replayWindowMs;
        this.maxBitrate = maxBitrate;
        this.maxRingBytes = replayWindowMs > 0 ? resolveReplayMemoryBudget(source) : 0L;
        this.frameIntervalMs = Math.max(1, 1000L / fps);
    }

    /**
     * Instant Replay mode: keeps only the last windowMs milliseconds in RAM.
     */
    public static GameRecorder forReplay(View source, int srcWidth, int srcHeight, int fps, long windowMs) {
        return new GameRecorder(source, null, srcWidth, srcHeight, fps, windowMs, 18_000_000);
    }

    private int customBitrate = 0;       // bits per second, 0 = automatic
    private boolean verticalCrop = false;
    private Bitmap fullBitmap;           // only used for TextureView + vertical crop

    /** Wanted bitrate in bits per second (0 = automatic). Must be called before start(). */
    public void setBitrate(int bitsPerSecond) {
        this.customBitrate = Math.max(0, bitsPerSecond);
    }

    /** Record only the centre 9:16 area of the screen. Must be called before start(). */
    public void setVerticalCrop(boolean vertical) {
        this.verticalCrop = vertical;
    }

    /** Enables the optional microphone/device audio path. Off by default for privacy and lower overhead. */
    public void setAudioCaptureEnabled(boolean enabled) {
        this.audioCaptureEnabled = enabled;
    }

    /** Prefer H.264 when low encoder overhead matters; HEVC is preferred for quality presets. */
    public void setPreferHevc(boolean prefer) {
        this.preferHevc = prefer;
    }

    /** Enables EGL-side GPU framebuffer capture, avoiding a CPU PixelCopy readback. PixelCopy remains the automatic fallback. */
    public void setZeroCopyEnabled(boolean enabled) {
        this.zeroCopyEnabled = enabled;
    }

    /** Centre crop with 9:16 aspect inside a w x h source, or null when no crop is wanted. */
    private Rect computeCrop(int w, int h) {
        if (!verticalCrop || w < 2 || h < 2) return null;
        int cw;
        int ch;
        if (w * 16L >= h * 9L) {
            cw = h * 9 / 16;
            ch = h;
        } else {
            cw = w;
            ch = w * 16 / 9;
        }
        int left = (w - cw) / 2;
        int top = (h - ch) / 2;
        return new Rect(left, top, left + cw, top + ch);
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

    private boolean isReplayMode() {
        return replayWindowMs > 0;
    }

    /** Bound the encoded replay ring to a conservative fraction of device memory. */
    private static long resolveReplayMemoryBudget(View source) {
        final long mb = 1024L * 1024L;
        try {
            Context context = source.getContext();
            ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (manager == null) return 48L * mb;
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            manager.getMemoryInfo(info);
            long total = info.totalMem;
            long baseline = total <= 3L * 1024L * mb ? 40L * mb
                    : total <= 6L * 1024L * mb ? 72L * mb : 112L * mb;
            long availableLimit = Math.max(20L * mb, info.availMem / 4L);
            return Math.max(20L * mb, Math.min(baseline, availableLimit));
        } catch (Throwable ignored) {
            return 48L * mb;
        }
    }

    private static int align(int value, int alignment) {
        if (alignment <= 1) alignment = 2;
        int v = value - (value % alignment);
        return Math.max(v, alignment);
    }

    /** Selects codec order based on the preset, then falls back to the other supported encoder. */
    public void start() throws IOException {
        if (!isReplayMode() && outFile != null) {
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            if (outFile.exists()) outFile.delete();
        }

        String[] mimes = preferHevc
                ? new String[]{MediaFormat.MIMETYPE_VIDEO_HEVC, MediaFormat.MIMETYPE_VIDEO_AVC}
                : new String[]{MediaFormat.MIMETYPE_VIDEO_AVC, MediaFormat.MIMETYPE_VIDEO_HEVC};
        Exception lastError = null;

        for (String mime : mimes) {
            MediaCodec c = null;
            try {
                c = MediaCodec.createEncoderByType(mime);
                MediaCodecInfo.CodecCapabilities caps = c.getCodecInfo().getCapabilitiesForType(mime);
                MediaCodecInfo.VideoCapabilities vc = caps.getVideoCapabilities();

                int targetW = srcWidth;
                int targetH = srcHeight;
                if (customBitrate == 0 && targetW > 1280) {
                    targetH = Math.max(2, (int) Math.round(targetH * (1280.0 / targetW)));
                    targetW = 1280;
                }
                int w = align(targetW, vc.getWidthAlignment());
                int h = align(targetH, vc.getHeightAlignment());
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

                long wanted = customBitrate > 0 ? customBitrate : Math.min(10_000_000L, (long) (w * (long) h * fps * 0.12));
                Range<Integer> br = vc.getBitrateRange();
                long clamped = Math.min(Math.max(wanted, br.getLower()), Math.min(br.getUpper(), maxBitrate));
                int bitrate = (int) clamped;

                MediaFormat format = MediaFormat.createVideoFormat(mime, w, h);
                format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
                format.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
                format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
                format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    format.setInteger(MediaFormat.KEY_PRIORITY, 0);
                    format.setInteger(MediaFormat.KEY_OPERATING_RATE, fps);
                }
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

        if (!isReplayMode()) {
            muxer = new MediaMuxer(outFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            if (audioCaptureEnabled) {
                audioCapturer = new GameAudioCapturer();
                if (!audioCapturer.start(null, muxer, muxerLock, () -> muxerStarted)) {
                    audioCapturer = null;
                }
            }
        }
        bitmap = Bitmap.createBitmap(encWidth, encHeight, Bitmap.Config.ARGB_8888);
        dstRect = new Rect(0, 0, encWidth, encHeight);

        running = true;
        startUptime = SystemClock.uptimeMillis();
        if (zeroCopyEnabled && source instanceof SurfaceView && !verticalCrop && inputSurface != null) {
            try {
                nativeSetRecorderSurface(inputSurface);
                zeroCopyAttached = true;
            } catch (Throwable ignored) {
                zeroCopyAttached = false;
            }
        }

        drainThread = new Thread(this::drainLoop, "CloudRec-Drain");
        drainThread.start();

        captureThread = new HandlerThread("CloudRec-Capture", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        captureThread.start();
        captureHandler = new Handler(captureThread.getLooper());
        captureHandler.post(this::captureFrame);
    }

    private void captureFrame() {
        if (!running) return;
        final long t0 = SystemClock.uptimeMillis();
        if (zeroCopyAttached && safeIsZeroCopyActive()) {
            // EGL swap hook already feeds every rendered frame directly to the encoder.
            // Stop the PixelCopy polling thread instead of waking Java once per frame.
            framesDrawn = Math.max(framesDrawn, safeGetZeroCopyFrameCount());
            if (captureHandler != null) captureHandler.removeCallbacksAndMessages(null);
            if (captureThread != null) captureThread.quitSafely();
            return;
        }

        if (source instanceof SurfaceView) {
            SurfaceView sv = (SurfaceView) source;
            if (sv.getHolder().getSurface().isValid()) {
                try {
                    android.graphics.Rect frame = sv.getHolder().getSurfaceFrame();
                    Rect crop = computeCrop(frame.width(), frame.height());
                    PixelCopy.OnPixelCopyFinishedListener done = result -> {
                        if (result == PixelCopy.SUCCESS) drawFrame();
                        scheduleNext(t0);
                    };
                    if (crop != null) PixelCopy.request(sv, crop, bitmap, done, captureHandler);
                    else PixelCopy.request(sv, bitmap, done, captureHandler);
                    return;
                } catch (IllegalArgumentException ignored) {
                }
            }
            scheduleNext(t0);
        } else if (source instanceof TextureView) {
            if (!uiCopyBusy.compareAndSet(false, true)) {
                scheduleNext(t0);
                return;
            }
            mainHandler.post(() -> {
                boolean ok = false;
                try {
                    TextureView tv = (TextureView) source;
                    if (tv.isAvailable()) {
                        Rect crop = computeCrop(tv.getWidth(), tv.getHeight());
                        if (crop == null) {
                            tv.getBitmap(bitmap);
                        } else {
                            if (fullBitmap == null || fullBitmap.getWidth() != tv.getWidth() || fullBitmap.getHeight() != tv.getHeight()) {
                                fullBitmap = Bitmap.createBitmap(tv.getWidth(), tv.getHeight(), Bitmap.Config.ARGB_8888);
                            }
                            tv.getBitmap(fullBitmap);
                            Canvas c = new Canvas(bitmap);
                            c.drawBitmap(fullBitmap, crop, dstRect, null);
                        }
                        ok = true;
                    }
                } catch (Exception ignored) {
                }
                uiCopyBusy.set(false);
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
                try { if (com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.shouldDrawInVideo()) com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.drawOntoCanvas(canvas, encWidth, encHeight); } catch (Throwable ignored) {}
            } finally {
                s.unlockCanvasAndPost(canvas);
            }
            framesDrawn++;
        } catch (Exception ignored) {
        }
    }

    private void addToRing(Sample s) {
        synchronized (ringLock) {
            ring.addLast(s);
            ringBytes += s.data.length;
            long keepUs = (replayWindowMs + 3000L) * 1000L;
            while (ring.size() > 1 && s.ptsUs - ring.peekFirst().ptsUs > keepUs) {
                ringBytes -= ring.pollFirst().data.length;
            }
            while (ringBytes > maxRingBytes && ring.size() > 1) {
                ringBytes -= ring.pollFirst().data.length;
            }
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
                    if (isReplayMode()) {
                        ringFormat = codec.getOutputFormat();
                    } else {
                        synchronized (muxerLock) {
                            trackIndex = muxer.addTrack(codec.getOutputFormat());
                            if (audioCapturer != null && audioCapturer.isRunning() && !audioCapturer.isTrackAdded()) {
                                muxerLock.wait(350);
                            }
                            muxer.start();
                            muxerStarted = true;
                            muxerLock.notifyAll();
                        }
                    }
                } catch (Exception e) {
                    break;
                }
                continue;
            }
            if (idx < 0) continue;

            ByteBuffer buf = codec.getOutputBuffer(idx);
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0;
            if (info.size > 0 && buf != null) {
                if (isReplayMode()) {
                    if (ringFormat != null) {
                        byte[] data = new byte[info.size];
                        buf.position(info.offset);
                        buf.limit(info.offset + info.size);
                        buf.get(data);
                        addToRing(new Sample(data, info.presentationTimeUs, info.flags));
                    }
                } else if (muxerStarted) {
                    if (firstPtsUs < 0) firstPtsUs = info.presentationTimeUs;
                    info.presentationTimeUs = Math.max(0, info.presentationTimeUs - firstPtsUs);
                    buf.position(info.offset);
                    buf.limit(info.offset + info.size);
                    try {
                        synchronized (muxerLock) {
                            muxer.writeSampleData(trackIndex, buf, info);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
            codec.releaseOutputBuffer(idx, false);
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
        }
    }

    /**
     * Instant Replay: writes the last seconds held in RAM to an MP4 file.
     * The callback runs on the main thread.
     */
    public void saveReplay(final File out, final SaveCallback callback) {
        saveReplay(out, replayWindowMs, (file, ok, durationMs) -> {
            if (callback != null) callback.onSaved(file, ok);
        });
    }

    /** Same as above but with the look-back length chosen by the caller, and the real saved length reported. */
    public interface SaveLengthCallback {
        void onSaved(File file, boolean ok, long durationMs);
    }

    public void saveReplay(final File out, final long lookBackMs, final SaveLengthCallback callback) {
        if (!isReplayMode() || !running) {
            mainHandler.post(() -> {
                if (callback != null) callback.onSaved(out, false, 0);
            });
            return;
        }
        final MediaFormat fmt = ringFormat;
        final List<Sample> snapshot;
        synchronized (ringLock) {
            snapshot = new ArrayList<>(ring);
        }

        new Thread(() -> {
            boolean ok = false;
            long savedMs = 0;
            MediaMuxer m = null;
            try {
                if (fmt == null || snapshot.isEmpty()) throw new IOException("Nothing buffered yet");

                long lastPts = snapshot.get(snapshot.size() - 1).ptsUs;
                long minPts = lastPts - lookBackMs * 1000L;
                int start = -1;
                for (int i = 0; i < snapshot.size(); i++) {
                    Sample s = snapshot.get(i);
                    if (s.ptsUs >= minPts && (s.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0) {
                        start = i;
                        break;
                    }
                }
                if (start < 0) {
                    for (int i = 0; i < snapshot.size(); i++) {
                        if ((snapshot.get(i).flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0) {
                            start = i;
                            break;
                        }
                    }
                }
                if (start < 0) throw new IOException("No key frame yet");

                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                if (out.exists()) out.delete();

                m = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                int track = m.addTrack(fmt);
                m.start();

                long base = snapshot.get(start).ptsUs;
                MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
                int written = 0;
                for (int i = start; i < snapshot.size(); i++) {
                    Sample s = snapshot.get(i);
                    bi.set(0, s.data.length, Math.max(0, s.ptsUs - base),
                            s.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME);
                    m.writeSampleData(track, ByteBuffer.wrap(s.data), bi);
                    written++;
                }
                m.stop();
                ok = written > 0;
                savedMs = Math.max(0, (lastPts - base) / 1000L);
            } catch (Exception e) {
                ok = false;
            } finally {
                if (m != null) {
                    try {
                        m.release();
                    } catch (Exception ignored) {
                    }
                }
            }
            if (!ok && out.exists()) out.delete();
            final boolean finalOk = ok;
            final long finalMs = savedMs;
            mainHandler.post(() -> {
                if (callback != null) callback.onSaved(out, finalOk, finalMs);
            });
        }, "CloudRec-SaveReplay").start();
    }

    /**
     * Stops recording asynchronously. The callback runs on the main thread (may be null).
     */
    public void stop(final StopCallback callback) {
        if (!running) return;
        running = false;
        if (zeroCopyAttached) {
            framesDrawn = Math.max(framesDrawn, safeGetZeroCopyFrameCount());
            zeroCopyAttached = false;
            try { nativeClearRecorderSurface(); } catch (Throwable ignored) {}
        }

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

                if (audioCapturer != null) {
                    audioCapturer.stop();
                    audioCapturer = null;
                }
                boolean ok = isReplayMode() || (muxerStarted && framesDrawn > 0);
                if (muxer != null) {
                    try {
                        if (muxerStarted) muxer.stop();
                    } catch (Exception e) {
                        ok = false;
                    }
                    try {
                        muxer.release();
                    } catch (Exception ignored) {
                    }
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
                synchronized (ringLock) {
                    ring.clear();
                    ringBytes = 0;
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
