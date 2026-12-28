package com.movtery.zalithlauncher.feature.cutscene;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import com.movtery.zalithlauncher.feature.theme.ThemeManager;

/** Native Canvas version of the Cloud Launcher Java setup screen (Java 8 / 17 / 21 / 25). */
public final class JavaSetupCutsceneView extends View {
    private static final String[] LABELS = {"Java 8", "Java 17", "Java 21", "Java 25"};
    private static final long DURATION_MS = 5200L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clipPath = new Path();
    private final Path wavePath = new Path();
    private final int accent;
    private final long startMs;
    private final Runnable onDone;
    private final boolean progressDriven;
    private final float[] runtimeProgress = {-1f, -1f, -1f, -1f};
    private float overallProgress;
    private boolean finished = false;
    private final Runnable finishRunnable = this::finishNow;

    private void finishNow() {
        if (finished) return;
        finished = true;
        if (onDone != null) onDone.run();
    }

    public JavaSetupCutsceneView(Context context, Runnable onDone) {
        this(context, onDone, false);
    }

    /**
     * When progressDriven is true, the screen remains visible until complete() is called
     * and its bars/ring are driven by the real unpack task callbacks.
     */
    public JavaSetupCutsceneView(Context context, Runnable onDone, boolean progressDriven) {
        super(context);
        this.accent = ThemeManager.accent(context);
        this.onDone = onDone;
        this.progressDriven = progressDriven;
        this.startMs = android.os.SystemClock.uptimeMillis();
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    public void setOverallProgress(int percent) {
        overallProgress = Math.max(0, Math.min(100, percent));
        postInvalidateOnAnimation();
    }

    public void setRuntimeProgress(String runtimeName, int percent) {
        if (runtimeName == null) return;
        String value = runtimeName.toLowerCase(java.util.Locale.ROOT);
        int index = value.contains("25") ? 3 : value.contains("21") ? 2
                : value.contains("17") ? 1 : value.contains("8") ? 0 : -1;
        if (index < 0) return;
        runtimeProgress[index] = Math.max(0, Math.min(100, percent));
        postInvalidateOnAnimation();
    }

    public void complete() {
        if (!progressDriven || finished) return;
        overallProgress = 100f;
        for (int i = 0; i < runtimeProgress.length; i++) runtimeProgress[i] = 100f;
        postInvalidateOnAnimation();
        removeCallbacks(finishRunnable);
        postDelayed(finishRunnable, 420L);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(finishRunnable);
        super.onDetachedFromWindow();
    }

    private int scaleColor(int color, float k) {
        int r = Math.min(255, Math.round(Color.red(color) * k));
        int g = Math.min(255, Math.round(Color.green(color) * k));
        int b = Math.min(255, Math.round(Color.blue(color) * k));
        return Color.rgb(r, g, b);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            postInvalidateOnAnimation();
            return;
        }
        long elapsed = android.os.SystemClock.uptimeMillis() - startMs;
        float p = progressDriven
                ? Math.max(0f, Math.min(1f, overallProgress / 100f))
                : Math.min(1f, elapsed / (float) DURATION_MS);
        float t = elapsed / 1000f;
        float s = Math.min(w / 844f, h / 390f);

        canvas.drawColor(0xFF020816);
        paint.setShader(new RadialGradient(w * 0.77f, h * 0.49f, Math.max(w, h) * 0.65f,
                scaleColor(accent, 0.42f), scaleColor(accent, 0.04f), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        canvas.save();
        canvas.translate((w - 844f * s) / 2f, (h - 390f * s) / 2f);
        canvas.scale(s, s);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(26f);
        textPaint.setAlpha(255);
        canvas.drawText("Preparing your launcher", 36f, 52f, textPaint);

        textPaint.setTextSize(12f);
        textPaint.setAlpha(165);
        canvas.drawText("Setting up Java runtimes (8 / 17 / 21 / 25)", 36f, 72f, textPaint);
        textPaint.setAlpha(255);

        float barW = 470f;
        for (int i = 0; i < LABELS.length; i++) {
            float y = 96f + i * 66f;
            float q = runtimeProgress[i] >= 0f
                    ? runtimeProgress[i] / 100f
                    : Math.max(0f, Math.min(1f, p * 4f - i));
            rect.set(36f, y, 36f + barW, y + 52f);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x18FFFFFF);
            canvas.drawRoundRect(rect, 26f, 26f, paint);

            if (q > 0f) {
                canvas.save();
                clipPath.reset();
                clipPath.addRoundRect(rect, 26f, 26f, Path.Direction.CW);
                canvas.clipPath(clipPath);

                float edge = 36f + barW * q;
                wavePath.reset();
                wavePath.moveTo(36f, y);
                for (float j = 0f; j <= 52f; j += 4f) {
                    float wave = q < 1f ? (float) Math.sin(j / 8f + t * 7f) * 5f : 28f;
                    wavePath.lineTo(edge + wave, y + j);
                }
                wavePath.lineTo(36f, y + 52f);
                wavePath.close();

                paint.setShader(new LinearGradient(36f, y, 36f + barW, y,
                        scaleColor(accent, 0.55f), accent, Shader.TileMode.CLAMP));
                canvas.drawPath(wavePath, paint);
                paint.setShader(null);

                paint.setColor(0x33FFFFFF);
                canvas.drawRect(36f, y + 5f, 36f + barW * q, y + 14f, paint);
                canvas.restore();
            }

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f);
            paint.setColor(q > 0f && q < 1f ? accent : 0x55FFFFFF);
            canvas.drawRoundRect(rect, 26f, 26f, paint);
            paint.setStyle(Paint.Style.FILL);

            textPaint.setShadowLayer(6f, 0f, 1f, Color.BLACK);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setTextSize(17f);
            canvas.drawText(LABELS[i], 60f, y + 32f, textPaint);
            textPaint.setTextAlign(Paint.Align.RIGHT);
            textPaint.setTextSize(13f);
            canvas.drawText(q >= 1f ? "Ready" : (q > 0f ? Math.round(q * 100f) + "%" : "Waiting"), 482f, y + 31f, textPaint);
            textPaint.clearShadowLayer();
        }

        // Orbital percentage ring on the right
        float cx = 690f, cy = 200f;
        paint.setStyle(Paint.Style.STROKE);
        int[] ringColors = {accent, scaleColor(accent, 0.7f), 0x66FFFFFF};
        for (int k = 0; k < 3; k++) {
            float rad = 88f + k * 16f;
            float startDeg = t * (k % 2 == 1 ? -1f : 1f) * (70f + k * 25f);
            rect.set(cx - rad, cy - rad, cx + rad, cy + rad);
            paint.setColor(ringColors[k]);
            paint.setStrokeWidth(5f - k * 1.4f);
            canvas.drawArc(rect, startDeg, 240f - k * 45f, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < 24; i++) {
            double ang = i * 2.4 + t * 0.6;
            float rad = 105f + (i * 37 % 55) + (float) Math.sin(t + i) * 8f;
            paint.setColor(accent);
            paint.setAlpha(155);
            canvas.drawRect(cx + (float) Math.cos(ang) * rad, cy + (float) Math.sin(ang) * rad,
                    cx + (float) Math.cos(ang) * rad + 2.5f, cy + (float) Math.sin(ang) * rad + 2.5f, paint);
        }
        paint.setAlpha(255);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(50f);
        canvas.drawText(Math.round(p * 100f) + "%", cx, cy + 18f, textPaint);

        canvas.restore();

        if (!progressDriven && p >= 1f) {
            if (!finished) {
                finished = true;
                if (onDone != null) post(onDone);
            }
            return;
        }
        if (progressDriven && finished) return;
        postInvalidateOnAnimation();
    }
}
