package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slowburn.person.Who;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A face for when you're close enough to see it: a nose, cheeks and a chin that catch the light, eyes that move behind their lids, and
 * lips with a shape of their own. Everything in it moves smoothly. Sixteenths of a block, on the front of a head that begins at z = 4.
 */
final class Visage {
    /** What makes one face different from another. */
    private record Look(int iris, int lash, int brow, int lip, int skin, boolean her, float full, float nose, float wide) {
    }

    private static final Look[] LOOKS = { new Look(0x5C8A4A, 0x2A1610, 0x6A3420, 0xC25A54, 0xF0C6A4, true, 1.05f, 0.92f, 1), new Look(0x6F8FB0, 0x15161C, 0x1A1B22, 0xB0705E, 0xE6B894, false, 0.78f, 1.1f, 0.98f),
            new Look(0x5A3620, 0x120A0E, 0x1E1216, 0x9A323E, 0x8E5A3C, true, 1.3f, 0.95f, 1.06f), new Look(0x6A4622, 0x2A1A10, 0x2E1E12, 0xA05A46, 0xC98E62, false, 0.9f, 1.05f, 1.04f),
            new Look(0x7FA6C8, 0x2A2018, 0xA88C58, 0xCE6E70, 0xF6D8C2, true, 0.92f, 0.86f, 0.94f), new Look(0x3E2816, 0x120E0E, 0x161010, 0x96503E, 0xB4774C, false, 0.95f, 1.08f, 1.05f),
            new Look(0x8A6AB8, 0x3A3448, 0x9EA3B4, 0xB4687A, 0xEFCBB0, true, 0.98f, 0.8f, 0.92f), new Look(0x4A2E18, 0x18110E, 0x1C1410, 0x8A4838, 0x9A6240, false, 1.0f, 1.12f, 1.08f),
            new Look(0x3E6A54, 0x140F12, 0x1C1416, 0xA2363E, 0xC68A60, true, 1.08f, 1.0f, 1), new Look(0x4E7E6A, 0x4A2410, 0x7A3A18, 0xBC6E5E, 0xF2CDB0, false, 0.82f, 1.0f, 0.96f) };

    private static final int GX = 30, GY = 30;
    private static final float EX = 1.95f, EY = 4.0f, MY = 1.55f;

    private final float[] v;
    private final Look k;
    private final Matrix4f m;
    private final Matrix3f n;
    private final int light;
    private VertexConsumer to;
    private final float smile, open, round, press, tuck, blush;

    private Visage(Look k, Pose q, PoseStack p, int light) {
        this.v = q.v;
        this.k = k;
        this.m = p.last().pose();
        this.n = p.last().normal();
        this.light = light;
        this.smile = Mth.clamp(this.v[Pose.SMILE], -1, 1.2f);
        this.open = Mth.clamp(this.v[Pose.OPEN], 0, 1.1f);
        this.round = Mth.clamp(this.v[Pose.ROUND] + this.v[Pose.PUCKER] * 0.75f, 0, 1);
        this.press = Mth.clamp(this.v[Pose.PRESS], 0, 1);
        this.tuck = Mth.clamp(this.v[Pose.TUCK], 0, 1);
        this.blush = Mth.clamp(this.v[Pose.BLUSH], 0, 1);
    }

    /** Draw it on a head that the caller has gone to. */
    static void draw(Who w, Pose q, PoseStack p, MultiBufferSource to, int light) {
        draw(LOOKS[w.ordinal()], w.id(), q, p, to, light);
    }

    static final int[] TONES = { 0xF4D6BE, 0xE6BC96, 0xCF9A6E, 0xAE7448, 0x85543A, 0x5E3A28 };
    private static final int[] LIPS = { 0xC8746E, 0xB86A5E, 0xA85C4C, 0x94503E, 0x823A38, 0x6E302E }, IRIS = { 0x5C8A4A, 0x6F8FB0, 0x4A2E18, 0x5A3A1C, 0x3E2816, 0x4E7E6A, 0x7A6A4A, 0x3A2414 };
    private static final java.util.Map<Integer, Look> STRANGERS = new java.util.HashMap<>();

    /** Somebody who's only passing by. The same number always has the same face. */
    static void stranger(int seed, boolean her, int tone, int hair, Pose q, PoseStack p, MultiBufferSource to, int light) {
        Look k = STRANGERS.computeIfAbsent(seed, s -> {
            java.util.Random r = new java.util.Random(s * 31L);
            int iris = tone > 2 ? IRIS[2 + r.nextInt(3)] : IRIS[r.nextInt(IRIS.length)];
            return new Look(iris, 0x1C1216, mix(hair, 0x100808, 0.35f), her && r.nextInt(3) == 0 ? mix(LIPS[tone], 0xB01830, 0.5f) : LIPS[tone], TONES[tone], her, (her ? 0.9f : 0.75f) + r.nextFloat() * 0.35f, 0.78f + r.nextFloat() * 0.42f, 0.9f + r.nextFloat() * 0.18f);
        });
        if (STRANGERS.size() > 400) {
            STRANGERS.clear();
        }
        draw(k, "t" + tone, q, p, to, light);
    }

    private static void draw(Look w, String skin, Pose q, PoseStack p, MultiBufferSource to, int light) {
        Visage f = new Visage(w, q, p, light);
        f.to = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("hd_" + skin)));
        f.skin();
        f.to = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("white")));
        f.eye(-1);
        f.eye(1);
        f.mouth();
        f.brow(-1);
        f.brow(1);
    }

    /** Only the lips, on somebody else's face. */
    static void lips(int tone, Pose q, PoseStack p, MultiBufferSource to, int light) {
        Visage f = new Visage(LOOKS[Who.RAF.ordinal()], q, p, light);
        f.to = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("white")));
        f.tone = tone;
        f.flat = 1;
        f.mouth();
    }

    private int tone = -1;
    private float flat;

    // ------------------------------------------------------------------ shape

    private static float bump(float x, float y, float cx, float cy, float sx, float sy) {
        float a = (x - cx) / sx, b = (y - cy) / sy;
        return (float) Math.exp(-(a * a + b * b) * 0.5f);
    }

    private static float soft(float a, float b, float x) {
        float t = Mth.clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private float jaw(float y) {
        return this.open * 0.42f * (1 - soft(0.9f, 1.7f, y));
    }

    /** How far the skin stands out here, counted from the flat front of the head. */
    private float rise(float x, float y) {
        if (this.flat > 0) {
            return 0.03f;
        }
        float a = Math.abs(x), ex = Math.min(1, (4 - a) / 1.1f), ey = Math.min(1, Math.min(y / 0.8f, (8 - y) / 0.9f));
        ex = ex * (2 - ex);
        ey = ey * (2 - ey);
        float up = this.smile > 0 ? this.smile : 0;
        float z = 0.16f;
        // the nose: narrow between the eyes, and widest at the wings
        if (y < 5.2f && y > 2.0f) {
            float s = Mth.clamp((5.0f - y) / 2.15f, 0, 1), h = y > 2.85f ? 0.10f + 0.86f * s * s * (1.35f - 0.35f * s) : 0.96f * soft(2.32f, 2.85f, y), w = 0.24f + 0.16f * s;
            z += this.k.nose * h * (float) Math.exp(-x * x / (2 * w * w));
            z += 0.30f * this.k.nose * bump(a, y, 0.42f, 2.66f, 0.17f, 0.17f);
        }
        z += 0.13f * bump(a, y, 1.7f, 5.15f, 1.1f, 0.30f);
        z -= 0.15f * bump(a, y, EX, EY + 0.1f, 0.95f, 0.55f);
        z += 0.17f * bump(a, y, 2.35f, 2.55f + 0.12f * up, 0.85f, 0.55f) * (1 + 0.8f * up);
        z += 0.16f * bump(a, y, 0, MY, 1.25f, 0.65f);
        z += 0.20f * bump(a, y, 0, 0.45f, 0.75f, 0.35f);
        z -= 0.07f * bump(a, y, 0, 0.98f, 0.6f, 0.14f);
        z -= 0.05f * bump(a, y, 0, 2.18f, 0.10f, 0.18f);
        z += 0.06f * bump(a, y, 0, 6.3f, 2.0f, 0.8f);
        return Math.max(0.02f, 0.02f + z * ex * ey);
    }

    /** Darker where it folds. */
    private float fold(float x, float y) {
        float a = Math.abs(x), f = 1, up = Math.max(0, this.smile);
        if (up > 0.05f && y < 2.9f && y > 1.1f) {
            float want = 0.72f + (2.75f - y) * 0.62f, d = (a - want) / 0.13f;
            f -= 0.15f * up * (float) Math.exp(-d * d) * soft(2.9f, 2.5f, y) * soft(1.1f, 1.5f, y);
        }
        float fr = this.v[Pose.FROWN];
        if (fr > 0.1f && y > 4.6f && y < 6.2f) {
            float d = (a - 0.24f) / 0.09f;
            f -= 0.16f * fr * (float) Math.exp(-d * d) * bump(0, y, 0, 5.35f, 1, 0.35f);
        } else if (fr < -0.1f && y > 5.6f) {
            float d = (float) Math.sin((y - 5.6f) * 7);
            f += 0.05f * fr * d * d * bump(x, 0, 0, 0, 1.4f, 1);
        }
        if (up > 0.6f) {
            float d = (y - 3.18f + (a - EX) * (a - EX) * 0.16f) / 0.09f;
            f -= 0.10f * (up - 0.6f) * 2 * (float) Math.exp(-d * d) * bump(a, 0, EX, 0, 0.7f, 1);
        }
        return f;
    }

    private void skin() {
        int w = GX + 1, h = GY + 1;
        float[] px = new float[w * h], py = new float[w * h], pz = new float[w * h], c = new float[w * h], b = new float[w * h];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                float x = -4 + 8f * i / GX, y = 8f * j / GY;
                int o = j * w + i;
                float in = Math.min(1, Math.min(4 - Math.abs(x), y) / 0.5f);
                px[o] = x;
                py[o] = y - jaw(y) * in;
                pz[o] = 4 + rise(x, y);
                c[o] = fold(x, y);
                b[o] = this.blush * Math.min(1, 0.95f * bump(Math.abs(x), y, 2.3f, 2.6f, 0.95f, 0.6f) + 0.45f * bump(x, y, 0, 3.0f, 0.5f, 0.35f));
            }
        }
        float[] nx = new float[w * h], ny = new float[w * h], nz = new float[w * h];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int o = j * w + i, l = i > 0 ? o - 1 : o, r = i < GX ? o + 1 : o, d = j > 0 ? o - w : o, u = j < GY ? o + w : o;
                float ax = px[r] - px[l], az = pz[r] - pz[l], by = Math.max(0.05f, py[u] - py[d]), bz = pz[u] - pz[d];
                float gx = -az / ax, gy = -bz / by, len = Mth.sqrt(gx * gx + gy * gy + 1);
                nx[o] = gx / len;
                ny[o] = gy / len;
                nz[o] = 1 / len;
            }
        }
        for (int j = 0; j < GY; j++) {
            for (int i = 0; i < GX; i++) {
                int o = j * w + i;
                int[] q = { o + w, o, o + 1, o + w + 1 };
                for (int e : q) {
                    float r = c[e], g = c[e] * (1 - 0.36f * b[e]), bl = c[e] * (1 - 0.33f * b[e]);
                    this.to.vertex(this.m, px[e], py[e], pz[e]).color(r, g, bl, 1).uv((float) (e % w) / GX, 1 - (float) (e / w) / GY).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(this.light).normal(this.n, nx[e], ny[e], nz[e]).endVertex();
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing in one colour

    private void dot(float x, float y, float z, int c, float s, float nx, float ny) {
        float nz = Mth.sqrt(Math.max(0.05f, 1 - nx * nx - ny * ny));
        this.to.vertex(this.m, x, y, z).color(Math.min(1, (c >> 16 & 255) / 255f * s), Math.min(1, (c >> 8 & 255) / 255f * s), Math.min(1, (c & 255) / 255f * s), 1).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(this.light).normal(this.n, nx, ny, nz).endVertex();
    }

    /** A piece between two lines: x from here to there, each end with its own top and bottom. */
    private void strip(float x0, float t0, float b0, float zt0, float zb0, float x1, float t1, float b1, float zt1, float zb1, int ct, float st, int cb, float sb, float nyt, float nyb) {
        if (t0 - b0 < 0.004f && t1 - b1 < 0.004f) {
            return;
        }
        dot(x0, t0, zt0, ct, st, 0, nyt);
        dot(x0, b0, zb0, cb, sb, 0, nyb);
        dot(x1, b1, zb1, cb, sb, 0, nyb);
        dot(x1, t1, zt1, ct, st, 0, nyt);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), c = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | c;
    }

    // ------------------------------------------------------------------ eyes

    private void eye(int side) {
        Look k = this.k;
        float lid = this.v[Pose.LID], up = Math.max(0, this.smile), hw = k.her ? 1.0f : 0.94f, hi = k.her ? 0.72f : 0.60f, lo = 0.50f, cx = side * EX;
        float gap = Mth.clamp(1 - lid, 0, 1.3f);
        lo *= 1 - 0.38f * Math.max(0, up - 0.2f);
        int n = 14;
        float[] x = new float[n + 1], u = new float[n + 1], l = new float[n + 1], z = new float[n + 1], fold = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = -1 + 2f * i / n, out = s * side, a = Math.abs(s);
            // rounder towards the nose, and drawn out a little on the other side
            float arch = (float) Math.pow(Math.max(0, 1 - Math.pow(a, 2.3)), 0.62), tilt = 0.10f * out;
            x[i] = cx + s * hw;
            float shut = EY - lo * arch * 0.80f + tilt;
            float whole = EY + hi * arch + tilt;
            u[i] = Mth.lerp(Math.min(1, gap), shut, whole) + Math.max(0, gap - 1) * 0.3f * arch;
            l[i] = Math.min(u[i], EY - lo * arch * (0.86f + 0.14f * Math.min(1, gap)) + tilt);
            fold[i] = whole + 0.13f + 0.05f * arch;
            z[i] = 4 + Math.max(rise(x[i], EY), 0.05f) + 0.035f + 0.05f * (1 - s * s);
        }
        boolean see = gap > 0.04f;
        int white = 0xF4EFEC, shade = 0xA99FAE, wet = 0xD8A7A0;
        if (see) {
            for (int i = 0; i < n; i++) {
                float e = Math.abs(-1 + 2f * (i + 0.5f) / n);
                int w = mix(white, wet, e > 0.82f ? 0.45f : 0);
                float m0 = Mth.lerp(0.62f, l[i], u[i]), m1 = Mth.lerp(0.62f, l[i + 1], u[i + 1]);
                strip(x[i], u[i], m0, z[i], z[i], x[i + 1], u[i + 1], m1, z[i + 1], z[i + 1], shade, 0.92f, w, 1, -0.3f, 0);
                strip(x[i], m0, l[i], z[i], z[i], x[i + 1], m1, l[i + 1], z[i + 1], z[i + 1], w, 1, w, 0.97f, 0, 0.1f);
            }
            float gx = cx + Mth.clamp(-this.v[Pose.GX], -1.2f, 1.2f) * 0.34f, gy = EY + 0.06f + Mth.clamp(this.v[Pose.GY], -1.2f, 1.2f) * 0.27f, r = 0.53f, zi = 0.03f;
            disc(gx, gy, r, x, u, l, z, zi, mix(k.iris, 0x0A0608, 0.62f), mix(k.iris, 0x0A0608, 0.62f));
            disc(gx, gy, r * 0.86f, x, u, l, z, zi + 0.012f, mix(k.iris, 0x0A0608, 0.38f), mix(k.iris, 0xFFFFFF, 0.24f));
            disc(gx, gy, 0.21f + 0.06f * this.blush, x, u, l, z, zi + 0.024f, 0x07050A, 0x0B080C);
            disc(gx - 0.17f, gy + 0.20f, 0.115f, x, u, l, z, zi + 0.036f, 0xFFFFFF, 0xFFFFFF);
            disc(gx + 0.19f, gy - 0.19f, 0.06f, x, u, l, z, zi + 0.036f, 0xE8E4F0, 0xE8E4F0);
        }
        // the lid itself, from its edge up to the fold
        int skin = mix(k.skin, k.her ? k.lip : 0x6A3A30, k.her ? 0.16f : 0.12f), deep = mix(k.skin, 0x3A1A1A, 0.34f);
        for (int i = 0; i < n; i++) {
            float zf0 = 4 + rise(x[i], fold[i]) + 0.02f, zf1 = 4 + rise(x[i + 1], fold[i + 1]) + 0.02f, zl0 = z[i] + 0.075f, zl1 = z[i + 1] + 0.075f;
            float m0 = Mth.lerp(0.45f, u[i], fold[i]), m1 = Mth.lerp(0.45f, u[i + 1], fold[i + 1]), zm0 = Mth.lerp(0.45f, zl0, zf0) + 0.05f, zm1 = Mth.lerp(0.45f, zl1, zf1) + 0.05f;
            strip(x[i], fold[i], m0, zf0, zm0, x[i + 1], fold[i + 1], m1, zf1, zm1, deep, 1, skin, 1, 0.45f, 0.25f);
            strip(x[i], m0, u[i], zm0, zl0, x[i + 1], m1, u[i + 1], zm1, zl1, skin, 1, skin, 0.94f, 0.1f, -0.25f);
        }
        // lashes: a line that gets thicker towards the corner, and a few that stand out from it
        float thick = k.her ? 0.125f : 0.07f;
        for (int i = 0; i < n; i++) {
            float o0 = 0.55f + 0.45f * (-1 + 2f * i / n) * side, o1 = 0.55f + 0.45f * (-1 + 2f * (i + 1) / n) * side, t0 = thick * o0, t1 = thick * o1, zz0 = z[i] + 0.095f, zz1 = z[i + 1] + 0.095f;
            strip(x[i], u[i] + t0 * 0.55f, u[i] - t0 * 0.45f, zz0, zz0 + 0.03f, x[i + 1], u[i + 1] + t1 * 0.55f, u[i + 1] - t1 * 0.45f, zz1, zz1 + 0.03f, k.lash, 1, k.lash, 0.9f, 0, 0);
            if (see) {
                strip(x[i], l[i] + 0.01f, l[i] - 0.03f, z[i] + 0.02f, z[i] + 0.02f, x[i + 1], l[i + 1] + 0.01f, l[i + 1] - 0.03f, z[i + 1] + 0.02f, z[i + 1] + 0.02f, mix(k.skin, k.lash, k.her ? 0.62f : 0.42f), 1, mix(k.skin, k.lash, 0.25f), 1, 0, 0);
            }
        }
        if (k.her) {
            float drop = Mth.clamp(lid, 0, 1);
            for (int j = 0; j < 7; j++) {
                float s = (-0.35f + 1.33f * j / 6) * side, f = (s + 1) / 2 * n;
                int i = Mth.clamp((int) f, 0, n - 1);
                float t = f - i, bx = Mth.lerp(t, x[i], x[i + 1]), by = Mth.lerp(t, u[i], u[i + 1]), bz = Mth.lerp(t, z[i], z[i + 1]) + 0.11f, len = 0.16f + 0.17f * j / 6;
                float dx = side * (0.10f + 0.16f * j / 6), dy = Mth.lerp(drop, len, -len * 0.55f);
                dot(bx - 0.028f, by, bz, k.lash, 1, 0, 0);
                dot(bx + 0.028f, by, bz, k.lash, 1, 0, 0);
                dot(bx + dx + 0.006f, by + dy, bz + 0.16f, k.lash, 1, 0, 0);
                dot(bx + dx - 0.006f, by + dy, bz + 0.16f, k.lash, 1, 0, 0);
            }
        }
    }

    /** Something round on the eye, as much of it as the lids leave to be seen. */
    private void disc(float cx, float cy, float r, float[] x, float[] u, float[] l, float[] z, float over, int top, int bottom) {
        int n = r > 0.3f ? 14 : 8;
        float px = 0, pt = 0, pb = 0, pz = 0;
        for (int i = 0; i <= n; i++) {
            float a = -Mth.PI + Mth.PI * i / n, xx = cx + Mth.cos(a) * r, h = Math.abs(Mth.sin(a)) * r;
            float f = (xx - x[0]) / (x[x.length - 1] - x[0]) * (x.length - 1);
            if (f <= 0 || f >= x.length - 1) {
                h = 0;
                f = Mth.clamp(f, 0, x.length - 1.001f);
                xx = x[0] + (x[x.length - 1] - x[0]) * f / (x.length - 1);
            }
            int j = (int) f;
            float t = f - j, hi = Mth.lerp(t, u[j], u[j + 1]), lo = Mth.lerp(t, l[j], l[j + 1]), zz = Mth.lerp(t, z[j], z[j + 1]) + over;
            float tt = Mth.clamp(cy + h, lo, hi), bb = Mth.clamp(cy - h, lo, hi);
            if (i > 0) {
                float s0 = (pt - cy + r) / (2 * r), s1 = (tt - cy + r) / (2 * r), q0 = (pb - cy + r) / (2 * r), q1 = (bb - cy + r) / (2 * r);
                if (pt - pb > 0.003f || tt - bb > 0.003f) {
                    dot(px, pt, pz, mix(bottom, top, s0), 1, 0, 0);
                    dot(px, pb, pz, mix(bottom, top, q0), 1, 0, 0);
                    dot(xx, bb, zz, mix(bottom, top, q1), 1, 0, 0);
                    dot(xx, tt, zz, mix(bottom, top, s1), 1, 0, 0);
                }
            }
            px = xx;
            pt = tt;
            pb = bb;
            pz = zz;
        }
    }

    private void brow(int side) {
        Look k = this.k;
        float raise = this.v[Pose.BROW], fr = this.v[Pose.FROWN];
        if (raise > 1.2f) {
            raise = side > 0 ? 1.1f : 0.05f;
        }
        int n = 9;
        float px = 0, pt = 0, pb = 0, pz = 0;
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n, x = side * (0.72f + 2.45f * s), arch = Mth.sin(s * 2.5f) * (k.her ? 0.34f : 0.20f) - s * s * 0.20f;
            float y = 5.42f + arch + raise * (0.34f + 0.10f * Mth.sin(s * 3)) + (fr > 0 ? -0.36f * fr * (1 - s) * (1 - s) : -0.38f * fr * (1 - s) * (1 - s) + 0.12f * fr * s) - 0.10f * Math.max(0, this.v[Pose.LID] - 0.6f);
            float w = (k.her ? 0.115f : 0.20f) * (s < 0.25f ? 0.72f + 1.1f * s : 1.05f - 0.85f * (s - 0.25f)), z = 4 + rise(x, y) + 0.045f;
            if (i > 0) {
                // it's hair, so it isn't all of one colour
                float d = (i * 7 % 3 - 1) * 0.10f;
                int c = mix(k.brow, k.skin, k.her ? 0.10f : 0.03f);
                strip(px, pt, pb, pz, pz + 0.03f, x, y + w, y - w, z, z + 0.03f, c, 1.08f + d, c, 0.88f + d, 0.3f, -0.2f);
            }
            px = x;
            pt = y + w;
            pb = y - w;
            pz = z;
        }
    }

    // ------------------------------------------------------------------ the mouth

    private void mouth() {
        Look k = this.k;
        int n = 18;
        float wide = this.v[Pose.WIDE], out = this.v[Pose.PUCKER], half = (0.98f * k.wide + 0.32f * Math.max(0, this.smile) + 0.16f * wide) * (1 - 0.40f * this.round), full = k.full * (1 - 0.42f * this.press) * (1 + 0.16f * this.round);
        float gap = this.open * (0.95f - 0.35f * this.round), corner = this.smile > 0 ? 0.40f * this.smile : 0.24f * this.smile, sly = this.v[Pose.BROW] > 1.2f ? 0.16f : 0;
        float[] x = new float[n + 1], a = new float[n + 1], b = new float[n + 1], c = new float[n + 1], d = new float[n + 1], z = new float[n + 1], edge = new float[n + 1];
        float my = MY - 0.02f;
        for (int i = 0; i <= n; i++) {
            float s = -1 + 2f * i / n, t = Math.abs(s), e = (float) Math.pow(Math.max(0, 1 - Math.pow(t, 2.4)), 0.75);
            x[i] = s * half;
            float line = my + (corner + sly * (s > 0 ? 1 : -0.3f)) * (float) Math.pow(t, 1.9) + 0.035f * (float) Math.cos(s * 9) * (1 - t) * (1 - this.open);
            float bow = 0.30f * full * (float) Math.pow(Math.max(0, 1 - Math.pow(t, 1.55)), 0.9) + 0.055f * full * (float) Math.exp(-Math.pow((t - 0.27f) / 0.15f, 2)) - 0.075f * full * (float) Math.exp(-Math.pow(s / 0.12f, 2)) * (1 - this.round * 0.7f);
            b[i] = line + gap * 0.34f * e;
            c[i] = line - gap * 0.66f * e + this.tuck * 0.12f * e;
            a[i] = b[i] + Math.max(0.012f, bow);
            d[i] = c[i] - Math.max(0.012f, 0.40f * full * (float) Math.pow(Math.max(0, 1 - Math.pow(t, 2.1)), 0.8) * (1 - 0.45f * this.tuck));
            edge[i] = e;
            z[i] = 4 + (this.flat > 0 ? 0.02f : rise(s * half, my));
        }
        // inside, where it's dark; and the edge of the teeth
        if (gap > 0.02f) {
            for (int i = 0; i < n; i++) {
                strip(x[i], b[i], c[i], z[i] + 0.03f, z[i] + 0.03f, x[i + 1], b[i + 1], c[i + 1], z[i + 1] + 0.03f, z[i + 1] + 0.03f, 0x22080C, 1, 0x5C1E24, 1, 0, 0);
                float show = Math.min(0.24f, gap * (0.30f + 0.22f * Math.max(0, Math.max(this.smile, wide))));
                float t0 = Math.min(show * edge[i], b[i] - c[i]), t1 = Math.min(show * edge[i + 1], b[i + 1] - c[i + 1]);
                if (show > 0.03f && Math.abs(i + 0.5f - n / 2f) < n * 0.40f) {
                    strip(x[i], b[i], b[i] - t0, z[i] + 0.045f, z[i] + 0.045f, x[i + 1], b[i + 1], b[i + 1] - t1, z[i + 1] + 0.045f, z[i + 1] + 0.045f, 0xCFC4BC, 1, 0xF6F1EA, 1, -0.2f, 0);
                }
            }
        }
        int lip = this.tone < 0 ? k.lip : mix(this.tone, 0xB04048, 0.38f), rim = mix(lip, this.tone < 0 ? k.skin : this.tone, k.her && this.tone < 0 ? 0.12f : 0.42f), wet = mix(lip, 0x3A0A10, 0.30f), shine = mix(lip, 0xFFF0EC, k.her ? 0.34f : 0.18f);
        for (int i = 0; i < n; i++) {
            lip(x[i], a[i], b[i], z[i], edge[i], x[i + 1], a[i + 1], b[i + 1], z[i + 1], edge[i + 1], out, mix(lip, 0x40101A, 0.12f), rim, wet, mix(lip, 0xFFF0EC, 0.10f), true);
            float t = Math.abs(i + 0.5f - n * 0.42f) / (n * 0.24f);
            lip(x[i], c[i], d[i], z[i], edge[i], x[i + 1], c[i + 1], d[i + 1], z[i + 1], edge[i + 1], out, lip, rim, wet, mix(lip, shine, Math.max(0, 1 - t * t)), false);
        }
    }

    private static final float[] ROWS = { 0, 0.22f, 0.5f, 0.78f, 1 }, SWELL = { 0.01f, 0.115f, 0.17f, 0.135f, 0.04f };

    /** One piece of a lip, round from the skin to where the other one touches it. The upper one is given from its outside in, the lower from its inside out. */
    private void lip(float x0, float t0, float b0, float z0, float e0, float x1, float t1, float b1, float z1, float e1, float out, int body, int rim, int wet, int light, boolean upper) {
        float far0 = (Painter.LIP - 0.42f) * out * e0, far1 = (Painter.LIP - 0.42f) * out * e1, k = 1 - 0.55f * this.press;
        for (int r = 0; r < 4; r++) {
            float p = ROWS[r], q = ROWS[r + 1];
            int in = upper ? r : 4 - r, jn = upper ? r + 1 : 3 - r;
            float h0 = SWELL[in] * k, h1 = SWELL[jn] * k;
            int[] cs = { rim, body, light, body, wet };
            float up = upper ? 0.55f - r * 0.35f : -0.75f + (3 - r) * 0.35f, un = upper ? 0.55f - (r + 1) * 0.35f : -0.75f + (3 - r - 1) * 0.35f;
            float reach = 1 - 0.75f * Math.abs(in - 3) / 3f, seach = 1 - 0.75f * Math.abs(jn - 3) / 3f;
            strip(x0, Mth.lerp(p, t0, b0), Mth.lerp(q, t0, b0), z0 + 0.03f + h0 * (0.35f + 0.65f * e0) + far0 * reach, z0 + 0.03f + h1 * (0.35f + 0.65f * e0) + far0 * seach, x1, Mth.lerp(p, t1, b1), Mth.lerp(q, t1, b1), z1 + 0.03f + h0 * (0.35f + 0.65f * e1) + far1 * reach, z1 + 0.03f + h1 * (0.35f + 0.65f * e1) + far1 * seach, cs[in], 1, cs[jn], 1, up, un);
        }
    }
}
