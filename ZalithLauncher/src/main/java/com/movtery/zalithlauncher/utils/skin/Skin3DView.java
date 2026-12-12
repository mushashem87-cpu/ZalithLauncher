package com.movtery.zalithlauncher.utils.skin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Lightweight interactive 3D Minecraft skin renderer using software 3D projection.
 * Supports touch-drag 360-degree yaw rotation and pitch tilt with crisp pixel-art textures.
 */
public class Skin3DView extends View {
    private Bitmap skin;
    private float yawDeg = 28f;
    private float pitchDeg = -12f;
    private float lastX, lastY;
    private final Paint bmpPaint = new Paint();
    private final Paint bgPaint = new Paint();
    private final List<Face> faces = new ArrayList<>();

    private static class Face {
        float[] x = new float[4];
        float[] y = new float[4];
        float avgZ;
        Bitmap tex;
        boolean mirror;
        float shade;
    }

    public Skin3DView(Context context) {
        super(context);
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bgPaint.setColor(0xFF101218);
    }

    public void setSkin(Bitmap bmp) {
        this.skin = bmp;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getX();
                lastY = event.getY();
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - lastX;
                float dy = event.getY() - lastY;
                yawDeg += dx * 0.7f;
                pitchDeg = Math.max(-45f, Math.min(45f, pitchDeg - dy * 0.45f));
                lastX = event.getX();
                lastY = event.getY();
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        canvas.drawRect(0, 0, w, h, bgPaint);
        if (skin == null || w <= 0 || h <= 0) return;

        faces.clear();
        boolean modern = skin.getHeight() >= skin.getWidth();
        float s = skin.getWidth() / 64.0f;

        // Character centered around origin: total height 32 units (-16 to +16)
        // Head: 8x8x8 at y [-16, -8]
        addBox(-4, -16, -4, 8, 8, 8, s, 0, 0, true);
        // Hat: slightly larger 8.6x8.6x8.6
        addBox(-4.3f, -16.3f, -4.3f, 8.6f, 8.6f, 8.6f, s, 32, 0, false);

        // Torso: 8x12x4 at y [-8, +4]
        addBox(-4, -8, -2, 8, 12, 4, s, 16, 16, true);
        if (modern) addBox(-4.2f, -8.2f, -2.2f, 8.4f, 12.4f, 4.4f, s, 16, 32, false);

        // Right Arm (viewer's left): 4x12x4 at x [-8, -4], y [-8, +4]
        addBox(-8, -8, -2, 4, 12, 4, s, 40, 16, true);
        if (modern) addBox(-8.2f, -8.2f, -2.2f, 4.4f, 12.4f, 4.4f, s, 40, 32, false);

        // Left Arm (viewer's right): 4x12x4 at x [+4, +8], y [-8, +4]
        if (modern) {
            addBox(4, -8, -2, 4, 12, 4, s, 32, 48, true);
            addBox(3.8f, -8.2f, -2.2f, 4.4f, 12.4f, 4.4f, s, 48, 48, false);
        } else {
            addBox(4, -8, -2, 4, 12, 4, s, 40, 16, true);
        }

        // Right Leg: 4x12x4 at x [-4, 0], y [+4, +16]
        addBox(-4, 4, -2, 4, 12, 4, s, 0, 16, true);
        if (modern) addBox(-4.2f, 3.8f, -2.2f, 4.4f, 12.4f, 4.4f, s, 0, 32, false);

        // Left Leg: 4x12x4 at x [0, +4], y [+4, +16]
        if (modern) {
            addBox(0, 4, -2, 4, 12, 4, s, 16, 48, true);
            addBox(-0.2f, 3.8f, -2.2f, 4.4f, 12.4f, 4.4f, s, 0, 48, false);
        } else {
            addBox(0, 4, -2, 4, 12, 4, s, 0, 16, true);
        }

        // Sort back-to-front (painter's algorithm)
        Collections.sort(faces, Comparator.comparingDouble(f -> f.avgZ));

        float scale = Math.min(w / 24f, h / 38f);
        float cx = w * 0.5f;
        float cy = h * 0.5f;

        Matrix m = new Matrix();
        Path clip = new Path();
        for (Face f : faces) {
            if (f.tex == null) continue;
            float[] dst = new float[]{
                    cx + f.x[0] * scale, cy + f.y[0] * scale,
                    cx + f.x[1] * scale, cy + f.y[1] * scale,
                    cx + f.x[2] * scale, cy + f.y[2] * scale,
                    cx + f.x[3] * scale, cy + f.y[3] * scale
            };
            // Backface culling (in screen space, keep front-facing)
            float cross = (dst[2] - dst[0]) * (dst[5] - dst[1]) - (dst[3] - dst[1]) * (dst[4] - dst[0]);
            if (cross <= 0) continue;

            float tw = f.tex.getWidth();
            float th = f.tex.getHeight();
            float[] src = new float[]{0, 0, tw, 0, tw, th, 0, th};
            m.setPolyToPoly(src, 0, dst, 0, 4);

            canvas.save();
            clip.reset();
            clip.moveTo(dst[0], dst[1]);
            clip.lineTo(dst[2], dst[3]);
            clip.lineTo(dst[4], dst[5]);
            clip.lineTo(dst[6], dst[7]);
            clip.close();
            canvas.clipPath(clip);
            bmpPaint.setAlpha(Math.round(255 * f.shade));
            canvas.drawBitmap(f.tex, m, bmpPaint);
            canvas.restore();
            f.tex.recycle();
        }
    }

    private void addBox(float bx, float by, float bz, float bw, float bh, float bd,
                        float s, int u, int v, boolean opaqueBase) {
        int texW = Math.max(1, Math.round(bw));
        int texH = Math.max(1, Math.round(bh));
        int texD = Math.max(1, Math.round(bd));
        // Standard MC UV layout for box (u, v) of size (w, h, d):
        // Front:  (u+d, v+d, w, h)
        // Back:   (u+d+w+d, v+d, w, h)
        // Right:  (u, v+d, d, h)
        // Left:   (u+d+w, v+d, d, h)
        // Top:    (u+d, v, w, d)
        // Bottom: (u+d+w, v, w, d)
        float x0 = bx, x1 = bx + bw;
        float y0 = by, y1 = by + bh;
        float z0 = bz, z1 = bz + bd;

        // Front (+Z)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
                crop(s, u + texD, v + texD, texW, texH), 1.0f, opaqueBase);
        // Back (-Z)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
                crop(s, u + texD + texW + texD, v + texD, texW, texH), 0.90f, opaqueBase);
        // Left (+X)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1,
                crop(s, u + texD + texW, v + texD, texD, texH), 0.94f, opaqueBase);
        // Right (-X)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
                crop(s, u, v + texD, texD, texH), 0.94f, opaqueBase);
        // Top (-Y)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1,
                crop(s, u + texD, v, texW, texD), 1.0f, opaqueBase);
        // Bottom (+Y)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
                crop(s, u + texD + texW, v, texW, texD), 0.85f, opaqueBase);
    }

    private void addQuad(float x0, float y0, float z0,
                         float x1, float y1, float z1,
                         float x2, float y2, float z2,
                         float x3, float y3, float z3,
                         Bitmap tex, float shade, boolean opaqueBase) {
        if (tex == null) return;
        double yr = Math.toRadians(yawDeg);
        double pr = Math.toRadians(pitchDeg);
        float cy = (float) Math.cos(yr), sy = (float) Math.sin(yr);
        float cp = (float) Math.cos(pr), sp = (float) Math.sin(pr);

        float[][] pts = {{x0, y0, z0}, {x1, y1, z1}, {x2, y2, z2}, {x3, y3, z3}};
        Face f = new Face();
        f.tex = tex;
        f.shade = shade;
        float zSum = 0;
        for (int i = 0; i < 4; i++) {
            float px = pts[i][0], py = pts[i][1], pz = pts[i][2];
            // Rotate Y (yaw)
            float rx = px * cy + pz * sy;
            float rz = -px * sy + pz * cy;
            // Rotate X (pitch)
            float ry = py * cp - rz * sp;
            float rz2 = py * sp + rz * cp;

            f.x[i] = rx;
            f.y[i] = ry;
            zSum += rz2;
        }
        // Smaller Z is further back in our painter's sort, larger Z is closer to viewer
        f.avgZ = zSum / 4f + (opaqueBase ? 0f : 0.05f);
        faces.add(f);
    }

    private Bitmap crop(float s, int u, int v, int w, int h) {
        try {
            int sx = Math.max(0, Math.round(u * s));
            int sy = Math.max(0, Math.round(v * s));
            int sw = Math.max(1, Math.min(skin.getWidth() - sx, Math.round(w * s)));
            int sh = Math.max(1, Math.min(skin.getHeight() - sy, Math.round(h * s)));
            return Bitmap.createBitmap(skin, sx, sy, sw, sh);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
