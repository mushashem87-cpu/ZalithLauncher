package com.movtery.zalithlauncher.feature.cutscene;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

import com.movtery.zalithlauncher.feature.theme.ThemeCardArt;
import com.movtery.zalithlauncher.feature.theme.ThemeManager;

/** Native Canvas version of the legendary 8-themes montage intro cutscene. */
public final class ThemeMontageCutsceneView extends View {
    private static final float TOTAL_SEC = 10.6f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path boltPath = new Path();
    private final RectF cardRect = new RectF();
    private final Rect imgBounds = new Rect();
    private final Drawable[] themeArts;
    private final int count;
    private final int accent;
    private final int curTheme;
    private final long startMs;
    private final Runnable onDone;
    private boolean finished = false;

    public ThemeMontageCutsceneView(Context context, Runnable onDone) {
        super(context);
        this.accent = ThemeManager.accent(context);
        this.curTheme = ThemeManager.getStyle(context);
        this.count = ThemeManager.NAMES.length;
        this.themeArts = new Drawable[count];
        for (int i = 0; i < count; i++) {
            themeArts[i] = ThemeCardArt.load(context, i, ThemeCardArt.SLOT_WELCOME);
        }
        this.onDone = onDone;
        this.startMs = android.os.SystemClock.uptimeMillis();
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        strokePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        strokePaint.setTextAlign(Paint.Align.CENTER);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setColor(Color.BLACK);
    }

    private float rnd(float n) {
        double v = Math.sin(n * 91.7) * 43758.5;
        return (float) (v - Math.floor(v));
    }

    private float ease(float v) {
        float c = Math.max(0f, Math.min(1f, v));
        return 1f - (float) Math.pow(1f - c, 4);
    }

    private void drawWarp(Canvas c, float t, float speed) {
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 160; i++) {
            float a = rnd(i) * 6.283f;
            float z = (rnd(i + 9) + t * speed * (0.5f + rnd(i + 3))) % 1f;
            float r = z * z * 520f;
            float r2 = r + z * 50f * speed;
            paint.setColor(i % 4 == 0 ? Color.WHITE : accent);
            paint.setAlpha(Math.round(z * 255f));
            paint.setStrokeWidth(Math.max(1f, z * 2.5f));
            c.drawLine(422f + (float) Math.cos(a) * r, 195f + (float) Math.sin(a) * r,
                    422f + (float) Math.cos(a) * r2, 195f + (float) Math.sin(a) * r2, paint);
        }
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawBolt(Canvas c, float x1, float y1, float x2, float y2, float seed) {
        boltPath.reset();
        boltPath.moveTo(x1, y1);
        for (int i = 1; i < 10; i++) {
            float q = i / 10f;
            float bx = x1 + (x2 - x1) * q + (rnd(seed + i) - 0.5f) * 42f;
            float by = y1 + (y2 - y1) * q + (rnd(seed + i * 7) - 0.5f) * 42f;
            boltPath.lineTo(bx, by);
        }
        boltPath.lineTo(x2, y2);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(accent);
        paint.setStrokeWidth(2.6f);
        paint.setAlpha(220);
        c.drawPath(boltPath, paint);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawThemeCard(Canvas c, int idx, float w, float h) {
        cardRect.set(-w / 2f, -h / 2f, w / 2f, h / 2f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF02040E);
        c.drawRoundRect(cardRect, 14f, 14f, paint);

        Drawable d = themeArts[idx];
        if (d != null) {
            imgBounds.set(Math.round(-w / 2f), Math.round(-h / 2f), Math.round(w / 2f), Math.round(h / 2f));
            d.setBounds(imgBounds);
            d.draw(c);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(accent);
        paint.setStrokeWidth(3f);
        c.drawRoundRect(cardRect, 14f, 14f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float vw = getWidth();
        float vh = getHeight();
        if (vw <= 0 || vh <= 0) {
            postInvalidateOnAnimation();
            return;
        }
        float t = (android.os.SystemClock.uptimeMillis() - startMs) / 1000f;
        float s = Math.min(vw / 844f, vh / 390f);

        canvas.drawColor(0xFF02030A);
        canvas.save();
        canvas.translate((vw - 844f * s) / 2f, (vh - 390f * s) / 2f);
        canvas.scale(s, s);

        if (t < 1.8f) {
            // Phase 1: Warp rings + lightning charge-up
            drawWarp(canvas, t, 0.25f + t * 0.48f);
            float q = ease(t / 1.8f);
            paint.setStyle(Paint.Style.STROKE);
            for (int k = 0; k < 4; k++) {
                float rad = 20f + k * 34f * q + (float) Math.sin(t * 6f + k) * 4f;
                cardRect.set(422f - rad, 195f - rad, 422f + rad, 195f + rad);
                paint.setColor(k % 2 == 0 ? accent : 0xBBE8F6FF);
                paint.setStrokeWidth(3f);
                canvas.drawArc(cardRect, (float) Math.toDegrees(t * 3f * (k % 2 == 1 ? 1 : -1)), 255f, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            if (t > 1.2f) {
                for (int k = 0; k < 6; k++) {
                    float ang = k * 1.047f + t;
                    drawBolt(canvas, 422f, 195f,
                            422f + (float) Math.cos(ang) * 420f,
                            195f + (float) Math.sin(ang) * 260f,
                            k + (int) (t * 18f));
                }
            }
        } else if (t < 6.6f) {
            // Phase 2: Fast showcase montage of all 8 themes!
            float u = (t - 1.8f) / 0.6f;
            int n = Math.min(count - 1, (int) u);
            int idx = (curTheme + 1 + n) % count;
            float fl = u - n;
            float side = (idx % 2 == 1) ? 1f : -1f;
            drawWarp(canvas, t, 0.7f);

            float q = ease(fl * 2.2f);
            float out = Math.max(0f, fl - 0.8f) * 5f;
            float scale = 1f + fl * 0.08f + out * 0.25f;

            canvas.save();
            canvas.translate(422f + side * (1f - q) * 700f - side * out * 260f, 190f);
            canvas.rotate(side * (1f - q) * 20f - side * 1.5f);
            canvas.scale(scale, scale);
            drawThemeCard(canvas, idx, 512f, 288f);
            canvas.restore();

            String label = ThemeManager.NAMES[idx].toUpperCase();
            float ny = 362f + (1f - q) * 55f;
            strokePaint.setTextSize(38f);
            strokePaint.setStrokeWidth(7f);
            textPaint.setTextSize(38f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText(label, 422f, ny, strokePaint);
            canvas.drawText(label, 422f, ny, textPaint);

            drawBolt(canvas, 0f, 30f + rnd(idx) * 80f, 844f, 40f + rnd(idx + 1) * 60f, idx * 31f + (int) (t * 20f));
            if (fl < 0.14f) {
                paint.setColor(accent);
                paint.setAlpha(Math.round((1f - fl / 0.14f) * 180f));
                canvas.drawRect(0, 0, 844f, 390f, paint);
                paint.setAlpha(255);
            }
        } else {
            // Phase 3: All 8 themes orbit -> shockwave + confetti + CLOUD LAUNCHER reveal
            float u = t - 6.6f;
            drawWarp(canvas, t, 0.35f);
            float qOrbit = ease(u / 1.1f);
            float rad = 900f - qOrbit * 560f;
            for (int i = 0; i < count; i++) {
                float ang = i * (6.283f / count) + u * 0.35f;
                canvas.save();
                canvas.translate(422f + (float) Math.cos(ang) * rad * 1.05f,
                        195f + (float) Math.sin(ang) * rad * 0.46f);
                canvas.rotate((float) Math.sin(ang) * 7f);
                drawThemeCard(canvas, i, 128f, 72f);
                canvas.restore();
            }

            paint.setStyle(Paint.Style.STROKE);
            for (int k = 0; k < 3; k++) {
                float sr = (u - 0.65f - k * 0.18f) * 620f;
                if (sr > 0f && sr < 700f) {
                    paint.setColor(accent);
                    paint.setAlpha(Math.round((1f - sr / 700f) * 255f));
                    paint.setStrokeWidth(14f - k * 4f);
                    canvas.drawCircle(422f, 195f, sr, paint);
                }
            }
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);

            if (u > 0.65f) {
                for (int i = 0; i < 110; i++) {
                    float ang = rnd(i) * 6.283f;
                    float dist = (u - 0.65f) * (90f + rnd(i + 5) * 340f);
                    float y = 195f + (float) Math.sin(ang) * dist + (u - 0.65f) * (u - 0.65f) * 60f;
                    paint.setColor(i % 3 == 0 ? Color.WHITE : accent);
                    paint.setAlpha(Math.max(0, Math.round((1f - (u - 0.65f) / 2.2f) * 255f)));
                    canvas.drawRect(422f + (float) Math.cos(ang) * dist - 3f, y - 2f,
                            422f + (float) Math.cos(ang) * dist + 4f, y + 2f, paint);
                }
                paint.setAlpha(255);
            }

            float qText = ease((u - 0.65f) * 1.9f);
            if (qText > 0f) {
                canvas.save();
                canvas.translate(422f, 206f);
                float ts = 1f + (1f - qText) * 0.8f;
                canvas.scale(ts, ts);
                strokePaint.setTextSize(50f);
                strokePaint.setStrokeWidth(9f);
                strokePaint.setAlpha(Math.round(qText * 255f));
                textPaint.setTextSize(50f);
                textPaint.setColor(Color.WHITE);
                textPaint.setAlpha(Math.round(qText * 255f));
                canvas.drawText("CLOUD LAUNCHER", 0f, 0f, strokePaint);
                canvas.drawText("CLOUD LAUNCHER", 0f, 0f, textPaint);
                canvas.restore();
            }

            float qSub = ease(u - 1.3f);
            if (qSub > 0f) {
                textPaint.setTextSize(15f);
                textPaint.setAlpha(Math.round(qSub * 255f));
                canvas.drawText("W E L C O M E", 422f, 150f, textPaint);
                textPaint.setAlpha(255);
            }

            if (u > 0.60f && u < 0.98f) {
                paint.setColor(Color.WHITE);
                paint.setAlpha(Math.round((1f - (u - 0.60f) / 0.38f) * 220f));
                canvas.drawRect(0, 0, 844f, 390f, paint);
                paint.setAlpha(255);
            }

            if (u > 3.4f) {
                paint.setColor(Color.BLACK);
                paint.setAlpha(Math.min(255, Math.round((u - 3.4f) / 0.6f * 255f)));
                canvas.drawRect(0, 0, 844f, 390f, paint);
                paint.setAlpha(255);
            }
        }

        canvas.restore();

        if (t >= TOTAL_SEC) {
            if (!finished) {
                finished = true;
                post(onDone);
            }
            return;
        }
        postInvalidateOnAnimation();
    }
}
