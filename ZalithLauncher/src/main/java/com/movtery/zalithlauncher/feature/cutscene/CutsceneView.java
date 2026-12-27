package com.movtery.zalithlauncher.feature.cutscene;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.nio.ByteBuffer;
import java.util.HashMap;

/** Android back-end of {@link CutsceneScene}. Hardware canvas, no per-frame bitmap allocation. */
final class CutsceneView extends View implements CutsceneScene.Gfx {
    private final Bitmap skin;
    private final int accent;
    private final boolean slim;
    private final Runnable onEnd;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spritePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint pixelPaint = new Paint(); // no filtering: crisp block and skin pixels
    private final Paint gradientPaint = new Paint(Paint.DITHER_FLAG);
    private final Path path = new Path();
    private final Matrix matrix = new Matrix();
    private final Matrix gradientMatrix = new Matrix();
    private final RectF rect = new RectF();
    private final float[] src = new float[8];
    private final HashMap<Long, Bitmap> crops = new HashMap<>();
    private final HashMap<Long, Shader> gradients = new HashMap<>();
    private final Paint auroraPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Bitmap[] sprites = new Bitmap[CutsceneScene.SPRITE_WIDTH.length];
    private final Rect columnSrc = new Rect();
    private final RectF columnDst = new RectF(0, 0, CutsceneScene.AURORA_COLUMN_W, CutsceneScene.AURORA_HEIGHT);
    private Bitmap drape;
    private final Bitmap[] textures = new Bitmap[CutsceneScene.TEX_COUNT];
    private final LightingColorFilter[] shades = new LightingColorFilter[33];
    private Canvas canvas;
    private CutsceneScene scene;
    private float time;
    private long last;
    private boolean ended;

    CutsceneView(Context context, Bitmap skin, int accent, boolean slim, Runnable onEnd) {
        super(context);
        this.skin = skin;
        this.accent = accent;
        this.slim = slim;
        this.onEnd = onEnd;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        pixelPaint.setFilterBitmap(false); // Android 10+ turns filtering on by default
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        try {
            boolean legacy = skin.getHeight() * 2 == skin.getWidth();
            boolean hat = !legacy || hasTransparency(32, 0, 32, 16);
            scene = new CutsceneScene(w, h, accent, slim, legacy, hat);
            releaseDrape(); // it carries the colours of the previous scene
        } catch (Throwable t) {
            finish();
        }
    }

    /** Old 64x32 skins often have a solid hat area that the game ignores. */
    private boolean hasTransparency(int u, int v, int w, int h) {
        int s = skin.getWidth() / 64;
        for (int x = u * s; x < (u + w) * s; x++) {
            for (int y = v * s; y < (v + h) * s; y++) {
                if (Color.alpha(skin.getPixel(x, y)) < 16) return true;
            }
        }
        return false;
    }

    private void finish() {
        if (ended) return;
        ended = true;
        post(onEnd);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (ended || scene == null) return;
        long now = SystemClock.uptimeMillis();
        // clamped step: a hitch or a system dialog pauses the story instead of skipping it
        if (last != 0) time += Math.min(0.05f, (now - last) / 1000f);
        last = now;
        canvas = c;
        try {
            scene.draw(this, time);
        } catch (Throwable t) {
            time = CutsceneScene.DURATION; // never trap the user behind a broken intro
        }
        canvas = null;
        View parent = (View) getParent();
        if (parent != null) parent.setAlpha(CutsceneScene.overlayAlpha(time));
        if (time >= CutsceneScene.DURATION) {
            finish();
        } else {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        ended = true;
        for (Bitmap b : crops.values()) if (b != skin) b.recycle();
        crops.clear();
        recycle(sprites);
        recycle(textures);
        releaseDrape();
    }

    private static void recycle(Bitmap[] bitmaps) {
        for (int i = 0; i < bitmaps.length; i++) {
            if (bitmaps[i] != null) bitmaps[i].recycle();
            bitmaps[i] = null;
        }
    }

    @Override
    public void gradient(float top, float bottom, int colorTop, int colorBottom) {
        if (bottom <= top) return;
        long key = ((long) colorTop << 32) | (colorBottom & 0xFFFFFFFFL);
        Shader shader = gradients.get(key);
        if (shader == null) {
            shader = new LinearGradient(0, 0, 0, 1, colorTop, colorBottom, Shader.TileMode.CLAMP);
            gradients.put(key, shader);
        }
        gradientMatrix.setScale(1, bottom - top);
        gradientMatrix.postTranslate(0, top);
        shader.setLocalMatrix(gradientMatrix);
        gradientPaint.setShader(shader); // set again so the new matrix is picked up
        canvas.drawRect(0, top, getWidth(), bottom, gradientPaint);
    }

    @Override
    public void polygon(float[] xy, int points, int color) {
        if (Color.alpha(color) == 0) return;
        path.rewind();
        path.moveTo(xy[0], xy[1]);
        for (int i = 1; i < points; i++) path.lineTo(xy[i * 2], xy[i * 2 + 1]);
        path.close();
        fill.setColor(color);
        canvas.drawPath(path, fill);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        stroke.setStrokeWidth(Math.max(0.5f, width));
        stroke.setColor(color);
        canvas.drawLine(x1, y1, x2, y2, stroke);
    }

    @Override
    public void circle(float cx, float cy, float radius, float width, int color) {
        stroke.setStrokeWidth(Math.max(0.5f, width));
        stroke.setColor(color);
        canvas.drawCircle(cx, cy, radius, stroke);
    }

    private void releaseDrape() {
        if (drape != null) drape.recycle();
        drape = null;
    }

    @Override
    public void aurora(int column, float[] q, float alpha) {
        if (drape == null) {
            drape = Bitmap.createBitmap(scene.auroraDrape(), CutsceneScene.AURORA_WIDTH,
                    CutsceneScene.AURORA_HEIGHT, Bitmap.Config.ARGB_8888);
        }
        float cw = CutsceneScene.AURORA_COLUMN_W, ch = CutsceneScene.AURORA_HEIGHT;
        src[0] = 0; src[1] = 0; src[2] = cw; src[3] = 0;
        src[4] = cw; src[5] = ch; src[6] = 0; src[7] = ch;
        if (!matrix.setPolyToPoly(src, 0, q, 0, 4)) return;
        int left = 1 + column * CutsceneScene.AURORA_COLUMN_W;
        columnSrc.set(left, 0, left + CutsceneScene.AURORA_COLUMN_W, CutsceneScene.AURORA_HEIGHT);
        auroraPaint.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 255))));
        canvas.save();
        canvas.concat(matrix);
        canvas.drawBitmap(drape, columnSrc, columnDst, auroraPaint); // filtering reads past the column
        canvas.restore();
    }

    private Bitmap sprite(int id) {
        if (sprites[id] == null) {
            Bitmap b = Bitmap.createBitmap(CutsceneScene.SPRITE_WIDTH[id], CutsceneScene.SPRITE_HEIGHT[id],
                    Bitmap.Config.ALPHA_8);
            byte[] alpha = CutsceneScene.spriteAlpha(id);
            int rowBytes = b.getRowBytes(), width = b.getWidth();
            ByteBuffer buffer = ByteBuffer.allocate(rowBytes * b.getHeight());
            for (int y = 0; y < b.getHeight(); y++) {
                buffer.position(y * rowBytes);
                buffer.put(alpha, y * width, width);
            }
            buffer.rewind();
            b.copyPixelsFromBuffer(buffer);
            sprites[id] = b;
        }
        return sprites[id];
    }

    @Override
    public void sprite(int id, float left, float top, float right, float bottom, int color) {
        if (Color.alpha(color) == 0 || right <= left || bottom <= top) return;
        spritePaint.setColor(color);
        rect.set(left, top, right, bottom);
        canvas.drawBitmap(sprite(id), null, rect, spritePaint);
    }

    @Override
    public void block(int texture, float[] q, float shade, float alpha) {
        if (textures[texture] == null) {
            textures[texture] = Bitmap.createBitmap(CutsceneScene.texturePixels(texture, accent),
                    CutsceneScene.TEX_SIZE, CutsceneScene.TEX_SIZE, Bitmap.Config.ARGB_8888);
        }
        mapped(textures[texture], false, q, shade, alpha);
    }

    @Override
    public void skin(int u, int v, int w, int h, boolean mirror, float[] q, float shade, float alpha) {
        long key = ((long) u << 24) | ((long) v << 16) | ((long) w << 8) | h;
        Bitmap tex = crops.get(key);
        if (tex == null) {
            int s = Math.max(1, skin.getWidth() / 64);
            if ((u + w) * s > skin.getWidth() || (v + h) * s > skin.getHeight()) return;
            tex = Bitmap.createBitmap(skin, u * s, v * s, w * s, h * s);
            crops.put(key, tex);
        }
        mapped(tex, mirror, q, shade, alpha);
    }

    /** Draws a bitmap onto a perspective quad. */
    private void mapped(Bitmap tex, boolean mirror, float[] q, float shade, float alpha) {
        float tw = tex.getWidth(), th = tex.getHeight();
        float l = mirror ? tw : 0, r = mirror ? 0 : tw;
        src[0] = l; src[1] = 0; src[2] = r; src[3] = 0;
        src[4] = r; src[5] = th; src[6] = l; src[7] = th;
        if (!matrix.setPolyToPoly(src, 0, q, 0, 4)) return;
        int level = Math.max(0, Math.min(32, Math.round(shade * 32)));
        if (shades[level] == null) {
            int g = Math.min(255, level * 8);
            shades[level] = new LightingColorFilter(Color.rgb(g, g, g), 0);
        }
        pixelPaint.setColorFilter(level == 32 ? null : shades[level]); // no filter at full light
        pixelPaint.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 255))));
        canvas.drawBitmap(tex, matrix, pixelPaint);
    }
}
