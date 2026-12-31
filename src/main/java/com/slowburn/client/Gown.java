package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A skirt with folds that hang, for when it's seen from close by. It goes round both legs wherever they are, and swings behind. */
final class Gown {
    private static int ROUND = 72, DOWN = 24;

    /** The middle of a leg so far below the hip. */
    private static Vector3f leg(Doll d, int i, float down) {
        return down <= 7.1f ? d.point(d.upper[i], 0, -down, 0) : d.point(d.lower[i], 0, 7.1f - down, 0);
    }

    static void draw(Doll d, Skirt.Cut c, PoseStack p, MultiBufferSource buf, int light, float swayX, float swayZ, float spin) {
        ROUND = Painter.lod == 0 ? 72 : Painter.lod == 1 ? 36 : 16;
        DOWN = Painter.lod == 0 ? 24 : Painter.lod == 1 ? 12 : 6;
        Matrix4f back = d.root.invertAffine(new Matrix4f());
        String stuff = c.stuff().name().toLowerCase(java.util.Locale.ROOT);
        boolean lace = c.stuff() == Skirt.Stuff.LACE;
        Vector3f[][] q = new Vector3f[DOWN + 1][ROUND + 1];
        float[][] shade = new float[DOWN + 1][ROUND + 1];
        float len = c.length() * 14 / 12f + 4.2f, full = Math.min(1.7f, c.flare() / 2.4f);
        float[] hip = Flesh.around(d.who, 14);
        for (int k = 0; k <= DOWN; k++) {
            float t = k / (float) DOWN, down = -4.2f + t * len, x, y, z, w, dp, ex = 0, ez = 0;
            if (down < 0) {
                // over the waist and the hips
                float h = (down + 4.2f) / 4.2f, s = h * h * (3 - 2 * h);
                Vector3f m = back.transformPosition(d.point(d.belly, 0, -down, 0));
                x = m.x;
                y = m.y;
                float[] r = Flesh.around(d.who, 14 - down);
                w = r[0] + 0.20f + 0.18f * s;
                dp = (r[1] + r[2]) / 2 + 0.20f + 0.18f * s;
                z = m.z - (r[2] - r[1]) / 2;
            } else {
                Vector3f a = back.transformPosition(leg(d, 2, down)), b = back.transformPosition(leg(d, 3, down));
                float open = c.flare() * Mth.clamp(down / 14f, 0, 1), s = t * t;
                x = (a.x + b.x) / 2 + swayX * s;
                y = (a.y + b.y) / 2;
                z = (a.z + b.z) / 2 + swayZ * s - Mth.lerp(Math.min(1, down / 5), (hip[2] - hip[1]) / 2, 0.2f);
                w = Math.abs(a.x - b.x) / 2 + Mth.lerp(Math.min(1, down / 6), hip[0] + 0.38f - 1.76f, 1.62f) + open;
                dp = Math.abs(a.z - b.z) / 2 + Mth.lerp(Math.min(1, down / 6), (hip[1] + hip[2]) / 2 + 0.38f, 1.75f) + open * 1.04f;
                Vector3f e = back.transformPosition(leg(d, 2, down + 0.5f)).add(back.transformPosition(leg(d, 3, down + 0.5f))).sub(a).sub(b).normalize();
                float g = Math.min(1, down / 5);
                ex = e.x * g;
                ez = e.z * g;
            }
            float deep = Mth.clamp((down + 1.0f) / 11, 0, 1), up = Mth.sqrt(Math.max(0.04f, 1 - ex * ex - ez * ez)), tw = spin * t * t * 0.4f;
            for (int i = 0; i <= ROUND; i++) {
                float a = Mth.TWO_PI * i / ROUND, s = Mth.sin(a), co = Mth.cos(a), px = Math.signum(s) * (float) Math.pow(Math.abs(s), 0.90), pz = Math.signum(co) * (float) Math.pow(Math.abs(co), 0.90);
                // cloth falls in folds that aren't all alike, and there are fewer of them the narrower it's cut
                float f1 = Mth.sin(a * 11 + 1.3f * Mth.sin(a * 2 + 0.7f) + 0.35f * Mth.sin(t * 5)), f2 = Mth.sin(a * 23 + 2.1f * Mth.sin(a * 3 + 2)), fold = (0.62f * f1 + 0.30f * f2 * deep) * (0.05f + 0.34f * deep * full), hem = 0.10f * full * deep * f1;
                float xx = px * (w + fold), zz = pz * (dp + fold), rx = xx * Mth.cos(tw) + zz * Mth.sin(tw), rz = -xx * Mth.sin(tw) + zz * Mth.cos(tw), along = rx * ex + rz * ez;
                q[k][i] = new Vector3f(x + rx - ex * along, y + up * along + (k == DOWN ? hem : 0), z + rz - ez * along);
                shade[k][i] = 1.0f + (0.16f * f1 + 0.07f * f2) * deep * Math.min(1, 0.45f + full * 0.55f) - 0.07f * t;
            }
        }
        Vector3f[][] o = new Vector3f[DOWN + 1][ROUND + 1];
        Vector3f u = new Vector3f(), v = new Vector3f();
        for (int k = 0; k <= DOWN; k++) {
            for (int i = 0; i <= ROUND; i++) {
                q[k][(i + 1) % ROUND].sub(q[k][(i % ROUND + ROUND - 1) % ROUND], u);
                q[Math.max(0, k - 1)][i].sub(q[Math.min(DOWN, k + 1)][i], v);
                Vector3f n = u.cross(v, new Vector3f());
                o[k][i] = n.lengthSquared() < 1.0E-9f ? n.set(0, 1, 0) : n.normalize();
            }
        }
        p.pushPose();
        p.last().pose().mul(d.root);
        p.last().normal().mul(new Matrix3f(d.root));
        VertexConsumer to = buf.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("stuff_" + (lace ? "satin" : stuff))));
        lay(p, to, light, c, q, o, shade, 0, DOWN, c.colour(), 0, lace ? 1.5f : 1);
        if (lace) {
            // a layer of lace over the satin, standing off it a little
            for (int k = 0; k <= DOWN; k++) {
                for (int i = 0; i <= ROUND; i++) {
                    q[k][i].add(new Vector3f(o[k][i]).mul(0.05f + 0.32f * k / DOWN));
                }
            }
            lay(p, buf.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("stuff_lace"))), light, c, q, o, shade, DOWN / 4, DOWN, 0xFFFDF9, 0, 1);
        }
        p.popPose();
    }

    private static void lay(PoseStack p, VertexConsumer to, int light, Skirt.Cut c, Vector3f[][] q, Vector3f[][] o, float[][] shade, int k0, int k1, int colour, float lift, float even) {
        Matrix4f m = p.last().pose();
        Matrix3f n = p.last().normal();
        float r = (colour >> 16 & 255) / 255f, g = (colour >> 8 & 255) / 255f, b = (colour & 255) / 255f, tile = switch (c.stuff()) {
            case SEQUINS -> 7.2f;
            case LACE -> 9;
            default -> 8;
        };
        for (int k = k0; k < k1; k++) {
            boolean hem = c.hem() != 0 && k == k1 - 1;
            float hr = hem ? (c.hem() >> 16 & 255) / 255f : r, hg = hem ? (c.hem() >> 8 & 255) / 255f : g, hb = hem ? (c.hem() & 255) / 255f : b;
            for (int i = 0; i < ROUND; i++) {
                for (int e = 0; e < 4; e++) {
                    int kk = e == 0 || e == 3 ? k : k + 1, ii = e > 1 ? i + 1 : i;
                    Vector3f a = q[kk][ii], w = o[kk][ii];
                    float s = shade[kk][ii];
                    // satin throws light back in bands, velvet at its edges
                    float up = w.y * 0.55f + 0.62f * w.z - 0.42f * w.x, gloss = switch (c.stuff()) {
                        case SATIN -> 0.62f * (float) Math.pow(Math.max(0, up), 7) + 0.10f * Math.max(0, -w.x);
                        case LACE -> 0.14f * (float) Math.pow(Math.max(0, up), 5);
                        case VELVET -> 0.20f * (1 - Math.abs(w.z)) * (s > 1 ? 1 : 0.4f);
                        case SEQUINS -> 0.35f * (float) Math.pow(Math.max(0, up), 3);
                        default -> 0;
                    };
                    float x = hr * s + gloss * (0.45f + 0.55f * hr), y = hg * s + gloss * (0.45f + 0.55f * hg), z = hb * s + gloss * (0.45f + 0.55f * hb);
                    if (c.stuff() == Skirt.Stuff.VELVET) {
                        x = hr * s + gloss * hr * 3;
                        y = hg * s + gloss * hg * 3;
                        z = hb * s + gloss * hb * 3;
                    }
                    to.vertex(m, a.x, a.y, a.z).color(Math.min(1, x * (c.stuff() == Skirt.Stuff.SEQUINS ? 1.12f : 1)), Math.min(1, y * (c.stuff() == Skirt.Stuff.SEQUINS ? 1.12f : 1)), Math.min(1, z * (c.stuff() == Skirt.Stuff.SEQUINS ? 1.12f : 1)), 1).uv(ii * 28.8f / ROUND / tile * (c.stuff() == Skirt.Stuff.SEQUINS ? 1.0f : 1), kk * 16f / DOWN / tile).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, w.x, w.y * 0.6f, w.z).endVertex();
                }
            }
        }
    }

    private Gown() {
    }
}
