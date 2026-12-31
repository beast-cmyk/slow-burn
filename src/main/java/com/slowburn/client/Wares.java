package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Small things that people wear on themselves: chains, earrings, glasses, and what a doctor has round the neck. */
final class Wares {
    private final Matrix4f m;
    private final Matrix3f n;
    private final VertexConsumer to;
    private final int light;

    private Wares(PoseStack p, VertexConsumer to, int light) {
        this.m = p.last().pose();
        this.n = p.last().normal();
        this.to = to;
        this.light = light;
    }

    /** A chain that lies on the skin, and what hangs on it. */
    static void neck(String kind, Doll d, PoseStack p, VertexConsumer to, int light) {
        Doll.at(p, d.chest);
        Wares w = new Wares(p, to, light);
        if (kind.endsWith("doctor")) {
            w.listen(d.who);
            p.popPose();
            return;
        }
        int chain = kind.endsWith("moon") ? 0xD4DAEC : kind.endsWith("pearl") ? 0xFFFDF6 : 0xE8BE54, gem = kind.endsWith("ruby") ? 0xD8203A : kind.endsWith("moon") ? 0xF4F8FF : kind.endsWith("pearl") ? 0xFFFDF6 : 0xF6DC82;
        boolean beads = kind.endsWith("pearl");
        int k = 26;
        float[][] at = new float[k + 1][];
        for (int i = 0; i <= k; i++) {
            float s = -1 + 2f * i / k, x = 1.50f * Mth.sin(s * Mth.HALF_PI), y = 5.75f - 1.55f * (1 - s * s);
            at[i] = new float[] { x, y, Flesh.front(d.who, x, y) + 0.06f };
        }
        if (beads) {
            for (float[] a : at) {
                w.bead(a[0], a[1], a[2], 0.10f, chain);
            }
        } else {
            w.wire(at, 0.030f, chain);
            w.bead(0, 4.03f, Flesh.front(d.who, 0, 4.03f) + 0.12f, 0.17f, gem);
        }
        p.popPose();
    }

    /** Two tubes that become one, and a cold round thing at the end of it. */
    private void listen(String who) {
        for (int side = -1; side <= 1; side += 2) {
            float[][] at = new float[17][];
            for (int i = 0; i <= 16; i++) {
                float t = i / 16f, x = side * (1.55f * (float) Math.pow(1 - t, 0.75) + 0.04f), y = 6.1f - 4.1f * t;
                at[i] = new float[] { x, y, Flesh.front(who, x, y) + 0.30f };
            }
            wire(at, 0.10f, 0x343C4A);
        }
        float[][] at = new float[7][];
        for (int i = 0; i < 7; i++) {
            at[i] = new float[] { 0.05f * i, 2.0f - 0.18f * i, Flesh.front(who, 0.05f * i, 2.0f - 0.18f * i) + 0.30f };
        }
        wire(at, 0.10f, 0x343C4A);
        bead(0.32f, 0.72f, Flesh.front(who, 0.3f, 0.72f) + 0.30f, 0.32f, 0xC8D0DA);
    }

    /** One in each ear, or in only one of them. */
    static void ears(String kind, String who, PoseStack p, VertexConsumer to, int light) {
        Wares w = new Wares(p, to, light);
        float[] e = Flesh.ear(who);
        int c = kind.endsWith("ruby") || kind.endsWith("red") ? 0xD8203A : kind.endsWith("moon") ? 0xF0F4FF : kind.endsWith("green") ? 0x1E9A5E : kind.endsWith("pearl") ? 0xFFFDF6 : 0xE8BE54;
        boolean one = kind.endsWith("one"), pearl = kind.endsWith("pearl");
        for (int side = one ? 1 : -1; side <= 1; side += 2) {
            float x = side * (e[0] + 0.02f), y = e[1] + 0.12f, z = e[2] + 0.06f;
            w.bead(x, y, z, one || pearl ? 0.17f : 0.10f, one ? 0xE8BE54 : pearl ? c : 0xE8BE54);
            if (!one && !pearl) {
                w.wire(new float[][] { { x, y, z }, { x, y - 0.55f, z } }, 0.025f, 0xE8BE54);
                w.bead(x, y - 0.78f, z, 0.20f, c);
            }
        }
    }

    /** A flower behind the left ear. */
    static void flower(PoseStack p, VertexConsumer to, int light) {
        p.pushPose();
        p.translate(3.05f, 5.0f, 0.5f);
        p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(62));
        p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-12));
        for (int ring = 0; ring < 2; ring++) {
            for (int i = 0; i < 6; i++) {
                p.pushPose();
                p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(60 * i + 30 * ring));
                p.translate(0, ring == 0 ? 0.62f : 0.36f, ring * 0.14f);
                p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(ring == 0 ? -14 : -34));
                p.scale(0.36f, 0.48f, 0.10f);
                new Wares(p, to, light).bead(0, 0, 0, 1, ring == 0 ? 0xE46A86 : 0xF4A0B2);
                p.popPose();
            }
        }
        new Wares(p, to, light).bead(0, 0, 0.26f, 0.17f, 0xF2CC5A);
        p.popPose();
    }

    /** Thin round ones, that sit on the nose where they ought to. */
    static void glasses(String who, PoseStack p, VertexConsumer to, int light, int c) {
        Wares w = new Wares(p, to, light);
        float[] e = Flesh.eye(who);
        float z = Math.max(e[2] + 0.42f, e[3] - 0.02f), rx = 0.90f, ry = 0.80f;
        int k = 28;
        for (int side = -1; side <= 1; side += 2) {
            float[][] ring = new float[k + 1][];
            for (int i = 0; i <= k; i++) {
                float a = Mth.TWO_PI * i / k, x = e[0] + 0.03f + rx * Mth.sin(a), y = e[1] - 0.06f + ry * Mth.cos(a);
                ring[i] = new float[] { side * x, y, z - 0.085f * x * x };
            }
            w.wire(ring, 0.055f, c);
            float x = e[0] + 0.03f + rx, far = Math.min(2.72f, Flesh.ear(who)[0]);
            w.wire(new float[][] { { side * x, e[1] + 0.12f, z - 0.085f * x * x }, { side * (x + 0.20f), e[1] + 0.13f, z - 0.085f * x * x - 0.40f }, { side * far, e[1] + 0.12f, 1.4f }, { side * (far + 0.10f), e[1] + 0.05f, -0.2f } }, 0.05f, c);
        }
        float x = e[0] + 0.03f - rx;
        w.wire(new float[][] { { -x, e[1] + 0.06f, z - 0.085f * x * x }, { -x * 0.4f, e[1] + 0.20f, z + 0.03f }, { x * 0.4f, e[1] + 0.20f, z + 0.03f }, { x, e[1] + 0.06f, z - 0.085f * x * x } }, 0.055f, c);
    }

    private void bead(float x, float y, float z, float r, int c) {
        int a = 8, b = 5;
        for (int j = 0; j < b; j++) {
            for (int i = 0; i < a; i++) {
                for (int e = 0; e < 4; e++) {
                    float u = Mth.TWO_PI * (i + (e > 1 ? 1 : 0)) / a, v = Mth.PI * (j + (e == 0 || e == 3 ? 0 : 1)) / b, nx = Mth.sin(v) * Mth.sin(u), ny = Mth.cos(v), nz = Mth.sin(v) * Mth.cos(u), up = Math.max(0, ny * 0.6f - nx * 0.4f + nz * 0.6f), s = 0.70f + 0.30f * up, g = 0.55f * up * up * up * up;
                    put(x + nx * r, y + ny * r, z + nz * r, nx, ny, nz, c, s, g);
                }
            }
        }
    }

    /** Something thin and round that goes from place to place. */
    private void wire(float[][] at, float r, int c) {
        Vector3f[] go = new Vector3f[at.length];
        for (int i = 0; i < at.length; i++) {
            float[] a = at[Math.max(0, i - 1)], b = at[Math.min(at.length - 1, i + 1)];
            go[i] = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
            if (go[i].lengthSquared() < 1.0E-8f) {
                go[i].set(0, 1, 0);
            }
            go[i].normalize();
        }
        for (int i = 0; i + 1 < at.length; i++) {
            for (int k = 0; k < 6; k++) {
                for (int e = 0; e < 4; e++) {
                    int j = e == 0 || e == 3 ? i : i + 1;
                    float a = Mth.TWO_PI * (k + (e > 1 ? 1 : 0)) / 6;
                    Vector3f side = Math.abs(go[j].z) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
                    side.sub(new Vector3f(go[j]).mul(side.dot(go[j]))).normalize();
                    Vector3f up = new Vector3f(go[j]).cross(side), o = side.mul(Mth.cos(a)).add(up.mul(Mth.sin(a)));
                    float s = 0.75f + 0.25f * Math.max(0, o.y), g = 0.45f * (float) Math.pow(Math.max(0, o.y * 0.6f + o.z * 0.7f), 4);
                    put(at[j][0] + o.x * r, at[j][1] + o.y * r, at[j][2] + o.z * r, o.x, o.y, o.z, c, s, g);
                }
            }
        }
    }

    private void put(float x, float y, float z, float nx, float ny, float nz, int c, float s, float g) {
        to.vertex(m, x, y, z).color(Math.min(1, (c >> 16 & 255) / 255f * s + g), Math.min(1, (c >> 8 & 255) / 255f * s + g), Math.min(1, (c & 255) / 255f * s + g), 1).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }
}
