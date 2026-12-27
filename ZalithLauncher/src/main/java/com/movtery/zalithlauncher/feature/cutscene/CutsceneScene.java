package com.movtery.zalithlauncher.feature.cutscene;

/**
 * Entry cutscene, pure Java (no Android imports) so the exact same choreography can be rendered
 * and checked on a computer. World units are skin pixels (one block = 16), Y is up, the character
 * stands at the origin and its front is +Z.
 *
 * Shots:
 *   0.0 - 1.5  aurora sky, a glowing star falls from the top to the middle
 *   1.5 - 2.6  low angle on the player standing on the snowy block summit, looking up
 *   2.6 - 4.3  wide shot on reflective block ice, camera circles behind the player, star sinks
 *   4.3 - 5.2  flash and concentric shockwave rings that reveal Home
 *
 * All block textures and sprites are generated here; no game or third party art is used.
 */
public final class CutsceneScene {

    /** Drawing back-end. Colours are ARGB. Quads are x,y pairs in order tl, tr, br, bl. */
    public interface Gfx {
        /** Vertical gradient over the full width from y=top to y=bottom. */
        void gradient(float top, float bottom, int colorTop, int colorBottom);
        void polygon(float[] xy, int points, int color);
        void line(float x1, float y1, float x2, float y2, float width, int color);
        void circle(float cx, float cy, float radius, float width, int color);
        /** One column of the aurora drape ({@link #auroraDrape}), filtered, on a sheared quad. */
        void aurora(int column, float[] xy8, float alpha);
        /** One of the SPRITE_* alpha masks, tinted with color and stretched to the rectangle. */
        void sprite(int id, float left, float top, float right, float bottom, int color);
        /** One of the TEX_* block textures (nearest filtering). shade and alpha are 0..1. */
        void block(int texture, float[] xy8, float shade, float alpha);
        /** Skin rectangle (in 64-wide skin units). */
        void skin(int u, int v, int w, int h, boolean mirror, float[] xy8, float shade, float alpha);
    }

    public static final float T_LOW = 1.5f, T_WIDE = 2.6f, T_IMPACT = 4.3f, T_COVERED = 4.66f,
            DURATION = 5.2f;

    // ---------------------------------------------------------------- generated art

    public static final int SPRITE_GLOW = 0;
    public static final int[] SPRITE_WIDTH = {64};
    public static final int[] SPRITE_HEIGHT = {64};

    /**
     * The drape goes once around the sky as AURORA_COLUMNS columns of one bitmap. The bitmap has
     * one extra wrapped pixel on each side, so filtering never shows a seam between columns.
     */
    public static final int AURORA_COLUMNS = 160, AURORA_COLUMN_W = 8, AURORA_HEIGHT = 128;
    public static final int AURORA_WIDTH = AURORA_COLUMNS * AURORA_COLUMN_W + 2;

    public static final int TEX_SIZE = 16;
    public static final int TEX_SNOW = 0, TEX_ICE = 1, TEX_PACKED_ICE = 2, TEX_STONE = 3,
            TEX_DEEP_STONE = 4, TEX_SNOW_SIDE = 5, TEX_COUNT = 6;

    /** Alpha values (0..255) of a sprite, row by row. */
    public static byte[] spriteAlpha(int id) {
        int w = SPRITE_WIDTH[id], h = SPRITE_HEIGHT[id];
        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float nx = (x + 0.5f) / w * 2 - 1, ny = (y + 0.5f) / h * 2 - 1;
                float f = clamp(1 - (float) Math.sqrt(nx * nx + ny * ny));
                out[y * w + x] = (byte) Math.round(clamp(f * f * (0.55f + 0.45f * f)) * 255);
            }
        }
        return out;
    }

    /**
     * ARGB pixels of the aurora drape: thin vertical rays, polar green hem, theme coloured tail.
     * Built once, so each frame only stretches columns of it.
     */
    public int[] auroraDrape() {
        int[] out = new int[AURORA_WIDTH * AURORA_HEIGHT];
        int around = AURORA_COLUMNS * AURORA_COLUMN_W;
        int bright = mix(auroraLow, 0xFFFFFFFF, 0.22f);
        for (int x = 0; x < AURORA_WIDTH; x++) {
            float u = 6.2832f * (Math.floorMod(x - 1, around) + 0.5f) / around;
            float ray = 0.48f + 0.24f * sin(u * 67) + 0.13f * sin(u * 31 + 1.3f)
                    + 0.20f * sin(u * 149 + sin(u * 23) * 2f); // fine threads
            ray = clamp(ray * ray * 1.15f);
            float tail = (0.80f + 0.45f * ray) / 1.25f; // share of the tile this column uses
            for (int y = 0; y < AURORA_HEIGHT; y++) {
                float v = 1 - (y + 0.5f) / AURORA_HEIGHT; // 0 at the hem, 1 at the top
                float high = curtain(v, 0.30f * tail / 1.85f, tail) * (0.36f + 0.34f * ray);
                float low = curtain(v, 0, tail / 1.85f) * (0.50f + 0.62f * ray);
                float thread = ray > 0.14f ? curtain(v, 0.006f, 0.72f * tail / 1.85f) * (ray - 0.12f) : 0;
                // stack the three layers with the usual "over" rule
                float a = high;
                float lowAlpha = clamp(low), threadAlpha = clamp(thread);
                float highLeft = a * (1 - lowAlpha);
                a = lowAlpha + highLeft;
                int color = a > 0 ? mix(auroraHigh, auroraLow, lowAlpha / a) : auroraHigh;
                float underLeft = a * (1 - threadAlpha);
                a = threadAlpha + underLeft;
                if (a > 0) color = mix(color, bright, threadAlpha / a);
                out[y * AURORA_WIDTH + x] = alpha(color, a);
            }
        }
        return out;
    }

    /** Vertical brightness of a drape layer: soft hem at {@code from}, long fade up to {@code to}. */
    private static float curtain(float v, float from, float to) {
        float p = (v - from) / (to - from);
        if (p <= 0 || p >= 1) return 0;
        float down = 1 - p; // 1 at the hem, 0 at the top
        return down > 0.84f ? smooth(clamp(p / 0.16f)) * 0.7628f
                : (float) Math.pow(down, 1.55);
    }

    /** ARGB pixels of a 16x16 block texture, lightly tinted towards the theme accent. */
    public static int[] texturePixels(int id, int accent) {
        int[] out = new int[TEX_SIZE * TEX_SIZE];
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int kind = id;
                if (id == TEX_SNOW_SIDE) {
                    int drip = 4 + (int) (hash(x, 3, 91) * 3);
                    kind = y < drip ? TEX_SNOW : TEX_STONE;
                }
                out[y * TEX_SIZE + x] = mix(texel(kind, x, y), accent, kind == TEX_SNOW ? 0.14f : 0.30f);
            }
        }
        return out;
    }

    private static int texel(int kind, int x, int y) {
        float n = hash(x, y, kind * 17 + 1);
        boolean edge = x == 0 || y == 0;
        if (kind == TEX_SNOW) {
            int c = n > 0.84f ? 0xFFD6E6FA : n > 0.45f ? 0xFFF0F7FF : 0xFFFFFFFF;
            return x == TEX_SIZE - 1 || y == TEX_SIZE - 1 ? mix(c, 0xFF8FAEDA, 0.45f) : c;
        }
        if (kind == TEX_ICE || kind == TEX_PACKED_ICE) {
            int base = kind == TEX_ICE ? 0xFF5FA8DC : 0xFF4C8CC6;
            int c = mix(base, n > 0.5f ? 0xFF7CC0EC : 0xFF4F96D0, Math.abs(n - 0.5f) * 0.7f);
            int d = (x + y * 2) % 23;
            if ((d < 2 && y > 2 && y < 13) || (y == 11 && x > 8 && x < 14)) c = mix(c, 0xFFCFEBFF, 0.30f);
            return edge ? mix(c, 0xFFB9E2FF, 0.11f) : c;
        }
        int base = kind == TEX_STONE ? 0xFF6D7C9C : 0xFF404C6A;
        float patch = hash(x / 3, y / 2, kind * 29 + 5);
        int c = mix(base, patch > 0.5f ? 0xFF8A97AE : 0xFF2C3447, Math.abs(patch - 0.5f) * 0.65f);
        if (n > 0.86f) c = mix(c, 0xFFC2CDE0, 0.3f);
        if (n < 0.12f) c = mix(c, 0xFF141926, 0.35f);
        if (x == TEX_SIZE - 1 || y == TEX_SIZE - 1) c = mix(c, 0xFF10162A, 0.30f);
        return c;
    }

    // ---------------------------------------------------------------- state

    private final float w, h, focal;
    private final boolean slim, legacy, hat;

    private final int skyTop, skyMid, skyLow, iceFar, iceMid, iceNear, auroraLow, auroraHigh,
            glowColor, ringColor, flashColor, snowCap, ridgeFar, ridgeNear;

    public CutsceneScene(float width, float height, int accent, boolean slim, boolean legacy, boolean hat) {
        this.w = width;
        this.h = height;
        this.focal = Math.min(height * 1.45f, width * 0.9f);
        this.slim = slim;
        this.legacy = legacy;
        this.hat = hat;
        int a = accent | 0xFF000000;
        skyTop = mix(0xFF02050F, a, 0.12f);
        skyMid = mix(0xFF050E20, a, 0.22f);
        skyLow = mix(0xFF091B36, a, 0.34f);
        iceFar = mix(0xFF9BDDF6, a, 0.45f);
        iceMid = mix(0xFF4596CC, a, 0.52f);
        iceNear = mix(0xFF1C4F86, a, 0.55f);
        // Lower hem stays polar green/teal, the tall tail takes the theme colour.
        auroraLow = mix(0xFF3DFFAE, a, 0.82f);
        auroraHigh = mix(a, 0xFFFFFFFF, 0.06f);
        glowColor = mix(a, 0xFFFFFFFF, 0.22f);
        // Pale accents would vanish on the white flash, so darken them for the rings.
        float luma = (0.299f * ((a >> 16) & 255) + 0.587f * ((a >> 8) & 255) + 0.114f * (a & 255)) / 255f;
        ringColor = luma > 0.62f ? mix(a, 0xFF35507A, 0.55f) : a;
        flashColor = mix(0xFFFFFFFF, a, 0.22f);
        snowCap = mix(0xFF9FBBDD, a, 0.40f);
        ridgeFar = mix(0xFF1D3760, a, 0.48f);
        ridgeNear = mix(0xFF0A1530, a, 0.30f);
        buildPeak();
        buildMounds();
    }

    // ---------------------------------------------------------------- math helpers

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static float prog(float t, float from, float to) { return clamp((t - from) / (to - from)); }
    private static float smooth(float p) { return p * p * (3 - 2 * p); }
    private static float lerp(float a, float b, float p) { return a + (b - a) * p; }
    private static float sin(float v) { return (float) Math.sin(v); }
    private static float cos(float v) { return (float) Math.cos(v); }
    private static float rnd(int i, int salt) {
        double s = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
        return (float) (s - Math.floor(s));
    }
    private static float hash(int x, int y, int salt) {
        int n = x * 374761393 + y * 668265263 + salt * 1442695041;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65536f;
    }
    private static int alpha(int color, float a) {
        return (Math.round(clamp(a) * 255) << 24) | (color & 0xFFFFFF);
    }
    private static int mix(int a, int b, float p) {
        int r = (int) lerp((a >> 16) & 255, (b >> 16) & 255, p);
        int g = (int) lerp((a >> 8) & 255, (b >> 8) & 255, p);
        int bl = (int) lerp(a & 255, b & 255, p);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static float track(float[] times, float[] values, float t) {
        if (t <= times[0]) return values[0];
        for (int i = 1; i < times.length; i++) {
            if (t <= times[i]) return lerp(values[i - 1], values[i], smooth(prog(t, times[i - 1], times[i])));
        }
        return values[values.length - 1];
    }

    // ---------------------------------------------------------------- camera

    private static final float NEAR = 4f;
    private float eyeX, eyeY, eyeZ, camYaw, camPitch;
    private float rightX, rightZ, upX, upY, upZ, fwdX, fwdY, fwdZ;
    private final float[] pr = new float[3]; // screen x, screen y, depth

    private static final float[] ORBIT_T = {2.6f, 2.85f, 3.15f, 3.5f};
    private static final float[] ORBIT_DEG = {12f, 46f, 122f, 180f};

    private void camera(float t) {
        if (t < T_LOW) {
            eyeX = 0; eyeY = 58; eyeZ = 0;
            camYaw = 0;
            camPitch = lerp(0.30f, 0.43f, smooth(prog(t, 0, T_LOW)));
        } else if (t < T_WIDE) {
            float p = smooth(prog(t, T_LOW, T_WIDE));
            float orbit = (float) Math.toRadians(lerp(38, 6, p));
            float dist = lerp(104, 82, p);
            float targetY = lerp(5.5f, 8.5f, p);
            eyeX = sin(orbit) * dist;
            eyeY = -15;
            eyeZ = cos(orbit) * dist;
            camYaw = (float) Math.atan2(-eyeX, -eyeZ);
            camPitch = (float) Math.atan2(targetY - eyeY, dist);
        } else {
            float orbit = (float) Math.toRadians(track(ORBIT_T, ORBIT_DEG, t));
            float dist = lerp(108, 100, smooth(prog(t, T_WIDE, 3.4f)));
            float advance = 132 * smooth(prog(t, 3.35f, 4.2f));
            float offset = 0.27f * w / focal * dist; // keeps the player on the left of the frame
            float cx = sin(orbit), cz = cos(orbit);
            eyeX = cos(orbit) * offset + cx * (dist - advance);
            eyeY = 27;
            eyeZ = -sin(orbit) * offset + cz * (dist - advance);
            camYaw = orbit + (float) Math.PI;
            camPitch = lerp(-0.034f, 0f, smooth(prog(t, 3.0f, T_IMPACT)));
        }
        float sy = sin(camYaw), cy = cos(camYaw), sp = sin(camPitch), cp = cos(camPitch);
        fwdX = sy * cp; fwdY = sp; fwdZ = cy * cp;
        rightX = -cy; rightZ = sy;
        upX = -sy * sp; upY = cp; upZ = -cy * sp;
    }

    /** Projects a world point into pr[]. Returns false if behind the camera. */
    private boolean project(float x, float y, float z) {
        float dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
        float depth = dx * fwdX + dy * fwdY + dz * fwdZ;
        if (depth < NEAR) return false;
        float xc = dx * rightX + dz * rightZ;
        float yc = dx * upX + dy * upY + dz * upZ;
        pr[0] = w * 0.5f + focal * xc / depth;
        pr[1] = h * 0.5f - focal * yc / depth;
        pr[2] = depth;
        return true;
    }

    private float horizonY() {
        return h * 0.5f + focal * (float) Math.tan(camPitch);
    }

    /** Screen y of a sky elevation (radians above the horizon). */
    private float skyY(float elevation) {
        float a = Math.max(-1.3f, Math.min(1.3f, camPitch - elevation));
        return h * 0.5f + focal * (float) Math.tan(a);
    }

    // ---------------------------------------------------------------- drawing helpers

    private final float[] poly = new float[16];
    private final float[] quad = new float[8];

    private void rect(Gfx g, float x1, float y1, float x2, float y2, int color) {
        poly[0] = x1; poly[1] = y1; poly[2] = x2; poly[3] = y1;
        poly[4] = x2; poly[5] = y2; poly[6] = x1; poly[7] = y2;
        g.polygon(poly, 4, color);
    }

    private static void glow(Gfx g, float x, float y, float rx, float ry, int color) {
        g.sprite(SPRITE_GLOW, x - rx, y - ry, x + rx, y + ry, color);
    }

    // ---------------------------------------------------------------- sky

    private void sky(Gfx g, float t) {
        float horizon = horizonY();
        float mid = horizon - h * 0.55f;
        if (mid > 0) g.gradient(0, mid, skyTop, skyMid);
        g.gradient(Math.max(0, mid), Math.max(1, horizon), skyMid, skyLow);
        if (horizon < h) rect(g, 0, horizon, w, h, skyLow);
        stars(g, t);
        aurora(g, t);
    }

    private void stars(Gfx g, float t) {
        for (int i = 0; i < 430; i++) {
            float az = rnd(i, 61) * 6.2832f, el = 0.01f + rnd(i, 62) * 1.1f;
            float ce = cos(el), dx = sin(az) * ce, dy = sin(el), dz = cos(az) * ce;
            float depth = dx * fwdX + dy * fwdY + dz * fwdZ;
            if (depth < 0.4f) continue;
            float x = w * 0.5f + focal * (dx * rightX + dz * rightZ) / depth;
            float y = h * 0.5f - focal * (dx * upX + dy * upY + dz * upZ) / depth;
            if (x < 0 || x > w || y < 0 || y > h || y > horizonY()) continue;
            float twinkle = 0.55f + 0.45f * sin(t * (2f + rnd(i, 63) * 4f) + i * 1.7f);
            float r = h * (i % 11 == 0 ? 0.0032f : 0.0017f);
            rect(g, x - r, y - r, x + r, y + r, alpha(0xFFEAF4FF, 0.75f * twinkle));
            if (i % 9 == 0) { // a few cross sparkles
                g.line(x - r * 4, y, x + r * 4, y, r * 0.6f, alpha(0xFFEAF4FF, 0.45f * twinkle));
                g.line(x, y - r * 4, x, y + r * 4, r * 0.6f, alpha(0xFFEAF4FF, 0.45f * twinkle));
            }
        }
    }

    private static final float[] RIBBON_EL = {0.200f, 0.425f, 0.66f};
    private static final float[] RIBBON_AMP = {0.040f, 0.060f, 0.050f};
    private static final float[] RIBBON_HEIGHT = {0.19f, 0.23f, 0.19f};
    private static final float[] RIBBON_ALPHA = {0.96f, 0.90f, 0.60f};
    private static final int[] RIBBON_SHIFT = {0, 57, 111}; // columns, so the ribbons differ

    /** Lower edge of an aurora drape at a given direction. */
    private float hem(int layer, float az, float t) {
        return RIBBON_EL[layer]
                + sin(az * 4 + layer * 2.1f + t * 0.55f) * RIBBON_AMP[layer]
                + sin(az * 9 - layer * 1.3f - t * 0.80f) * RIBBON_AMP[layer] * 0.55f
                + sin(az * 23 + layer + t * 0.60f) * RIBBON_AMP[layer] * 0.16f;
    }

    private void aurora(Gfx g, float t) {
        float step = 6.2832f / AURORA_COLUMNS;
        float half = (float) Math.atan(w * 0.5f / focal) + step * 2;
        for (int layer = 2; layer >= 0; layer--) {
            float drift = t * (layer == 1 ? -0.035f : 0.028f); // the rays slide slowly
            int first = (int) Math.floor((-camYaw - half - drift) / step);
            int last = (int) Math.ceil((-camYaw + half - drift) / step);
            float tall = RIBBON_HEIGHT[layer] * 1.25f * 1.85f;
            // one height per ribbon, so neighbouring columns meet without a seam
            float height = skyY(RIBBON_EL[layer] - 0.022f) - skyY(RIBBON_EL[layer] - 0.022f + tall);
            for (int j = first; j < last; j++) {
                float az0 = -(j * step + drift), az1 = az0 - step; // left and right edge on screen
                float x0 = w * 0.5f + focal * (float) Math.tan(camYaw - az0);
                float x1 = w * 0.5f + focal * (float) Math.tan(camYaw - az1);
                float hem0 = hem(layer, az0, t), hem1 = hem(layer, az1, t);
                float b0 = skyY(hem0 - 0.022f), b1 = skyY(hem1 - 0.022f);
                if (Math.max(b0, b1) < 0 || Math.min(b0, b1) - height > h) continue;
                quad[0] = x0; quad[1] = b0 - height; quad[2] = x1; quad[3] = b1 - height;
                quad[4] = x1; quad[5] = b1; quad[6] = x0; quad[7] = b0;
                float patch = 0.80f + 0.20f * sin((az0 + az1) * 1.5f + layer * 1.9f - t * 0.6f);
                int column = Math.floorMod(j + RIBBON_SHIFT[layer], AURORA_COLUMNS);
                g.aurora(column, quad, RIBBON_ALPHA[layer] * patch);
            }
        }
    }

    /**
     * Distant mountains made of square steps, with a gap where the star sets. The valley pass
     * draws one darker range lower down, seen from the summit.
     */
    private void ridges(Gfx g, float sink, boolean valley) {
        for (int layer = valley ? 1 : 0; layer < 2; layer++) {
            int bins = layer == 0 ? 300 : 240;
            float step = 6.2832f / bins;
            float half = (float) Math.atan(w * 0.5f / focal) + step * 2;
            int first = (int) Math.floor((camYaw - half) / step);
            int last = (int) Math.ceil((camYaw + half) / step);
            float unit = step * 0.80f;
            float seed = valley ? 2.6f : layer * 1.7f + 0.4f;
            int rock = valley ? mix(ridgeNear, skyTop, 0.35f) : layer == 0 ? ridgeFar : ridgeNear;
            int snow = mix(rock, snowCap, layer == 0 ? 0.55f : 0.34f);
            int shadow = mix(rock, snowCap, layer == 0 ? 0.26f : 0.15f);
            for (int k = first; k <= last; k++) {
                float az = k * step;
                float big = 1 - Math.abs(sin(az * 4 + seed));
                float small = 1 - Math.abs(sin(az * 11 + seed * 2.3f));
                float height = valley ? 0.008f + 0.070f * big * big + 0.030f * small
                        : layer == 0 ? 0.012f + 0.105f * big * big + 0.036f * small
                        : 0.004f + 0.050f * big * big + 0.022f * small;
                float fromStar = (float) Math.abs(Math.atan2(sin(az), cos(az)));
                height *= 0.14f + 0.86f * clamp((fromStar - 0.10f) / 0.45f);
                int blocks = Math.round(height / unit);
                if (blocks <= 0) continue;
                float xa = w * 0.5f + focal * (float) Math.tan(camYaw - az - step * 0.5f);
                float xb = w * 0.5f + focal * (float) Math.tan(camYaw - az + step * 0.5f);
                float x0 = Math.min(xa, xb) - 0.5f, x1 = Math.max(xa, xb) + 0.5f;
                float top = skyY(sink + blocks * unit), base = skyY(sink - 0.004f);
                if (top > h) continue;
                rect(g, x0, top, x1, base, rock);
                if (valley || blocks < 5) continue;
                int cap = Math.min(4, (blocks - 3) / 2 + (hash(k, layer, 77) > 0.6f ? 1 : 0));
                float capEnd = skyY(sink + (blocks - cap) * unit);
                rect(g, x0, top, x1, capEnd, snow);
                if (hash(k, layer, 78) > 0.35f) {
                    rect(g, x0, capEnd, x1, skyY(sink + (blocks - cap - 1) * unit), shadow);
                }
            }
        }
    }

    // ---------------------------------------------------------------- blocks

    /** A patch of the voxel world: one column of blocks per cell. */
    private static final class Terrain {
        static final int EMPTY = -1000;
        final int minX, minZ, nx, nz, floor;
        final int[] level, order;
        final float[] key;

        Terrain(int minX, int minZ, int nx, int nz, int floor) {
            this.minX = minX; this.minZ = minZ; this.nx = nx; this.nz = nz; this.floor = floor;
            level = new int[nx * nz];
            order = new int[nx * nz];
            key = new float[nx * nz];
            for (int i = 0; i < level.length; i++) level[i] = EMPTY;
        }

        int at(int ix, int iz) {
            int x = ix - minX, z = iz - minZ;
            return x < 0 || z < 0 || x >= nx || z >= nz ? EMPTY : level[z * nx + x];
        }

        void set(int ix, int iz, int value) {
            level[(iz - minZ) * nx + ix - minX] = value;
        }
    }

    private Terrain peak, mounds;

    /** Stepped summit: the player stands on level 0, every ring further out is lower. */
    private void buildPeak() {
        peak = new Terrain(-16, -18, 33, 24, -8);
        for (int iz = -6; iz <= 5; iz++) {
            for (int ix = -9; ix <= 9; ix++) {
                int dx = ix < 0 ? -ix : Math.max(0, ix - 1); // blocks (0,0) and (1,0) are the summit
                int dz = Math.abs(iz);
                int d = Math.max(dx, dz) + (dx > 0 && dz > 0 ? 1 : 0);
                int level = -d;
                if (d > 1 && hash(ix, iz, 7) > 0.62f) level--;
                if (iz <= -2 && (ix == -4 || ix == 5) && hash(ix, iz, 8) > 0.3f) level += 2;
                if (level > -8) peak.set(ix, iz, level);
            }
        }
        crag(-10, -9, 2);
        crag(7, -12, 2);
    }

    private void crag(int atX, int atZ, int top) {
        for (int dz = -5; dz <= 5; dz++) {
            for (int dx = -5; dx <= 5; dx++) {
                int ix = atX + dx, iz = atZ + dz;
                int level = top - Math.abs(dx) - Math.abs(dz) - (hash(ix, iz, 9) > 0.55f ? 1 : 0);
                if (level > -6 && level > peak.at(ix, iz)) peak.set(ix, iz, level);
            }
        }
    }

    private static final int[][] MOUNDS = { // block x, block z, height
            {-12, 17, 3}, {13, 21, 4}, {-19, 9, 3}, {19, 10, 2}, {-15, 31, 5}, {18, 33, 3},
            {-13, -18, 4}, {14, -21, 3}, {-22, -8, 3}, {21, -5, 4}, {2, -30, 3}};

    /** Small stepped snow and stone hills far out on the ice. */
    private void buildMounds() {
        mounds = new Terrain(-27, -35, 55, 71, 0);
        for (int[] m : MOUNDS) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    int ix = m[0] + dx, iz = m[1] + dz;
                    int height = m[2] - Math.max(Math.abs(dx), Math.abs(dz))
                            - (hash(ix, iz, 13) > 0.6f ? 1 : 0);
                    if (height > 0 && height > mounds.at(ix, iz)) mounds.set(ix, iz, height);
                }
            }
        }
    }

    /** Back-to-front by grid distance, which is an exact painter order for a column grid. */
    private void terrain(Gfx g, Terrain tr, float fog) {
        int n = 0;
        float ex = eyeX / 16f, ez = eyeZ / 16f;
        for (int i = 0; i < tr.level.length; i++) {
            if (tr.level[i] == Terrain.EMPTY) continue;
            float key = Math.abs(tr.minX + i % tr.nx - ex) + Math.abs(tr.minZ + i / tr.nx - ez);
            int j = n - 1;
            while (j >= 0 && tr.key[j] < key) {
                tr.key[j + 1] = tr.key[j];
                tr.order[j + 1] = tr.order[j];
                j--;
            }
            tr.key[j + 1] = key;
            tr.order[j + 1] = i;
            n++;
        }
        for (int k = 0; k < n; k++) {
            int i = tr.order[k];
            column(g, tr, tr.minX + i % tr.nx, tr.minZ + i / tr.nx, tr.level[i], fog);
        }
    }

    private void column(Gfx g, Terrain tr, int ix, int iz, int level, float fog) {
        float x0 = ix * 16 - 8, x1 = x0 + 16, z0 = iz * 16 - 8, z1 = z0 + 16;
        float top = level * 16;
        boolean mound = tr.floor == 0;
        boolean snowy = mound ? hash(ix, iz, 21) > 0.08f : level >= -2 || hash(ix, iz, 22) > 0.62f;
        boolean icy = hash(ix, iz, 23) > 0.84f && !(ix == 0 && iz == 0);
        int topTex = icy ? TEX_PACKED_ICE : snowy ? TEX_SNOW : TEX_STONE;

        // sides first, only the ones that face the camera and stick out above the neighbour
        for (int side = 0; side < 4; side++) {
            boolean faces = side == 0 ? eyeZ > z1 : side == 1 ? eyeZ < z0 : side == 2 ? eyeX > x1 : eyeX < x0;
            if (!faces) continue;
            int neighbour = tr.at(ix + (side == 2 ? 1 : side == 3 ? -1 : 0), iz + (side == 0 ? 1 : side == 1 ? -1 : 0));
            int down = neighbour == Terrain.EMPTY ? tr.floor : neighbour;
            float shade = side == 0 ? 0.92f : side == 1 ? 0.76f : side == 2 ? 0.68f : 0.82f;
            for (int l = down; l < level; l++) {
                float yb = l * 16, yt = yb + 16;
                int below = level - 1 - l;
                int tex = below == 0 || (mound && below == 1 && hash(ix, iz, 24) > 0.5f)
                        ? (icy ? TEX_PACKED_ICE : snowy ? TEX_SNOW_SIDE : TEX_STONE)
                        : hash(ix + side, l, iz) > 0.80f ? TEX_PACKED_ICE
                        : below < 3 ? TEX_STONE : TEX_DEEP_STONE;
                float depthShade = mound ? 1f : Math.max(0.42f, 1 + l * 0.085f);
                boolean ok;
                if (side == 0) ok = face(x0, yt, z1, x1, yt, z1, x1, yb, z1, x0, yb, z1);
                else if (side == 1) ok = face(x1, yt, z0, x0, yt, z0, x0, yb, z0, x1, yb, z0);
                else if (side == 2) ok = face(x1, yt, z1, x1, yt, z0, x1, yb, z0, x1, yb, z1);
                else ok = face(x0, yt, z0, x0, yt, z1, x0, yb, z1, x0, yb, z0);
                if (ok) g.block(tex, quad, shade * depthShade * fog, opacity);
            }
        }
        if (mirrorSign > 0 && eyeY > top && face(x0, top, z0, x1, top, z0, x1, top, z1, x0, top, z1)) {
            float depthShade = mound ? 1f : Math.max(0.45f, 1 + level * 0.075f);
            g.block(topTex, quad, depthShade * fog, 1f);
        }
    }

    private float seam = 0.6f; // 0 for see-through faces, where an overlap would show as a line
    private float opacity = 1f;

    /** Projects four corners into quad[], slightly grown to hide seams. False if off screen. */
    private boolean face(float ax, float ay, float az, float bx, float by, float bz,
                         float cx, float cy, float cz, float dx, float dy, float dz) {
        ay *= mirrorSign; by *= mirrorSign; cy *= mirrorSign; dy *= mirrorSign;
        if (!project(ax, ay, az)) return false;
        quad[0] = pr[0]; quad[1] = pr[1];
        if (!project(bx, by, bz)) return false;
        quad[2] = pr[0]; quad[3] = pr[1];
        if (!project(cx, cy, cz)) return false;
        quad[4] = pr[0]; quad[5] = pr[1];
        if (!project(dx, dy, dz)) return false;
        quad[6] = pr[0]; quad[7] = pr[1];
        float minX = Math.min(Math.min(quad[0], quad[2]), Math.min(quad[4], quad[6]));
        float maxX = Math.max(Math.max(quad[0], quad[2]), Math.max(quad[4], quad[6]));
        float minY = Math.min(Math.min(quad[1], quad[3]), Math.min(quad[5], quad[7]));
        float maxY = Math.max(Math.max(quad[1], quad[3]), Math.max(quad[5], quad[7]));
        if (maxX < 0 || minX > w || maxY < 0 || minY > h) return false;
        float mx = (quad[0] + quad[2] + quad[4] + quad[6]) / 4;
        float my = (quad[1] + quad[3] + quad[5] + quad[7]) / 4;
        for (int i = 0; i < 8; i += 2) {
            quad[i] += quad[i] > mx ? seam : -seam;
            quad[i + 1] += quad[i + 1] > my ? seam : -seam;
        }
        return true;
    }

    /** Flat reflective ice plateau: a smooth gradient to the horizon plus block tiles up close. */
    private void iceField(Gfx g, float t) {
        float horizon = horizonY();
        float split = horizon + h * 0.13f;
        g.gradient(horizon, split, iceFar, iceMid);
        g.gradient(split, Math.max(split + 1, h), iceMid, iceNear);

        final float far = 330f, fade = 150f;
        int ex = Math.round(eyeX / 16f), ez = Math.round(eyeZ / 16f);
        float spread = w * 0.5f / focal;
        for (int iz = ez - 24; iz <= ez + 24; iz++) {
            for (int ix = ex - 24; ix <= ex + 24; ix++) {
                float dx = ix * 16 - eyeX, dz = iz * 16 - eyeZ;
                float depth = dx * fwdX + dz * fwdZ - eyeY * fwdY;
                if (depth < 26 || depth > far) continue;
                if (Math.abs(dx * rightX + dz * rightZ) > depth * spread + 26) continue;
                float x0 = ix * 16 - 8, z0 = iz * 16 - 8;
                seam = 0;
                if (!face(x0, 0, z0, x0 + 16, 0, z0, x0 + 16, 0, z0 + 16, x0, 0, z0 + 16)) continue;
                int tex = hash(ix, iz, 31) > 0.80f ? TEX_PACKED_ICE : TEX_ICE;
                float a = 0.40f * (1 - smooth(clamp((depth - fade) / (far - fade))));
                if (a > 0.02f) g.block(tex, quad, 1f, a);
            }
        }
        seam = 0.6f;

        // the sky mirrored in the ice
        float step = 6.2832f / 150;
        float half = (float) Math.atan(w * 0.5f / focal) + step * 2;
        for (int k = (int) Math.floor((camYaw - half) / step); k * step <= camYaw + half; k++) {
            float az = k * step;
            float x = w * 0.5f + focal * (float) Math.tan(camYaw - az);
            float ray = 0.5f + 0.32f * sin(az * 67 + t * 1.6f) + 0.18f * sin(az * 31 - t * 1.1f);
            ray *= ray;
            float depthY = h * (0.10f + 0.16f * ray);
            glow(g, x, horizon + depthY * 1.02f, focal * step * 1.4f, depthY,
                    alpha(mix(auroraLow, 0xFFFFFFFF, 0.2f), 0.10f + 0.30f * ray));
            if (k % 3 == 0) {
                glow(g, x, horizon + h * 0.34f, focal * step * 2.2f, h * 0.20f, alpha(auroraHigh, 0.20f));
            }
        }

        // drifting reflections, as short horizontal glints lying on the ice
        for (int i = 0; i < 80; i++) {
            float gx = (rnd(i, 41) - 0.5f) * 620 + sin(t * 0.7f + i) * 6;
            float gz = (rnd(i, 42) - 0.5f) * 620;
            if (!project(gx, 0.1f, gz) || pr[2] < 40 || pr[1] > h) continue;
            float len = focal * (7 + rnd(i, 43) * 14) / pr[2];
            float a = 0.16f + 0.14f * sin(t * 2.3f + i * 2f);
            g.line(pr[0] - len, pr[1], pr[0] + len, pr[1], Math.max(1f, h * 0.0022f), alpha(0xFFE4F6FF, a));
        }
        g.line(0, horizon, w, horizon, Math.max(1f, h * 0.0035f), alpha(mix(iceFar, 0xFFFFFFFF, 0.65f), 0.95f));
    }

    /** Rings spreading on the glossy ice around the player's feet. */
    private void ripples(Gfx g, float t) {
        for (int i = 0; i < 3; i++) {
            float age = (t * 0.55f + i / 3f) % 1f;
            float radius = 9 + age * 34;
            int color = alpha(0xFFE9F8FF, 0.34f * (1 - age));
            float px = 0, py = 0;
            boolean drawing = false;
            for (int k = 0; k <= 36; k++) {
                float angle = k * 6.2832f / 36;
                boolean ok = project(cos(angle) * radius, 0, sin(angle) * radius);
                if (ok && drawing) g.line(px, py, pr[0], pr[1], Math.max(1f, h * 0.0024f), color);
                drawing = ok;
                px = pr[0];
                py = pr[1];
            }
        }
    }

    // ---------------------------------------------------------------- pose and model

    private float headYaw, headPitch, armSway;

    private void pose(float t) {
        if (t < T_WIDE) {
            float p = smooth(prog(t, T_LOW + 0.1f, T_WIDE - 0.15f));
            headYaw = lerp(-24, 20, p);
            headPitch = lerp(-10, -19, p);
        } else {
            headYaw = lerp(10, 0, smooth(prog(t, T_WIDE, 3.0f)));
            headPitch = lerp(-14, -6, smooth(prog(t, T_WIDE, T_IMPACT)));
        }
        armSway = sin(t * 2.6f) * 1.6f;
    }

    /** 3x4 transform: rotation (row major) + translation. */
    private static final class M {
        final float[] a = new float[12];

        M identity() {
            for (int i = 0; i < 12; i++) a[i] = 0;
            a[0] = a[5] = a[10] = 1;
            return this;
        }

        M copy(M o) {
            System.arraycopy(o.a, 0, a, 0, 12);
            return this;
        }

        M translate(float x, float y, float z) {
            for (int r = 0; r < 12; r += 4) a[r + 3] += a[r] * x + a[r + 1] * y + a[r + 2] * z;
            return this;
        }

        M rotate(int axis, float deg) {
            float s = (float) Math.sin(Math.toRadians(deg)), c = (float) Math.cos(Math.toRadians(deg));
            int i = axis == 0 ? 1 : axis == 1 ? 2 : 0, j = axis == 0 ? 2 : axis == 1 ? 0 : 1;
            for (int r = 0; r < 12; r += 4) {
                float ai = a[r + i], aj = a[r + j];
                a[r + i] = ai * c + aj * s;
                a[r + j] = -ai * s + aj * c;
            }
            return this;
        }
    }

    private static final int PARTS = 6;

    private static final class Part {
        final M m = new M();
        float x0, y0, z0, x1, y1, z1, depth;
        int u, v, ou, ov, tw, th, td;
        boolean mirror, overlay;
    }

    private final Part[] parts = new Part[PARTS];
    private final Part[] order = new Part[PARTS];

    {
        for (int i = 0; i < PARTS; i++) order[i] = parts[i] = new Part();
    }

    private final M root = new M(), joint = new M();

    private void box(int index, M m, float x0, float y0, float z0, float x1, float y1, float z1,
                     int u, int v, int ou, int ov, int tw, int th, int td, boolean overlay, boolean mirror) {
        Part p = parts[index];
        p.m.copy(m);
        p.x0 = x0; p.y0 = y0; p.z0 = z0; p.x1 = x1; p.y1 = y1; p.z1 = z1;
        p.u = u; p.v = v; p.ou = ou; p.ov = ov; p.tw = tw; p.th = th; p.td = td;
        p.overlay = overlay; p.mirror = mirror;
    }

    private void build() {
        root.identity();
        boolean extra = !legacy;
        box(0, root, -4, 12, -2, 4, 24, 2, 16, 16, 16, 32, 8, 12, 4, extra, false);
        joint.copy(root).translate(0, 24, 0).rotate(1, headYaw).rotate(0, headPitch);
        box(1, joint, -4, 0, -4, 4, 8, 4, 0, 0, 32, 0, 8, 8, 8, hat, false);
        int aw = slim ? 3 : 4;
        joint.copy(root).translate(-4, 22, 0).rotate(2, -3 - armSway).rotate(0, -2);
        box(2, joint, -aw, -10, -2, 0, 2, 2, 40, 16, 40, 32, aw, 12, 4, extra, false);
        joint.copy(root).translate(4, 22, 0).rotate(2, 3 + armSway).rotate(0, -2);
        box(3, joint, 0, -10, -2, aw, 2, 2, legacy ? 40 : 32, legacy ? 16 : 48, 48, 48, aw, 12, 4, extra, legacy);
        box(4, root, -4, 0, -2, 0, 12, 2, 0, 16, 0, 32, 4, 12, 4, extra, false);
        box(5, root, 0, 0, -2, 4, 12, 2, legacy ? 0 : 16, legacy ? 16 : 48, 0, 48, 4, 12, 4, extra, legacy);
    }

    private final float[] cx = new float[8], cy = new float[8];
    private float mirrorSign = 1; // -1 while drawing the reflection in the ice

    private boolean corners(Part p, float grow) {
        float[] a = p.m.a;
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? p.x0 - grow : p.x1 + grow;
            float y = (i & 2) == 0 ? p.y0 - grow : p.y1 + grow;
            float z = (i & 4) == 0 ? p.z0 - grow : p.z1 + grow;
            if (!project(a[0] * x + a[1] * y + a[2] * z + a[3],
                    mirrorSign * (a[4] * x + a[5] * y + a[6] * z + a[7]),
                    a[8] * x + a[9] * y + a[10] * z + a[11])) return false;
            cx[i] = pr[0];
            cy[i] = pr[1];
        }
        return true;
    }

    // corner index bits: 1 = +x, 2 = +y, 4 = +z. Order per face: tl, tr, br, bl
    private static final int[][] FACES = {
            {6, 7, 5, 4}, // front
            {3, 2, 0, 1}, // back
            {2, 6, 4, 0}, // player's right (-x)
            {7, 3, 1, 5}, // player's left (+x)
            {2, 3, 7, 6}, // top
            {4, 5, 1, 0}, // bottom
    };
    private static final float[] SHADE = {1f, 0.74f, 0.84f, 0.84f, 1f, 0.62f};

    private void skinFace(Gfx g, Part p, int f, int u, int v, boolean wantFront, float opacity) {
        int[] c = FACES[f];
        float cross = (cx[c[1]] - cx[c[0]]) * (cy[c[2]] - cy[c[0]]) - (cy[c[1]] - cy[c[0]]) * (cx[c[2]] - cx[c[0]]);
        boolean front = mirrorSign > 0 ? cross > 0 : cross < 0; // a mirror flips the winding
        if (front != wantFront) return;
        for (int i = 0; i < 4; i++) {
            quad[i * 2] = cx[c[i]];
            quad[i * 2 + 1] = cy[c[i]];
        }
        int w0 = p.tw, h0 = p.th, d = p.td;
        int side = p.mirror && (f == 2 || f == 3) ? 5 - f : f; // mirrored legacy limbs swap sides
        float shade = SHADE[f] * 0.97f;
        switch (side) {
            case 0: g.skin(u + d, v + d, w0, h0, p.mirror, quad, shade, opacity); break;
            case 1: g.skin(u + d + w0 + d, v + d, w0, h0, p.mirror, quad, shade, opacity); break;
            case 2: g.skin(u, v + d, d, h0, p.mirror, quad, shade, opacity); break;
            case 3: g.skin(u + d + w0, v + d, d, h0, p.mirror, quad, shade, opacity); break;
            case 4: g.skin(u + d, v, w0, d, p.mirror, quad, shade, opacity); break;
            default: g.skin(u + d + w0, v, w0, d, p.mirror, quad, shade, opacity); break;
        }
    }

    private void character(Gfx g, float opacity) {
        for (Part p : parts) {
            float[] a = p.m.a;
            float x = (p.x0 + p.x1) / 2, y = (p.y0 + p.y1) / 2, z = (p.z0 + p.z1) / 2;
            p.depth = project(a[0] * x + a[1] * y + a[2] * z + a[3],
                    mirrorSign * (a[4] * x + a[5] * y + a[6] * z + a[7]),
                    a[8] * x + a[9] * y + a[10] * z + a[11]) ? pr[2] : 0;
        }
        for (int i = 0; i < PARTS; i++) order[i] = parts[i];
        for (int i = 1; i < PARTS; i++) { // far to near
            Part k = order[i];
            int j = i - 1;
            while (j >= 0 && order[j].depth < k.depth) { order[j + 1] = order[j]; j--; }
            order[j + 1] = k;
        }
        for (Part p : order) {
            float grow = p.th == 8 ? 0.5f : 0.28f;
            // a reflection skips the outer layer's far faces so it does not double up
            if (p.overlay && opacity >= 1 && corners(p, grow)) {
                for (int f = 0; f < 4; f++) skinFace(g, p, f, p.ou, p.ov, false, opacity);
            }
            if (corners(p, 0)) for (int f = 0; f < 6; f++) skinFace(g, p, f, p.u, p.v, true, opacity);
            if (p.overlay && corners(p, grow)) {
                for (int f = 0; f < 6; f++) skinFace(g, p, f, p.ou, p.ov, true, opacity);
            }
        }
    }

    // ---------------------------------------------------------------- the star

    private final float[] star = new float[2];

    /** Screen position of the falling star. Each shot frames it on its own, like an edited film. */
    private void starAt(float t, float horizon) {
        if (t < T_LOW) {
            float p = prog(t, 0.05f, T_LOW);
            float e = 1 - (1 - p) * (1 - p);
            star[0] = w * lerp(0.60f, 0.525f, e) + sin(p * 3.14159f) * w * 0.012f;
            star[1] = h * lerp(-0.08f, 0.49f, e);
        } else if (t < T_WIDE) {
            float p = prog(t, T_LOW + 0.2f, T_WIDE);
            float e = 1 - (1 - p) * (1 - p);
            star[0] = w * lerp(0.74f, 0.66f, e);
            star[1] = h * lerp(-0.08f, 0.37f, e);
        } else {
            float p = prog(t, T_WIDE, T_IMPACT);
            star[0] = w * lerp(0.67f, 0.50f, smooth(prog(t, T_WIDE, 4.0f)));
            star[1] = horizon - h * 0.31f * (1 - (float) Math.pow(p, 1.35));
        }
    }

    private void fallingStar(Gfx g, float t) {
        float from = t < T_LOW ? 0.05f : t < T_WIDE ? T_LOW + 0.2f : T_WIDE;
        if (t < from) return;
        float horizon = horizonY();
        starAt(t, horizon);
        float x = star[0], y = star[1];
        float grow = smooth(prog(t, 3.5f, T_IMPACT));
        float r = h * (0.030f + 0.030f * grow) * (1 + 0.07f * sin(t * 19));

        float px = x, py = y;
        for (int k = 1; k <= 16; k++) { // tail: where the star was a moment ago
            float back = t - k * 0.032f;
            if (back < from) break;
            starAt(back, horizon);
            float a = 1 - k / 17f;
            g.line(px, py, star[0], star[1], r * 0.34f * a, alpha(glowColor, 0.45f * a));
            g.line(px, py, star[0], star[1], r * 0.11f * a, alpha(0xFFFFFFFF, 0.85f * a));
            px = star[0];
            py = star[1];
        }

        if (t >= T_WIDE) { // its reflection: a long soft streak on the ice
            float length = r * 5.5f;
            float mirrored = Math.max(horizon + length * 0.9f, horizon + (horizon - y));
            glow(g, x, mirrored, r * 0.9f, length, alpha(glowColor, 0.75f));
            glow(g, x, mirrored, r * 0.35f, length * 0.6f, alpha(0xFFFFFFFF, 0.70f));
        }
        glow(g, x, y, r * 4.6f, r * 4.6f, alpha(glowColor, 0.55f));
        glow(g, x, y, r * 2.2f, r * 2.2f, alpha(glowColor, 0.90f));
        glow(g, x, y, r * 1.25f, r * 1.25f, 0xFFFFFFFF);
        spike(g, x, y, r * 3.4f, r * 0.15f, true);
        spike(g, x, y, r * 2.5f, r * 0.15f, false);
        if (grow > 0) { // light spills along the horizon as it gets close
            glow(g, x, horizon, w * 0.30f * grow, r * 0.55f, alpha(glowColor, 0.90f * grow));
        }
    }

    private void spike(Gfx g, float x, float y, float length, float half, boolean vertical) {
        float ax = vertical ? 0 : length, ay = vertical ? length : 0;
        float bx = vertical ? half : 0, by = vertical ? 0 : half;
        poly[0] = x - ax; poly[1] = y - ay; poly[2] = x + bx; poly[3] = y + by;
        poly[4] = x + ax; poly[5] = y + ay; poly[6] = x - bx; poly[7] = y - by;
        g.polygon(poly, 4, alpha(0xFFFFFFFF, 0.88f));
    }

    // ---------------------------------------------------------------- impact

    private void impact(Gfx g, float t) {
        float s = t - T_IMPACT;
        if (s < 0) return;
        float x = w * 0.5f, y = h * 0.5f; // the horizon at the moment of impact
        float cover = s < T_COVERED - T_IMPACT ? smooth(prog(t, T_IMPACT, T_COVERED - 0.04f))
                : 1 - smooth(prog(t, T_COVERED + 0.06f, DURATION - 0.04f));
        float burst = prog(t, T_IMPACT, T_COVERED);
        if (t < T_COVERED) {
            float r = h * (0.12f + burst * 1.6f);
            glow(g, x, y, r * 1.5f, r, alpha(0xFFFFFFFF, 0.95f));
        }
        rect(g, 0, 0, w, h, alpha(flashColor, cover));

        float reach = (float) Math.sqrt(w * w + h * h) * 0.55f;
        float fadeOut = 1 - smooth(prog(t, DURATION - 0.22f, DURATION));
        for (int i = 0; i < 5; i++) {
            float age = s - i * 0.13f;
            if (age <= 0) continue;
            float radius = h * (0.06f + age * 1.35f + age * age * 0.25f);
            if (radius > reach) continue;
            float a = clamp(age / 0.08f) * (1 - 0.55f * radius / reach) * fadeOut;
            g.circle(x, y, radius, h * 0.022f, alpha(ringColor, a * 0.20f));
            g.circle(x, y, radius, h * 0.0052f, alpha(ringColor, a * 0.90f));
        }
    }

    // ---------------------------------------------------------------- frame

    public void draw(Gfx g, float t) {
        t = Math.max(0, Math.min(DURATION, t));
        if (t >= T_COVERED) { // the world is gone: only flash and rings, Home shows through
            impact(g, t);
            return;
        }
        camera(t);
        pose(t);
        build();
        mirrorSign = 1;

        sky(g, t);
        ridges(g, 0f, false);
        float horizon = horizonY();
        float haze = h * 0.10f;
        g.gradient(horizon - haze, horizon, alpha(auroraLow, 0f), alpha(mix(auroraLow, iceFar, 0.5f), 0.22f));

        if (t >= T_LOW && t < T_WIDE) {
            // the valley far below the summit, with lower ranges fading into it
            if (horizon < h) g.gradient(horizon, h, mix(skyLow, ridgeFar, 0.5f), skyTop);
            ridges(g, -0.095f, true);
            float mist = h * 0.07f;
            g.gradient(horizon, horizon + mist, alpha(skyLow, 0.55f), alpha(skyLow, 0f));
            terrain(g, peak, 0.92f);
            character(g, 1f);
        } else if (t < T_LOW) {
            // opening sky shot: only dark land under the ranges, no bright ice edge in the frame
            if (horizon < h) g.gradient(horizon, h, mix(skyLow, ridgeFar, 0.5f), skyTop);
        } else {
            iceField(g, t);
            mirrorSign = -1;
            seam = 0;
            opacity = 0.26f;
            terrain(g, mounds, 0.94f);
            opacity = 1f;
            seam = 0.6f;
            mirrorSign = 1;
            terrain(g, mounds, 1f);
            ripples(g, t);
            mirrorSign = -1;
            character(g, 0.40f);
            mirrorSign = 1;
            if (project(0, 0, 0)) {
                float r = focal * 9 / pr[2];
                glow(g, pr[0], pr[1], r, r * 0.20f, alpha(0xFF04182E, 0.55f));
            }
            character(g, 1f);
        }

        // the world holds its breath just before the hit
        float dim = smooth(prog(t, 3.80f, 4.18f));
        if (dim > 0) {
            rect(g, 0, 0, w, h, alpha(skyTop, 0.22f * dim));
            rect(g, 0, horizon, w, h, alpha(skyTop, 0.62f * dim));
        }
        fallingStar(g, t);
        impact(g, t);
        if (t < 0.30f) rect(g, 0, 0, w, h, alpha(0xFF000000, 1 - t / 0.30f));
    }

    /** Whole-overlay opacity: only the last moment fades so the SKIP button leaves softly. */
    public static float overlayAlpha(float t) {
        return 1 - smooth(prog(t, DURATION - 0.18f, DURATION));
    }
}
