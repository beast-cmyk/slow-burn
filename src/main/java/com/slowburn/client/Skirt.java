package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A skirt that goes round both legs wherever they are, and swings behind when its wearer turns. */
public final class Skirt {
    public enum Stuff { COTTON, SATIN, VELVET, SEQUINS, LACE }

    /** How far below the hips it reaches (12 is the ground), how wide it opens, and what it's made of. */
    public record Cut(float length, float flare, int colour, Stuff stuff, int hem) {
    }

    // sequins are small, and everything else is fine with bigger patches
    private static int ROUND = 24, DOWN = 11;

    /** The middle of a leg so far below the hip. */
    private static Vector3f leg(Doll d, int i, float down) {
        Vector3f v = down <= 6 ? d.point(d.upper[i], 0, -down, 0) : d.point(d.lower[i], 0, 6 - down, 0);
        return v;
    }

    public static void draw(Doll d, Cut c, PoseStack p, VertexConsumer to, int light, float swayX, float swayZ, float spin) {
        boolean fine = c.stuff == Stuff.SEQUINS;
        ROUND = fine ? 48 : 24;
        DOWN = fine ? 26 : 11;
        Matrix4f back = d.root.invertAffine(new Matrix4f());
        float[][] ring = new float[DOWN + 1][7];
        for (int k = 0; k <= DOWN; k++) {
            float t = k / (float) DOWN, down = -3.6f + t * (c.length + 3.6f);
            float[] o = ring[k];
            float open = c.flare * Mth.clamp((down + 1.5f) / 13.5f, 0, 1);
            if (down < 0) {
                Vector3f m = back.transformPosition(d.point(d.belly, 0, -down, 0));
                o[0] = m.x;
                o[1] = m.y;
                o[2] = m.z;
                o[3] = 4.35f + 0.25f * t;
                o[4] = 2.45f + 0.3f * t + (3.6f + down) * 0.10f;
            } else {
                Vector3f a = back.transformPosition(leg(d, 2, down)), b = back.transformPosition(leg(d, 3, down));
                float s = t * t;
                o[0] = (a.x + b.x) / 2 + swayX * s;
                o[1] = (a.y + b.y) / 2;
                o[2] = (a.z + b.z) / 2 + swayZ * s;
                o[3] = Math.abs(a.x - b.x) / 2 + 2.5f + open;
                o[4] = Math.abs(a.z - b.z) / 2 + 2.6f + open * 1.05f;
                // it hangs square to the legs, wherever they point
                Vector3f e = back.transformPosition(leg(d, 2, down + 0.5f)).add(back.transformPosition(leg(d, 3, down + 0.5f))).sub(a).sub(b);
                e.normalize();
                float k2 = Math.min(1, down / 5);
                o[5] = e.x * k2;
                o[6] = e.z * k2;
            }
        }
        p.pushPose();
        p.last().pose().mul(d.root);
        p.last().normal().mul(new Matrix3f(d.root));
        Matrix4f m = p.last().pose();
        Matrix3f n = p.last().normal();
        float r = (c.colour >> 16 & 255) / 255f, g = (c.colour >> 8 & 255) / 255f, b = (c.colour & 255) / 255f;
        float[] q = new float[12], nor = new float[3];
        for (int k = 0; k < DOWN; k++) {
            for (int i = 0; i < ROUND; i++) {
                corner(ring, k, i, spin, c, q, 0);
                corner(ring, k + 1, i, spin, c, q, 3);
                corner(ring, k + 1, i + 1, spin, c, q, 6);
                corner(ring, k, i + 1, spin, c, q, 9);
                float ux = q[3] - q[0], uy = q[4] - q[1], uz = q[5] - q[2], vx = q[9] - q[0], vy = q[10] - q[1], vz = q[11] - q[2];
                nor[0] = uy * vz - uz * vy;
                nor[1] = uz * vx - ux * vz;
                nor[2] = ux * vy - uy * vx;
                // so that it's no brighter than what it's sewn to
                nor[1] *= 0.3f;
                float l = Mth.sqrt(nor[0] * nor[0] + nor[1] * nor[1] + nor[2] * nor[2]) + 1.0E-6f;
                nor[0] /= l;
                nor[1] /= l;
                nor[2] /= l;
                float s = shade(c, k, i, spin), w = 0;
                if (c.stuff == Stuff.SEQUINS && s > 1.4f) {
                    w = 0.35f;
                }
                float cr = Mth.lerp(w, r, 1), cg = Mth.lerp(w, g, 0.95f), cb = Mth.lerp(w, b, 0.8f);
                if (k == DOWN - 1 && c.hem != 0) {
                    cr = (c.hem >> 16 & 255) / 255f;
                    cg = (c.hem >> 8 & 255) / 255f;
                    cb = (c.hem & 255) / 255f;
                    s = 1;
                }
                Vox.quad(m, n, to, light, Math.min(1, cr * s), Math.min(1, cg * s), Math.min(1, cb * s), nor, q[0], q[1], q[2], q[3], q[4], q[5], q[6], q[7], q[8], q[9], q[10], q[11]);
            }
        }
        p.popPose();
    }

    private static void corner(float[][] ring, int k, int i, float spin, Cut c, float[] q, int at) {
        float[] o = ring[k];
        float t = k / (float) DOWN, a = i * Mth.TWO_PI / ROUND, s = Mth.sin(a), z = Mth.cos(a);
        // a little square at the waist, like the body, and rounder further down; the folds open towards the hem
        float sq = Mth.lerp(Math.min(1, t * 1.6f), 0.36f, 0.12f), e = 1 + sq * (Math.abs(s * z) * 2) * 0.9f;
        float fold = 1 + (0.03f + 0.075f * t) * Math.min(1.6f, c.flare / 2.2f) * Mth.cos(i * Mth.TWO_PI / 3 + (k > 4 ? 0.0f : 0.0f)) * t;
        float tw = spin * t * t * 0.4f;
        float x = s * o[3] * e * fold, y = z * o[4] * e * fold;
        float px = x * Mth.cos(tw) + y * Mth.sin(tw), pz = -x * Mth.sin(tw) + y * Mth.cos(tw), along = px * o[5] + pz * o[6], up = Mth.sqrt(Math.max(0.04f, 1 - o[5] * o[5] - o[6] * o[6]));
        q[at] = o[0] + px - o[5] * along;
        q[at + 1] = o[1] + up * along;
        q[at + 2] = o[2] + pz - o[6] * along;
    }

    private static float shade(Cut c, int k, int i, float spin) {
        int h = (int) (((i * 0x9E3779B1L ^ k * 0x85EBCA77L ^ (long) i * k * 0x27D4EB2FL) >>> 13) & 15);
        float fold = Mth.cos((i + 0.5f) * Mth.TWO_PI / 3) * 0.10f * Math.min(1, k * 11f / DOWN / 4f), down = 1.03f - 0.16f * k / DOWN;
        return switch (c.stuff) {
            case SATIN -> down + fold * 1.5f + (Mth.sin(i * 0.9f + k * 0.55f) > 0.86f ? 0.24f : 0) - (Mth.sin(i * 0.9f + k * 0.55f + 3) > 0.86f ? 0.09f : 0);
            case VELVET -> down + fold + (h - 7) * 0.012f + (Mth.sin(i * 1.3f) > 0.8f ? 0.35f : 0);
            case SEQUINS -> down * (h > 13 ? 1.7f : h > 8 ? 1.12f : h < 3 ? 0.74f : 0.92f) + fold * 0.6f;
            case LACE -> down + 0.04f + fold * 0.7f + ((i + k) % 2 == 0 ? 0.03f : -0.03f);
            default -> down + fold + (h - 7) * 0.006f;
        };
    }

    private Skirt() {
    }
}
