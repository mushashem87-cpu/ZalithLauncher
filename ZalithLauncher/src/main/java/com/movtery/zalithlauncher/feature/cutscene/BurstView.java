package com.movtery.zalithlauncher.feature.cutscene;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

/** Spinning rings and sparks in the theme colour. Draws only; never takes touches. */
public final class BurstView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final int accent;
    private final long duration;
    private long start;
    private String theme = "";

    public BurstView(Context context, int accent, long duration) {
        super(context);
        this.accent = accent | 0xFF000000;
        this.duration = duration;
        String[] ids = com.movtery.zalithlauncher.feature.theme.ThemePackageManager.idsForThemes();
        int style = com.movtery.zalithlauncher.feature.theme.ThemeManager.getStyle(context);
        if (style >= 0 && style < ids.length) theme = ids[style];
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Shows the burst over the whole screen and removes it when it ends. */
    public static void show(Activity activity, int accent, long duration) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        BurstView view = new BurstView(activity, accent, duration);
        view.setElevation(90 * activity.getResources().getDisplayMetrics().density);
        content.addView(view, new ViewGroup.LayoutParams(-1, -1));
        view.postDelayed(() -> content.removeView(view), duration);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (start == 0) start = SystemClock.uptimeMillis();
        float t = Math.min(1f, (SystemClock.uptimeMillis() - start) / (float) duration);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float reach = (float) Math.hypot(cx, cy);
        int fade = Math.round(255 * (1 - t));
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 10; i++) {
            float p = (i / 10f + t) % 1f;
            float r = p * p * reach;
            paint.setColor(i % 3 == 0 ? 0xFFFFFFFF : accent);
            paint.setAlpha(fade);
            paint.setStrokeWidth(2f + p * 14f);
            oval.set(cx - r, cy - r, cx + r, cy + r);
            canvas.drawArc(oval, i * 37f + (i % 2 == 0 ? 360f : -360f) * t, 220f, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        paint.setAlpha(fade);
        for (int i = 0; i < 60; i++) {
            double a = i * 2.39996;
            float d = t * reach * (0.35f + (i % 13) / 16f);
            float x = cx + (float) Math.cos(a) * d, y = cy + (float) Math.sin(a) * d, s = 2f + i % 5;
            paint.setStrokeWidth(s);
            switch (theme) {
                case "sukuna": // slashes
                    canvas.drawLine(x - s * 9, y + s * 9, x + s * 9, y - s * 9, paint);
                    break;
                case "killua":
                case "raiden": // lightning
                    canvas.drawLine(x, y, x + s * 4, y + s * 5, paint);
                    canvas.drawLine(x + s * 4, y + s * 5, x, y + s * 9, paint);
                    break;
                case "2b": // white shards
                    paint.setColor(0xFFFFFFFF);
                    paint.setAlpha(fade);
                    canvas.drawRect(x, y, x + s * 2, y + s * 5, paint);
                    break;
                case "jinwoo": // rising shadows
                    canvas.drawCircle((i * 97f) % getWidth(), getHeight() - ((t * (1 + i % 4) * .5f + i / 60f) % 1f) * getHeight(), s * 2, paint);
                    break;
                case "gojo": // void orbit
                    double o = a + t * 6;
                    canvas.drawCircle(cx + (float) Math.cos(o) * d, cy + (float) Math.sin(o) * d * .4f, s, paint);
                    break;
                case "boa": // drifting petals
                    canvas.drawOval(x, y, x + s * 4, y + s * 2, paint);
                    break;
                default:
                    canvas.drawCircle(x, y, s, paint);
            }
        }
        if (t < 1f) postInvalidateOnAnimation();
    }
}
